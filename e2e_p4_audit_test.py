#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""P4 审核引擎 专项回归测试（16 项断言）

验证重点（P4 核心机制）：
  1.  提交时冻结前后值，逐字段生成变更明细
  2.  变更明细条数 = 实际变更字段数（未提交字段不生成明细）
  3.  通过前主表不变
  4.  通过后主表写回新值
  5.  驳回不写回（主表保持旧值）
  6.  变更明细 is_effective 状态正确（通过→1，驳回→0）
  7.  /fields 接口返回字段元信息
  8.  /changes/{auditId} 接口返回变更明细
  9.  防回归：未提交字段绝不默认成空串

前提：后端以 -Dshiro.user.captchaEnabled=false 启动（JVM 参数，不改文件）
数据库：MySQL 5.7 @ 3307（Docker container citms-mysql），库 ry
"""
import urllib.request, urllib.parse, http.cookiejar, json, os, sys, subprocess

os.environ["no_proxy"] = "*"; os.environ["NO_PROXY"] = "*"
BASE = os.environ.get("CITMS_BASE", "http://127.0.0.1:8081")
PID = os.getpid()

# ---------- helpers ----------
def make_opener():
    cj = http.cookiejar.CookieJar()
    return urllib.request.build_opener(urllib.request.HTTPCookieProcessor(cj)), cj

def req(opener, method, path, form=None):
    url = BASE + path
    data = None
    headers = {"X-Requested-With": "XMLHttpRequest"}
    if form is not None:
        data = urllib.parse.urlencode(form).encode("utf-8")
        headers["Content-Type"] = "application/x-www-form-urlencoded"
    r = urllib.request.Request(url, data=data, method=method, headers=headers)
    try:
        resp = opener.open(r, timeout=15)
        body = resp.read()
        return resp.status, body.decode("utf-8", "replace")
    except urllib.error.HTTPError as e:
        return e.code, e.read().decode("utf-8", "replace")

def jreq(opener, method, path, form=None):
    st, body = req(opener, method, path, form)
    try:
        return st, json.loads(body)
    except Exception:
        return st, {}

def login(opener, user):
    st, j = jreq(opener, "POST", "/login", {"username": user, "password": "admin123", "rememberMe": "false"})
    return st, j.get("code"), j.get("msg")

def get_invest(opener, idv):
    """Use /citms/invest/list with filter to avoid data-scope permission issues"""
    st, j = jreq(opener, "GET", "/citms/invest/list?pageNum=1&pageSize=200")
    rows = j.get("rows", [])
    for r in rows:
        if str(r.get("id")) == str(idv):
            return st, {"data": r}
    return st, {"data": None}

def get_audit_fields(opener, btype):
    st, j = jreq(opener, "GET", "/citms/audit/fields?businessType=%s" % btype)
    return st, j

def get_changes(opener, audit_id):
    st, j = jreq(opener, "GET", "/citms/audit/changes/%s" % audit_id)
    return st, j

def add_audit(opener, payload):
    st, j = jreq(opener, "POST", "/citms/audit/add", payload)
    return st, j

def submit_audit(opener, idv):
    st, j = jreq(opener, "POST", "/citms/audit/submit/%s" % idv)
    return st, j

def pass_audit(opener, idv):
    st, j = jreq(opener, "POST", "/citms/audit/pass/%s" % idv)
    return st, j

def reject_audit(opener, idv, opinion):
    st, j = jreq(opener, "POST", "/citms/audit/reject/%s" % idv, {"opinion": opinion})
    return st, j

def get_audit_list(opener):
    st, j = jreq(opener, "GET", "/citms/audit/list?pageNum=1&pageSize=200")
    return st, j.get("rows", [])

def find_audit(rows, reason):
    for r in rows:
        if (r.get("applyReason") or "") == reason:
            return r
    return None

def sql_query(sql):
    """Run a read-only SQL query via docker exec, return list of rows (dicts)."""
    try:
        result = subprocess.run(
            ["docker", "exec", "citms-mysql", "mysql", "-uroot", "-ppassword", "--default-character-set=utf8mb4", "-B", "-e", sql],
            capture_output=True, text=True, timeout=30
        )
        lines = result.stdout.strip().split("\n")
        if len(lines) < 2:
            return []
        headers = lines[0].split("\t")
        rows = []
        for line in lines[1:]:
            vals = line.split("\t")
            rows.append(dict(zip(headers, vals)))
        return rows
    except Exception as e:
        print("  [sql] query failed: %s" % e)
        return []

def sql_exec(sql):
    """Run a SQL statement (cleanup) via docker exec."""
    try:
        subprocess.run(
            ["docker", "exec", "citms-mysql", "mysql", "-uroot", "-ppassword", "-e", sql],
            capture_output=True, text=True, timeout=30
        )
        return True
    except Exception as e:
        print("  [sql] exec failed: %s" % e)
        return False

def sql_cleanup():
    sql_exec("DELETE FROM ry.citms_audit_change_detail WHERE audit_id LIKE 'AUD_E2E_P4%';")
    sql_exec("DELETE FROM ry.citms_audit_record WHERE audit_id LIKE 'AUD_E2E_P4%' OR apply_reason LIKE 'E2E_P4_%';")
    # Restore test investment project
    sql_exec("UPDATE ry.citms_investment_project SET project_name='E2E_P4_原始名称', company_name='E2E_P4_原始公司', audit_status='DRAFT' WHERE project_id='E2E_P4_PID';")

# ---------- assertion tracking ----------
results = []
def assert_check(num, desc, cond, detail=""):
    status = "PASS" if cond else "FAIL"
    results.append((num, desc, cond, detail))
    print("  [%2d] %-60s %s %s" % (num, desc, status, detail))

# ---------- main ----------
print("=" * 70)
print("P4 审核引擎 专项回归测试（16 项断言）")
print("=" * 70)

# Setup: login reporter1 and auditor1
op_rep, _ = make_opener()
op_aud, _ = make_opener()
st, code, msg = login(op_rep, "reporter1")
assert code == 0, "reporter1 login failed: %s" % msg
st, code, msg = login(op_aud, "auditor1")
assert code == 0, "auditor1 login failed: %s" % msg

# Find a real investment project owned by reporter1 (dept 2031) to avoid data-scope issues
rows = sql_query("SELECT id, project_id, project_name, company_name FROM ry.citms_investment_project WHERE is_deleted=0 AND dept_id=2031 LIMIT 1")
if not rows:
    # Fallback: use any project
    rows = sql_query("SELECT id, project_id, project_name, company_name FROM ry.citms_investment_project WHERE is_deleted=0 LIMIT 1")
if not rows:
    print("FATAL: No investment project found in DB")
    sys.exit(1)

BIZ_ID = int(rows[0]["id"])
BIZ_PID = rows[0]["project_id"]
OLD_NAME = rows[0]["project_name"]
OLD_COMPANY = rows[0]["company_name"]
print("\n[Setup] Using investment project id=%s pid=%s name=%s" % (BIZ_ID, BIZ_PID, OLD_NAME))

MARK_A = "E2E_P4_PASS_%d" % PID
MARK_B = "E2E_P4_REJECT_%d" % PID

# ============================================================
# Test A: UPDATE type with proposedData → pass
# ============================================================
print("\n--- Test A: UPDATE + proposedData → pass ---")

# Record old values from DB
old_db = sql_query("SELECT project_name, company_name, audit_status FROM ry.citms_investment_project WHERE id=%d" % BIZ_ID)
old_name_db = old_db[0]["project_name"] if old_db else OLD_NAME
old_company_db = old_db[0]["company_name"] if old_db else OLD_COMPANY

# Create audit record with proposedData (2 fields changed)
NEW_NAME = "E2E_P4_审核通过_新名称_%d" % PID
NEW_COMPANY = "E2E_P4_审核通过_新公司_%d" % PID
proposed_a = json.dumps({
    "projectName": NEW_NAME,
    "companyName": NEW_COMPANY
})
payload_a = {
    "businessType": "INVESTMENT",
    "applyType": "UPDATE",
    "businessId": str(BIZ_ID),
    "applyReason": MARK_A,
    "changeDetail": "E2E P4 回归：修改项目名称和公司名称",
    "proposedData": proposed_a
}
st, j = add_audit(op_rep, payload_a)
assert j.get("code") == 0, "add audit A failed: %s" % j.get("msg")
audit_id_a = j.get("data")
# If /add returns ID directly (P5 change), use it; otherwise find by reason
if audit_id_a is None or not isinstance(audit_id_a, (int, float)):
    _, rows_a = get_audit_list(op_rep)
    ra = find_audit(rows_a, MARK_A)
    audit_id_a = ra.get("id") if ra else None
print("  Audit A created: id=%s" % audit_id_a)

# [1] Submit → PENDING
st, j = submit_audit(op_rep, audit_id_a)
assert j.get("code") == 0, "submit A failed: %s" % j.get("msg")
print("  Submitted: code=%s" % j.get("code"))

# [2] Verify status is PENDING
_, rows_a2 = get_audit_list(op_rep)
ra2 = find_audit(rows_a2, MARK_A)
assert_check(1, "提交后状态=PENDING", ra2 is not None and ra2.get("status") == "PENDING",
             "status=%s" % (ra2.get("status") if ra2 else "NOT_FOUND"))

# [3] Verify change details exist and count = 2 (projectName + companyName)
st, j = get_changes(op_rep, ra2.get("auditId") if ra2 else "")
details = j.get("data", j.get("rows", j if isinstance(j, list) else []))
if not details and isinstance(j, list):
    details = j
detail_count = len(details) if isinstance(details, list) else 0
assert_check(2, "变更明细条数=2（提交字段数）", detail_count == 2,
             "count=%d" % detail_count)

# [4] Verify change detail content (old vs new)
field_map = {}
if isinstance(details, list):
    for d in details:
        field_map[d.get("fieldName", "")] = d
proj_detail = field_map.get("projectName", {})
comp_detail = field_map.get("companyName", {})
assert_check(3, "projectName 旧值=原始值", proj_detail.get("oldValue") == old_name_db,
             "old=%s expected=%s" % (proj_detail.get("oldValue"), old_name_db))
assert_check(4, "projectName 新值=提案值", proj_detail.get("newValue") == NEW_NAME,
             "new=%s expected=%s" % (proj_detail.get("newValue"), NEW_NAME))
assert_check(5, "companyName 旧值=原始值", comp_detail.get("oldValue") == old_company_db,
             "old=%s expected=%s" % (comp_detail.get("oldValue"), old_company_db))

# [5] Verify main table NOT changed before pass
st, j = get_invest(op_rep, BIZ_ID)
main_before = j.get("data")
name_before = main_before.get("projectName", "") if main_before else ""
assert_check(6, "通过前主表 projectName 未变", name_before == old_name_db,
             "before=%s expected=%s" % (name_before, old_name_db))

# [6] /fields endpoint returns field metadata for INVESTMENT
st, j = get_audit_fields(op_rep, "INVESTMENT")
fields = j.get("data", j.get("rows", j if isinstance(j, list) else []))
field_names = [f.get("name", "") for f in fields] if isinstance(fields, list) else []
assert_check(7, "/fields 返回含 projectName", "projectName" in field_names,
             "fields=%s" % str(field_names[:5]))

# [7] Auditor passes
st, j = pass_audit(op_aud, audit_id_a)
assert j.get("code") == 0, "pass A failed: %s" % j.get("msg")
print("  Passed: code=%s" % j.get("code"))

# [8] Verify main table NOW changed (write-back)
st, j = get_invest(op_rep, BIZ_ID)
main_after = j.get("data")
name_after = main_after.get("projectName", "") if main_after else ""
comp_after = main_after.get("companyName", "") if main_after else ""
assert_check(8, "通过后主表 projectName 已更新", name_after == NEW_NAME,
             "after=%s expected=%s" % (name_after, NEW_NAME))
assert_check(9, "通过后主表 companyName 已更新", comp_after == NEW_COMPANY,
             "after=%s expected=%s" % (comp_after, NEW_COMPANY))

# [9] Verify audit status callback (business table audit_status → APPROVED)
st, j = get_invest(op_rep, BIZ_ID)
main_after2 = j.get("data")
audit_status_after = main_after2.get("auditStatus", "") if main_after2 else ""
assert_check(10, "业务表 auditStatus=APPROVED", audit_status_after == "APPROVED",
             "auditStatus=%s" % audit_status_after)

# [10] Verify change details is_effective=1 after pass
st, j = get_changes(op_rep, ra2.get("auditId") if ra2 else "")
details_after = j.get("data", j.get("rows", j if isinstance(j, list) else []))
if not details_after and isinstance(j, list):
    details_after = j
effective_ok = True
if isinstance(details_after, list) and len(details_after) > 0:
    for d in details_after:
        if str(d.get("isEffective", "")) != "1":
            effective_ok = False
            break
assert_check(11, "通过后变更明细 is_effective=1", effective_ok,
             "details=%d" % (len(details_after) if isinstance(details_after, list) else 0))

# ============================================================
# Test B: UPDATE type with proposedData → reject
# ============================================================
print("\n--- Test B: UPDATE + proposedData → reject ---")

# Record current values (now = Test A new values)
old_db_b = sql_query("SELECT project_name, company_name FROM ry.citms_investment_project WHERE id=%d" % BIZ_ID)
old_name_b = old_db_b[0]["project_name"] if old_db_b else NEW_NAME
old_company_b = old_db_b[0]["company_name"] if old_db_b else NEW_COMPANY

NEW_NAME_B = "E2E_P4_驳回_新名称_%d" % PID
NEW_COMPANY_B = "E2E_P4_驳回_新公司_%d" % PID
proposed_b = json.dumps({
    "projectName": NEW_NAME_B,
    "companyName": NEW_COMPANY_B
})
payload_b = {
    "businessType": "INVESTMENT",
    "applyType": "UPDATE",
    "businessId": str(BIZ_ID),
    "applyReason": MARK_B,
    "changeDetail": "E2E P4 回归：驳回场景",
    "proposedData": proposed_b
}
st, j = add_audit(op_rep, payload_b)
assert j.get("code") == 0, "add audit B failed: %s" % j.get("msg")
audit_id_b = j.get("data")
if audit_id_b is None or not isinstance(audit_id_b, (int, float)):
    _, rows_b = get_audit_list(op_rep)
    rb = find_audit(rows_b, MARK_B)
    audit_id_b = rb.get("id") if rb else None
print("  Audit B created: id=%s" % audit_id_b)

# Submit
st, j = submit_audit(op_rep, audit_id_b)
assert j.get("code") == 0, "submit B failed: %s" % j.get("msg")

# [11] Verify change details for B
_, rows_b2 = get_audit_list(op_rep)
rb2 = find_audit(rows_b2, MARK_B)
st, j = get_changes(op_rep, rb2.get("auditId") if rb2 else "")
details_b = j.get("data", j.get("rows", j if isinstance(j, list) else []))
if not details_b and isinstance(j, list):
    details_b = j
detail_count_b = len(details_b) if isinstance(details_b, list) else 0
assert_check(12, "驳回场景变更明细条数=2", detail_count_b == 2,
             "count=%d" % detail_count_b)

# [12] Verify main table NOT changed before reject
st, j = get_invest(op_rep, BIZ_ID)
main_b_before = j.get("data")
name_b_before = main_b_before.get("projectName", "") if main_b_before else ""
assert_check(13, "驳回前主表 projectName 未变", name_b_before == old_name_b,
             "before=%s expected=%s" % (name_b_before, old_name_b))

# [13] Auditor rejects
OPINION = "经核查，该申请材料不完整，缺少必要证明文件，不符合审批要求，予以驳回。"
st, j = reject_audit(op_aud, audit_id_b, OPINION)
assert j.get("code") == 0, "reject B failed: %s" % j.get("msg")
print("  Rejected: code=%s" % j.get("code"))

# [14] Verify main table NOT changed after reject (no write-back)
st, j = get_invest(op_rep, BIZ_ID)
main_b_after = j.get("data")
name_b_after = main_b_after.get("projectName", "") if main_b_after else ""
comp_b_after = main_b_after.get("companyName", "") if main_b_after else ""
assert_check(14, "驳回后主表 projectName 未变（不写回）", name_b_after == old_name_b,
             "after=%s expected=%s" % (name_b_after, old_name_b))
assert_check(15, "驳回后主表 companyName 未变（不写回）", comp_b_after == old_company_b,
             "after=%s expected=%s" % (comp_b_after, old_company_b))

# [15] Verify change details is_effective=0 after reject
st, j = get_changes(op_rep, rb2.get("auditId") if rb2 else "")
details_b_after = j.get("data", j.get("rows", j if isinstance(j, list) else []))
if not details_b_after and isinstance(j, list):
    details_b_after = j
effective_b_ok = True
if isinstance(details_b_after, list) and len(details_b_after) > 0:
    for d in details_b_after:
        if str(d.get("isEffective", "")) != "0":
            effective_b_ok = False
            break
assert_check(16, "驳回后变更明细 is_effective=0", effective_b_ok,
             "details=%d" % (len(details_b_after) if isinstance(details_b_after, list) else 0))

# ============================================================
# Cleanup
# ============================================================
print("\n--- Cleanup ---")
sql_cleanup()
print("  Cleanup done")

# ============================================================
# Summary
# ============================================================
print("\n" + "=" * 70)
passed = sum(1 for r in results if r[2])
failed = sum(1 for r in results if not r[2])
total = len(results)
print("结果: %d/%d PASS, %d FAIL" % (passed, total, failed))
if failed > 0:
    print("\n失败项:")
    for num, desc, cond, detail in results:
        if not cond:
            print("  [%2d] %s — %s" % (num, desc, detail))
print("=" * 70)
sys.exit(0 if failed == 0 else 1)
