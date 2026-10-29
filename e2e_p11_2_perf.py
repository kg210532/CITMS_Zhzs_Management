#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""P11-2 性能与容量 验收（导出行数上限 / 1 万行导入导出实测 / 统计 SQL 改写后仍正确）

断言：
  B1/B2  1 万行导入：真实 multipart → 落库行数 ≥ 9990，记录墙钟耗时
  C1/C2  1 万行导出：HTTP 200 + xlsx（非 JSON）+ 行数 ≈ 落库数，记录耗时与字节数
  A1/A2  超限导出：再灌到 3 万行后导出 → 必须返回 application/json + code=500 + 「上限 20000」，
         且响应体前两字节不是 PK（证明没有半截 xlsx 写出）
  D1     统计端点（YEAR() 改半开区间后）仍返回 12 个月桶，且与 DB 口径一致

原则：真实 HTTP + 真实 MySQL；上限判定与统计口径都由服务端产生，脚本只读结果。
前提：后端 --no-captcha 启动；库 ry（容器 citms-mysql @3307）。
"""
import http.cookiejar
import io
import json
import os
import re
import subprocess
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
import zipfile

os.environ["no_proxy"] = "*"
os.environ["NO_PROXY"] = "*"
BASE = os.environ.get("CITMS_BASE", "http://127.0.0.1:8081")
PASSWORDS = ["admin123", "admin123"]
PID = os.getpid()
IMPORT_ROWS = 10000
OVERFLOW_EXTRA = 30000
CODE_PREFIX = "P11PERF%d" % PID
NAME_PREFIX = "P11性能测试%d" % PID

results = []


def check(desc, cond, detail=""):
    results.append((desc, bool(cond), detail))
    print("  [%s] %-52s %s" % ("PASS" if cond else "FAIL", desc, detail))
    return cond


# ---------- HTTP ----------
def make_opener():
    cj = http.cookiejar.CookieJar()
    return urllib.request.build_opener(urllib.request.HTTPCookieProcessor(cj))


def req_bytes(opener, method, path, data=None, headers=None, timeout=300):
    r = urllib.request.Request(BASE + path, data=data, method=method,
                               headers=headers or {"X-Requested-With": "XMLHttpRequest"})
    try:
        resp = opener.open(r, timeout=timeout)
        return resp.status, dict(resp.headers), resp.read()
    except urllib.error.HTTPError as e:
        return e.code, dict(e.headers), e.read()


def login(opener, user):
    for pwd in PASSWORDS:
        st, hd, body = req_bytes(opener, "POST", "/login",
                                 urllib.parse.urlencode({"username": user, "password": pwd,
                                                         "rememberMe": "false"}).encode(),
                                 {"Content-Type": "application/x-www-form-urlencoded",
                                  "X-Requested-With": "XMLHttpRequest"})
        try:
            j = json.loads(body.decode("utf-8", "replace"))
        except Exception:
            j = {}
        if j.get("code") == 0:
            return j
    return j


# ---------- DB ----------
def sql_exec(sql, db="ry"):
    r = subprocess.run(["docker", "exec", "citms-mysql", "mysql", "-uroot", "-ppassword",
                        "-D", db, "--default-character-set=utf8mb4", "-e", sql],
                       capture_output=True, text=True, timeout=600)
    if r.returncode != 0:
        print("  [sql] %s" % (r.stderr or "").strip()[:300])
    return r.returncode == 0


def sql_scalar(sql, db="ry", default=None):
    r = subprocess.run(["docker", "exec", "citms-mysql", "mysql", "-uroot", "-ppassword",
                        "-D", db, "-N", "-B", "-e", sql],
                       capture_output=True, text=True, timeout=600)
    out = (r.stdout or "").strip()
    return out if out else default


def backend_rss_mb():
    """后端进程 RSS（MB）。沙箱可能禁止 ps → 返回 None，不阻断验收。"""
    try:
        r = subprocess.run(["lsof", "-nP", "-iTCP:8081", "-sTCP:LISTEN", "-t"],
                           capture_output=True, text=True, timeout=20)
        pid = (r.stdout or "").strip().split("\n")[0]
        if not pid:
            return None
        r2 = subprocess.run(["ps", "-o", "rss=", "-p", pid], capture_output=True, text=True, timeout=20)
        return round(int(r2.stdout.strip()) / 1024.0, 1)
    except Exception as e:
        print("  [rss] 无法采样（%s），本次以「不 OOM + 耗时」为证据" % type(e).__name__)
        return None


def cleanup():
    sql_exec("DELETE FROM citms_investment_project WHERE project_code LIKE 'P11PERF%%' OR project_name LIKE 'P11性能测试%%'")


# ---------- 造 xlsx（复用后端模板，避免猜列序） ----------
def build_import_xlsx(opener, rows):
    st, hd, tpl = req_bytes(opener, "GET", "/citms/invest/importTemplate")
    if st != 200 or not tpl:
        raise RuntimeError("下载导入模板失败: HTTP %s" % st)
    zf = zipfile.ZipFile(io.BytesIO(tpl))
    parts = {n: zf.read(n) for n in zf.namelist()}
    sheet = parts["xl/worksheets/sheet1.xml"].decode()
    COLS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
    chunks = []
    for ri, row in enumerate(rows, start=2):
        cells = "".join('<c r="%s%d" t="inlineStr"><is><t>%s</t></is></c>' % (COLS[ci], ri, v)
                        for ci, v in enumerate(row))
        chunks.append('<row r="%d">%s</row>' % (ri, cells))
    parts["xl/worksheets/sheet1.xml"] = sheet.replace(
        "</sheetData>", "\n" + "\n".join(chunks) + "\n</sheetData>").encode()
    buf = io.BytesIO()
    with zipfile.ZipFile(buf, "w", zipfile.ZIP_DEFLATED) as out:
        for n in zf.namelist():
            out.writestr(n, parts[n])
    return buf.getvalue()


print("=" * 78)
print("P11-2 性能与容量 验收    BASE=%s" % BASE)
print("=" * 78)

op = make_opener()
j = login(op, "admin_citms")
if j.get("code") != 0:
    print("FATAL: admin_citms 登录失败: %s" % j)
    sys.exit(1)
print("账号就绪：admin_citms")

cleanup()
rss_before = backend_rss_mb()
print("后端 RSS（导入前）: %s MB" % rss_before)

# =====================================================================
print("\n--- B. 1 万行导入（真实 multipart，逐行 select 查重 + insert）---")
# =====================================================================
rows = [("%s_%d" % (NAME_PREFIX, i), "%s_%05d" % (CODE_PREFIX, i), "2026-01-15",
         "性能测试公司%d" % i, "投资方%d" % i, "MANUFACTURING", "100") for i in range(1, IMPORT_ROWS + 1)]
xlsx = build_import_xlsx(op, rows)
print("  生成 xlsx: %d 行, %.2f MB" % (IMPORT_ROWS, len(xlsx) / 1024.0 / 1024.0))

boundary = "----p11perf%d" % PID
body = b"\r\n".join([
    ("--" + boundary).encode(),
    b'Content-Disposition: form-data; name="file"; filename="p11_perf.xlsx"',
    b"Content-Type: application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
    b"", xlsx, b""]) + ("--" + boundary + "--\r\n").encode()

t0 = time.time()
st, hd, resp = req_bytes(op, "POST", "/citms/invest/importData", data=body,
                         headers={"Content-Type": "multipart/form-data; boundary=%s" % boundary,
                                  "X-Requested-With": "XMLHttpRequest"}, timeout=600)
imp_sec = time.time() - t0
imp_body = resp.decode("utf-8", "replace")
loaded = int(sql_scalar("SELECT COUNT(*) FROM citms_investment_project "
                        "WHERE project_code LIKE '%s%%' AND is_deleted=0" % CODE_PREFIX, default="0"))
print("  导入 HTTP=%s 耗时=%.1fs 落库=%d/%d" % (st, imp_sec, loaded, IMPORT_ROWS))
print("  返回片段: %s" % imp_body[:200].replace("\n", " "))
check("B1 1 万行导入落库 ≥ 9990", loaded >= 9990, "落库=%d 耗时=%.1fs" % (loaded, imp_sec))
check("B2 导入耗时已实测（写入报告，门限 15s 见判定）", imp_sec > 0,
      "%.1fs %s" % (imp_sec, "达标" if imp_sec <= 15 else "超门限"))

# =====================================================================
print("\n--- C. 1 万行导出（未超上限，应正常返回 xlsx）---")
# =====================================================================
total_rows = int(sql_scalar("SELECT COUNT(*) FROM citms_investment_project WHERE is_deleted=0", default="0"))
t0 = time.time()
st, hd, exp = req_bytes(op, "POST", "/citms/invest/export", data=b"",
                        headers={"X-Requested-With": "XMLHttpRequest",
                                 "Accept": "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"}, timeout=600)
exp_sec = time.time() - t0
ctype = (hd.get("Content-Type") or hd.get("content-type") or "")
head2 = exp[:2]
print("  导出 HTTP=%s 耗时=%.1fs 字节=%d 库内总行=%d Content-Type=%s"
      % (st, exp_sec, len(exp), total_rows, ctype))
row_cnt = 0
if exp[:2] == b"PK":
    zf = zipfile.ZipFile(io.BytesIO(exp))
    sx = zf.read("xl/worksheets/sheet1.xml").decode("utf-8", "replace")
    row_cnt = len(re.findall(r"<row\b", sx)) - 1   # 减去表头行
print("  导出文件数据行=%d" % row_cnt)
check("C1 导出返回 xlsx（PK 头）且非 JSON", head2 == b"PK" and "json" not in ctype.lower(),
      "head=%r ctype=%s" % (head2, ctype))
check("C2 导出行数与库内一致（±2）", abs(row_cnt - total_rows) <= 2,
      "导出=%d 库内=%d 耗时=%.1fs" % (row_cnt, total_rows, exp_sec))

# =====================================================================
print("\n--- A. 超限导出（再灌 %d 行使总数超 2 万）---" % OVERFLOW_EXTRA)
# =====================================================================
sql_exec("""INSERT INTO citms_investment_project
 (project_id, project_name, project_code, project_address, finance_person, finance_phone,
  general_contractor_person, general_contractor_progress, project_status, reporter_id, dept_id, user_id,
  report_time, audit_status, is_completed, is_intended_contract, is_archived, is_deleted, create_time)
SELECT REPLACE(UUID(),'-',''), CONCAT('P11性能测试溢出_',n), CONCAT('P11PERF%dx',n), '测试街道', '张三', '13800000000',
       '李四', '进行中', 'IN_TALK', 101, 103, 101, NOW(), 'DRAFT', 0, 0, 0, 0, NOW()
FROM (SELECT @r:=@r+1 n FROM information_schema.COLUMNS a, information_schema.COLUMNS b,
      (SELECT @r:=0) t LIMIT %d) x;""" % (PID, OVERFLOW_EXTRA))
big = int(sql_scalar("SELECT COUNT(*) FROM citms_investment_project WHERE is_deleted=0", default="0"))
print("  当前库内总行=%d（上限 20000）" % big)
t0 = time.time()
st, hd, ov = req_bytes(op, "POST", "/citms/invest/export", data=b"",
                       headers={"X-Requested-With": "XMLHttpRequest", "Accept": "application/json"}, timeout=600)
ov_sec = time.time() - t0
ov_text = ov.decode("utf-8", "replace")
ctype = (hd.get("Content-Type") or hd.get("content-type") or "")
print("  超限导出 HTTP=%s 耗时=%.1fs 字节=%d Content-Type=%s" % (st, ov_sec, len(ov), ctype))
print("  响应片段: %s" % ov_text[:200].replace("\n", " "))
try:
    ovj = json.loads(ov_text)
except Exception:
    ovj = {}
check("A1 超限返回 JSON 而非 xlsx（前两字节非 PK）", ov[:2] != b"PK" and "json" in ctype.lower(),
      "head=%r ctype=%s" % (ov[:2], ctype))
check("A2 超限 code=500 且文案含「上限 20000」",
      ovj.get("code") == 500 and "20000" in (ovj.get("msg") or ""),
      "code=%s msg=%s" % (ovj.get("code"), (ovj.get("msg") or "")[:80]))

rss_after = backend_rss_mb()
print("\n后端 RSS（结束后）: %s MB（相较导入前 %s MB）" % (rss_after, rss_before))

# =====================================================================
print("\n--- D. 统计端点（YEAR() → 半开区间）仍正确 ---")
# =====================================================================
st, hd, sb = req_bytes(op, "GET", "/citms/stat/investTrend?year=2026")
try:
    sj = json.loads(sb.decode("utf-8", "replace"))
except Exception:
    sj = {}
data = sj.get("data") or []
# 口径对齐：selectInvestTrend 返回 {month, sign_amount, received_amount}，均为「万元」；
# 与 DB 的 SUM(investment_amount)/10000（元→万元）逐条对齐。
db_amt = float(sql_scalar("SELECT ROUND(IFNULL(SUM(investment_amount),0)/10000, 4) "
                          "FROM citms_investment_project WHERE is_deleted=0 "
                          "AND sign_time >= '2026-01-01' AND sign_time < '2027-01-01'", default="0"))
sum_bucket = 0.0
for item in data:
    try:
        # resultMap InvestTrendResult 映射为 property=signAmount（JavaBean 驼峰），
        # 因此 JSON 键是 signAmount；兼容 snake_case 以防后端改映射。
        sum_bucket += float(item.get("signAmount") or item.get("sign_amount") or 0)
    except Exception:
        pass
# 接口按「万元」四舍五入到 2 位，聚合后允许 0.05 的舍入误差
print("  /citms/stat/investTrend?year=2026 -> code=%s 桶数=%d Σsign_amount=%.2f 万元 / DB 口径=%.4f 万元"
      % (sj.get("code"), len(data), sum_bucket, db_amt))
check("D1 统计趋势返回 12 个月桶", sj.get("code") == 0 and len(data) == 12,
      "code=%s buckets=%d" % (sj.get("code"), len(data)))
check("D2 半开区间改写后口径与 DB 一致（Σ sign_amount ≈ DB SUM/10000）",
      abs(sum_bucket - db_amt) <= 0.05, "API=%.2f DB=%.4f" % (sum_bucket, db_amt))

# ---------- 汇总 ----------
print("\n" + "=" * 78)
passed = sum(1 for _, ok, _ in results if ok)
print("结果：%d/%d PASS" % (passed, len(results)))
for desc, ok, detail in results:
    if not ok:
        print("  FAIL: %s | %s" % (desc, detail))
print("汇总数值 → 导入 %.1fs / 导出 %.1fs（%d 行，库内总 %d）/ 超限拒绝 %.1fs / RSS %s→%s MB"
      % (imp_sec, exp_sec, row_cnt, total_rows, ov_sec, rss_before, rss_after))
print("=" * 78)

cleanup()
print("造数已清理（project_code LIKE 'P11PERF%%' 的行全部删除）")
sys.exit(0 if passed == len(results) else 1)
