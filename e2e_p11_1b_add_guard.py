#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""P11-1b ADD 入口处置（B 方案：禁用 ADD + 文档写明）专项验收

决策依据：docs/P11_代码评审报告.md §2 P1-2；口径见 docs/P11-1b_ADD入口处置_DECISION.md。

断言清单：
  A1 新增（addAndSubmit）提交 ADD → 被拒，文案指向「新增（ADD）类申请暂未开放」
  A2 新增（add）提交 ADD        → 同样被拒（两个新增入口都覆盖）
  A3 编辑（edit）把 UPDATE 单改成 ADD → 被拒（防绕过：先建 UPDATE 草稿再改类型）
  A4 历史 ADD 单据点「通过」→ 被拒，文案指向「暂不支持通过」（不再静默 APPROVED 而无主表数据）
  A5 被拒后历史单据状态未变（仍 PENDING，且 audit_result / auditor_id 未被写）
  A6 查询入口未破坏：/citms/audit/list?applyType=ADD 仍能筛出历史 ADD 单据
  A7 UPDATE 类全流程不受影响：建单 → 提交 → 通过，三步 code 均为 0

原则：真实 HTTP + 真实 MySQL，不 mock；脚本内不复制业务规则，只读服务端结果。
前提：后端以 --no-captcha 启动；库 ry（容器 citms-mysql @3307）。
"""
import http.cookiejar
import json
import os
import subprocess
import sys
import urllib.error
import urllib.parse
import urllib.request

os.environ["no_proxy"] = "*"
os.environ["NO_PROXY"] = "*"
BASE = os.environ.get("CITMS_BASE", "http://127.0.0.1:8081")
PASSWORDS = ["admin123", "admin123"]
TAG = "E2E_P11_1B"
MSG_ADD_CLOSED = "新增（ADD）类申请暂未开放"
MSG_NO_PASS = "暂不支持通过"


# ---------- HTTP ----------
def make_opener():
    cj = http.cookiejar.CookieJar()
    return urllib.request.build_opener(urllib.request.HTTPCookieProcessor(cj))


def req(opener, method, path, form=None):
    url = BASE + path
    data = None
    headers = {"X-Requested-With": "XMLHttpRequest"}
    if form is not None:
        data = urllib.parse.urlencode(form).encode("utf-8")
        headers["Content-Type"] = "application/x-www-form-urlencoded"
    r = urllib.request.Request(url, data=data, method=method, headers=headers)
    try:
        resp = opener.open(r, timeout=30)
        return resp.status, resp.read().decode("utf-8", "replace")
    except urllib.error.HTTPError as e:
        return e.code, e.read().decode("utf-8", "replace")


def jreq(opener, method, path, form=None):
    st, body = req(opener, method, path, form)
    try:
        return st, json.loads(body)
    except Exception:
        return st, {"_raw": body}


def login(opener, user):
    last = None
    for pwd in PASSWORDS:
        st, j = jreq(opener, "POST", "/login",
                     {"username": user, "password": pwd, "rememberMe": "false"})
        if j.get("code") == 0:
            return j.get("code"), j.get("msg")
        last = (j.get("code"), j.get("msg"))
    return last


# ---------- DB ----------
def sql_query(sql):
    result = subprocess.run(
        ["docker", "exec", "citms-mysql", "mysql", "-uroot", "-ppassword", "-D", "ry",
         "--default-character-set=utf8mb4", "-B", "-e", sql],
        capture_output=True, text=True, timeout=60)
    lines = result.stdout.strip().split("\n")
    if len(lines) < 2:
        return []
    headers = lines[0].split("\t")
    return [dict(zip(headers, line.split("\t"))) for line in lines[1:]]


def sql_exec(sql):
    result = subprocess.run(
        ["docker", "exec", "citms-mysql", "mysql", "-uroot", "-ppassword", "-D", "ry",
         "--default-character-set=utf8mb4", "-e", sql],
        capture_output=True, text=True, timeout=60)
    if result.returncode != 0:
        print("  [sql] exec failed: %s" % (result.stderr or "").strip()[:300])
        return False
    return True


def scalar(sql, default=None):
    rows = sql_query(sql)
    return list(rows[0].values())[0] if rows else default


def is_null(v):
    """mysql -B 把 SQL NULL 打印成字符串 'NULL'。"""
    return v is None or v == "" or v == "NULL" or v == "None"


results = []


def check(desc, cond, detail=""):
    results.append((desc, bool(cond), detail))
    print("  [%s] %-56s %s" % ("PASS" if cond else "FAIL", desc, detail))
    return cond


ORIG = {}


def cleanup():
    sql_exec("DELETE d FROM citms_audit_change_detail d JOIN citms_audit_record r "
             "ON d.audit_id=r.audit_id WHERE r.apply_reason LIKE '%s_%%';" % TAG)
    sql_exec("DELETE FROM citms_audit_record WHERE apply_reason LIKE '%s_%%';" % TAG)
    if ORIG:
        sql_exec("DELETE FROM citms_audit_callback_retry WHERE business_type='INVESTMENT' "
                 "AND business_id=%d;" % ORIG["id"])
        sql_exec("UPDATE citms_investment_project SET audit_status='%s' WHERE id=%d;"
                 % (ORIG["audit_status"], ORIG["id"]))


print("=" * 78)
print("P11-1b ADD 入口处置 专项验收（B 方案）")
print("BASE = %s" % BASE)
print("=" * 78)

op_rep, op_aud = make_opener(), make_opener()
for op, user in ((op_rep, "reporter1"), (op_aud, "auditor1")):
    code, msg = login(op, user)
    if code != 0:
        print("FATAL: %s 登录失败: %s" % (user, msg))
        sys.exit(1)
print("账号就绪：reporter1 / auditor1")

# 选一条真实投资项目（A7 与 A3 用），并记录基线以还原
rows = sql_query("SELECT id, project_name, audit_status FROM ry.citms_investment_project "
                 "WHERE is_deleted=0 AND dept_id=2031 LIMIT 1")
if not rows:
    rows = sql_query("SELECT id, project_name, audit_status FROM ry.citms_investment_project "
                     "WHERE is_deleted=0 LIMIT 1")
if not rows:
    print("FATAL: 库中无可用投资项目")
    sys.exit(1)
BIZ_ID = int(rows[0]["id"])
ORIG["id"] = BIZ_ID
ORIG["audit_status"] = rows[0]["audit_status"]

cleanup()

# =====================================================================
print("\n--- A1/A2 新增入口拦截（ADD）---")
# =====================================================================
st, j = jreq(op_rep, "POST", "/citms/audit/addAndSubmit", {
    "businessType": "INVESTMENT", "businessId": str(BIZ_ID), "applyType": "ADD",
    "applyReason": "%s_ADD_SUBMIT" % TAG,
    "proposedData": json.dumps({"projectName": "不应落库的名称"}, ensure_ascii=False),
})
print("  addAndSubmit(ADD) -> HTTP %s %s" % (st, json.dumps(j, ensure_ascii=False)[:160]))
check("A1 addAndSubmit 提交 ADD 被拒", j.get("code") != 0 and MSG_ADD_CLOSED in (j.get("msg") or ""),
      "code=%s msg=%s" % (j.get("code"), j.get("msg")))

st, j = jreq(op_rep, "POST", "/citms/audit/add", {
    "businessType": "INVESTMENT", "businessId": str(BIZ_ID), "applyType": "ADD",
    "applyReason": "%s_ADD_ONLY" % TAG,
})
print("  add(ADD)         -> HTTP %s %s" % (st, json.dumps(j, ensure_ascii=False)[:160]))
check("A2 add 提交 ADD 被拒", j.get("code") != 0 and MSG_ADD_CLOSED in (j.get("msg") or ""),
      "code=%s msg=%s" % (j.get("code"), j.get("msg")))

# =====================================================================
print("\n--- A3 编辑入口拦截（先把 UPDATE 草稿改成 ADD）---")
# =====================================================================
st, j = jreq(op_rep, "POST", "/citms/audit/add", {
    "businessType": "INVESTMENT", "businessId": str(BIZ_ID), "applyType": "UPDATE",
    "applyReason": "%s_EDIT_DRAFT" % TAG,
})
check("A3-0 建一张合法 UPDATE 草稿", j.get("code") == 0, "code=%s" % j.get("code"))
draft = None
if j.get("code") == 0:
    st, jl = jreq(op_rep, "GET", "/citms/audit/list?pageNum=1&pageSize=500")
    for r in jl.get("rows", []):
        if (r.get("applyReason") or "") == "%s_EDIT_DRAFT" % TAG:
            draft = r
            break
st, j = jreq(op_rep, "POST", "/citms/audit/edit",
             {"id": (draft or {}).get("id"), "applyType": "ADD"})
print("  edit(id=%s, applyType=ADD) -> %s" % ((draft or {}).get("id"), json.dumps(j, ensure_ascii=False)[:160]))
check("A3 edit 把 UPDATE 改成 ADD 被拒",
      draft is not None and j.get("code") != 0 and MSG_ADD_CLOSED in (j.get("msg") or ""),
      "code=%s msg=%s" % (j.get("code"), j.get("msg")))

# =====================================================================
print("\n--- A4/A5/A6 历史 ADD 单据（5 条 P1 种子）---")
# =====================================================================
st, jl = jreq(op_rep, "GET", "/citms/audit/list?pageNum=1&pageSize=200&applyType=ADD")
hist = [r for r in jl.get("rows", []) if r.get("applyType") == "ADD"]
print("  历史 ADD 单据条数（列表接口筛选）: %d" % len(hist))
check("A6 查询入口未破坏：仍能筛出历史 ADD 单据", len(hist) > 0, "count=%d" % len(hist))

target = None
for r in hist:
    if r.get("status") == "PENDING":
        target = r
        break
if target is None:
    check("A4 历史 ADD 单据通过被拒", False, "无 PENDING 的 ADD 单据可测")
else:
    before = sql_query("SELECT status, IFNULL(audit_result,'NULL') ar, IFNULL(auditor_id,'NULL') aid "
                       "FROM ry.citms_audit_record WHERE id=%s;" % target["id"])[0]
    st, j = jreq(op_aud, "POST", "/citms/audit/pass/%s" % target["id"])
    print("  pass(ADD id=%s) -> HTTP %s %s" % (target["id"], st, json.dumps(j, ensure_ascii=False)[:200]))
    check("A4 历史 ADD 单据通过被拒（不再静默 APPROVED）",
          j.get("code") != 0 and MSG_NO_PASS in (j.get("msg") or ""),
          "code=%s msg=%s" % (j.get("code"), j.get("msg")))
    after = sql_query("SELECT status, IFNULL(audit_result,'NULL') ar, IFNULL(auditor_id,'NULL') aid "
                      "FROM ry.citms_audit_record WHERE id=%s;" % target["id"])[0]
    check("A5 被拒后单据状态未变（仍 PENDING，result/auditor 为空）",
          after["status"] == "PENDING" and is_null(after["ar"]) and is_null(after["aid"])
          and after["status"] == before["status"],
          "before=%s after=%s ar=%s aid=%s" % (before["status"], after["status"], after["ar"], after["aid"]))

# =====================================================================
print("\n--- A7 UPDATE 类全流程不受影响 ---")
# =====================================================================
st, j = jreq(op_rep, "POST", "/citms/audit/addAndSubmit", {
    "businessType": "INVESTMENT", "businessId": str(BIZ_ID), "applyType": "UPDATE",
    "applyReason": "%s_UPDATE_FLOW" % TAG,
})
ok_add = j.get("code") == 0
print("  addAndSubmit(UPDATE) -> %s" % json.dumps(j, ensure_ascii=False)[:120])
audit_id = j.get("data")
st, jp = jreq(op_aud, "POST", "/citms/audit/pass/%s" % audit_id) if ok_add else (0, {"code": -1})
print("  pass(UPDATE id=%s)   -> %s" % (audit_id, json.dumps(jp, ensure_ascii=False)[:120]))
check("A7 UPDATE 类：建单+提交+通过 全链路成功", ok_add and jp.get("code") == 0,
      "addCode=%s passCode=%s" % (j.get("code") if ok_add else "n/a", jp.get("code")))

# ---------- 汇总 ----------
print("\n" + "=" * 78)
passed = sum(1 for _, ok, _ in results if ok)
print("结果：%d/%d PASS" % (passed, len(results)))
for desc, ok, detail in results:
    if not ok:
        print("  FAIL: %s | %s" % (desc, detail))
print("=" * 78)

cleanup()
print("测试数据已清理（业务行 audit_status 已还原；本用例审核单已删除）")
sys.exit(0 if passed == len(results) else 1)
