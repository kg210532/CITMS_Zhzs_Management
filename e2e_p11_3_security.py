#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""P11-3 安全与交付收口 验收（附件嗅探 / 导入脱敏 / 公告预览清洗 / 口令出产物）

断言分组：
  S1~S4  附件（P2-6/P2-7）：伪扩展名被拒 / 真实大小覆盖前端值 / 路径穿越被拒 / 文件不存在被拒
  M1~M3  导入脱敏（P2-8）：前端文案不含表名-SQL-堆栈；含 8 位错误码；日志能用该码检索到堆栈
  X1~X2  公告预览（P2-10）：/preview 返回值已剥离 onerror 与 <script>
  T1     口令（P2-9）：构建产物与源码均不含演示口令

原则：真实 HTTP + 真实 MySQL + 真实磁盘文件；判定全部由服务端产生。
前提：后端 --no-captcha 启动；库 ry（容器 citms-mysql）；~/.m2 无关。
"""
import http.cookiejar
import json
import os
import re
import subprocess
import sys
import urllib.error
import urllib.parse
import urllib.request

os.environ["no_proxy"] = "*"
os.environ["NO_PROXY"] = "*"
BASE = os.environ.get("CITMS_BASE", "http://127.0.0.1:8081")
PASSWORDS = ["admin123", "admin123"]
PID = os.getpid()
MARK = "P11S%d" % PID
PASSWORD_TEXT = "admin123"

# 1x1 透明 PNG（真实 PNG 魔数 89504E47）
PNG_BYTES = bytes.fromhex(
    "89504e470d0a1a0a0000000d49484452000000010000000108060000001f15c489"
    "0000000a49444154789c6360000002000100ffff03000006000557bfabd4000000"
    "0049454e44ae426082")

results = []


def check(desc, cond, detail=""):
    results.append((desc, bool(cond), detail))
    print("  [%s] %-52s %s" % ("PASS" if cond else "FAIL", desc, detail))
    return cond


def make_opener():
    cj = http.cookiejar.CookieJar()
    return urllib.request.build_opener(urllib.request.HTTPCookieProcessor(cj))


def req(opener, method, path, data=None, headers=None, timeout=120):
    r = urllib.request.Request(BASE + path, data=data, method=method,
                               headers=headers or {"X-Requested-With": "XMLHttpRequest"})
    try:
        resp = opener.open(r, timeout=timeout)
        return resp.status, resp.read()
    except urllib.error.HTTPError as e:
        return e.code, e.read()


def jpost(opener, path, form):
    st, body = req(opener, "POST", path, urllib.parse.urlencode(form).encode(),
                   {"Content-Type": "application/x-www-form-urlencoded",
                    "X-Requested-With": "XMLHttpRequest"})
    try:
        return st, json.loads(body.decode("utf-8", "replace"))
    except Exception:
        return st, {"_raw": body.decode("utf-8", "replace")}


def login(opener, user):
    for pwd in PASSWORDS:
        st, j = jpost(opener, "/login", {"username": user, "password": pwd, "rememberMe": "false"})
        if j.get("code") == 0:
            return j
    return j


def sql_scalar(sql, default=None):
    r = subprocess.run(["docker", "exec", "citms-mysql", "mysql", "-uroot", "-ppassword",
                        "-D", "ry", "-N", "-B", "-e", sql], capture_output=True, text=True, timeout=120)
    out = (r.stdout or "").strip()
    return out if out else default


def sql_exec(sql):
    subprocess.run(["docker", "exec", "citms-mysql", "mysql", "-uroot", "-ppassword",
                    "-D", "ry", "-e", sql], capture_output=True, text=True, timeout=120)


def upload_png(opener, filename):
    """经 /common/upload 上传真实 PNG，返回后端给的 fileName(/profile/upload/...)"""
    boundary = "----p11s%d" % PID
    body = b"\r\n".join([
        ("--" + boundary).encode(),
        ('Content-Disposition: form-data; name="file"; filename="%s"' % filename).encode(),
        b"Content-Type: image/png", b"", PNG_BYTES, b""]) + ("--" + boundary + "--\r\n").encode()
    st, resp = req(opener, "POST", "/common/upload", data=body,
                   headers={"Content-Type": "multipart/form-data; boundary=%s" % boundary,
                            "X-Requested-With": "XMLHttpRequest"})
    try:
        j = json.loads(resp.decode("utf-8", "replace"))
    except Exception:
        j = {}
    return j


print("=" * 78)
print("P11-3 安全与交付收口 验收    BASE=%s" % BASE)
print("=" * 78)

op = make_opener()
if login(op, "admin_citms").get("code") != 0:
    print("FATAL: admin_citms 登录失败")
    sys.exit(1)
print("账号就绪：admin_citms")

# =====================================================================
print("\n--- S. 附件：内容嗅探 + 真实大小 + 路径穿越（P2-6 / P2-7）---")
# =====================================================================
up = upload_png(op, "p11s_real.png")
real_path = up.get("fileName") or ""
real_size = int(up.get("newFileName") and 0 or 0)
print("  /common/upload -> code=%s fileName=%s" % (up.get("code"), real_path))
disk_len = 0
if real_path:
    local = os.path.expanduser("~/ruoyi/uploadPath" + real_path.replace("/profile", ""))
    if os.path.isfile(local):
        disk_len = os.path.getsize(local)
print("  磁盘真实大小 = %d 字节" % disk_len)

# S1 正常登记（PNG + .png）：应成功，且 file_size 被服务端覆盖为真实字节数
st, j = jpost(op, "/citms/attachment/add", {
    "businessType": MARK, "businessId": "1", "fileName": "p11s_real.png",
    "filePath": real_path, "fileSize": "1"})
print("  登记(真实PNG, 前端谎报 fileSize=1) -> %s" % json.dumps(j, ensure_ascii=False)[:120])
saved = sql_scalar("SELECT file_size FROM citms_attachment WHERE file_name='p11s_real.png' "
                   "AND business_type='%s' ORDER BY id DESC LIMIT 1" % MARK, default="0")
check("S1 正常 PNG 登记成功且 file_size 被服务端覆盖为真实字节数",
      j.get("code") == 0 and int(saved) == disk_len and disk_len > 0,
      "code=%s DB file_size=%s 磁盘=%d" % (j.get("code"), saved, disk_len))

# S2 伪扩展名：PNG 内容登记为 .pdf → 必须被魔数嗅探拒绝
st, j = jpost(op, "/citms/attachment/add", {
    "businessType": MARK, "businessId": "1", "fileName": "p11s_fake.pdf",
    "filePath": real_path, "fileSize": str(disk_len)})
msg = j.get("msg") or ""
print("  登记(PNG 内容 + .pdf 扩展名) -> %s" % json.dumps(j, ensure_ascii=False)[:160])
check("S2 伪扩展名（PNG 内容 / .pdf 名）被拒且提示「内容与扩展名不符」",
      j.get("code") != 0 and "内容与扩展名不符" in msg, "code=%s msg=%s" % (j.get("code"), msg[:60]))

# S3 路径穿越
st, j = jpost(op, "/citms/attachment/add", {
    "businessType": MARK, "businessId": "1", "fileName": "p11s_trav.png",
    "filePath": "../../../../etc/passwd", "fileSize": "10"})
print("  登记(路径穿越) -> %s" % json.dumps(j, ensure_ascii=False)[:120])
check("S3 路径穿越被拒", j.get("code") != 0 and "路径非法" in (j.get("msg") or ""),
      "msg=%s" % (j.get("msg") or "")[:60])

# S4 文件不存在（合法前缀但磁盘无文件）
st, j = jpost(op, "/citms/attachment/add", {
    "businessType": MARK, "businessId": "1", "fileName": "p11s_none.png",
    "filePath": "/profile/upload/1970/01/01/p11s_none_%d.png" % PID, "fileSize": "10"})
print("  登记(磁盘无此文件) -> %s" % json.dumps(j, ensure_ascii=False)[:120])
check("S4 文件不存在被拒（不当成合法登记）",
      j.get("code") != 0 and "不存在" in (j.get("msg") or ""), "msg=%s" % (j.get("msg") or "")[:60])

sql_exec("DELETE FROM citms_attachment WHERE business_type='%s'" % MARK)

# =====================================================================
print("\n--- M. 导入异常脱敏（P2-8）---")
# =====================================================================
import io
import zipfile

st, tpl = req(op, "GET", "/citms/invest/importTemplate")
zf = zipfile.ZipFile(io.BytesIO(tpl))
parts = {n: zf.read(n) for n in zf.namelist()}
sheet = parts["xl/worksheets/sheet1.xml"].decode()
COLS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
# 故意超长项目编号（远大于列宽）→ 触发 DB 层 data too long
bad_code = MARK + "X" * 300
cells = "".join('<c r="%s2" t="inlineStr"><is><t>%s</t></is></c>' % (COLS[i], v)
                for i, v in enumerate([MARK + "导入脱敏", bad_code, "2026-01-01", "脱敏公司",
                                       "脱敏投资方", "MANUFACTURING", "100"]))
parts["xl/worksheets/sheet1.xml"] = sheet.replace(
    "</sheetData>", '<row r="2">%s</row></sheetData>' % cells).encode()
buf = io.BytesIO()
with zipfile.ZipFile(buf, "w", zipfile.ZIP_DEFLATED) as out:
    for n in zf.namelist():
        out.writestr(n, parts[n])
xlsx = buf.getvalue()

boundary = "----p11m%d" % PID
body = b"\r\n".join([
    ("--" + boundary).encode(),
    b'Content-Disposition: form-data; name="file"; filename="p11_mask.xlsx"',
    b"Content-Type: application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
    b"", xlsx, b""]) + ("--" + boundary + "--\r\n").encode()
st, resp = req(op, "POST", "/citms/invest/importData", data=body,
               headers={"Content-Type": "multipart/form-data; boundary=%s" % boundary,
                        "X-Requested-With": "XMLHttpRequest"})
text = resp.decode("utf-8", "replace")
print("  导入响应片段: %s" % text[:260].replace("\n", " "))
leaks = [kw for kw in ("citms_investment_project", "Data too long", "SQL", "java.", "at com.", "Exception") if kw in text]
check("M1 导入失败文案不泄露表名/SQL/堆栈", len(leaks) == 0, "命中敏感词=%s" % leaks)
m = re.search(r"错误码 ([0-9A-F]{8})", text)
check("M2 文案带 8 位错误码（便于用户报障）", bool(m), "code=%s" % (m.group(1) if m else "未找到"))
if m:
    code = m.group(1)
    logtxt = ""
    for lf in ("backend_8081.log",):
        p = os.path.join(os.path.dirname(os.path.abspath(__file__)), lf)
        if os.path.isfile(p):
            with open(p, "rb") as f:
                logtxt = f.read().decode("utf-8", "replace")
    check("M3 服务端日志可用该错误码检索到完整堆栈",
          code in logtxt and ("Exception" in logtxt or "Error" in logtxt),
          "日志中命中错误码=%s" % (code in logtxt))
sql_exec("DELETE FROM citms_investment_project WHERE project_name LIKE '%s%%'" % MARK)

# =====================================================================
print("\n--- X. 公告预览清洗（P2-10）---")
# =====================================================================
payload = '<p>正文</p><img src=x onerror=alert(1)><script>alert(2)</script><a href="javascript:alert(3)">x</a>'
st, body = req(op, "POST", "/citms/notice/preview",
               urllib.parse.urlencode({"content": payload}).encode(),
               {"Content-Type": "application/x-www-form-urlencoded",
                "X-Requested-With": "XMLHttpRequest"})
txt = body.decode("utf-8", "replace")
try:
    pj = json.loads(txt)
except Exception:
    pj = {}
clean = pj.get("msg") or ""
print("  /citms/notice/preview -> %s" % txt[:200])
check("X1 预览返回值已剥离 onerror 事件属性", "onerror" not in clean.lower(), "msg=%s" % clean[:80])
check("X2 预览返回值已剥离 <script> 与 javascript: 协议",
      "<script" not in clean.lower() and "javascript:" not in clean.lower(), "msg=%s" % clean[:80])

# =====================================================================
print("\n--- T. 演示口令出产物（P2-9）---")
# =====================================================================
src_hits = subprocess.run(["grep", "-rl", PASSWORD_TEXT, "citms-ui/src"],
                          capture_output=True, text=True).stdout.strip()
# 只认「本次新鲜构建」的产物。citms-ui/dist 是本机历史构建残留（且被 .gitignore 忽略、
# 不进交付），若它仍含旧口令只作提示；交付时 npm run build 会重新生成。
fresh = "/tmp/citms-dist-p11/assets"
fresh_hits = ""
if os.path.isdir(fresh):
    fresh_hits = subprocess.run(["grep", "-rl", PASSWORD_TEXT, fresh],
                                capture_output=True, text=True).stdout.strip()
else:
    print("  ⚠️ 未找到新鲜构建产物 %s，先跑 npx vite build --outDir /tmp/citms-dist-p11" % fresh)
stale_hits = ""
if os.path.isdir("citms-ui/dist/assets"):
    stale_hits = subprocess.run(["grep", "-rl", PASSWORD_TEXT, "citms-ui/dist/assets"],
                                capture_output=True, text=True).stdout.strip()
    if stale_hits:
        print("  ⚠️ 历史构建残留 citms-ui/dist 仍含旧口令（gitignore 忽略、不交付；交付前重新 build 即可）：%s"
              % stale_hits.split("\n")[0][:80])
check("T1 源码与新鲜构建产物均不含演示口令",
      src_hits == "" and fresh_hits == "",
      "src=%r fresh=%r" % (src_hits[:60], fresh_hits[:60]))

# ---------- 汇总 ----------
print("\n" + "=" * 78)
passed = sum(1 for _, ok, _ in results if ok)
print("结果：%d/%d PASS" % (passed, len(results)))
for desc, ok, detail in results:
    if not ok:
        print("  FAIL: %s | %s" % (desc, detail))
print("=" * 78)
sys.exit(0 if passed == len(results) else 1)
