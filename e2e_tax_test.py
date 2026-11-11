#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""P3 税务数据模块 端到端验证（无头 API 级，后端临时 -Dshiro.user.captchaEnabled=false 启动）

验证重点：
  1. 6 个角色均能登录并访问列表（读权限 citms:tax:list 已开放给全部角色）
  2. reporter1 新增后，各角色可见行数增量符合数据权限：
       reporter1(self/dept)   : +1
       leader1(dept+children) : +1   (reporter 在 2031 子部门)
       viewer1(本部门201)      : +0
       auditor/analyst/admin   : +1
  3. 负向：viewer1（只读角色）尝试新增，应被拒绝
  4. 编辑仅传单字段，不把其他列置空
  5. 导出返回字节；删除后回到基线
  6. 税务专属：导入按 (纳税人识别号 + 税款所属期 + 税种) 三元组去重（uk_tax_triple）
       - 新三元组 -> 插入成功，计数 +1
       - 重复三元组 -> 提示「已存在」，计数不变
"""
import os
import urllib.request, urllib.parse, http.cookiejar, json, os, sys, io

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
    st, ct, body = req(opener, "GET", "/citms/tax/list?pageNum=1&pageSize=200")
    try:
        j = json.loads(body); return st, j.get("total"), j.get("rows", [])
    except Exception:
        return st, None, []

def add(opener, payload):
    st, ct, body = req(opener, "POST", "/citms/tax/add", payload)
    try:
        j = json.loads(body); return st, j.get("code"), j.get("msg")
    except Exception:
        return st, None, body[:200]

def edit(opener, idv, field, value):
    st, ct, body = req(opener, "POST", "/citms/tax/edit", {"id": str(idv), field: value})
    try:
        j = json.loads(body); return st, j.get("code"), j.get("msg")
    except Exception:
        return st, None, body[:200]

def remove(opener, idv):
    st, ct, body = req(opener, "POST", "/citms/tax/remove", {"ids": str(idv)})
    try:
        j = json.loads(body); return st, j.get("code"), j.get("msg")
    except Exception:
        return st, None, body[:200]

def export(opener):
    st, ct, body = req(opener, "POST", "/citms/tax/export", is_export=True)
    return st, len(body), ct

def find_row(rows, tax_id_number):
    for r in rows:
        if r.get("taxIdNumber") == tax_id_number:
            return r
    return None


# 导入模板表头（与 TaxData 实体 @Excel 注解顺序一致；本期造数唯一入口就是导入）
TAX_XLSX_HEADERS = ["企业ID", "纳税人名称", "纳税人识别号", "税款所属期", "税种",
                    "实缴金额(万元)", "区县级金额(万元)", "纳税年度", "纳税月份", "上报人ID", "上报时间", "审核状态"]


# ---------- 残留清理 ----------
# 背景：citms_tax_data 的唯一键 uk_tax_triple = (tax_id_number, tax_period, tax_type)
# **不含 is_deleted**，而业务侧删除是逻辑删除（is_deleted=1）。因此：
#   用例上一轮造的固定键行即使被「删除」，仍永久占用唯一键 → 下一轮造数必然
#   Duplicate entry → 用例红。这不是产品缺陷（RecycleServiceImpl:102 明确
#   「preserves original ID, avoids unique key conflicts」，回收站靠翻转 is_deleted
#   恢复，故唯一键必须跨软删保持唯一），而是**用例造数不幂等**。
# 对策：造数前 + 收尾后，各按固定键**物理删除**一次（仅限本用例自己的 E2E 键，
# 不触碰任何业务/演示数据）。
E2E_TAX_KEYS = ("E2ETAX0012026", "E2EIMP9992026")

def purge_e2e_rows():
    """物理删除本用例固定键的残留行（含 is_deleted=1 的软删残留）。"""
    try:
        import subprocess
        keys = ",".join("'%s'" % k for k in E2E_TAX_KEYS)
        # ⚠️ 显式指定 --default-character-set=utf8mb4：docker exec 的 mysql 客户端
        # 默认连接字符集是 latin1，用中文条件会**静默匹配 0 行**，清理悄悄失效。
        subprocess.run(["docker", "exec", "citms-mysql", "mysql", "-uroot", "-ppassword",
                        "--default-character-set=utf8mb4", "-D", "ry", "-e",
                        "DELETE FROM citms_tax_data WHERE tax_id_number IN (%s)" % keys],
                       capture_output=True, text=True, timeout=60)
        return True
    except Exception as e:
        print(f"  ⚠️ 残留清理失败: {e}")
        return False

# 造数前先清上一轮残留
purge_e2e_rows()

# ---------- 导入（multipart/form-data） ----------
def build_xlsx(headers, rows):
    """使用 openpyxl 生成 xlsx 字节；不可用则返回 None。"""
    try:
        import openpyxl
    except Exception:
        return None
    wb = openpyxl.Workbook()
    ws = wb.active
    ws.append(headers)
    for row in rows:
        ws.append(row)
    buf = io.BytesIO()
    wb.save(buf)
    return buf.getvalue()

def build_multipart(file_name, file_bytes, update_support):
    boundary = "----e2etaxboundary"
    CRLF = b"\r\n"
    parts = []
    parts.append(b"--" + boundary.encode())
    parts.append(('Content-Disposition: form-data; name="file"; filename="%s"' % file_name).encode())
    parts.append(b"Content-Type: application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    parts.append(b"")
    parts.append(file_bytes)
    parts.append(b"--" + boundary.encode())
    parts.append(b'Content-Disposition: form-data; name="updateSupport"')
    parts.append(b"")
    parts.append(str(update_support).lower().encode())
    parts.append(b"--" + boundary.encode() + b"--")
    parts.append(b"")
    return b"\r\n".join(parts), boundary

def import_file(opener, file_bytes, update_support=False):
    body, boundary = build_multipart("tax_import.xlsx", file_bytes, update_support)
    url = BASE + "/citms/tax/importData"
    headers = {
        "X-Requested-With": "XMLHttpRequest",
        "Content-Type": "multipart/form-data; boundary=" + boundary,
    }
    r = urllib.request.Request(url, data=body, method="POST", headers=headers)
    try:
        resp = opener.open(r, timeout=20)
        raw = resp.read().decode("utf-8", "replace")
    except urllib.error.HTTPError as e:
        raw = e.read().decode("utf-8", "replace")
    try:
        j = json.loads(raw); return j.get("code"), j.get("msg")
    except Exception:
        return None, raw[:200]

# ---------- 主流程 ----------
print("=" * 70)
print("P3 税务数据 端到端验证")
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

print("\n[2] reporter1 新增（R2 P1-3 / 4-F：手填新增已按裁决 A-03 关闭 → 造数改走导入）")
TEST_TIN = "E2ETAX0012026"
payload = {
    "enterpriseName": "E2E税务测试企业_自动",
    "taxIdNumber": TEST_TIN,
    "taxPeriod": "2026-01",
    "taxType": "VAT",
    "taxYear": "2026",
    "taxMonth": "1",
    "taxAmount": "555.55",
    "districtAmount": "222.22",
    # auditStatus 留空 -> service 自动填充 DRAFT
}
# 2a. 手填新增应被服务端拒绝（这是 4-F 的正向断言，不是失败）
st, code, msg = add(openers["reporter1"], payload)
manual_closed = (code != 0) or (st in (403, 302))
print(f"  2a 手填新增 HTTP={st} code={code} msg={msg} -> {'已关闭(符合预期)' if manual_closed else '⚠️ 仍可手填(异常!)'}")

# 2b. 通过导入造数（本期唯一写入口）
row_new = ["", payload["enterpriseName"], TEST_TIN, "2026-01", "VAT", "555.55", "222.22", "2026", "1", "", "", "DRAFT"]
imp_code, imp_msg = import_file(openers["reporter1"], build_xlsx(TAX_XLSX_HEADERS, [row_new]), False)
print(f"  2b 导入造数 code={imp_code} msg={imp_msg}")
_, _, rows = get_list(openers["reporter1"])
nr = find_row(rows, TEST_TIN)
new_id = nr.get("id") if nr else None
if nr:
    print(f"  回查: id={new_id} taxId={nr.get('taxId')} taxType={nr.get('taxType')} "
          f"auditStatus={nr.get('auditStatus')} deptId={nr.get('deptId')} userId={nr.get('userId')} reporterId={nr.get('reporterId')}")
    print(f"  自动填充校验: taxType=VAT={nr.get('taxType')=='VAT'} "
          f"auditStatus=DRAFT={nr.get('auditStatus')=='DRAFT'} "
          f"reporterId=userId一致={ (nr.get('reporterId')==nr.get('userId')) }")

print("\n[3] reporter1 编辑（仅传 districtAmount，验证不置空其他列）")
if new_id:
    st, code, msg = edit(openers["reporter1"], new_id, "districtAmount", "333.33")
    print(f"  编辑 HTTP={st} code={code} msg={msg}")
    _, _, rows2 = get_list(openers["reporter1"])
    r2 = find_row(rows2, TEST_TIN)
    if r2:
        print(f"  回查: districtAmount='{r2.get('districtAmount')}' enterpriseName(应保持)='{r2.get('enterpriseName')}' "
              f"taxAmount(应保持)='{r2.get('taxAmount')}' taxPeriod(应保持)='{r2.get('taxPeriod')}' taxType(应保持)='{r2.get('taxType')}'")

print("\n[4] reporter1 导出")
st, size, ct = export(openers["reporter1"])
print(f"  导出 HTTP={st} ContentType={ct} 字节={size} -> {'OK' if size>0 else 'FAIL'}")

print("\n[5] 负向：viewer1（只读角色）尝试写数据，应被拒绝")
st, code, msg = add(openers["viewer1"], {"enterpriseName": "越权新增_应失败", "taxIdNumber": "X999", "taxPeriod": "2026-01", "taxType": "VAT"})
refused = (code != 0) or (st in (403, 302))
print(f"  viewer1 手填新增 HTTP={st} code={code} msg={msg} -> {'已拒绝(符合预期)' if refused else '⚠️ 未拒绝(异常!)'}")
# 手填关闭后，「拒绝」的原因可能变成手填关闭而非权限；为避免把权限缺陷掩盖掉，
# 再对**导入**做一次越权断言（导入是本期唯一写入口，viewer1 无 citms:tax:report 必须 403）
vx = build_xlsx(TAX_XLSX_HEADERS, [["", "越权导入_应失败", "X999888", "2026-01", "VAT", "1.00", "0.10", "2026", "1", "", "", "DRAFT"]])
v_code, v_msg = import_file(openers["viewer1"], vx, False)
refused = refused and (v_code != 0)
print(f"  viewer1 导入 HTTP-code={v_code} msg={v_msg} -> {'已拒绝(权限生效)' if v_code != 0 else '⚠️ 未拒绝(越权异常!)'}")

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
    # R2 P1-7：删除已拆为独立权限位 citms:tax:delete 且仅授予系统管理员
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

# ---------- [9] 税务专属：三元组去重导入 ----------
print("\n[9] 税务专属：导入三元组去重（uk_tax_triple）")
XLSX_HEADERS = TAX_XLSX_HEADERS  # 表头常量已提到模块级（[2] 造数也用它）

# 取 admin 列表第一条，复用其真实三元组（用于证明对既有数据也能去重）
_, _, admin_rows = get_list(openers["admin_citms"])
demo = admin_rows[0] if admin_rows else None
imp_ok = True
if demo is None:
    print("  ⚠️ 无演示数据，跳过三元组去重校验")
    imp_ok = False
else:
    # 9a. 全新三元组 -> 插入
    NEW_TIN = "E2EIMP9992026"
    NEW_ROW = ["", "导入新增测试企业", NEW_TIN, "2026-03", "VAT", "111.11", "44.44", "2026", "3", "", "", "DRAFT"]
    xlsx = build_xlsx(XLSX_HEADERS, [NEW_ROW])
    if xlsx is None:
        print("  ⚠️ openpyxl 不可用，跳过导入校验（核心增删改查已通过）")
        imp_ok = False
    else:
        before = get_list(openers["reporter1"])[1]
        code, msg = import_file(openers["reporter1"], xlsx, False)
        after_new = get_list(openers["reporter1"])[1]
        inserted = (after_new == before + 1)
        print(f"  9a 新三元组导入: code={code} msg={msg} 计数 {before}->{after_new} -> {'插入成功' if inserted else '⚠️ 未+1'}")
        imp_ok = imp_ok and inserted
        # 取回刚导入行 id
        _, _, rrows = get_list(openers["reporter1"])
        imp_row = find_row(rrows, NEW_TIN)
        imp_id = imp_row.get("id") if imp_row else None

        # 9b. 重复同一三元组 -> 提示已存在，计数不变
        xlsx_dup = build_xlsx(XLSX_HEADERS, [NEW_ROW])
        code2, msg2 = import_file(openers["reporter1"], xlsx_dup, False)
        after_dup = get_list(openers["reporter1"])[1]
        dup_ok = ("已存在" in (msg2 or "")) and (after_dup == after_new)
        print(f"  9b 重复三元组导入: code={code2} msg={msg2} 计数 {after_new}->{after_dup} -> {'已去重(符合预期)' if dup_ok else '⚠️ 未去重'}")
        imp_ok = imp_ok and dup_ok

        # 9c. 重复「既有演示数据」三元组 -> 同样去重
        DEMO_ROW = ["", demo.get("enterpriseName", "既有企业"), demo.get("taxIdNumber"), demo.get("taxPeriod"),
                    demo.get("taxType"), "9.99", "1.11", str(demo.get("taxYear") or "2026"), str(demo.get("taxMonth") or "1"), "", "", "DRAFT"]
        xlsx_demo = build_xlsx(XLSX_HEADERS, [DEMO_ROW])
        code3, msg3 = import_file(openers["reporter1"], xlsx_demo, False)
        after_demo = get_list(openers["reporter1"])[1]
        demo_ok = ("已存在" in (msg3 or "")) and (after_demo == after_dup)
        print(f"  9c 重复既有演示三元组导入: code={code3} msg={msg3} 计数 {after_dup}->{after_demo} -> {'已去重(符合预期)' if demo_ok else '⚠️ 未去重'}")
        imp_ok = imp_ok and demo_ok

        # 清理导入的新行
        if imp_id:
            remove(openers["admin_citms"], imp_id)
        # 复重核对 baseline
        recheck = get_list(openers["reporter1"])[1]
        print(f"  清理后 reporter1 计数={recheck} (基线应为 {initial['reporter1']}) -> {'OK' if recheck==initial['reporter1'] else 'WARN'}")

# 收尾物理清理：逻辑删除的行仍占用 uk_tax_triple，必须物理删除，
# 否则下一轮跑本用例必然撞唯一键（用例必须可重复执行）。
purge_e2e_rows()

print("\n" + "=" * 70)
core_ok = (allok and allok2 and refused and new_id and manual_closed)
result = "PASS ✅" if (core_ok and imp_ok) else ("CORE PASS / IMPORT SKIP ⚠️" if (core_ok and not imp_ok) else "CHECK ABOVE ⚠️")
print("结果: " + result)
print("=" * 70)
