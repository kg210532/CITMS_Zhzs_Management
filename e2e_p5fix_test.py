#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""P5-修复 ① R-11/R-12 + ② version 乐观锁 专项验证（仅标准库）

覆盖断言：
  [A] R-12 附件权限泛化（citms:attachment:list / citms:attachment:report）
      A1 7 个角色均可访问 /citms/attachment/list（list 权限已授全角色）
      A2 只读角色 viewer1 新增附件被拒（无 citms:attachment:report）
      A3 reporter1 新增附件成功
  [B] R-11 鉴权下载（D-5=B：/citms/attachment/download/{id}）
      B1 上传→登记→本部门下载成功，字节数与上传一致（真二进制回传）
      B2 跨部门下载被拒（视图角色 viewer1 dept=201 取 reporter1 dept=2031 的附件）
      B3 全量权限角色 admin_citms 下载成功
      B4 不存在的附件 id 被拒
  [C] ② version 乐观锁铺齐 4 个业务表（建设/土地/税务/公告）
      C1 列表返回含 version 字段（resultMap + selectVo 已接线）
      C2 连续两次编辑均成功（WHERE version 未误拦正常写入）
      C3 每次编辑后 version 严格 +1（证明 version = version + 1 生效）

前置：后端以 --shiro.user.captchaEnabled=false 启动于 8081。
测试结束清理自建数据，保证可重复运行。
"""
import os
import urllib.request, urllib.parse, http.cookiejar, json, os, sys, uuid, time, subprocess

from e2e_seed import import_from_payload  # R2 P1-3（4-F）：土地/税务造数改走导入

os.environ["no_proxy"] = "*"; os.environ["NO_PROXY"] = "*"
BASE = os.environ.get("CITMS_BASE", "http://127.0.0.1:8081")
SQL = ("docker exec citms-mysql mysql -uroot -ppassword --default-character-set=utf8mb4 "
       "-e \"USE ry; %s\" 2>/dev/null")

# ---------- 断言计数 ----------
PASS = 0
FAIL = 0
def check(label, cond, detail=""):
    global PASS, FAIL
    if cond:
        PASS += 1
        print("  [%2d] %-58s PASS %s" % (PASS + FAIL, label, detail))
    else:
        FAIL += 1
        print("  [%2d] %-58s FAIL %s" % (PASS + FAIL, label, detail))

# ---------- HTTP 基础 ----------
def make_opener():
    cj = http.cookiejar.CookieJar()
    return urllib.request.build_opener(urllib.request.HTTPCookieProcessor(cj))

def req(opener, method, path, form=None, raw=False):
    url = BASE + path
    data = None
    headers = {"X-Requested-With": "XMLHttpRequest"}
    if form is not None:
        data = urllib.parse.urlencode(form).encode("utf-8")
        headers["Content-Type"] = "application/x-www-form-urlencoded"
    r = urllib.request.Request(url, data=data, method=method, headers=headers)
    try:
        resp = opener.open(r, timeout=20)
        body = resp.read()
        ct = resp.headers.get("Content-Type", "")
        return resp.status, ct, (body if raw else body.decode("utf-8", "replace"))
    except urllib.error.HTTPError as e:
        body = e.read()
        ct = e.headers.get("Content-Type", "")
        return e.code, ct, (body if raw else body.decode("utf-8", "replace"))

def as_json(body):
    try:
        return json.loads(body)
    except Exception:
        return {}

def login(opener, user):
    st, ct, body = req(opener, "POST", "/login",
                       {"username": user, "password": "admin123", "rememberMe": "false"})
    j = as_json(body)
    return j.get("code"), j.get("msg")

def upload_file(opener, filename, content):
    """multipart/form-data 上传到 RuoYi /common/upload（不依赖第三方库）"""
    boundary = "----CITMSE2E" + uuid.uuid4().hex
    buf = bytearray()
    buf += ("--%s\r\n" % boundary).encode()
    buf += ('Content-Disposition: form-data; name="file"; filename="%s"\r\n' % filename).encode()
    buf += b"Content-Type: application/octet-stream\r\n\r\n"
    buf += content
    buf += ("\r\n--%s--\r\n" % boundary).encode()
    r = urllib.request.Request(
        BASE + "/common/upload", data=bytes(buf), method="POST",
        headers={"Content-Type": "multipart/form-data; boundary=%s" % boundary,
                 "X-Requested-With": "XMLHttpRequest"})
    resp = opener.open(r, timeout=30)
    return as_json(resp.read().decode("utf-8", "replace"))

# 最小合法 PNG（1x1 透明像素），保证扩展名白名单与二进制回传校验均有意义
PNG_BYTES = bytes.fromhex(
    "89504e470d0a1a0a0000000d4948445200000001000000010806000000"
    "1f15c4890000000d4944415478da63fcffff3f03000500010d0a2db4"
    "0000000049454e44ae426082")

# ---------- 各模块 helper ----------
def module_list(opener, mod):
    st, ct, body = req(opener, "GET", "/citms/%s/list?pageNum=1&pageSize=200" % mod)
    j = as_json(body)
    return j.get("rows", [])

def module_add(opener, mod, payload):
    st, ct, body = req(opener, "POST", "/citms/%s/add" % mod, payload)
    j = as_json(body)
    return st, j.get("code"), j.get("msg")

def module_edit(opener, mod, payload):
    st, ct, body = req(opener, "POST", "/citms/%s/edit" % mod, payload)
    j = as_json(body)
    return st, j.get("code"), j.get("msg")

def module_remove(opener, mod, ids):
    st, ct, body = req(opener, "POST", "/citms/%s/remove" % mod, {"ids": str(ids)})
    return as_json(body).get("code")

def api_attachment_list(opener):
    st, ct, body = req(opener, "GET", "/citms/attachment/list?pageNum=1&pageSize=200")
    j = as_json(body)
    return st, j.get("code"), j.get("rows", [])

def api_attachment_add(opener, payload):
    st, ct, body = req(opener, "POST", "/citms/attachment/add", payload)
    j = as_json(body)
    return st, j.get("code"), j.get("msg")

def api_attachment_remove(opener, att_id):
    st, ct, body = req(opener, "POST", "/citms/attachment/remove", {"ids": str(att_id)})
    return as_json(body).get("code")

def api_attachment_download(opener, att_id):
    """返回 (http_status, content_type, body_bytes)"""
    return req(opener, "GET", "/citms/attachment/download/%s" % att_id, raw=True)

# ------------------------------------------------------------------
print("=" * 74)
print("P5-修复 ① R-11/R-12 + ② version 乐观锁 专项验证")
print("=" * 74)

ROLES = ["reporter1", "leader1", "viewer1", "auditor1", "analyst1", "admin_citms"]
openers = {}
for u in ROLES:
    op = make_opener()
    code, msg = login(op, u)
    openers[u] = op
    assert code == 0, "登录失败 %s: %s" % (u, msg)
print("[Setup] 6 角色登录成功")

stamp = time.strftime("%m%d%H%M%S")
created = {"att": [], "invest": [], "construct": [], "land": [], "tax": [], "notice": []}

try:
    # =============================================================
    # [A] R-12 附件权限泛化
    # =============================================================
    print("\n--- [A] R-12 附件权限泛化（citms:attachment:*）---")
    ok_roles = []
    for u in ROLES:
        st, code, rows = api_attachment_list(openers[u])
        ok_roles.append(u if code == 0 else "%s(code=%s)" % (u, code))
    check("A1 6 角色均可读 /citms/attachment/list", all("code=" not in r for r in ok_roles),
          "ok=%s" % ",".join(r for r in ok_roles if "code=" not in r))

    st, code, msg = api_attachment_add(openers["viewer1"], {
        "businessType": "INVESTMENT", "businessId": "1",
        "fileName": "越权_应失败.png", "filePath": "/profile/upload/x.png", "fileSize": "1"})
    check("A2 只读角色 viewer1 新增附件被拒（无 report 权限）", code != 0,
          "code=%s msg=%s" % (code, (msg or "")[:40]))

    # =============================================================
    # [B] R-11 鉴权下载
    # =============================================================
    print("\n--- [B] R-11 鉴权下载（D-5=B）---")
    # 取一个 reporter1 可见的招商项目作为业务挂载点
    invest_rows = module_list(openers["reporter1"], "invest")
    assert invest_rows, "reporter1 招商列表为空，无法挂载附件"
    biz_id = invest_rows[0].get("id")
    print("  [Setup] 挂载业务 project id=%s name=%s" % (biz_id, invest_rows[0].get("projectName")))

    up = upload_file(openers["reporter1"], "e2e_p5fix_%s.png" % stamp, PNG_BYTES)
    assert up.get("code") == 0 or up.get("fileName"), "上传失败: %s" % up
    stored_path = up.get("fileName")            # /profile/upload/YYYY/MM/DD/xxx.png
    print("  [Setup] 上传成功 filePath=%s size=%s" % (stored_path, up.get("originalFilename")))

    st, code, msg = api_attachment_add(openers["reporter1"], {
        "businessType": "INVESTMENT", "businessId": str(biz_id),
        "fileName": "e2e_p5fix_%s.png" % stamp, "filePath": stored_path,
        "fileSize": str(len(PNG_BYTES))})
    check("A3 reporter1 新增附件成功", code == 0, "code=%s msg=%s" % (code, msg))

    _, _, att_rows = api_attachment_list(openers["reporter1"])
    my_att = next((r for r in att_rows if r.get("filePath") == stored_path), None)
    assert my_att, "未回查到刚登记的附件"
    att_id = my_att.get("id")
    created["att"].append(att_id)
    print("  [Setup] 附件 id=%s fileSize回填=%s" % (att_id, my_att.get("fileSize")))

    st, ct, body = api_attachment_download(openers["reporter1"], att_id)
    check("B1 本部门下载成功（HTTP 200 + 二进制）",
          st == 200 and b"\x89PNG" in body[:8] and len(body) == len(PNG_BYTES),
          "http=%s ct=%s bytes=%s/%s" % (st, ct.split(";")[0], len(body), len(PNG_BYTES)))

    # B2 跨部门越权：viewer1(dept 201, scope=3) 取 reporter1(dept 2031) 的附件
    # 断言以"是否真的吐出了文件字节"为准，避免 JSON/HTML 形态差异造成误判
    st, ct, body = api_attachment_download(openers["viewer1"], att_id)
    leaked = body[:8].startswith(b"\x89PNG")
    j = as_json(body.decode("utf-8", "replace"))
    check("B2 跨部门下载被拒（未泄漏文件字节）", not leaked,
          "http=%s code=%s msg=%s" % (st, j.get("code"), (j.get("msg") or "")[:34]))

    st, ct, body = api_attachment_download(openers["admin_citms"], att_id)
    check("B3 全量权限 admin_citms 下载成功",
          st == 200 and len(body) == len(PNG_BYTES),
          "http=%s bytes=%s" % (st, len(body)))

    st, ct, body = api_attachment_download(openers["reporter1"], 99999999)
    j = as_json(body.decode("utf-8", "replace"))
    check("B4 不存在的附件 id 被拒", (j.get("code") not in (0, None)) or st != 200,
          "http=%s code=%s msg=%s" % (st, j.get("code"), (j.get("msg") or "")[:34]))

    # =============================================================
    # [C] version 乐观锁 ×4
    # =============================================================
    print("\n--- [C] ② version 乐观锁铺齐 4 业务表 ---")

    modules = [
        # (mod, 名称字段, add 载荷, edit 载荷生成器, 名称匹配键)
        ("construct", "projectName",
         {"projectName": "E2E_乐观锁_建设_%s" % stamp, "constructionUnit": "测试建设单位有限公司",
          "projectAddress": "测试区建设路1号", "totalInvestment": "100.00",
          "constructionScale": "建筑面积1万平米", "isCompleted": "0", "inputUnit": "建设管理部"},
         lambda nm, rid: {"id": str(rid), "projectName": nm + "_改"},
         "projectName"),
        ("land", "plotName",
         {"plotName": "E2E_乐观锁_土地_%s" % stamp, "landNature": "INDUSTRIAL",
          "supplyMethod": "LISTING", "landLocation": "测试区土地路1号", "landArea": "10.00",
          "transferee": "测试受让单位有限公司", "transactionPrice": "50.00", "paidAmount": "20.00"},
         lambda nm, rid: {"id": str(rid), "plotName": nm + "_改"},
         "plotName"),
        ("tax", "enterpriseName",
         {"enterpriseName": "E2E_乐观锁_税务_%s" % stamp, "taxIdNumber": "E2ELOCK" + stamp,
          "taxPeriod": "2026-01", "taxType": "VAT", "taxYear": "2026", "taxMonth": "1",
          "taxAmount": "1.00", "districtAmount": "0.50"},
         lambda nm, rid: {"id": str(rid), "taxAmount": "2.00"},
         "taxIdNumber"),
        ("notice", "title",
         {"title": "E2E_乐观锁_公告_%s" % stamp, "noticeType": "NOTICE",
          "remindMethod": "系统消息", "content": "<p>乐观锁测试</p>"},
         lambda nm, rid: {"id": str(rid), "title": nm + "_改"},
         "title"),
    ]

    globals()["stamp"] = stamp  # 供 lambda 闭包可见

    for mod, namefield, addpayload, mk_edit, matchkey in modules:
        cn = {"construct": "建设", "land": "土地", "tax": "税务", "notice": "公告"}[mod]
        print("  -- %s(%s) --" % (cn, mod))
        addpayload = dict(addpayload)

        if mod in ("land", "tax"):
            # R2 P1-3（4-F）：土地/税务的「手填新增」已关闭（裁决 A-03），造数改走导入；
            # 本段验的是 version 乐观锁，与写入口无关，故断言保持不变。
            code, msg = import_from_payload(openers["reporter1"], mod, addpayload)
        else:
            st, code, msg = module_add(openers["reporter1"], mod, addpayload)
        check("C0[%s] 创建业务记录成功（土地/税务经导入）" % cn, code == 0,
              "code=%s msg=%s" % (code, (msg or "")[:36]))
        if code != 0:
            continue

        rows = module_list(openers["reporter1"], mod)
        if mod == "tax":
            row = next((r for r in rows if r.get("taxIdNumber") == addpayload["taxIdNumber"]), None)
        else:
            row = next((r for r in rows if r.get(matchkey) == addpayload[matchkey]), None)
        if not row:
            check("C1[%s] 列表返回含 version 字段" % cn, False, "未回查到新增记录")
            continue

        rid = row.get("id")
        v0 = row.get("version")
        created[mod].append(rid)
        check("C1[%s] 列表返回含 version 字段（非 None）" % cn, v0 is not None,
              "id=%s version=%s" % (rid, v0))

        name_val = addpayload.get(namefield)
        # 第一次编辑
        st, code, msg = module_edit(openers["reporter1"], mod, mk_edit(name_val, rid))
        c2_ok = (code == 0)
        # 第二次编辑
        st2, code2, msg2 = module_edit(openers["reporter1"], mod, mk_edit(name_val, rid))
        c2_ok = c2_ok and (code2 == 0)
        check("C2[%s] 连续两次编辑均成功（乐观锁未误拦）" % cn, c2_ok,
              "1st code=%s 2nd code=%s %s" % (code, code2, (msg or msg2 or "")[:30]))

        rows2 = module_list(openers["reporter1"], mod)
        row2 = next((r for r in rows2 if r.get("id") == rid), None)
        v2 = row2.get("version") if row2 else None
        check("C3[%s] version 每次编辑 +1（0→1→2）" % cn,
              (v0 is not None and v2 is not None and int(v2) - int(v0) == 2),
              "version %s -> %s" % (v0, v2))

    # =============================================================
    # 清理
    # =============================================================
    print("\n--- Cleanup ---")
    for mod, _, _, _, _ in modules:
        for rid in created[mod]:
            module_remove(openers["admin_citms"], mod, rid)
    for aid in created["att"]:
        api_attachment_remove(openers["reporter1"], aid)
    # 兜底：清掉 E2E_乐观锁_ 前缀残留 + 测试上传的附件
    sql = ("DELETE FROM citms_construction_project WHERE project_name LIKE 'E2E_乐观锁_%%'; "
           "DELETE FROM citms_land_transfer WHERE plot_name LIKE 'E2E_乐观锁_%%'; "
           "DELETE FROM citms_tax_data WHERE tax_id_number LIKE 'E2ELOCK%%'; "
           "DELETE FROM citms_notice WHERE title LIKE 'E2E_乐观锁_%%'; "
           "DELETE FROM citms_attachment WHERE file_name LIKE 'e2e_p5fix_%%';")
    subprocess.run(SQL % sql, shell=True, capture_output=True)
    print("  清理完成")

except Exception as e:
    FAIL += 1
    print("\n[EXCEPTION] %s: %s" % (type(e).__name__, e))

print("\n" + "=" * 74)
print("结果: %d/%d PASS, %d FAIL" % (PASS, PASS + FAIL, FAIL))
print("=" * 74)
sys.exit(0 if FAIL == 0 else 1)
