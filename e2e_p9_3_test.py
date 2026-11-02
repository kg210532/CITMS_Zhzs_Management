#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""P9-3 附件收口 E2E Test

【R2-fix 批次 0 / D-1 适配】
P11-3 收紧了附件登记契约（AttachmentServiceImpl.validateAttachment）：
  ① 由 filePath 反推磁盘真实文件取 length()，不再信前端回传的 fileSize；
  ② 读文件头魔数判定真实类型族，与扩展名不匹配即拒；
  ③ 路径须落在 upload 目录下且文件真实存在。
因此「登记一个磁盘上不存在的假路径」已被正确拒绝 —— 旧用例
（filePath=/profile/upload/test/test_report.pdf）必然红。

本文件照抄 e2e_p9_test.py 在 P11-3 中已验证的做法：
  先经 /common/upload 真上传一个真 PDF → 拿到真实落盘路径 → 再登记该路径。
生产代码零改动；本项属「用例红 ≠ 功能坏」的用例适配。

断言分组：
  [1] 未登录访问被拦
  [2] 已登录可列表
  [3] 登记校验：扩展名白名单 / 超限 / 假路径被拒 / 真 PDF 登记成功
  [4] 下载验证：本人可下 / 跨部门被拒
  [5] 权限隔离：viewer1 可列表不可登记
  [6] 删除
"""
import os
import urllib.request, urllib.parse, http.cookiejar, json, sys

BASE = os.environ.get("CITMS_BASE", "http://127.0.0.1:8081")
PASSED, FAILED = 0, 0
PID = os.getpid()

# 每次运行用唯一文件名，避免历史残留（citms_attachment 里已有 is_deleted=1 的
# test_report.pdf / p9_report.pdf）在按 fileName 模糊匹配的列表查询中误命中，
# 导致「删除后不在列表」断言被旧行干扰。
FILE_NAME = "p93_report_%d.pdf" % PID
BIZ_TYPE = "OTHER"
# business_id 是 bigint NOT NULL；999903 为本用例专属段位，避开既有 99999/999901
BIZ_ID = "999903"

# 最小合法 PDF（%PDF- 魔数 + 完整对象结构），供 /common/upload 真上传
PDF_BYTES = (b"%PDF-1.4\n1 0 obj<</Type/Catalog/Pages 2 0 R>>endobj\n"
             b"2 0 obj<</Type/Pages/Kids[3 0 R]/Count 1>>endobj\n"
             b"3 0 obj<</Type/Page/Parent 2 0 R/MediaBox[0 0 200 200]>>endobj\n"
             b"trailer<</Root 1 0 R>>\n%%EOF\n")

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

    def post_raw(self, path, body, content_type):
        """原始 body 的 POST —— 用于 /common/upload multipart 上传真实文件 fixture。"""
        req = urllib.request.Request(BASE + path, data=body, method="POST")
        req.add_header("Content-Type", content_type)
        try:
            resp = self.opener.open(req, timeout=60)
            return resp.status, parse_body(resp.read())
        except urllib.error.HTTPError as e:
            return e.code, parse_body(e.read())
        except Exception as e:
            return 0, {"code": -1, "msg": str(e)}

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
    "businessType": BIZ_TYPE, "businessId": BIZ_ID,
    "fileName": "evil.html", "filePath": "/profile/upload/test/evil.html", "fileSize": "100"
})
j = parse_body(body)
check("reject .html upload", j.get("code") != 0, body[:200].decode())

st, body = s_adm.post_form("/citms/attachment/add", {
    "businessType": BIZ_TYPE, "businessId": BIZ_ID,
    "fileName": "virus.exe", "filePath": "/profile/upload/test/virus.exe", "fileSize": "100"
})
j = parse_body(body)
check("reject .exe upload", j.get("code") != 0, body[:200].decode())

# 假路径（P11-3 新契约：文件必须真实存在）——反向断言，验证加固确实生效
st, body = s_adm.post_form("/citms/attachment/add", {
    "businessType": BIZ_TYPE, "businessId": BIZ_ID,
    "fileName": FILE_NAME, "filePath": "/profile/upload/test/%s" % FILE_NAME,
    "fileSize": "1024"
})
j = parse_body(body)
check("reject fake path (file not on disk)", j.get("code") != 0, body[:200].decode())

# 真 PDF：先经 /common/upload 落盘，再登记返回的真实路径（P11-3 契约）
_bd = "----p93pdf%d" % PID
_body = b"\r\n".join([
    ("--" + _bd).encode(),
    ('Content-Disposition: form-data; name="file"; filename="%s"' % FILE_NAME).encode(),
    b"Content-Type: application/pdf", b"", PDF_BYTES, b""]) + ("--" + _bd + "--\r\n").encode()
st, up = s_adm.post_raw("/common/upload", _body, "multipart/form-data; boundary=%s" % _bd)
_real_path = (up or {}).get("fileName") or ""
check("real PDF uploaded to disk", bool(_real_path), f"path={_real_path[:60]}")

st, body = s_adm.post_form("/citms/attachment/add", {
    "businessType": BIZ_TYPE, "businessId": BIZ_ID,
    "fileName": FILE_NAME, "filePath": _real_path, "fileSize": str(len(PDF_BYTES))
})
j = parse_body(body)
check("valid .pdf accepted", j.get("code") == 0, body[:200].decode())

# >10MB：真实落盘一个 >10MB 的 PDF，验证服务端按真实字节数拒绝
_big_path = _real_path.replace(".pdf", "_big.pdf")
_big_local = os.path.expanduser("~/ruoyi/uploadPath" + _big_path.replace("/profile", ""))
try:
    os.makedirs(os.path.dirname(_big_local), exist_ok=True)
    with open(_big_local, "wb") as f:
        f.write(PDF_BYTES)
        f.write(b"\n%" + b"0" * (11 * 1024 * 1024))
    st, body = s_adm.post_form("/citms/attachment/add", {
        "businessType": BIZ_TYPE, "businessId": BIZ_ID,
        "fileName": FILE_NAME.replace(".pdf", "_big.pdf"),
        "filePath": _big_path, "fileSize": str(11 * 1024 * 1024)
    })
    j = parse_body(body)
    check("reject >10MB real file", j.get("code") != 0, body[:200].decode())
finally:
    if os.path.isfile(_big_local):
        os.remove(_big_local)

# ── 4. Download + cross-dept ──
print("\n[4] Download verification")
st, body = s_adm.get("/citms/attachment/list?businessType=%s&businessId=%s&fileName=%s&pageNum=1&pageSize=10"
                     % (BIZ_TYPE, BIZ_ID, FILE_NAME))
j = parse_body(body)
target = None
for r in j.get("rows", []):
    if r.get("fileName") == FILE_NAME:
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
    "businessType": BIZ_TYPE, "businessId": BIZ_ID,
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

    st, body = s_adm.get("/citms/attachment/list?businessType=%s&businessId=%s&fileName=%s&pageNum=1&pageSize=10"
                          % (BIZ_TYPE, BIZ_ID, FILE_NAME))
    j = parse_body(body)
    remaining = [r for r in j.get("rows", []) if r.get("fileName") == FILE_NAME]
    check("deleted not in list", len(remaining) == 0, f"found {len(remaining)}")

# ── 7. 清理本用例产生的残留（保证幂等：可重复执行、不累积脏数据） ──
# ① 磁盘物理文件：/common/upload 落盘的文件在附件逻辑删除后仍留在磁盘
# ② DB 逻辑删除行：只清本用例专属 business_id=999903 + 文件名前缀 p93_，不碰其他数据
print("\n[7] Cleanup")
try:
    _local = os.path.expanduser("~/ruoyi/uploadPath" + _real_path.replace("/profile", ""))
    if _real_path and os.path.isfile(_local):
        os.remove(_local)
        print(f"    \u2192 removed disk file {_local}")
except Exception as e:
    print(f"    \u2192 disk cleanup skipped: {e}")
try:
    import subprocess
    # ⚠️ 显式指定 --default-character-set=utf8mb4：docker exec 的 mysql 客户端
    # 默认连接字符集是 latin1，用中文条件会**静默匹配 0 行**，清理悄悄失效。
    subprocess.run(["docker", "exec", "citms-mysql", "mysql", "-uroot", "-ppassword",
                    "--default-character-set=utf8mb4", "-D", "ry", "-e",
                    "DELETE FROM citms_attachment WHERE business_id=999903 "
                    "AND file_name LIKE 'p93_%%'"], capture_output=True, text=True, timeout=60)
    print("    \u2192 purged DB rows for business_id=999903")
except Exception as e:
    print(f"    \u2192 DB cleanup skipped: {e}")

print(f"\n{'='*60}")
print(f"P9-3 \u9644\u4ef6\u6536\u53e3 E2E Test")
print(f"{'='*60}")
print(f"\nResult: {PASSED} passed, {FAILED} failed")
sys.exit(1 if FAILED else 0)
