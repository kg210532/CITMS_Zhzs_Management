#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""P3 通知公告模块 端到端验证（无头 API 级，后端临时 -Dshiro.user.captchaEnabled=false 启动）

验证重点：
  1. 6 个角色均能登录并访问列表（读权限 citms:notice:list 已开放给全部角色）
  2. reporter1 新增后，各角色可见行数增量符合数据权限（公告归属=发布人部门）：
       reporter1(self/dept)   : +1
       leader1(dept+children) : +1   (reporter 在 2031 子部门)
       viewer1(本部门201)      : +0
       auditor/analyst/admin   : +1
  3. 富文本 XSS 清洗：content 含 <script> 应被剥离，安全标签保留
  4. 负向：viewer1（只读角色）尝试新增，应被拒绝
  5. 发布/撤回工作流：DRAFT -> PUBLISHED(publishTime 写入) -> WITHDRAWN
  6. 编辑仅传单字段，不把其他列置空（content 保留）
  7. 导出返回字节；删除后回到基线
"""
import os
import urllib.request, urllib.parse, http.cookiejar, json, os, sys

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
    st, ct, body = req(opener, "GET", "/citms/notice/list?pageNum=1&pageSize=200")
    try:
        j = json.loads(body); return st, j.get("total"), j.get("rows", [])
    except Exception:
        return st, None, []

def add(opener, payload):
    st, ct, body = req(opener, "POST", "/citms/notice/add", payload)
    try:
        j = json.loads(body); return st, j.get("code"), j.get("msg")
    except Exception:
        return st, None, body[:200]

def edit(opener, payload):
    st, ct, body = req(opener, "POST", "/citms/notice/edit", payload)
    try:
        j = json.loads(body); return st, j.get("code"), j.get("msg")
    except Exception:
        return st, None, body[:200]

def publish(opener, idv):
    st, ct, body = req(opener, "POST", "/citms/notice/publish/%s" % idv)
    try:
        j = json.loads(body); return st, j.get("code"), j.get("msg")
    except Exception:
        return st, None, body[:200]

def withdraw(opener, idv):
    st, ct, body = req(opener, "POST", "/citms/notice/withdraw/%s" % idv)
    try:
        j = json.loads(body); return st, j.get("code"), j.get("msg")
    except Exception:
        return st, None, body[:200]

def remove(opener, idv):
    st, ct, body = req(opener, "POST", "/citms/notice/remove", {"ids": str(idv)})
    try:
        j = json.loads(body); return st, j.get("code"), j.get("msg")
    except Exception:
        return st, None, body[:200]

def export(opener):
    st, ct, body = req(opener, "POST", "/citms/notice/export", is_export=True)
    return st, len(body), ct

def find_row(rows, title):
    for r in rows:
        if r.get("title") == title:
            return r
    return None

# ---------- 主流程 ----------
print("=" * 70)
print("P3 通知公告 端到端验证")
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

print("\n[2] reporter1 新增（content 含 XSS 载荷，验证服务端清洗）")
TEST_TITLE = "E2E公告_XSS测试_%d" % (os.getpid() % 100000)
XSS_CONTENT = "<script>alert('xss')</script><b>安全加粗</b><p>正常段落</p><img src=x onerror=alert(1)>"
payload = {
    "title": TEST_TITLE,
    "noticeType": "NOTICE",
    "remindMethod": "系统消息",
    "content": XSS_CONTENT,
    # status 留空 -> service 自动填充 DRAFT
}
st, code, msg = add(openers["reporter1"], payload)
print(f"  新增 HTTP={st} code={code} msg={msg}")
_, _, rows = get_list(openers["reporter1"])
nr = find_row(rows, TEST_TITLE)
new_id = nr.get("id") if nr else None
if nr:
    content = nr.get("content") or ""
    print(f"  回查: id={new_id} noticeId={nr.get('noticeId')} status={nr.get('status')} "
          f"deptId={nr.get('deptId')} userId={nr.get('userId')} publisherId={nr.get('publisherId')}")
    print(f"  XSS清洗校验: 含<script>={('script' in content.lower())} | 保留<b>安全加粗>={('安全加粗' in content)} | 含onerror={('onerror' in content.lower())}")
    xss_stripped = ("script" not in content.lower()) and ("onerror" not in content.lower())
    print(f"  -> {'XSS已剥离(符合预期)' if xss_stripped else '⚠️ XSS未完全剥离'}")
else:
    xss_stripped = False
    print("  ⚠️ 新增后未回查到行，XSS校验跳过")

print("\n[3] reporter1 编辑（仅传 title，验证 content 不被置空）")
if new_id:
    st, code, msg = edit(openers["reporter1"], {"id": str(new_id), "title": TEST_TITLE + "_改"})
    print(f"  编辑 HTTP={st} code={code} msg={msg}")
    _, _, rows2 = get_list(openers["reporter1"])
    r2 = find_row(rows2, TEST_TITLE + "_改")
    if r2:
        c2 = r2.get("content") or ""
        print(f"  回查: title='{r2.get('title')}' content保留XSS清洗后内容={('安全加粗' in c2)} status保持={r2.get('status')}")
        edit_ok = ("安全加粗" in c2) and (r2.get("status") == "DRAFT")
    else:
        edit_ok = False
        print("  ⚠️ 编辑后未回查到行")
else:
    edit_ok = False

print("\n[4] reporter1 发布 -> PUBLISHED")
if new_id:
    st, code, msg = publish(openers["reporter1"], new_id)
    print(f"  发布 HTTP={st} code={code} msg={msg}")
    _, _, rows3 = get_list(openers["reporter1"])
    r3 = find_row(rows3, TEST_TITLE + "_改")
    if r3:
        print(f"  回查: status={r3.get('status')} publishTime={r3.get('publishTime')}")
        publish_ok = (r3.get("status") == "PUBLISHED") and (r3.get("publishTime") is not None)
    else:
        publish_ok = False
else:
    publish_ok = False

print("\n[5] reporter1 撤回 -> WITHDRAWN")
if new_id:
    st, code, msg = withdraw(openers["reporter1"], new_id)
    print(f"  撤回 HTTP={st} code={code} msg={msg}")
    _, _, rows4 = get_list(openers["reporter1"])
    r4 = find_row(rows4, TEST_TITLE + "_改")
    if r4:
        print(f"  回查: status={r4.get('status')}")
        withdraw_ok = (r4.get("status") == "WITHDRAWN")
    else:
        withdraw_ok = False
else:
    withdraw_ok = False

print("\n[6] reporter1 导出")
st, size, ct = export(openers["reporter1"])
print(f"  导出 HTTP={st} ContentType={ct} 字节={size} -> {'OK' if size>0 else 'FAIL'}")
export_ok = size > 0

print("\n[7] 负向：viewer1（只读角色）尝试新增，应被拒绝")
st, code, msg = add(openers["viewer1"], {"title": "越权新增_应失败", "noticeType": "NOTICE", "content": "x"})
refused = (code != 0) or (st in (403, 302))
print(f"  viewer1 新增 HTTP={st} code={code} msg={msg} -> {'已拒绝(符合预期)' if refused else '⚠️ 未拒绝(异常!)'}")

print("\n[8] 新增后 数据权限隔离复测（增量断言）")
expect_delta = {"reporter1": 1, "leader1": 1, "viewer1": 0, "auditor1": 1, "analyst1": 1, "admin_citms": 1}
after, allok = {}, True
for u in roles:
    _, total, _ = get_list(openers[u]); after[u] = total
    d = (after[u]-initial[u]) if (after[u] is not None and initial[u] is not None) else None
    exp = expect_delta[u]
    ok = (d == exp)
    allok = allok and ok
    print(f"  {u:12s} 初始={initial[u]} -> 新增后={after[u]} (Δ={d}, 期望={exp}) -> {'OK' if ok else '⚠️ 不符'}")

print("\n[9] reporter1 删除（逻辑删除）")
if new_id:
    st, code, msg = remove(openers["reporter1"], new_id)
    print(f"  删除 HTTP={st} code={code} msg={msg}")

print("\n[10] 删除后 复核（应全部回到基线）")
final, allok2 = {}, True
for u in roles:
    _, total, _ = get_list(openers[u]); final[u] = total
    ok = (total == initial[u])
    allok2 = allok2 and ok
    print(f"  {u:12s} 删除后={total} 期望={initial[u]} -> {'OK' if ok else 'WARN'}")

print("\n" + "=" * 70)
core_ok = (allok and allok2 and refused and new_id and xss_stripped and edit_ok and publish_ok and withdraw_ok and export_ok)
result = "PASS ✅" if core_ok else "CHECK ABOVE ⚠️"
print("结果: " + result)
print("=" * 70)
