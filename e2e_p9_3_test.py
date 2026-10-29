#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""P9-3 附件收口 E2E Test"""
import os
import urllib.request, urllib.parse, http.cookiejar, json, sys

BASE = os.environ.get("CITMS_BASE", "http://127.0.0.1:8081")
PASSED, FAILED = 0, 0

def check(name, cond, detail=""):
    global PASSED, FAILED
    mark = "\u2713" if cond else "\u2717"
    if cond: PASSED += 1
    else: FAILED += 1
    print(f"  {mark} {name}" + (f"  {detail}" if detail and not cond else ""))

def parse_body(body):
    """Parse response body — may be JSON or HTML error page."""
    try:
        return json.loads(body)
    except Exception:
        text = body.decode(errors="replace")
        if "<!DOCTYPE" in text or "<html" in text:
            return {"code": 500, "msg": "HTML error page", "_html": True}
        return {"code": -1, "msg": text[:200]}

class Session:
    def __init__(self):
        self.cj = http.cookiejar.CookieJar()
        self.opener = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(self.cj))

    def login(self, username, password="admin123"):
        data = urllib.parse.urlencode({"username": username, "password": password, "rememberMe": "false"}).encode()
        req = urllib.request.Request(BASE + "/login", data=data, method="POST")
        req.add_header("Content-Type", "application/x-www-form-urlencoded")
        try:
            resp = self.opener.open(req)
            j = json.loads(resp.read())
            return j.get("code") == 0
        except Exception:
            return False

    def get(self, path):
        req = urllib.request.Request(BASE + path, method="GET")
        try:
            resp = self.opener.open(req)
            return resp.status, resp.read()
        except urllib.error.HTTPError as e:
            return e.code, e.read()
        except Exception as e:
            return 0, str(e).encode()

    def post_form(self, path, data):
        body = urllib.parse.urlencode(data).encode()
        req = urllib.request.Request(BASE + path, data=body, method="POST")
        req.add_header("Content-Type", "application/x-www-form-urlencoded")
        try:
            resp = self.opener.open(req)
            return resp.status, resp.read()
        except urllib.error.HTTPError as e:
            return e.code, e.read()
        except Exception as e:
            return 0, str(e).encode()

# ── 1. Unauthenticated access ──
print("\n[1] Unauthenticated access")
anon = Session()
st, body = anon.get("/citms/attachment/download/1")
check("unauth /download/{id} blocked", st != 200 or b"login" in body.lower(), f"status={st}")

st, body = anon.get("/citms/attachment/list")
check("unauth /list blocked", st != 200 or b"login" in body.lower(), f"status={st}")

# ── 2. Authenticated list ──
print("\n[2] Authenticated list (reporter1)")
s_rep = Session()
check("login reporter1", s_rep.login("reporter1"))

st, body = s_rep.get("/citms/attachment/list?pageNum=1&pageSize=10")
j = parse_body(body)
check("list returns code=0", j.get("code") == 0, body[:200].decode())
check("list has rows+total", "rows" in j and "total" in j)
print(f"    \u2192 reporter1 sees {len(j.get('rows', []))} attachments")

# ── 3. Upload validation ──
print("\n[3] Upload validation (admin_citms)")
s_adm = Session()
check("login admin_citms", s_adm.login("admin_citms"))

st, body = s_adm.post_form("/citms/attachment/add", {
    "businessType": "OTHER", "businessId": "99999",
    "fileName": "evil.html", "filePath": "/profile/upload/test/evil.html", "fileSize": "100"
})
j = parse_body(body)
check("reject .html upload", j.get("code") != 0, body[:200].decode())

st, body = s_adm.post_form("/citms/attachment/add", {
    "businessType": "OTHER", "businessId": "99999",
    "fileName": "virus.exe", "filePath": "/profile/upload/test/virus.exe", "fileSize": "100"
})
j = parse_body(body)
check("reject .exe upload", j.get("code") != 0, body[:200].decode())

st, body = s_adm.post_form("/citms/attachment/add", {
    "businessType": "OTHER", "businessId": "99999",
    "fileName": "big.pdf", "filePath": "/profile/upload/test/big.pdf", "fileSize": str(20 * 1024 * 1024)
})
j = parse_body(body)
check("reject >10MB file", j.get("code") != 0, body[:200].decode())

st, body = s_adm.post_form("/citms/attachment/add", {
    "businessType": "OTHER", "businessId": "99999",
    "fileName": "test_report.pdf", "filePath": "/profile/upload/test/test_report.pdf", "fileSize": "1024"
})
j = parse_body(body)
check("valid .pdf accepted", j.get("code") == 0, body[:200].decode())

# ── 4. Download + cross-dept ──
print("\n[4] Download verification")
st, body = s_adm.get("/citms/attachment/list?businessType=OTHER&fileName=test_report&pageNum=1&pageSize=5")
j = parse_body(body)
target = None
for r in j.get("rows", []):
    if r.get("fileName") == "test_report.pdf":
        target = r
        break
check("uploaded attachment found", target is not None, f"rows={len(j.get('rows', []))}")

if target:
    att_id = target["id"]
    st, body = s_adm.get(f"/citms/attachment/download/{att_id}")
    check("auth download not 401", st != 401, f"status={st}")

    st, body = s_rep.get(f"/citms/attachment/download/{att_id}")
    j2 = parse_body(body)
    is_denied = st != 200 or j2.get("code") != 0
    check("cross-dept download denied", is_denied, f"status={st}, body={body[:100].decode(errors='replace')}")

# ── 5. Permission isolation ──
print("\n[5] Permission isolation (viewer1)")
s_view = Session()
check("login viewer1", s_view.login("viewer1"))

st, body = s_view.get("/citms/attachment/list?pageNum=1&pageSize=10")
j = parse_body(body)
check("viewer1 can list", j.get("code") == 0, body[:200].decode())

st, body = s_view.post_form("/citms/attachment/add", {
    "businessType": "OTHER", "businessId": "99998",
    "fileName": "hacked.pdf", "filePath": "/profile/upload/test/hacked.pdf", "fileSize": "100"
})
j = parse_body(body)
check("viewer1 cannot add (no report perm)", j.get("code") != 0, body[:200].decode())

# ── 6. Delete ──
print("\n[6] Delete (admin_citms)")
if target:
    st, body = s_adm.post_form("/citms/attachment/remove", {"ids": str(target["id"])})
    j = parse_body(body)
    check("delete attachment", j.get("code") == 0, body[:200].decode())

    st, body = s_adm.get("/citms/attachment/list?businessType=OTHER&fileName=test_report&pageNum=1&pageSize=5")
    j = parse_body(body)
    remaining = [r for r in j.get("rows", []) if r.get("fileName") == "test_report.pdf"]
    check("deleted not in list", len(remaining) == 0, f"found {len(remaining)}")

print(f"\n{'='*60}")
print(f"P9-3 \u9644\u4ef6\u6536\u53e3 E2E Test")
print(f"{'='*60}")
print(f"\nResult: {PASSED} passed, {FAILED} failed")
sys.exit(1 if FAILED else 0)
