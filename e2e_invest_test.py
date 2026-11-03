#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""P3 招商引资模块 端到端验证（无头 API 级，后端临时 -Dshiro.user.captchaEnabled=false 启动）"""
import os
import urllib.request, urllib.parse, http.cookiejar, json, os

os.environ["no_proxy"] = "*"; os.environ["NO_PROXY"] = "*"
BASE = os.environ.get("CITMS_BASE", "http://127.0.0.1:8081")
def make_opener():
    cj = http.cookiejar.CookieJar()
    return urllib.request.build_opener(urllib.request.HTTPCookieProcessor(cj)), cj

def req(opener, method, path, form=None, is_export=False):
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
        if is_export:
            return resp.status, resp.headers.get("Content-Type",""), body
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
    st, ct, body = req(opener, "GET", "/citms/invest/list?pageNum=1&pageSize=100")
    try:
        j = json.loads(body); return st, j.get("total"), j.get("rows", [])
    except Exception:
        return st, None, []

def add(opener, payload):
    st, ct, body = req(opener, "POST", "/citms/invest/add", payload)
    try:
        j = json.loads(body); return st, j.get("code"), j.get("msg")
    except Exception:
        return st, None, body[:200]

def edit(opener, idv, field, value):
    st, ct, body = req(opener, "POST", "/citms/invest/edit", {"id": str(idv), field: value})
    try:
        j = json.loads(body); return st, j.get("code"), j.get("msg")
    except Exception:
        return st, None, body[:200]

def remove(opener, idv):
    st, ct, body = req(opener, "POST", "/citms/invest/remove", {"ids": str(idv)})
    try:
        j = json.loads(body); return st, j.get("code"), j.get("msg")
    except Exception:
        return st, None, body[:200]

def export(opener):
    st, ct, body = req(opener, "POST", "/citms/invest/export", is_export=True)
    return st, len(body), ct

def find_row(rows, name):
    for r in rows:
        if r.get("projectName") == name:
            return r
    return None

print("=" * 70)
print("P3 招商引资 端到端验证（修复后重测）")
print("=" * 70)

roles = {
    "reporter1":   ("citms_reporter",  "仅本人"),
    "leader1":     ("citms_leader",    "本部门及下级"),
    "viewer1":     ("citms_viewer",    "本部门"),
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
        print(f"  {u:12s} 登录=OK | listHTTP={lst} | 可见行数={total} | 角色={rk}({scope})")
    else:
        initial[u] = None
        print(f"  {u:12s} 登录=FAIL code={code} msg={msg}")

print("\n[2] reporter1 新增")
TEST_NAME = "E2E自动化测试项目_招商"
payload = {
    "projectName": TEST_NAME, "companyName": "测试科技有限公司", "investorName": "测试投资方",
    "industryType": "制造业", "investmentAmount": "8888.88", "receivedAmount": "1000.00",
    "projectContent": "端到端自动化验证用项目", "projectAddress": "测试街道1号", "area": "城东片区",
    "inputUnit": "投资促进部", "financePerson": "张三", "financePhone": "13800000000",
    "generalContractorPerson": "李四", "generalContractorProgress": "基础施工阶段",
    "isCompleted": "0", "isIntendedContract": "1",
}
st, code, msg = add(openers["reporter1"], payload)
print(f"  新增 HTTP={st} code={code} msg={msg}")
_, _, rows = get_list(openers["reporter1"])
nr = find_row(rows, TEST_NAME)
new_id = nr.get("id") if nr else None
if nr:
    print(f"  回查: id={new_id} code={nr.get('projectCode')} status={nr.get('projectStatus')} "
          f"audit={nr.get('auditStatus')} deptId={nr.get('deptId')} userId={nr.get('userId')} reporterId={nr.get('reporterId')}")

print("\n[3] reporter1 编辑（仅传 id+概况，验证不置空其他列）")
if new_id:
    st, code, msg = edit(openers["reporter1"], new_id, "projectContent", "E2E编辑后的概况")
    print(f"  编辑 HTTP={st} code={code} msg={msg}")
    _, _, rows2 = get_list(openers["reporter1"])
    r2 = find_row(rows2, TEST_NAME)
    if r2:
        print(f"  回查: 概况='{r2.get('projectContent')}' 公司名(应保持)='{r2.get('companyName')}' 投资金额(应保持)='{r2.get('investmentAmount')}'")

print("\n[4] reporter1 导出")
st, size, ct = export(openers["reporter1"])
print(f"  导出 HTTP={st} ContentType={ct} 字节={size} -> {'OK' if size>0 else 'FAIL'}")

print("\n[5] 新增后 数据权限隔离复测")
after = {}
for u in roles:
    _, total, _ = get_list(openers[u]); after[u] = total
    d = (after[u]-initial[u]) if (after[u] is not None and initial[u] is not None) else "?"
    print(f"  {u:12s} 初始={initial[u]} -> 新增后={after[u]} (Δ={d})")

print("\n[6] reporter1 删除")
if new_id:
    # R2 P1-7：删除已拆为独立权限位 citms:invest:delete 且仅授予系统管理员
    #   （把关结论 D-04「删除仅管理员」）→ reporter1 已无删除权，改用 admin_citms
    st, code, msg = remove(openers["admin_citms"], new_id)
    print(f"  删除 HTTP={st} code={code} msg={msg}")

print("\n[7] 删除后 复核")
final = {}
allok = True
for u in roles:
    _, total, _ = get_list(openers[u]); final[u] = total
    ok = (total == initial[u])
    allok = allok and ok
    print(f"  {u:12s} 删除后={total} 期望={initial[u]} -> {'OK' if ok else 'WARN'}")

print("\n" + "=" * 70)
print("预期对照:")
print("  reporter1 仅本人  : 4 -> 5 -> 4")
print("  leader1   本部门及下级: 4 -> 5 -> 4")
print("  viewer1   本部门(201): 0 -> 0 -> 0   (无201数据, 但应能查看空列表)")
print("  auditor1  全部      : 25 -> 26 -> 25")
print("  analyst1  全部      : 25 -> 26 -> 25")
print("  admin_citms 全部    : 25 -> 26 -> 25")
print("=" * 70)
print("PASS" if allok else "CHECK ABOVE")
