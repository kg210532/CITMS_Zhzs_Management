#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""P9-2 消息中心 端到端验证

Verify:
  1. Message list endpoint returns 200 with proper structure
  2. Unread count endpoint works
  3. Publish notice → creates NOTICE messages for all users
  4. Mark read → is_read flips, unread count decrements
  5. Mark all read → all is_read = 1
  6. Permission: viewer can see messages, cannot mark read (if no perm)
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
print("P9-2 消息中心 E2E Test")
print("=" * 60)

# --- 1. Message list (as reporter1) ---
print("\n[1] 消息列表 (reporter1)")
op_rep = login("reporter1")
st, body = req(op_rep, "GET", "/citms/message/list?pageNum=1&pageSize=10")
j = json.loads(body)
check("message/list returns code=0", j.get("code") == 0, f"st={st} body={body[:200]}")
rows = j.get("rows", [])
total = j.get("total", 0)
check("list has structure (rows+total)", "rows" in j and "total" in j)
print(f"    → reporter1 has {total} messages")

# --- 2. Unread count ---
print("\n[2] 未读数 (reporter1)")
st, body = req(op_rep, "GET", "/citms/message/unreadCount")
j = json.loads(body)
check("unreadCount returns code=0", j.get("code") == 0, body[:200])
unread_before = j.get("data", {}).get("count", -1)
check("unreadCount is non-negative int", isinstance(unread_before, int) and unread_before >= 0, str(unread_before))
print(f"    → reporter1 unread before publish: {unread_before}")

# --- 3. Publish notice → creates messages ---
print("\n[3] 发布公告 → 消息推送 (admin_citms)")
op_admin = login("admin_citms")

# Create a draft notice
st, body = req(op_admin, "POST", "/citms/notice/add", {
    "title": "P9-2 测试公告",
    "noticeType": "NOTICE",
    "content": "<p>这是一条用于测试消息中心的公告</p>",
    "status": "DRAFT"
})
j = json.loads(body)
check("create draft notice", j.get("code") == 0, body[:200])

# Find the notice id
st, body = req(op_admin, "GET", "/citms/notice/list?pageNum=1&pageSize=5&title=P9-2%20%E6%B5%8B%E8%AF%95%E5%85%AC%E5%91%8A")
j = json.loads(body)
notice_rows = j.get("rows", [])
check("test notice found in list", len(notice_rows) >= 1, f"got {len(notice_rows)}")
if not notice_rows:
    print("ABORT: cannot continue without notice")
    sys.exit(1)
notice_id = notice_rows[0]["id"]

# Publish it (path variable: /publish/{id})
st, body = req(op_admin, "POST", f"/citms/notice/publish/{notice_id}")
j = json.loads(body)
check("publish notice succeeds", j.get("code") == 0, body[:200])

# Verify reporter1 now has a NOTICE message
st, body = req(op_rep, "GET", "/citms/message/list?pageNum=1&pageSize=20")
j = json.loads(body)
rows = j.get("rows", [])
notice_msgs = [r for r in rows if r.get("msgType") == "NOTICE" and "P9-2" in (r.get("title") or "")]
check("reporter1 received NOTICE message after publish", len(notice_msgs) >= 1, f"found {len(notice_msgs)} NOTICE msgs, total={len(rows)}")

if notice_msgs:
    msg = notice_msgs[0]
    check("message title contains notice title", "P9-2" in (msg.get("title") or ""), msg.get("title", ""))
    check("message businessType=NOTICE", msg.get("businessType") == "NOTICE", str(msg.get("businessType")))
    test_msg_id = msg["msgId"]
else:
    test_msg_id = None

# --- 4. Mark read ---
print("\n[4] 标记已读 (reporter1)")
st, body = req(op_rep, "GET", "/citms/message/unreadCount")
unread_before_read = json.loads(body).get("data", {}).get("count", -1)
print(f"    → unread before mark-read: {unread_before_read}")

if test_msg_id:
    st, body = req(op_rep, "POST", "/citms/message/read", {"msgId": test_msg_id})
    j = json.loads(body)
    check("markRead returns code=0", j.get("code") == 0, body[:200])

    # Verify unread count decreased
    st, body = req(op_rep, "GET", "/citms/message/unreadCount")
    unread_after = json.loads(body).get("data", {}).get("count", -1)
    check("unread count decreased after markRead", unread_after < unread_before_read, f"before={unread_before_read} after={unread_after}")

    # Verify is_read flipped in list
    st, body = req(op_rep, "GET", "/citms/message/list?pageNum=1&pageSize=20")
    j = json.loads(body)
    rows = j.get("rows", [])
    marked = [r for r in rows if r.get("msgId") == test_msg_id]
    check("message is_read=1 in list", marked and marked[0].get("isRead") == 1, str(marked))

# --- 5. Mark all read ---
print("\n[5] 全部已读 (reporter1)")
st, body = req(op_rep, "POST", "/citms/message/readAll")
j = json.loads(body)
check("markAllRead returns code=0", j.get("code") == 0, body[:200])

st, body = req(op_rep, "GET", "/citms/message/unreadCount")
unread_final = json.loads(body).get("data", {}).get("count", -1)
check("unread=0 after markAllRead", unread_final == 0, f"got {unread_final}")

# --- 6. Permission check ---
print("\n[6] 权限验证")
# viewer1 should have citms:message:list (granted to all roles)
op_viewer = login("viewer1")
st, body = req(op_viewer, "GET", "/citms/message/list?pageNum=1&pageSize=5")
j = json.loads(body)
check("viewer1 message/list → 200", j.get("code") == 0, f"st={st} body={body[:100]}")

# viewer1 should also have citms:message:read
st, body = req(op_viewer, "GET", "/citms/message/unreadCount")
j = json.loads(body)
check("viewer1 unreadCount → 200", j.get("code") == 0, f"st={st} body={body[:100]}")

# --- Cleanup: delete the test notice ---
print("\n[Cleanup]")
st, body = req(op_admin, "POST", "/citms/notice/remove", {"ids": str(notice_id)})
j = json.loads(body)
check("cleanup: test notice deleted", j.get("code") == 0, body[:200])

# --- Summary ---
print(f"\n{'=' * 60}")
print(f"Result: {PASS} passed, {FAIL} failed")
print(f"{'=' * 60}")
sys.exit(1 if FAIL else 0)
