#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""P9-1 公告收口 端到端验证

验证重点：
  1. 公告类型 CRUD：list → add → edit → remove（含 reference-check on delete）
  2. XSS 清洗：paste <script> + <img onerror> → save → content stripped
  3. Permission: viewer1 cannot access /type/list (403), reporter1 can (200)
"""
import os
import urllib.request, urllib.parse, http.cookiejar, json, sys

BASE = os.environ.get("CITMS_BASE", "http://127.0.0.1:8081")
PASS = 0
FAIL = 0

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
        body = resp.read().decode("utf-8", "replace")
        return resp.status, body
    except urllib.error.HTTPError as e:
        return e.code, e.read().decode("utf-8", "replace")

def login(user):
    op, _ = make_opener()
    st, body = req(op, "POST", "/login", {"username": user, "password": "admin123", "rememberMe": "false"})
    j = json.loads(body)
    assert j.get("code") == 0, f"login {user} failed: {body[:200]}"
    return op

def check(name, cond, detail=""):
    global PASS, FAIL
    if cond:
        PASS += 1
        print(f"  ✓ {name}")
    else:
        FAIL += 1
        print(f"  ✗ {name}  {detail}")

print("=" * 60)
print("P9-1 公告收口 E2E Test")
print("=" * 60)

# --- 1. Type CRUD (as admin) ---
print("\n[1] 公告类型 CRUD (admin)")
op = login("admin_citms")

st, body = req(op, "GET", "/citms/notice/type/list")
j = json.loads(body)
types_before = j.get("data", [])
check("type/list returns 200", st == 200, f"st={st}")
check("type/list has items", len(types_before) >= 4, f"got {len(types_before)}")
existing_values = {t["dictValue"] for t in types_before}
check("seeded types present (NOTICE/POLICY)", "NOTICE" in existing_values and "POLICY" in existing_values, str(existing_values))

# Add new type
st, body = req(op, "POST", "/citms/notice/type/add", {
    "dictLabel": "测试类型",
    "dictValue": "P9TEST",
    "dictSort": "99",
    "isDefault": "N"
})
j = json.loads(body)
check("type/add succeeds", j.get("code") == 0, body[:200])

# Verify it appears in list
st, body = req(op, "GET", "/citms/notice/type/list")
j = json.loads(body)
new_types = [t for t in j.get("data", []) if t["dictValue"] == "P9TEST"]
check("new type P9TEST in list", len(new_types) == 1, f"found {len(new_types)}")
p9test_code = new_types[0]["dictCode"] if new_types else None

# Edit the type
if p9test_code:
    st, body = req(op, "POST", "/citms/notice/type/edit", {
        "dictCode": str(p9test_code),
        "dictLabel": "测试类型改",
        "dictSort": "98"
    })
    j = json.loads(body)
    check("type/edit succeeds", j.get("code") == 0, body[:200])

    # Verify edit
    st, body = req(op, "GET", "/citms/notice/type/list")
    j = json.loads(body)
    edited = [t for t in j.get("data", []) if t["dictValue"] == "P9TEST"]
    check("edited label reflected", edited and edited[0]["dictLabel"] == "测试类型改", str(edited))

# Duplicate value should fail
st, body = req(op, "POST", "/citms/notice/type/add", {
    "dictLabel": "重复",
    "dictValue": "P9TEST",
    "dictSort": "99"
})
j = json.loads(body)
check("duplicate dictValue rejected", j.get("code") != 0 or "已存在" in j.get("msg", ""), body[:200])

# Remove the test type (no references → should succeed)
if p9test_code:
    st, body = req(op, "POST", "/citms/notice/type/remove", {"dictCode": str(p9test_code)})
    j = json.loads(body)
    check("type/remove succeeds (unreferenced)", j.get("code") == 0, body[:200])

# --- 2. XSS cleaning ---
print("\n[2] XSS 清洗 (admin)")
xss_payload = '<script>alert(1)</script><p>Safe <b>bold</b> text</p><img src=x onerror=alert(2)>'
st, body = req(op, "POST", "/citms/notice/add", {
    "title": "XSS Test P9-1",
    "noticeType": "NOTICE",
    "content": xss_payload,
    "status": "DRAFT"
})
j = json.loads(body)
check("add notice with XSS content", j.get("code") == 0, body[:200])

# Get the notice back
st, body = req(op, "GET", "/citms/notice/list?pageNum=1&pageSize=5&title=XSS%20Test%20P9-1")
j = json.loads(body)
rows = j.get("rows", [])
check("XSS notice in list", len(rows) >= 1, f"got {len(rows)}")
if rows:
    row = rows[0]
    content = row.get("content", "")
    check("<script> stripped", "<script>" not in content.lower(), content[:200])
    check("onerror stripped", "onerror" not in content.lower(), content[:200])
    check("safe <b> preserved", "<b>" in content or "<strong>" in content, content[:200])
    xss_notice_id = row["id"]

    # Cleanup: delete the XSS test notice
    st, body = req(op, "POST", "/citms/notice/remove", {"ids": str(xss_notice_id)})
    j = json.loads(body)
    check("cleanup XSS notice deleted", j.get("code") == 0, body[:200])

# --- 3. Permission check ---
print("\n[3] 权限验证")
# viewer1 should NOT have citms:notice:type (Shiro denies → 403 or app-level 500 with permission msg)
op_viewer = login("viewer1")
st, body = req(op_viewer, "GET", "/citms/notice/type/list")
denied = st == 403 or ("权限" in body and "citms:notice:type" in body)
check("viewer1 type/list denied (no perm)", denied, f"st={st} body={body[:100]}")

# reporter1 SHOULD have citms:notice:type
op_rep = login("reporter1")
st, body = req(op_viewer, "GET", "/citms/notice/type/list")  # reuse viewer to confirm
st2, body2 = req(op_rep, "GET", "/citms/notice/type/list")
j2 = json.loads(body2)
check("reporter1 type/list → 200", st2 == 200 and j2.get("code") == 0, f"st={st2}")

# reporter1 can add a type
st, body = req(op_rep, "POST", "/citms/notice/type/add", {
    "dictLabel": "Reporter类型",
    "dictValue": "REPTYPE",
    "dictSort": "97"
})
j = json.loads(body)
check("reporter1 type/add succeeds", j.get("code") == 0, body[:200])
if j.get("code") == 0:
    # cleanup
    st, body = req(op_rep, "GET", "/citms/notice/type/list")
    j = json.loads(body)
    rt = [t for t in j.get("data", []) if t["dictValue"] == "REPTYPE"]
    if rt:
        req(op_rep, "POST", "/citms/notice/type/remove", {"dictCode": str(rt[0]["dictCode"])})

# --- Summary ---
print(f"\n{'=' * 60}")
print(f"Result: {PASS} passed, {FAIL} failed")
print(f"{'=' * 60}")
sys.exit(1 if FAIL else 0)
