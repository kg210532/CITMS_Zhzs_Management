#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""P3 土地出让模块 端到端验证（无头 API 级，后端临时 -Dshiro.user.captchaEnabled=false 启动）

验证重点：
  1. 6 个角色均能登录并访问列表（读权限 citms:land:list 已开放给全部角色）
  2. reporter1 新增后，各角色可见行数增量符合数据权限：
       reporter1(self)        : +1
       leader1(dept+sub)      : +1   (reporter 在 2031 子部门)
       viewer1(本部门201)      : +0
       auditor/analyst/admin  : +1
  3. 负向：viewer1（只读角色）尝试新增，应被拒绝
  4. 编辑仅传单字段，不把其他列置空
  5. 导出返回字节；删除后回到基线
"""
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
    st, ct, body = req(opener, "GET", "/citms/land/list?pageNum=1&pageSize=200")
    try:
        j = json.loads(body); return st, j.get("total"), j.get("rows", [])
    except Exception:
        return st, None, []

def add(opener, payload):
    st, ct, body = req(opener, "POST", "/citms/land/add", payload)
    try:
        j = json.loads(body); return st, j.get("code"), j.get("msg")
    except Exception:
        return st, None, body[:200]

def edit(opener, idv, field, value):
    st, ct, body = req(opener, "POST", "/citms/land/edit", {"id": str(idv), field: value})
    try:
        j = json.loads(body); return st, j.get("code"), j.get("msg")
    except Exception:
        return st, None, body[:200]

def remove(opener, idv):
    st, ct, body = req(opener, "POST", "/citms/land/remove", {"ids": str(idv)})
    try:
        j = json.loads(body); return st, j.get("code"), j.get("msg")
    except Exception:
        return st, None, body[:200]

def export(opener):
    st, ct, body = req(opener, "POST", "/citms/land/export", is_export=True)
    return st, len(body), ct

def find_row(rows, name):
    for r in rows:
        if r.get("plotName") == name:
            return r
    return None


# ---------- 导入造数（R2 P1-3 / 4-F：手填新增已按裁决 A-03 关闭，导入成为唯一写入口） ----------
def build_multipart(file_name, file_bytes, update_support):
    boundary = "----e2elandboundary"
    parts = [
        b"--" + boundary.encode(),
        ('Content-Disposition: form-data; name="file"; filename="%s"' % file_name).encode(),
        b"Content-Type: application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        b"",
        file_bytes,
        b"--" + boundary.encode(),
        b'Content-Disposition: form-data; name="updateSupport"',
        b"",
        str(update_support).lower().encode(),
        b"--" + boundary.encode() + b"--",
        b"",
    ]
    return b"\r\n".join(parts), boundary


def get_land_template(opener):
    """下载导入模板（用有权限的会话下载；越权校验时复用同一份字节，避免把 403 当成模板）"""
    st, ct, body = req(opener, "GET", "/citms/land/importTemplate", is_export=True)
    if not isinstance(body, (bytes, bytearray)) or body[:2] != b"PK":
        return None
    return body


def import_land(opener, values_by_header, template_bytes=None):
    """按**服务端下载到的模板真实列序**填一行再导入。

    不硬编码列序：模板由 ExcelUtil 依实体 @Excel 注解生成，列序可能随实体调整而变；
    用表头文案映射可以避免「列错位 → 数据串到别的字段」这类隐蔽错误。
    """
    try:
        import io
        import openpyxl
    except Exception:
        return None, "openpyxl 不可用"
    body = template_bytes if template_bytes is not None else get_land_template(opener)
    if body is None:
        return None, "模板下载失败（无权限或服务不可用）"
    wb = openpyxl.load_workbook(io.BytesIO(body))
    ws = wb.active
    headers = [("" if c.value is None else str(c.value)).strip() for c in ws[1]]
    ws.append([values_by_header.get(h, "") for h in headers])
    buf = io.BytesIO()
    wb.save(buf)
    payload, boundary = build_multipart("land_import.xlsx", buf.getvalue(), False)
    r = urllib.request.Request(BASE + "/citms/land/importData", data=payload, method="POST", headers={
        "X-Requested-With": "XMLHttpRequest",
        "Content-Type": "multipart/form-data; boundary=" + boundary,
    })
    try:
        raw = opener.open(r, timeout=30).read().decode("utf-8", "replace")
    except urllib.error.HTTPError as e:
        raw = e.read().decode("utf-8", "replace")
    try:
        j = json.loads(raw)
        return j.get("code"), j.get("msg")
    except Exception:
        return None, raw[:200]

print("=" * 70)
print("P3 土地出让 端到端验证")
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

print("\n[2] reporter1 写数据（R2 P1-3 / 4-F：手填新增已按裁决 A-03 关闭 → 造数改走导入）")
TEST_NAME = "E2E自动化测试地块_土地"
payload = {
    "plotName": TEST_NAME, "landNature": "INDUSTRIAL", "supplyMethod": "LISTING",
    "landLocation": "测试区土地路1号", "landArea": "50.00", "transferee": "测试受让单位有限公司",
    "transactionPrice": "1000.00", "paidAmount": "300.00",
    # transferStatus / paymentStatus / auditStatus 留空，验证 service 自动填充
}
# 2a. 手填新增应被服务端拒绝（4-F 的正向断言，不是失败）
st, code, msg = add(openers["reporter1"], payload)
manual_closed = (code != 0) or (st in (403, 302))
print(f"  2a 手填新增 HTTP={st} code={code} msg={msg} -> {'已关闭(符合预期)' if manual_closed else '⚠️ 仍可手填(异常!)'}")

# 2b. 通过导入造数（本期唯一写入口）
imp_code, imp_msg = import_land(openers["reporter1"], {
    "地块名称": TEST_NAME,
    "地块性质": "INDUSTRIAL",
    "供地方式": "LISTING",
    "土地位置": "测试区土地路1号",
    "土地面积(亩)": "50.00",
    "土地受让单位": "测试受让单位有限公司",
    "出让总金额(万元)": "1000.00",
    "已缴纳金额(万元)": "300.00",
})
print(f"  2b 导入造数 code={imp_code} msg={imp_msg}")
_, _, rows = get_list(openers["reporter1"])
nr = find_row(rows, TEST_NAME)
new_id = nr.get("id") if nr else None
if nr:
    print(f"  回查: id={new_id} plotNumber={nr.get('plotNumber')} transferStatus={nr.get('transferStatus')} "
          f"paymentStatus={nr.get('paymentStatus')} auditStatus={nr.get('auditStatus')} deptId={nr.get('deptId')} userId={nr.get('userId')} reporterId={nr.get('reporterId')}")
    print(f"  自动填充校验: transferStatus=LISTING={nr.get('transferStatus')=='LISTING'} "
          f"paymentStatus=UNPAID={nr.get('paymentStatus')=='UNPAID'} "
          f"auditStatus=DRAFT={nr.get('auditStatus')=='DRAFT'} "
          f"plotNumber前缀TD={ (nr.get('plotNumber') or '').startswith('TD') }")

print("\n[3] reporter1 编辑（仅传 landLocation，验证不置空其他列）")
if new_id:
    st, code, msg = edit(openers["reporter1"], new_id, "landLocation", "编辑后的土地位置")
    print(f"  编辑 HTTP={st} code={code} msg={msg}")
    _, _, rows2 = get_list(openers["reporter1"])
    r2 = find_row(rows2, TEST_NAME)
    if r2:
        print(f"  回查: 位置='{r2.get('landLocation')}' 受让单位(应保持)='{r2.get('transferee')}' "
              f"出让总额(应保持)='{r2.get('transactionPrice')}' plotNumber(应保持)='{r2.get('plotNumber')}'")

print("\n[4] reporter1 导出")
st, size, ct = export(openers["reporter1"])
print(f"  导出 HTTP={st} ContentType={ct} 字节={size} -> {'OK' if size>0 else 'FAIL'}")

print("\n[5] 负向：viewer1（只读角色）尝试写数据，应被拒绝")
st, code, msg = add(openers["viewer1"], {"plotName": "越权新增_应失败", "transferee": "x", "landLocation": "x"})
refused = (code != 0) or (st in (403, 302))
print(f"  viewer1 手填新增 HTTP={st} code={code} msg={msg} -> {'已拒绝(符合预期)' if refused else '⚠️ 未拒绝(异常!)'}")
# 手填关闭后「拒绝」的原因可能是手填关闭而非权限 → 再对**导入**补一次越权断言
# （导入是本期唯一写入口，viewer1 无 citms:land:report，必须被拒）
# 注意：模板用 reporter1 的会话来下载——若用 viewer1 下载会被 403，拿到的不是 xlsx，
# openpyxl 会抛 BadZipFile，那样就把「权限校验」测成了「文件格式异常」。
tmpl = get_land_template(openers["reporter1"])
v_code, v_msg = import_land(openers["viewer1"], {"地块名称": "越权导入_应失败", "土地受让单位": "x",
                                                "土地位置": "x", "地块性质": "INDUSTRIAL",
                                                "供地方式": "LISTING"}, tmpl)
refused = refused and (v_code != 0)
print(f"  viewer1 导入 code={v_code} msg={v_msg} -> {'已拒绝(权限生效)' if v_code != 0 else '⚠️ 未拒绝(越权异常!)'}")

print("\n[6] 新增后 数据权限隔离复测（增量断言）")
expect_delta = {"reporter1": 1, "leader1": 1, "viewer1": 0, "auditor1": 1, "analyst1": 1, "admin_citms": 1}
after, allok = {}, True
for u in roles:
    _, total, _ = get_list(openers[u]); after[u] = total
    d = (after[u]-initial[u]) if (after[u] is not None and initial[u] is not None) else None
    exp = expect_delta[u]
    ok = (d == exp)
    allok = allok and ok
    print(f"  {u:12s} 初始={initial[u]} -> 新增后={after[u]} (Δ={d}, 期望={exp}) -> {'OK' if ok else '⚠️ 不符'}")

print("\n[7] reporter1 删除")
if new_id:
    # R2 P1-7：删除已拆为独立权限位 citms:land:delete 且仅授予系统管理员
    #   （把关结论 D-04「删除仅管理员」）→ reporter1 已无删除权，改用 admin_citms
    st, code, msg = remove(openers["admin_citms"], new_id)
    print(f"  删除 HTTP={st} code={code} msg={msg}")

print("\n[8] 删除后 复核（应全部回到基线）")
final, allok2 = {}, True
for u in roles:
    _, total, _ = get_list(openers[u]); final[u] = total
    ok = (total == initial[u])
    allok2 = allok2 and ok
    print(f"  {u:12s} 删除后={total} 期望={initial[u]} -> {'OK' if ok else 'WARN'}")

print("\n" + "=" * 70)
print("结果: " + ("PASS ✅" if (allok and allok2 and refused and new_id and manual_closed) else "CHECK ABOVE ⚠️"))
print("=" * 70)
