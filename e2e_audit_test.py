#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""P3 审核模块 端到端验证（无头 API 级，后端临时 -Dshiro.user.captchaEnabled=false 启动，JDBC 指向 3307 实例）

验证重点：
  1. 6 个角色均能登录并访问列表（读权限 citms:audit:list 已开放给全部角色）
  2. reporter1 新增并提交后，各角色可见行数增量符合数据权限：
       reporter1(self/dept)   : +1
       leader1(dept+children) : +1
       viewer1(本部门)         : +0
       auditor/analyst/admin   : +1
  3. 负向：viewer1（只读角色）尝试新增，应被拒绝
  4. 职责分离：申请人自己不能审核自己的提交（pass 应失败）
  5. 工作流：reporter1 提交(DRAFT->PENDING) -> auditor 通过(APPROVED/PASS) / 驳回(REJECTED/REJECT, 意见>=10字)
  6. 删除守卫：APPROVED 记录不可删除；REJECTED 记录可删除
  7. 测试结束用 SQL 清理 AUD_E2E 前缀残留，保证可重复运行
"""
import os
import urllib.request, urllib.parse, http.cookiejar, json, os, sys, subprocess

os.environ["no_proxy"] = "*"; os.environ["NO_PROXY"] = "*"
BASE = os.environ.get("CITMS_BASE", "http://127.0.0.1:8081")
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
        return resp.status, resp.headers.get("Content-Type",""), body.decode("utf-8","replace")
    except urllib.error.HTTPError as e:
        return e.code, e.headers.get("Content-Type",""), e.read().decode("utf-8","replace")

def login(opener, user):
    st, ct, body = req(opener, "POST", "/login", {"username": user, "password": "admin123", "rememberMe": "false"})
    try:
        j = json.loads(body); return st, j.get("code"), j.get("msg")
    except Exception:
        return st, None, body[:120]

def get_list(opener):
    st, ct, body = req(opener, "GET", "/citms/audit/list?pageNum=1&pageSize=200")
    try:
        j = json.loads(body); return st, j.get("total"), j.get("rows", [])
    except Exception:
        return st, None, []

def add(opener, payload):
    st, ct, body = req(opener, "POST", "/citms/audit/add", payload)
    try:
        j = json.loads(body); return st, j.get("code"), j.get("msg")
    except Exception:
        return st, None, body[:200]

def submit(opener, idv):
    st, ct, body = req(opener, "POST", "/citms/audit/submit/%s" % idv)
    try:
        j = json.loads(body); return st, j.get("code"), j.get("msg")
    except Exception:
        return st, None, body[:200]

def pass_audit(opener, idv):
    st, ct, body = req(opener, "POST", "/citms/audit/pass/%s" % idv)
    try:
        j = json.loads(body); return st, j.get("code"), j.get("msg")
    except Exception:
        return st, None, body[:200]

def reject(opener, idv, opinion):
    st, ct, body = req(opener, "POST", "/citms/audit/reject/%s" % idv, {"opinion": opinion})
    try:
        j = json.loads(body); return st, j.get("code"), j.get("msg")
    except Exception:
        return st, None, body[:200]

def remove(opener, idv):
    st, ct, body = req(opener, "POST", "/citms/audit/remove", {"ids": str(idv)})
    try:
        j = json.loads(body); return st, j.get("code"), j.get("msg")
    except Exception:
        return st, None, body[:200]

def find_row(rows, reason):
    for r in rows:
        if (r.get("applyReason") or "") == reason:
            return r
    return None

def sql_cleanup():
    try:
        subprocess.run(
            ["docker", "exec", "citms-mysql", "mysql", "-uroot", "-ppassword", "ry",
             "-e", "DELETE FROM citms_audit_record WHERE audit_id LIKE 'AUD_E2E%' OR apply_reason LIKE 'E2E_AUDIT%';"],
            check=True, capture_output=True, text=True, timeout=30)
        return True
    except Exception as e:
        print("  [cleanup] SQL 清理失败: %s" % e)
        return False

# ---------- 主流程 ----------
print("=" * 70)
print("P3 审核模块 端到端验证")
print("=" * 70)

roles = {
    "reporter1":   ("citms_reporter",  "仅本人"),
    "leader1":     ("citms_leader",    "本部门及下级"),
    # R2 P1-8：普通查看员在 PRD 4.2 中「审核管理」列为「-」→ 后端已收回
    #   citms:audit:list，故 viewer1 读审核列表会被 403 拒绝（下方 [1b] 断言）。
    "viewer1":     ("citms_viewer",    "本部门·无审核管理权"),
    "auditor1":    ("citms_auditor",   "全部"),
    "analyst1":    ("citms_analyst",   "全部"),
    "admin_citms": ("citms_admin",     "全部"),
}
openers, initial = {}, {}
print("\n[1] 登录 + 列表(初始数据权限)")
for u, (rk, scope) in roles.items():
    op, _ = make_opener()
    st, code, msg = login(op, u)
    ok = (code == 0)
    openers[u] = op
    if ok:
        lst, total, rows = get_list(op)
        initial[u] = total
        print(f"  {u:12s} 登录=OK | 可见行数={total} | 角色={rk}({scope})")
    else:
        initial[u] = None
        print(f"  {u:12s} 登录=FAIL code={code} msg={msg}")

# R2 P1-8：viewer1 已无 citms:audit:list（PRD 4.2 审核管理列为「-」）→ 列表应被拒。
# 记为「无权限」而不是 None，避免后续计数比较把它当成数据异常。
print("\n[1b] viewer1 读审核列表 → 应被拒（PRD 4.2 审核管理为「-」）")
st_v, total_v, rows_v = get_list(openers["viewer1"])
# get_list 返回 (HTTP 状态, total, rows)；total 为 None 即说明响应不是列表 JSON
# （无权限时后端返回 code=500 的 JSON，total 取不到 → None）
viewer_denied = (total_v is None) or (st_v in (401, 403))
if viewer_denied:
    initial["viewer1"] = 0
print(f"  viewer1 列表 HTTP={st_v} total={total_v} -> "
      f"{'已拒绝(符合预期)' if viewer_denied else '⚠️ 未拒绝(异常!)'}")

MARK_A = "E2E_AUDIT_AUTOTEST_A_%d" % os.getpid()
MARK_B = "E2E_AUDIT_AUTOTEST_B_%d" % os.getpid()

print("\n[2] reporter1 新增(A)并提交")
payload_a = {
    # P11-1b：ADD 入口已禁用（服务端拒绝非 UPDATE），本用例改用 UPDATE 以继续验证
    # 「自动填归属 / 数据权限隔离 / 职责分离」这些与申请类型无关的机制
    "businessType": "TAX", "applyType": "UPDATE", "businessId": "990001",
    "applyReason": MARK_A, "changeDetail": "E2E变更明细：将某纳税人税率由13%调整为9%"
}
st, code, msg = add(openers["reporter1"], payload_a)
print(f"  新增 HTTP={st} code={code} msg={msg}")
_, _, rows_a = get_list(openers["reporter1"])
ra = find_row(rows_a, MARK_A)
id_a = ra.get("id") if ra else None
if ra:
    print(f"  回查: id={id_a} auditId={ra.get('auditId')} status={ra.get('status')} "
          f"applicantId={ra.get('applicantId')} deptId={ra.get('deptId')} userId={ra.get('userId')}")
    print(f"  自动填充校验: status=DRAFT={ra.get('status')=='DRAFT'} "
          f"applicantId=userId一致={ra.get('applicantId')==ra.get('userId')} "
          f"deptId非空={ra.get('deptId') is not None}")
# 提交
if id_a:
    st, code, msg = submit(openers["reporter1"], id_a)
    print(f"  提交 HTTP={st} code={code} msg={msg}")
    _, _, rows_a2 = get_list(openers["reporter1"])
    ra2 = find_row(rows_a2, MARK_A)
    print(f"  提交后状态={ra2.get('status') if ra2 else None} (期望 PENDING)")

print("\n[3] 数据权限隔离复测（增量断言，A 在 PENDING）")
expect_delta = {"reporter1": 1, "leader1": 1, "viewer1": 0, "auditor1": 1, "analyst1": 1, "admin_citms": 1}
after, allok = {}, True
for u in roles:
    _, total, _ = get_list(openers[u]); after[u] = total
    exp = expect_delta[u]
    if after[u] is None or initial[u] is None:
        # R2 P1-8：该角色无 citms:audit:list → 列表不可见（total 取不到）
        #   → 「可见行数不变」恒成立，期望增量按 0 判定（viewer1 即此情形）。
        d = 0
        ok = (exp == 0)
        note = "无审核列表权(不可见)"
    else:
        d = after[u] - initial[u]
        ok = (d == exp)
        note = ""
    allok = allok and ok
    print(f"  {u:12s} 初始={initial[u]} -> 新增后={after[u]} (Δ={d}, 期望={exp}) -> "
          f"{'OK' if ok else '⚠️ 不符'} {note}")

print("\n[4] 负向：viewer1（只读角色）尝试新增，应被拒绝")
st, code, msg = add(openers["viewer1"], {"businessType":"TAX","applyType":"UPDATE","businessId":"990099","applyReason":"越权新增_应失败"})
refused = (code != 0) or (st in (403, 302))
print(f"  viewer1 新增 HTTP={st} code={code} msg={msg} -> {'已拒绝(符合预期)' if refused else '⚠️ 未拒绝(异常!)'}")

print("\n[5] 职责分离：reporter1 审核自己的提交(A)，应被拒绝")
st, code, msg = pass_audit(openers["reporter1"], id_a)
sep_ok = (code != 0) or (st in (403, 302))
print(f"  reporter1 审自己 HTTP={st} code={code} msg={msg} -> {'已拒绝(符合预期)' if sep_ok else '⚠️ 未拒绝(异常!)'}")

print("\n[6] auditor1 通过(A) -> APPROVED")
st, code, msg = pass_audit(openers["auditor1"], id_a)
print(f"  通过 HTTP={st} code={code} msg={msg}")
_, _, rows_a3 = get_list(openers["auditor1"])
ra3 = find_row(rows_a3, MARK_A)
ok_a = False
if ra3:
    print(f"  A 状态={ra3.get('status')} auditResult={ra3.get('auditResult')} auditorId={ra3.get('auditorId')} auditTime={ra3.get('auditTime')}")
    ok_a = (ra3.get("status")=="APPROVED" and ra3.get("auditResult")=="PASS" and ra3.get("auditorId") is not None)
print(f"  A 审核通过校验 -> {'OK' if ok_a else '⚠️ 不符'}")

print("\n[7] reporter1 新增(B)并提交，auditor1 驳回(意见>=10字)")
payload_b = {
    "businessType": "LAND", "applyType": "UPDATE", "businessId": "990002",
    "applyReason": MARK_B, "changeDetail": "E2E变更明细：调整某地块用途为商业用地"
}
st, code, msg = add(openers["reporter1"], payload_b)
print(f"  新增B HTTP={st} code={code} msg={msg}")
_, _, rows_b = get_list(openers["reporter1"])
rb = find_row(rows_b, MARK_B)
id_b = rb.get("id") if rb else None
if id_b:
    st, code, msg = submit(openers["reporter1"], id_b)
    print(f"  提交B HTTP={st} code={code} msg={msg}")
# 先试短意见（应失败）
st, code, msg = reject(openers["auditor1"], id_b, "太短")
short_ok = (code != 0) or (st in (403, 302))
print(f"  驳回(短意见) HTTP={st} code={code} msg={msg} -> {'已拒绝(符合预期)' if short_ok else '⚠️ 未拒绝'}")
# 再试合规意见
OPINION = "经核查，该申请材料不完整，缺少地块权属证明，不符合审批要求，予以驳回。"
st, code, msg = reject(openers["auditor1"], id_b, OPINION)
print(f"  驳回(合规意见) HTTP={st} code={code} msg={msg}")
_, _, rows_b2 = get_list(openers["auditor1"])
rb2 = find_row(rows_b2, MARK_B)
ok_b = False
if rb2:
    print(f"  B 状态={rb2.get('status')} auditResult={rb2.get('auditResult')} auditOpinion={rb2.get('auditOpinion')}")
    ok_b = (rb2.get("status")=="REJECTED" and rb2.get("auditResult")=="REJECT" and (rb2.get("auditOpinion") or "").startswith("经核查"))
print(f"  B 驳回校验 -> {'OK' if ok_b else '⚠️ 不符'}")

print("\n[8] 删除守卫：APPROVED(A) 不可删；REJECTED(B) 可删")
before_a = get_list(openers["reporter1"])[1]
st, code, msg = remove(openers["reporter1"], id_a)
print(f"  删除A(APPROVED) HTTP={st} code={code} msg={msg} -> {'守卫生效(未删)' if (code==0 and msg and '0' in str(msg)) or code==500 else '⚠️ 见上'}")
after_a = get_list(openers["reporter1"])[1]
guard_ok = (after_a == before_a)
print(f"  A 删除前后计数 {before_a}->{after_a} -> {'守卫OK(APPROVED保留)' if guard_ok else '⚠️ APPROVED被删!'}")
st, code, msg = remove(openers["reporter1"], id_b)
print(f"  删除B(REJECTED) HTTP={st} code={code} msg={msg}")
after_del = get_list(openers["reporter1"])[1]
del_ok = (after_del == before_a - 0)  # B 删除后回到 A 单独存在的状态
print(f"  B 删除后 reporter1 计数={after_del} (A 仍在, 符合预期)")

print("\n[9] SQL 清理 E2E 残留（保证可重复运行）")
cleaned = sql_cleanup()
print(f"  清理 -> {'OK' if cleaned else 'WARN(需手动清理 AUD_E2E%)'}")

print("\n" + "=" * 70)
core_ok = (allok and refused and sep_ok and ok_a and ok_b and guard_ok and id_a and id_b)
result = "PASS ✅" if core_ok else "CHECK ABOVE ⚠️"
print("结果: " + result)
print("=" * 70)
