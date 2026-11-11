#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""P9-6 全量 E2E 回归：公告XSS + 类型CRUD + 消息链路 + 附件鉴权 + 回收站全链 + 字段核对

前置：后端须以 --no-captcha 启动（stop-all.sh && sleep 3 && start-all.sh --no-captcha）。
判成功 code=0（登录/业务 JSON），越权/未登录看 HTTP 401/403 或 code!=0。
"""
import os
import urllib.request, urllib.parse, http.cookiejar, json, sys, time

from e2e_seed import import_from_payload  # R2 P1-3（4-F）：土地/税务造数改走导入

BASE = os.environ.get("CITMS_BASE", "http://127.0.0.1:8081")
PASSED, FAILED = 0, 0

OK_MARK, BAD_MARK = "\u2713", "\u2717"

def check(name, cond, detail=""):
    global PASSED, FAILED
    if cond: PASSED += 1
    else: FAILED += 1
    mark = OK_MARK if cond else BAD_MARK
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
            return json.loads(resp.read()).get("code") == 0
        except Exception:
            return False

    def req(self, path, method="GET", form=None, binary=False):
        data = None
        headers = {}
        if form is not None:
            data = urllib.parse.urlencode(form).encode("utf-8")
            headers["Content-Type"] = "application/x-www-form-urlencoded"
        r = urllib.request.Request(BASE + path, data=data, method=method, headers=headers)
        try:
            resp = self.opener.open(r, timeout=30)
            body = resp.read()
            return resp.status, (body if binary else parse_body(body))
        except urllib.error.HTTPError as e:
            body = e.read()
            return e.code, (body if binary else parse_body(body))
        except Exception as e:
            return 0, (str(e).encode() if binary else {"code": -1, "msg": str(e)})

    def post_raw(self, path, body, content_type):
        """原始 body 的 POST（P11-3：用于 /common/upload 上传真实文件 fixture）"""
        r = urllib.request.Request(BASE + path, data=body, method="POST",
                                   headers={"Content-Type": content_type})
        try:
            resp = self.opener.open(r, timeout=60)
            return resp.status, parse_body(resp.read())
        except urllib.error.HTTPError as e:
            return e.code, parse_body(e.read())
        except Exception as e:
            return 0, {"code": -1, "msg": str(e)}

    def get(self, path, binary=False):
        return self.req(path, "GET", binary=binary)

    def post(self, path, form=None):
        return self.req(path, "POST", form)

    def put(self, path):
        return self.req(path, "PUT")

    def delete(self, path):
        return self.req(path, "DELETE")

def unread(j):
    d = j.get("data")
    if isinstance(d, dict):
        return d.get("count")
    return d if isinstance(d, int) else None

def find_row(rows, key, value):
    for r in rows:
        if r.get(key) == value:
            return r
    return None


# ---------- 残留清理 ----------
# citms_tax_data 的唯一键 uk_tax_triple = (tax_id_number, tax_period, tax_type)
# **不含 is_deleted**，而业务删除是逻辑删除 → 本用例上一轮造的固定三元组
# (91110108MA01A99999, 2026-09, VAT) 即使被删仍永久占位 → 下一轮造数必然
# Duplicate entry → tax=None → 后续 row["id"] 抛 TypeError，整个用例崩。
# 这是**用例造数不幂等**（唯一键跨软删保持唯一是刻意设计，回收站靠翻转
# is_deleted 恢复，见 RecycleServiceImpl:102），故按固定键物理清理残留。
def purge_e2e_tax_rows():
    try:
        import subprocess
        subprocess.run(["docker", "exec", "citms-mysql", "mysql", "-uroot", "-ppassword",
                        "-D", "ry", "-e",
                        "DELETE FROM citms_tax_data WHERE tax_id_number='91110108MA01A99999' "
                        "AND tax_period='2026-09' AND tax_type='VAT'"],
                       capture_output=True, text=True, timeout=60)
    except Exception as e:
        print(f"  ⚠️ 残留清理失败: {e}")


def purge_e2e_land_rows():
    """物理清理本用例造的 land 行。

    两个叠加原因导致 land 造数不幂等：
    ① uk_land_no(plot_number) 不含 is_deleted，而业务删除是逻辑删除；
    ② 回收站 purge（RecycleServiceImpl:135-143）只硬删「回收站快照行」，
       **不删业务行** —— 故本用例跑完后 land 业务行仍以 is_deleted=0 存活，
       plot_number 永久占位，下一轮必然撞唯一键。
    另：原用例 plot_number 只取到分钟（TS[:4]=HHMM），同一分钟内重跑必撞。
    清理条件按 plot_name 前缀（本用例专属），不触碰任何业务/演示数据。
    """
    try:
        import subprocess
        # ⚠️ 必须显式指定 --default-character-set=utf8mb4：docker exec 的 mysql
        # 客户端默认连接字符集是 latin1，用中文 LIKE 会**静默匹配 0 行**
        # （实测：latin1 命中 0 行 vs utf8mb4 命中 6 行），清理会悄悄失效。
        subprocess.run(["docker", "exec", "citms-mysql", "mysql", "-uroot", "-ppassword",
                        "--default-character-set=utf8mb4", "-D", "ry", "-e",
                        "DELETE FROM citms_land_transfer WHERE plot_name LIKE 'P9回归地块%'"],
                       capture_output=True, text=True, timeout=60)
    except Exception as e:
        print(f"  ⚠️ land 残留清理失败: {e}")


purge_e2e_tax_rows()
purge_e2e_land_rows()

print("=" * 60)
print("P9-6 全量 E2E 回归（公告/消息/附件/回收站）")
print("=" * 60)

s_adm = Session(); check("login admin_citms", s_adm.login("admin_citms"))
s_rep = Session(); check("login reporter1", s_rep.login("reporter1"))
s_lde = Session(); check("login leader1", s_lde.login("leader1"))
s_vwr = Session(); check("login viewer1", s_vwr.login("viewer1"))
anon = Session()

# ─────────────────────────── 1. 公告 XSS（验收判据①） ───────────────────────────
print("\n[1] 公告 XSS（script + img onerror 不 execute）")
st, j = s_adm.post("/citms/notice/add", {
    "title": "P9XSS公告<script>alert(1)</script>",
    "noticeType": "NOTICE",
    "content": "<p>正常段落</p><script>window.__p9xss=1</script>"
               "<img src=x onerror=\"window.__p9xss2=1\">",
    "remindMethod": "SYSTEM"
})
check("notice add code=0", j.get("code") == 0, str(j)[:200])

st, j = s_adm.get("/citms/notice/list?title=P9XSS&pageSize=5")
row = find_row(j.get("rows", []), "title", "P9XSS公告<script>alert(1)</script>") or \
      find_row(j.get("rows", []), "title", "P9XSS公告")
nid = row.get("id") if row else None
check("xss notice found in list", nid is not None, f"rows={len(j.get('rows', []))}")

if nid:
    st, j = s_adm.get(f"/citms/notice/{nid}")
    content = (j.get("data") or {}).get("content") or ""
    check("script tag stripped from saved content", "<script" not in content.lower(), content[:200])
    check("img onerror stripped from saved content", "onerror" not in content.lower(), content[:200])
    check("safe <p> preserved", "<p>正常段落</p>" in content, content[:200])

# 类型 CRUD
print("\n[2] 公告类型 CRUD")
st, j = s_adm.get("/citms/notice/type/list")
types_before = j.get("data", [])
check("type/list code=0 with >=4 items", j.get("code") == 0 and len(types_before) >= 4, f"n={len(types_before)}")

st, j = s_adm.post("/citms/notice/type/add", {"dictLabel": "P9回归类型", "dictValue": "P9REGRESS", "dictSort": "98", "isDefault": "N"})
check("type/add code=0", j.get("code") == 0, str(j)[:200])

st, j = s_adm.get("/citms/notice/type/list")
t = find_row(j.get("data", []), "dictValue", "P9REGRESS")
check("new type visible in list", t is not None)
if t:
    st, j = s_adm.post("/citms/notice/type/edit", {"dictCode": t["dictCode"], "dictLabel": "P9回归类型改", "dictValue": "P9REGRESS", "dictSort": "98", "isDefault": "N"})
    check("type/edit code=0", j.get("code") == 0, str(j)[:200])
    st, j = s_adm.get("/citms/notice/type/list")
    t2 = find_row(j.get("data", []), "dictValue", "P9REGRESS")
    check("edit reflected (label changed)", t2 is not None and t2.get("dictLabel") == "P9回归类型改", str(t2)[:150])
    st, j = s_adm.post("/citms/notice/type/remove", {"dictCode": t["dictCode"]})
    check("type/remove code=0", j.get("code") == 0, str(j)[:200])
    st, j = s_adm.get("/citms/notice/type/list")
    check("removed type gone", find_row(j.get("data", []), "dictValue", "P9REGRESS") is None)
    # 字段核对（门禁：抽接口字段 vs 表字段）
    keys = set(t.keys()) if t else set()
    for f in ("dictCode", "dictLabel", "dictValue", "dictSort", "isDefault"):
        check(f"type field {f} present", f in keys, str(keys))

# ─────────────────────────── 3. 消息链路（发布→unreadCount→read） ───────────────────────────
print("\n[3] 消息链路 publish → unreadCount → read")
st, j = s_rep.get("/citms/message/unreadCount")
u_before = unread(j)
check("rep unreadCount code=0", j.get("code") == 0 and isinstance(u_before, int), str(j)[:150])

if nid:
    st, j = s_adm.post(f"/citms/notice/publish/{nid}")
    check("publish code=0", j.get("code") == 0, str(j)[:200])
    time.sleep(1)
    st, j = s_rep.get("/citms/message/unreadCount")
    u_after = unread(j)
    check("rep unreadCount +1 after publish", isinstance(u_after, int) and u_after == u_before + 1, f"before={u_before} after={u_after}")

    st, j = s_rep.get("/citms/message/list?pageNum=1&pageSize=10")
    rows = j.get("rows", [])
    mrow = find_row(rows, "title", f"新公告：P9XSS公告") or \
           max(rows, key=lambda r: (r.get("createTime") or "")) if rows else None
    msg_id = mrow.get("msgId") if mrow else None
    check("message row with 新公告 title exists", msg_id is not None, f"rows={len(rows)}")
    if msg_id:
        st, j = s_rep.post("/citms/message/read", {"msgId": msg_id})
        check("mark read code=0", j.get("code") == 0, str(j)[:200])
        st, j = s_rep.get("/citms/message/unreadCount")
        u_read = unread(j)
        check("unreadCount -1 after read", isinstance(u_read, int) and u_read == u_after - 1, f"after={u_after} now={u_read}")
        # 字段核对
        for f in ("id", "msgId", "msgType", "title", "content", "businessId", "businessType"):
            check(f"message field {f} present", f in (mrow.keys() if mrow else set()), str(mrow.keys()) if mrow else "no row")

# ─────────────────────────── 4. 附件鉴权 + 上传校验（验收判据②） ───────────────────────────
print("\n[4] 附件鉴权 + 上传校验")
st, body = anon.get("/citms/attachment/download/1", binary=True)
low = body.lower() if isinstance(body, bytes) else str(body).lower().encode()
check("unauth download blocked (401/403/login)", st in (401, 403) or b"login" in low, f"status={st}")
st, jx = anon.get("/citms/attachment/list")
check("unauth list blocked", st in (401, 403) or jx.get("code") not in (0, None), f"status={st}")

st, j = s_adm.post("/citms/attachment/add", {"businessType": "OTHER", "businessId": "999901", "fileName": "evil.html", "filePath": "/profile/upload/p9/evil.html", "fileSize": "100"})
check("reject .html upload", j.get("code") != 0, str(j)[:150])
st, j = s_adm.post("/citms/attachment/add", {"businessType": "OTHER", "businessId": "999901", "fileName": "virus.exe", "filePath": "/profile/upload/p9/virus.exe", "fileSize": "100"})
check("reject .exe upload", j.get("code") != 0, str(j)[:150])
st, j = s_adm.post("/citms/attachment/add", {"businessType": "OTHER", "businessId": "999901", "fileName": "big.pdf", "filePath": "/profile/upload/p9/big.pdf", "fileSize": str(20 * 1024 * 1024)})
check("reject >10MB upload", j.get("code") != 0, str(j)[:150])
# P11-3 契约变更（P2-6/P2-7）：附件登记现在会「由 filePath 反推磁盘真实文件」校验大小并做
# 魔数嗅探，因此这里必须先真上传一个**真 PDF**，再用返回的 /profile 路径登记；
# 旧的 /profile/upload/p9/p9_report.pdf 是磁盘上不存在的假路径（旧实现只看前端 fileSize，
# 正是本次要堵的洞）。
PDF_BYTES = (b"%PDF-1.4\n1 0 obj<</Type/Catalog/Pages 2 0 R>>endobj\n"
             b"2 0 obj<</Type/Pages/Kids[3 0 R]/Count 1>>endobj\n"
             b"3 0 obj<</Type/Page/Parent 2 0 R/MediaBox[0 0 200 200]>>endobj\n"
             b"trailer<</Root 1 0 R>>\n%%EOF\n")
_bd = "----p9pdf"
_body = b"\r\n".join([
    ("--" + _bd).encode(),
    b'Content-Disposition: form-data; name="file"; filename="p9_report.pdf"',
    b"Content-Type: application/pdf", b"", PDF_BYTES, b""]) + ("--" + _bd + "--\r\n").encode()
st, up = s_adm.post_raw("/common/upload", _body, "multipart/form-data; boundary=%s" % _bd)
_real_path = (up or {}).get("fileName") or ""
check("真实 PDF 上传落盘（P11-3 前置）", bool(_real_path), f"path={_real_path[:60]}")
st, j = s_adm.post("/citms/attachment/add", {"businessType": "OTHER", "businessId": "999901", "fileName": "p9_report.pdf", "filePath": _real_path, "fileSize": "1024"})
check("valid .pdf accepted code=0", j.get("code") == 0, str(j)[:200])
# 注：伪扩展名（PNG 内容 + .pdf 名）的负向断言集中在 e2e_p11_3_security.py 的 S2 用例，此处不重复。

st, j = s_adm.get("/citms/attachment/list?businessType=OTHER&fileName=p9_report&pageNum=1&pageSize=5")
att = find_row(j.get("rows", []), "fileName", "p9_report.pdf")
check("uploaded attachment found", att is not None, f"rows={len(j.get('rows', []))}")
if att:
    st, body = s_adm.get(f"/citms/attachment/download/{att['id']}", binary=True)
    check("owner download not 401/403", st not in (401, 403), f"status={st}")
    st, body = s_rep.get(f"/citms/attachment/download/{att['id']}", binary=True)
    low = body.lower() if isinstance(body, bytes) else str(body).lower().encode()
    is_denied = st in (401, 403) or b"login" in low or b"<html" in low
    check("cross-dept download denied (no file bytes leak)", is_denied, f"status={st}, body={body[:100] if isinstance(body, bytes) else ''}")
    for f in ("id", "attachmentId", "businessType", "businessId", "fileName", "filePath", "fileSize"):
        check(f"attachment field {f} present", f in att.keys(), str(att.keys()))
    st, j = s_adm.post("/citms/attachment/remove", {"ids": str(att["id"])})
    check("attachment remove code=0", j.get("code") == 0, str(j)[:150])

# ─────────────────────────── 5. 回收站全链（验收判据③） ───────────────────────────
print("\n[5] 回收站 delete→snapshot→restore→purge")
TS = time.strftime("%H%M%S")

def add_and_find(prefix, form):
    key, val = form.pop("_findkey", None), form.pop("_findval", None)
    if prefix in ("/citms/tax", "/citms/land"):
        # R2 P1-3（4-F）：土地/税务的手填新增已关闭（裁决 A-03）→ 造数改走导入；
        # 本用例验的是回收站链路，与写入口无关，断言保持原样。
        mod = prefix.rsplit("/", 1)[-1]
        code, msg = import_from_payload(s_adm.opener, mod, form)
        check(f"{prefix} import code=0", code == 0, str(msg)[:200])
    else:
        st, j = s_adm.post(prefix + "/add", form)
        check(f"{prefix} add code=0", j.get("code") == 0, str(j)[:200])
    st, j = s_adm.get(prefix + "/list?pageNum=1&pageSize=20")
    return find_row(j.get("rows", []), key, val)

inv = add_and_find("/citms/invest", {
    "projectName": f"P9回归项目{TS}", "companyName": "P9回归公司", "industryType": "MANUFACTURING",
    "investmentAmount": "1000", "projectAddress": "P9回归街道", "financePerson": "P9财务",
    "financePhone": "13900000099", "generalContractorPerson": "P9总包", "generalContractorProgress": "未开工",
    "_findkey": "projectName", "_findval": f"P9回归项目{TS}"})
tax = add_and_find("/citms/tax", {
    "enterpriseName": f"P9回归企业{TS}", "taxIdNumber": "91110108MA01A99999",
    "taxPeriod": "2026-09", "taxType": "VAT",
    "taxAmount": "88.88", "taxYear": "2026", "taxMonth": "9",
    "_findkey": "enterpriseName", "_findval": f"P9回归企业{TS}"})
land = add_and_find("/citms/land", {
    "plotName": f"P9回归地块{TS}", "plotNumber": f"TD{time.strftime('%Y%m%d%H%M%S')}{os.getpid() % 1000:03d}",
    "landNature": "INDUSTRIAL", "supplyMethod": "LISTING",
    "landLocation": "P9回归路", "landArea": "10.5", "transferee": "P9回归受让方",
    "transactionPrice": "100", "paidAmount": "100", "transferStatus": "COMPLETED",
    "paymentStatus": "PAID", "_findkey": "plotName", "_findval": f"P9回归地块{TS}"})
check("3 test rows created", all(x is not None for x in (inv, tax, land)),
      f"inv={bool(inv)} tax={bool(tax)} land={bool(land)}")

# 审核记录基线（D-25：restore 不得 touch audit records）
st, j = s_adm.get("/citms/audit/list?pageNum=1&pageSize=500")
audit_before = len(j.get("rows", []))
check("audit baseline fetched", isinstance(audit_before, int), f"n={audit_before}")

bins = {}
for name, prefix, row in (("invest", "/citms/invest", inv), ("tax", "/citms/tax", tax), ("land", "/citms/land", land)):
    if row is None:
        # 造数失败（残留/唯一键冲突等）时不可继续 —— 跳过本项，
        # 避免 row["id"] 抛 TypeError 让整个用例崩在无意义的栈上。
        check(f"{name} remove code=0", False, f"{name} 行未创建（造数失败），跳过删除")
        bins[name] = None
        continue
    st, j = s_adm.post(prefix + "/remove", {"ids": str(row["id"])})
    check(f"{name} remove code=0", j.get("code") == 0, str(j)[:200])

st, j = s_adm.get("/citms/recycle/list?pageNum=1&pageSize=50&restoreStatus=RESTORABLE")
for name, row in (("invest", inv), ("tax", tax), ("land", land)):
    if row is None:
        bins[name] = None
        continue
    b = find_row(j.get("rows", []), "businessId", row["id"])
    bins[name] = b
    check(f"{name} snapshot visible in recycle bin", b is not None and b.get("restoreStatus") == "RESTORABLE",
          f"rows={len(j.get('rows', []))}")
check("recycle field restoreStatus present", any("restoreStatus" in (b or {}) for b in bins.values()))

# detail: JSON 快照字段与原行一致
if bins.get("tax"):
    st, j = s_adm.get(f"/citms/recycle/{bins['tax']['recycleId']}")
    snap = j.get("data") or {}
    ok_json = False
    try:
        orig = json.loads(snap.get("originalData") or "{}")
        ok_json = orig.get("enterpriseName") == tax["enterpriseName"] and float(orig.get("taxAmount") or 0) == 88.88
    except Exception as e:
        ok_json = False
    check("snapshot JSON parseable & fields match original row", ok_json, str(snap)[:200])
    for f in ("id", "recycleId", "businessId", "businessType", "originalData", "deleteBy", "restoreStatus"):
        check(f"recycle field {f} present", f in snap.keys(), str(snap.keys()))

# restore all three
for name, b in bins.items():
    if b:
        st, j = s_adm.put(f"/citms/recycle/restore/{b['recycleId']}")
        check(f"{name} restore code=0", j.get("code") == 0, str(j)[:200])

st, j = s_adm.get("/citms/recycle/list?pageNum=1&pageSize=200")
for name, b in bins.items():
    if b:
        b2 = find_row(j.get("rows", []), "recycleId", b["recycleId"])
        check(f"{name} bin status -> RESTORED", b2 is not None and b2.get("restoreStatus") == "RESTORED", str(b2)[:150])

st, j = s_adm.get("/citms/invest/list?pageNum=1&pageSize=20")
check("invest row back after restore", find_row(j.get("rows", []), "projectName", f"P9回归项目{TS}") is not None)
st, j = s_adm.get("/citms/tax/list?pageNum=1&pageSize=20")
check("tax row back after restore", find_row(j.get("rows", []), "enterpriseName", f"P9回归企业{TS}") is not None)
st, j = s_adm.get("/citms/land/list?pageNum=1&pageSize=20")
check("land row back after restore", find_row(j.get("rows", []), "plotName", f"P9回归地块{TS}") is not None)

# D-25: audit records untouched by delete+restore
st, j = s_adm.get("/citms/audit/list?pageNum=1&pageSize=500")
audit_after = len(j.get("rows", []))
check("audit record count unchanged (D-25)", audit_after == audit_before, f"before={audit_before} after={audit_after}")

# purge
for name, b in bins.items():
    if b:
        st, j = s_adm.delete(f"/citms/recycle/purge/{b['recycleId']}")
        check(f"{name} purge code=0", j.get("code") == 0, str(j)[:200])
st, j = s_adm.get("/citms/recycle/list?pageNum=1&pageSize=50")
leftover = [r for r in j.get("rows", []) if r.get("businessType") in ("INVESTMENT", "TAX", "LAND")
            and r.get("businessId") in {row["id"] for row in (inv, tax, land) if row}]
check("purged rows gone from recycle list", len(leftover) == 0, f"left={len(leftover)}")

# 权限：viewer1 no recycle access
st, j = s_vwr.get("/citms/recycle/list?pageNum=1&pageSize=10")
check("viewer1 recycle list denied", j.get("code") not in (0, None) or st in (401, 403), f"status={st} code={j.get('code')}")

# 收尾物理清理税务/土地行：uk_tax_triple / uk_land_no 均不含 is_deleted，
# 且回收站 purge 只删快照不删业务行 → 逻辑删除的行仍永久占位，
# 下一轮造数必然撞唯一键 → 用例必须可重复执行。
purge_e2e_tax_rows()
purge_e2e_land_rows()

# ─────────────────────────── summary ───────────────────────────
print(f"\n{'=' * 60}")
print(f"P9-6 全量 E2E 回归  Result: {PASSED} passed, {FAILED} failed")
print(f"{'=' * 60}")
sys.exit(1 if FAILED else 0)
