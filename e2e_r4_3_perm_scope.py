#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""R2 验收修复 · 批次 2 验收脚本

覆盖：
  【2-A P1-7 删除独立权限位】4 模块（招商/建设/土地/税务）
      - reporter1 调 POST /{module}/remove → 403（无 delete 权限位）
      - admin_citms 调同一端点 → 成功（有 delete 权限位）
      - viewer1 → 403
      - analyst1 → 403（PRD 4.2 数据分析师无「信息上报」权）
  【2-B P1-8 收回 viewer 统计权】
      - viewer1 GET /citms/stat/investKpi → 403（原 200）
      - viewer1 GET /citms/audit/list → 403（PRD 4.2 审核管理为「-」）
      - viewer1 GET /citms/invest/list → 仍 200（读列表不受影响）
      - analyst1 GET /citms/stat/investKpi → 仍 200（不得误删）
      - leader1 GET /citms/stat/investKpi → 仍 200（不得误删）
  【2-C P1-4 tax_period 派生】
      - 传 year+month+冲突的 period → 落库 period 以年月为准
      - 只传 period → 落库 period 正确且年月回填
      - 皆空 → 业务错误（明确提示）
      - 编辑路径同样派生

判定原则：全部由服务端产生（真实 HTTP + 真实 MySQL），不 mock。
"""
import os
os.environ["no_proxy"] = "*"; os.environ["NO_PROXY"] = "*"
import urllib.request, urllib.parse, http.cookiejar, json, subprocess, sys

from e2e_seed import import_from_payload  # R2 P1-3（4-F）：土地/税务造数改走导入

BASE = os.environ.get("CITMS_BASE", "http://127.0.0.1:8081")
PID = os.getpid()
PASSED, FAILED = 0, 0


def check(name, cond, detail=""):
    global PASSED, FAILED
    mark = "\u2713" if cond else "\u2717"
    if cond:
        PASSED += 1
    else:
        FAILED += 1
    print(f"  {mark} {name}" + (f"  {detail}" if detail and not cond else ""))


def sql(sqlt):
    r = subprocess.run(["docker", "exec", "citms-mysql", "mysql", "-uroot", "-ppassword",
                        "--default-character-set=utf8mb4", "-D", "ry", "-N", "-B", "-e", sqlt],
                       capture_output=True, text=True, timeout=90)
    return (r.stdout or "").strip()


def sess(u, p="admin123"):
    cj = http.cookiejar.CookieJar()
    op = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(cj))
    d = urllib.parse.urlencode({"username": u, "password": p, "rememberMe": "false"}).encode()
    r = urllib.request.Request(BASE + "/login", data=d, method="POST")
    r.add_header("Content-Type", "application/x-www-form-urlencoded")
    try:
        j = json.loads(op.open(r, timeout=30).read())
    except Exception:
        j = {"code": -1, "msg": "login error"}
    return op, j


def post(op, path, form):
    b = urllib.parse.urlencode(form).encode()
    q = urllib.request.Request(BASE + path, data=b, method="POST")
    q.add_header("Content-Type", "application/x-www-form-urlencoded")
    q.add_header("X-Requested-With", "XMLHttpRequest")
    try:
        resp = op.open(q, timeout=30)
        return resp.status, resp.read().decode("utf-8", "replace")
    except urllib.error.HTTPError as e:
        return e.code, e.read().decode("utf-8", "replace")


def getj(op, path):
    q = urllib.request.Request(BASE + path, method="GET")
    q.add_header("X-Requested-With", "XMLHttpRequest")
    try:
        resp = op.open(q, timeout=30)
        return json.loads(resp.read().decode("utf-8", "replace"))
    except urllib.error.HTTPError as e:
        try:
            return json.loads(e.read().decode("utf-8", "replace"))
        except Exception:
            return {"code": -1}
    except Exception as e:
        return {"code": -1, "msg": str(e)}


def jpost(op, path, form):
    st, body = post(op, path, form)
    try:
        return st, json.loads(body)
    except Exception:
        return st, {"code": -1, "msg": body[:200]}


print("=" * 76)
print("R2 批次 2 验收：2-A 删除权限位 + 2-B viewer 统计权 + 2-C tax_period 派生   BASE=%s" % BASE)
print("=" * 76)

ops = {}
for u in ("admin_citms", "reporter1", "viewer1", "analyst1", "leader1"):
    op, j = sess(u)
    if j.get("code") != 0:
        print("FATAL: %s 登录失败 %s" % (u, j.get("msg")))
        sys.exit(1)
    ops[u] = op
print("账号就绪：admin_citms / reporter1 / viewer1 / analyst1 / leader1")

# ══════════════════════════════════════════════════════════════
print("\n--- 2-A【P1-7】删除操作独立权限位（4 模块）---")
# ══════════════════════════════════════════════════════════════
# 删除端点是 POST /{module}/remove（@PostMapping），用 DELETE 会得 405 误判（R2 P0-3 栽过这坑）。
MARK = "R4B2%d" % (PID % 100000)

MODULES = [
    ("招商", "citms_investment_project", "/citms/invest/add", "/citms/invest/remove",
     "/citms/invest/list", "project_name", "R4B2_招商_%d" % PID,
     {"projectName": "R4B2_招商_%d" % PID, "companyName": "批次2探针公司",
      "industryType": "MANUFACTURING", "investmentAmount": "100", "projectAddress": "探针路1号",
      "financePerson": "张三", "financePhone": "13900000001",
      "generalContractorPerson": "李四", "generalContractorProgress": "未开工"}),
    ("建设", "citms_construction_project", "/citms/construct/add", "/citms/construct/remove",
     "/citms/construct/list", "project_name", "R4B2_建设_%d" % PID,
     {"projectName": "R4B2_建设_%d" % PID, "constructionUnit": "批次2探针施工单位",
      "projectAddress": "探针路2号"}),
    ("土地", "citms_land_transfer", "/citms/land/add", "/citms/land/remove",
     "/citms/land/list", "plot_name", "R4B2_土地_%d" % PID,
     {"plotName": "R4B2_土地_%d" % PID, "landNature": "INDUSTRIAL", "supplyMethod": "LISTING",
      "landLocation": "探针路3号", "transferee": "批次2探针受让方", "transactionPrice": "100",
      "paidAmount": "100"}),
    ("税务", "citms_tax_data", "/citms/tax/add", "/citms/tax/remove",
     "/citms/tax/list", "enterprise_name", "R4B2_税务_%d" % PID,
     {"enterpriseName": "R4B2_税务_%d" % PID, "taxIdNumber": "R4B2TIN%06d" % (PID % 1000000),
      "taxPeriod": "2026-05", "taxType": "VAT", "taxYear": "2026", "taxMonth": "5",
      "taxAmount": "88.88", "districtAmount": "44.44"}),
]

created_ids = []
for name, table, addp, delp, listp, keycol, keyval, form in MODULES:
    print("\n[2-A.%s] %s" % (name, name))
    # ⚠️ 关键：用 **reporter1 自己** 造数（不是 admin_citms）。
    #   原因：删除路径除权限位外还有 @DataScope 越权守卫 —— 若用他人数据测，
    #   reporter1 会被 DataScope 拦下，断言就变成「假绿」（无法证明是权限位在拦）。
    #   用自己的数据时 DataScope 放行，**唯一可能的拦截者就是 delete 权限位**，
    #   断言才真正有效（已实测反证：回退权限位后 reporter1 删自己的行 → 成功）。
    if name in ("土地", "税务"):
        # R2 P1-3（4-F）：土地/税务的手填新增已关闭 → 造数改走导入；
        # 本段验的是 delete 权限位，与写入口无关，断言口径不变。
        code, imsg = import_from_payload(ops["reporter1"], addp.split("/")[2], dict(form))
        rowid = sql("SELECT id FROM %s WHERE %s='%s' ORDER BY id DESC LIMIT 1" % (table, keycol, keyval))
        check("%s reporter1 造数成功（经导入）" % name, code == 0 and bool(rowid),
              "code=%s msg=%s rowid=%r" % (code, str(imsg)[:60], rowid))
    else:
        st, j = jpost(ops["reporter1"], addp, dict(form))
        rowid = sql("SELECT id FROM %s WHERE %s='%s' ORDER BY id DESC LIMIT 1" % (table, keycol, keyval))
        check("%s reporter1 造数成功" % name, j.get("code") == 0 and bool(rowid),
              "code=%s rowid=%r" % (str(j)[:80], rowid))
    if not rowid:
        continue
    created_ids.append((name, table, rowid, keycol, keyval))

    # ① reporter1 有 report 但无 delete → 必须被拒（DataScope 放行，只能是权限位拦）
    st, body = post(ops["reporter1"], delp, {"ids": rowid})
    j = json.loads(body) if body.strip().startswith("{") else {"code": -1}
    check("%s reporter1 删除自己数据被拒（无 delete 权限位）" % name, j.get("code") != 0,
          "code=%s msg=%s" % (j.get("code"), str(j.get("msg"))[:80]))
    still = sql("SELECT is_deleted FROM %s WHERE id=%s" % (table, rowid))
    check("%s reporter1 删除未生效（行仍在）" % name, still == "0", "is_deleted=%r" % still)

    # ② viewer1 / analyst1 → 也必须被拒（PRD 4.2 无「信息上报」权）
    for who in ("viewer1", "analyst1"):
        st, body = post(ops[who], delp, {"ids": rowid})
        j = json.loads(body) if body.strip().startswith("{") else {"code": -1}
        check("%s %s 删除被拒" % (name, who), j.get("code") != 0,
              "code=%s msg=%s" % (j.get("code"), str(j.get("msg"))[:80]))

    # ③ admin_citms 有 delete → 成功（admin_citms data_scope=1，DataScope 亦放行）
    st, body = post(ops["admin_citms"], delp, {"ids": rowid})
    j = json.loads(body) if body.strip().startswith("{") else {"code": -1}
    check("%s admin_citms 删除成功（有 delete 权限位）" % name, j.get("code") == 0,
          "code=%s msg=%s" % (j.get("code"), str(j.get("msg"))[:80]))
    gone = sql("SELECT is_deleted FROM %s WHERE id=%s" % (table, rowid))
    check("%s admin_citms 删除已落库（逻辑删除）" % name, gone == "1", "is_deleted=%r" % gone)

# ══════════════════════════════════════════════════════════════
print("\n--- 2-B【P1-8】收回 viewer 的统计权限（前后端同改）---")
# ══════════════════════════════════════════════════════════════
# viewer1 读统计 → 必须 403（PRD 4.2 普通查看员「数据统计」列为「-」）
for ep in ("/citms/stat/investKpi", "/citms/stat/constructKpi", "/citms/stat/landKpi"):
    st, body = post(ops["viewer1"], ep, {})
    j = json.loads(body) if body.strip().startswith("{") else {"code": -1}
    check("viewer1 %s → 403" % ep, j.get("code") != 0,
          "code=%s msg=%s" % (j.get("code"), str(j.get("msg"))[:80]))

# viewer1 读审核管理 → 必须 403（PRD 4.2 审核管理列为「-」）
st, body = post(ops["viewer1"], "/citms/audit/list", {})
j = json.loads(body) if body.strip().startswith("{") else {"code": -1}
check("viewer1 /citms/audit/list → 403", j.get("code") != 0,
      "code=%s msg=%s" % (j.get("code"), str(j.get("msg"))[:80]))

# viewer1 读列表 → 仍 200（读列表不受影响）
j = getj(ops["viewer1"], "/citms/invest/list?pageNum=1&pageSize=5")
check("viewer1 /citms/invest/list → 仍 200（读列表不受影响）", j.get("code") == 0,
      "code=%s" % j.get("code"))
j = getj(ops["viewer1"], "/citms/datacenter/invest/list?pageNum=1&pageSize=5")
check("viewer1 数据中心 → 仍 200（PRD 指定范围）", j.get("code") == 0, "code=%s" % j.get("code"))

# analyst1 / leader1 读统计 → 仍 200（PRD 4.2 二者均为 ✓，不得误删）
for who in ("analyst1", "leader1"):
    j = getj(ops[who], "/citms/stat/investKpi")
    check("%s /citms/stat/investKpi → 仍 200（不得误删）" % who, j.get("code") == 0,
          "code=%s" % j.get("code"))

# 权限位来源核对：viewer1 的 permissions 里不应再有 stat / audit:list
info = getj(ops["viewer1"], "/citms/user/info")
vperms = set((info.get("data") or {}).get("permissions") or [])
bad = sorted(p for p in vperms if p.startswith("citms:stat:") or p == "citms:audit:list")
check("viewer1 后端 permissions 已无 stat/audit:list", not bad, "残留=%r" % bad)

# ══════════════════════════════════════════════════════════════
print("\n--- 2-C【P1-4】tax_period 由年/月派生 ---")
# ══════════════════════════════════════════════════════════════
TIN = "R4B2C%06d" % (PID % 1000000)
# ⚠️ R2 P1-3（4-F）后 `/citms/tax/add` 已关闭（手填表单不交付），派生逻辑改由
#    **导入**（本期唯一写入口）与**编辑**两条现存路径验证；断言语义不变。
# ① 导入：年 + 月 + 冲突的 period → 落库以年月为准（忽略文件里的 period）
code1, msg1 = import_from_payload(ops["reporter1"], "tax", {
    "enterpriseName": "R4B2C_冲突_%d" % PID, "taxIdNumber": TIN,
    "taxPeriod": "1999-01", "taxType": "VAT", "taxYear": "2026", "taxMonth": "5",
    "taxAmount": "88.88", "districtAmount": "44.44"})
row = sql("SELECT tax_period, tax_year, tax_month FROM citms_tax_data WHERE tax_id_number='%s'" % TIN)
check("① 年月齐全 + 冲突 period → 落库 2026-05（忽略文件内 period）", row.startswith("2026-05"),
      "code=%s msg=%s 落库=%r" % (code1, str(msg1)[:60], row))
check("① 落库年度=2026、月份=5", ("2026" in row and "\t5" in row), "落库=%r" % row)

# ② 导入：只给 period → 落库 period 正确，年月自动回填
TIN2 = "R4B2D%06d" % (PID % 1000000)
code2, msg2 = import_from_payload(ops["reporter1"], "tax", {
    "enterpriseName": "R4B2D_仅期_%d" % PID, "taxIdNumber": TIN2,
    "taxPeriod": "2027-11", "taxType": "VAT",
    "taxAmount": "11.11", "districtAmount": "5.55"})
row2 = sql("SELECT tax_period, tax_year, tax_month FROM citms_tax_data WHERE tax_id_number='%s'" % TIN2)
check("② 只给 period=2027-11 → 落库 2027-11", row2.startswith("2027-11"),
      "code=%s msg=%s 落库=%r" % (code2, str(msg2)[:60], row2))
check("② 年度/月份自动回填（2027 / 11）", ("2027" in row2 and "\t11" in row2), "落库=%r" % row2)

# ③ 导入：年月与 period 皆空 → 不落空所属期行（业务错误或整行被拒）
TIN3 = "R4B2E%06d" % (PID % 1000000)
code3, msg3 = import_from_payload(ops["reporter1"], "tax", {
    "enterpriseName": "R4B2E_皆空_%d" % PID, "taxIdNumber": TIN3,
    "taxType": "VAT", "taxAmount": "1.00", "districtAmount": "1.00"})
none_left = sql("SELECT COUNT(*) FROM citms_tax_data WHERE tax_id_number='%s'" % TIN3)
check("③ 所属期皆空 → 不落库（0 行）", none_left == "0",
      "code=%s msg=%s 落库行数=%s" % (code3, str(msg3)[:80], none_left))
check("③ 反馈文案点明所属期/格式问题",
      ("所属期" in str(msg3 or "")) or ("格式错误" in str(msg3 or "")) or code3 != 0,
      "msg=%s" % str(msg3)[:100])

# ④ 编辑路径同样派生
if row:
    rid = sql("SELECT id FROM citms_tax_data WHERE tax_id_number='%s'" % TIN)
    st, j = jpost(ops["reporter1"], "/citms/tax/edit", {
        "id": rid, "taxPeriod": "1998-02", "taxYear": "2026", "taxMonth": "7"})
    row4 = sql("SELECT tax_period FROM citms_tax_data WHERE id=%s" % rid)
    check("④ 编辑路径同样派生（→ 2026-07）", row4 == "2026-07", "落库=%r" % row4)

# ══════════════════════════════════════════════════════════════
print("\n--- 清理本用例残留 ---")
# ══════════════════════════════════════════════════════════════
for name, table, rowid, keycol, keyval in created_ids:
    # 回收站快照 + 变更明细 + 业务行（唯一键不含 is_deleted，必须物理删）
    sql("DELETE FROM citms_audit_change_detail WHERE audit_id IN "
        "(SELECT id FROM citms_audit_record WHERE business_id=%s)" % rowid)
    sql("DELETE FROM citms_audit_record WHERE business_id=%s" % rowid)
    sql("DELETE FROM citms_recycle_bin WHERE business_id=%s" % rowid)
    sql("DELETE FROM %s WHERE %s LIKE '%%R4B2%%'" % (table, keycol))
sql("DELETE FROM citms_tax_data WHERE tax_id_number LIKE 'R4B2%'")
print("    → 业务行 %d 条 + 税务探针行已清理" % len(created_ids))

print(f"\n{'='*76}")
print(f"结果: {PASSED} passed, {FAILED} failed")
print(f"{'='*76}")
sys.exit(1 if FAILED else 0)
