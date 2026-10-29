#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""P9-4 回收站 E2E Test: delete→snapshot→restore→purge"""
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

    def put(self, path):
        req = urllib.request.Request(BASE + path, method="PUT")
        try:
            resp = self.opener.open(req)
            return resp.status, resp.read()
        except urllib.error.HTTPError as e:
            return e.code, e.read()
        except Exception as e:
            return 0, str(e).encode()

    def delete(self, path):
        req = urllib.request.Request(BASE + path, method="DELETE")
        try:
            resp = self.opener.open(req)
            return resp.status, resp.read()
        except urllib.error.HTTPError as e:
            return e.code, e.read()
        except Exception as e:
            return 0, str(e).encode()

# ── 1. Unauthenticated access blocked ──
print("\n[1] Unauthenticated access")
anon = Session()
st, body = anon.get("/citms/recycle/list")
check("unauth /recycle/list blocked", st != 200 or b"login" in body.lower(), f"status={st}")

# ── 2. Admin login + create test record ──
print("\n[2] Admin setup")
s_adm = Session()
check("login admin", s_adm.login("admin"))

# Create an invest project to delete (all NOT NULL fields must be provided)
import time
test_code = f"TEST-P94-{int(time.time()) % 100000}"
st, body = s_adm.post_form("/citms/invest/add", {
    "projectName": "P9-4回收站测试项目",
    "projectCode": test_code,
    "companyName": "测试公司",
    "investmentAmount": "500",
    "projectAddress": "测试街道1号",
    "financePerson": "张三",
    "financePhone": "13800000001",
    "generalContractorPerson": "李四",
    "generalContractorProgress": "施工中",
    "projectStatus": "IN_PROGRESS"
})
j = parse_body(body)
check("create invest project", j.get("code") == 0, body[:200].decode())

# Get the list to find the created record's ID
st, body = s_adm.get(f"/citms/invest/list?pageNum=1&pageSize=5&projectCode={test_code}")
j = parse_body(body)
rows = j.get("rows", [])
check("find created project in list", len(rows) > 0, f"rows={len(rows)}")
test_id = rows[0]["id"] if rows else None
check("got project id", test_id is not None, f"id={test_id}")

# ── 3. Delete → snapshot visible in recycle bin ──
print("\n[3] Delete → snapshot")
if test_id:
    st, body = s_adm.post_form("/citms/invest/remove", {"ids": str(test_id)})
    j = parse_body(body)
    check("delete project succeeds", j.get("code") == 0, body[:200].decode())

    # Check recycle bin list
    st, body = s_adm.get("/citms/recycle/list?pageNum=1&pageSize=10&businessType=INVESTMENT")
    j = parse_body(body)
    check("recycle list code=0", j.get("code") == 0, body[:200].decode())
    rows = j.get("rows", [])
    check("snapshot visible in recycle bin", len(rows) > 0, f"total={j.get('total')}")

    # Find our snapshot
    target = None
    for r in rows:
        if r.get("businessId") == test_id and r.get("businessType") == "INVESTMENT":
            target = r
            break
    check("found specific snapshot", target is not None, f"rows={len(rows)}")

    if target:
        recycle_id = target["recycleId"]
        check("restore_status=RESTORABLE", target.get("restoreStatus") == "RESTORABLE")

        # Detail endpoint
        st, body = s_adm.get(f"/citms/recycle/{recycle_id}")
        j = parse_body(body)
        check("detail code=0", j.get("code") == 0, body[:200].decode())
        detail_data = j.get("data", {})
        check("detail has originalData", bool(detail_data.get("originalData")), "no snapshot JSON")
        snapshot = json.loads(detail_data.get("originalData", "{}"))
        check("snapshot has projectName", snapshot.get("projectName") == "P9-4回收站测试项目", f"got={snapshot.get('projectName')}")

        # ── 4. Restore ──
        print("\n[4] Restore")
        st, body = s_adm.put(f"/citms/recycle/restore/{recycle_id}")
        j = parse_body(body)
        check("restore code=0", j.get("code") == 0, body[:200].decode())

        # Verify status changed
        st, body = s_adm.get(f"/citms/recycle/{recycle_id}")
        j = parse_body(body)
        d = j.get("data", {})
        check("status now RESTORED", d.get("restoreStatus") == "RESTORED", f"got={d.get('restoreStatus')}")

        # Verify business row exists again (new ID due to auto-increment)
        st, body = s_adm.get(f"/citms/invest/list?pageNum=1&pageSize=5&projectCode={test_code}")
        j = parse_body(body)
        rows = j.get("rows", [])
        check("restored project visible in list", len(rows) > 0, f"rows={len(rows)}")
        if rows:
            restored = rows[0]
            check("restored projectName matches", restored.get("projectName") == "P9-4回收站测试项目")

        # ── 5. Purge ──
        print("\n[5] Purge")
        st, body = s_adm.delete(f"/citms/recycle/purge/{recycle_id}")
        j = parse_body(body)
        check("purge code=0", j.get("code") == 0, body[:200].decode())

        # Verify gone from recycle bin
        st, body = s_adm.get(f"/citms/recycle/{recycle_id}")
        j = parse_body(body)
        check("purged record no longer found", j.get("code") != 0 or not j.get("data"), f"code={j.get('code')}")
    else:
        print("  SKIP: no snapshot found, skipping restore/purge tests")

# ── 6. Permission isolation ──
print("\n[6] Permission isolation")
s_viewer = Session()
check("login viewer1", s_viewer.login("viewer1"))
st, body = s_viewer.get("/citms/recycle/list")
check("viewer1 cannot access recycle list", st != 200 or b"login" in body.lower() or b"permission" in body.lower() or parse_body(body).get("code") != 0, f"status={st} body={body[:100].decode()}")

# ── Summary ──
print(f"\n{'='*40}\nRESULT: {PASSED} passed, {FAILED} failed\n{'='*40}")
sys.exit(1 if FAILED > 0 else 0)
