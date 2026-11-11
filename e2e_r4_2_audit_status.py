#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""R2 验收修复 · 批次 1 验收脚本

覆盖：
  【1-B P0-2 审核态防伪】4 模块（招商/建设/土地/税务）× 新增 + 编辑
      - 新增带 auditStatus=APPROVED → 落库必须为 DRAFT
      - 编辑带 auditStatus=APPROVED → 落库必须保持库内原值
      - 审核链路不受影响：提交审核 → 通过 → audit_status 变 APPROVED
  【1-A P0-1 权限后端驱动】
      - admin（若依超管）登录 → 后端 admin=true → 前端应全放行（不再落 403）
      - 各角色从 /citms/user/info 取到的 permissions 与 sys_role_menu 一致
      - viewer1 的 permissions 不含 stat 权限位时，前端侧栏不应出现「数据统计」
        （后端越权部分由批次 2 收回；此处只断言「权限源已切换到后端」）

判定原则：全部由服务端产生（真实 HTTP + 真实 MySQL），不 mock。
"""
import os
os.environ["no_proxy"] = "*"; os.environ["NO_PROXY"] = "*"
import urllib.request, urllib.parse, http.cookiejar, json, subprocess, sys

from e2e_seed import import_from_payload  # R2 P1-3（4-F）：土地/税务造数改走导入

BASE = os.environ.get("CITMS_BASE", "http://127.0.0.1:8081")
PID = os.getpid()
PASSED, FAILED = 0, 0


def check(name, cond, detail=""):
    global PASSED, FAILED
    mark = "\u2713" if cond else "\u2717"
    if cond:
        PASSED += 1
    else:
        FAILED += 1
    print(f"  {mark} {name}" + (f"  {detail}" if detail and not cond else ""))


def sql(sqlt):
    r = subprocess.run(["docker", "exec", "citms-mysql", "mysql", "-uroot", "-ppassword",
                        "--default-character-set=utf8mb4", "-D", "ry", "-N", "-B", "-e", sqlt],
                       capture_output=True, text=True, timeout=90)
    return (r.stdout or "").strip()


def sess(u, p="admin123"):
    cj = http.cookiejar.CookieJar()
    op = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(cj))
    d = urllib.parse.urlencode({"username": u, "password": p, "rememberMe": "false"}).encode()
    r = urllib.request.Request(BASE + "/login", data=d, method="POST")
    r.add_header("Content-Type", "application/x-www-form-urlencoded")
    try:
        j = json.loads(op.open(r, timeout=30).read())
    except Exception:
        j = {"code": -1, "msg": "login error"}
    return op, j


def post(op, path, form):
    b = urllib.parse.urlencode(form).encode()
    q = urllib.request.Request(BASE + path, data=b, method="POST")
    q.add_header("Content-Type", "application/x-www-form-urlencoded")
    q.add_header("X-Requested-With", "XMLHttpRequest")
    try:
        resp = op.open(q, timeout=30)
        return resp.status, resp.read().decode("utf-8", "replace")
    except urllib.error.HTTPError as e:
        return e.code, e.read().decode("utf-8", "replace")


def getj(op, path):
    q = urllib.request.Request(BASE + path, method="GET")
    try:
        resp = op.open(q, timeout=30)
        return json.loads(resp.read().decode("utf-8", "replace"))
    except urllib.error.HTTPError as e:
        try:
            return json.loads(e.read().decode("utf-8", "replace"))
        except Exception:
            return {"code": -1}


def jpost(op, path, form):
    st, body = post(op, path, form)
    try:
        return st, json.loads(body)
    except Exception:
        return st, {"code": -1, "msg": body[:200]}


# ══════════════════════════════════════════════════════════════
print("=" * 74)
print("R2 批次 1 验收：1-A 权限后端驱动 + 1-B 审核态防伪    BASE=%s" % BASE)
print("=" * 74)

op_rep, j = sess("reporter1")
if j.get("code") != 0:
    print("FATAL: reporter1 登录失败 %s" % j.get("msg"))
    sys.exit(1)
print("账号就绪：reporter1")

# ══════════════════════════════════════════════════════════════
print("\n--- 1-B：审核态防伪（4 模块 × 新增 + 编辑）---")
# ══════════════════════════════════════════════════════════════
# 每项：(模块名, 表名, add 路径, list 路径, edit 路径, 唯一键列, 唯一键值, 构造表单)
MARK = "R2P02%d" % (PID % 100000)

MODULES = [
    ("招商", "citms_investment_project", "/citms/invest/add", "/citms/invest/list",
     "/citms/invest/edit", "project_name", "R2P02_招商_%d" % PID,
     {"projectName": "R2P02_招商_%d" % PID, "companyName": "探针公司",
      "industryType": "MANUFACTURING", "investmentAmount": "100", "projectAddress": "探针路1号",
      "financePerson": "张三", "financePhone": "13900000001",
      "generalContractorPerson": "李四", "generalContractorProgress": "未开工"}),
    ("建设", "citms_construction_project", "/citms/construct/add", "/citms/construct/list",
     "/citms/construct/edit", "project_name", "R2P02_建设_%d" % PID,
     {"projectName": "R2P02_建设_%d" % PID, "constructionUnit": "探针施工单位",
      "projectAddress": "探针路2号"}),
    ("土地", "citms_land_transfer", "/citms/land/add", "/citms/land/list",
     "/citms/land/edit", "plot_name", "R2P02_土地_%d" % PID,
     {"plotName": "R2P02_土地_%d" % PID, "landNature": "INDUSTRIAL", "supplyMethod": "LISTING",
      "landLocation": "探针路3号", "transferee": "探针受让方", "transactionPrice": "100",
      "paidAmount": "100"}),
    ("税务", "citms_tax_data", "/citms/tax/add", "/citms/tax/list",
     "/citms/tax/edit", "enterprise_name", "R2P02_税务_%d" % PID,
     {"enterpriseName": "R2P02_税务_%d" % PID, "taxIdNumber": "R2P02TIN%06d" % (PID % 1000000),
      "taxPeriod": "2026-05", "taxType": "VAT", "taxYear": "2026", "taxMonth": "5",
      "taxAmount": "88.88", "districtAmount": "44.44"}),
]

created = []  # (模块, 表, id, 唯一键列, 唯一键值)
for name, table, addp, listp, editp, keycol, keyval, form in MODULES:
    print("\n[1-B.%s] %s" % (name, name))
    payload = dict(form)
    payload["auditStatus"] = "APPROVED"          # ← 伪造审核通过
    if name in ("土地", "税务"):
        # R2 P1-3（4-F）：土地/税务的手填新增入口已关闭 —— 该模块已无法经 add 伪造审核态，
        # 这比「防伪生效」更彻底。造数改走导入，且导入文件里同样塞 APPROVED，
        # 用来验证**导入路径也挡得住**（service 层 AuditStatusGuard 无条件置 DRAFT）。
        st, j = jpost(op_rep, addp, payload)
        check("%s 手填新增已关闭（4-F）→ 伪造路径消失" % name, j.get("code") != 0, str(j)[:160])
        code, imsg = import_from_payload(op_rep, addp.split("/")[2], payload)
        check("%s 导入造数（文件内带 APPROVED）" % name, code == 0, str(imsg)[:160])
    else:
        st, j = jpost(op_rep, addp, payload)
        check("%s 新增带 APPROVED → 接口 code=0" % name, j.get("code") == 0, str(j)[:160])

    rowid = sql("SELECT id FROM %s WHERE %s='%s' ORDER BY id DESC LIMIT 1" % (table, keycol, keyval))
    check("%s 造数后有落库行" % name, bool(rowid), "rowid=%r" % rowid)

    if not rowid:
        continue

    # ① 新增/导入：落库必须是 DRAFT
    db_status = sql("SELECT audit_status FROM %s WHERE id=%s" % (table, rowid))
    check("%s 伪造 APPROVED → 落库 DRAFT" % name, db_status == "DRAFT",
          "落库=%r（期望 DRAFT）" % db_status)

    # ② 编辑：把库内状态改成 APPROVED（模拟已审核通过），再带 APPROVED 编辑 → 应保持 APPROVED
    sql("UPDATE %s SET audit_status='APPROVED' WHERE id=%s" % (table, rowid))
    epayload = {"id": rowid, "auditStatus": "APPROVED"}
    st, j = jpost(op_rep, editp, epayload)
    db_after = sql("SELECT audit_status FROM %s WHERE id=%s" % (table, rowid))
    check("%s 编辑伪造 APPROVED → 保持库内原值 APPROVED" % name, db_after == "APPROVED",
          "落库=%r（期望 APPROVED）" % db_after)

    # ③ 编辑：DRAFT 可写回（被驳回后重新编辑仍待审）
    sql("UPDATE %s SET audit_status='REJECTED' WHERE id=%s" % (table, rowid))
    st, j = jpost(op_rep, editp, {"id": rowid, "auditStatus": "DRAFT"})
    db_after2 = sql("SELECT audit_status FROM %s WHERE id=%s" % (table, rowid))
    check("%s 编辑写回 DRAFT → 落库 DRAFT（白名单）" % name, db_after2 == "DRAFT",
          "落库=%r（期望 DRAFT）" % db_after2)

    created.append((name, table, rowid, keycol, keyval))

# ══════════════════════════════════════════════════════════════
print("\n--- 1-B.审核链路不受影响（提交审核 → 通过 → APPROVED）---")
# ══════════════════════════════════════════════════════════════
# 用招商模块跑完整审核链路：新上报 → 提交审核 → 审核员通过 → audit_status=APPROVED
if created:
    name, table, rowid, keycol, keyval = created[0]
    op_aud, ja = sess("auditor1")
    if ja.get("code") != 0:
        check("审核员登录", False, str(ja)[:120])
    else:
        # 审核员提交审核（/citms/audit/add + submit），再 approve
        # ⚠️ 必须用 applyType=UPDATE：P11-1b 明确「新增（ADD）类申请审核通过不写回
        #   业务主表，暂不支持通过」（AuditServiceImpl:393-399），故只有 UPDATE 类
        #   走通审核→写回链路 —— 这也正是验证「审核引擎是审核态唯一合法写入方」的正确路径。
        st, j = jpost(op_rep, "/citms/audit/addAndSubmit", {
            "businessType": "INVESTMENT", "businessId": rowid, "applyType": "UPDATE",
            "applyReason": "R2 批次1验收：提交变更申请",
            "proposedData": json.dumps({"projectName": keyval, "companyName": "审核写回公司"}, ensure_ascii=False)})
        audit_id = j.get("data") if isinstance(j.get("data"), (int, str)) else None
        check("审核单创建（addAndSubmit 成功）", audit_id is not None,
              "resp=%s" % str(j)[:180])
        if audit_id:
            # 确认审核单真的落库且状态为 PENDING（不能只看接口返回值）
            st_row = sql("SELECT status FROM citms_audit_record WHERE id=%s" % audit_id)
            check("审核单状态=PENDING", st_row == "PENDING", "status=%r" % st_row)
        if audit_id:
            st, j = jpost(op_aud, "/citms/audit/pass/%s" % audit_id, {"auditOpinion": "R2批次1验收通过"})
            check("审核通过接口 code=0", j.get("code") == 0, str(j)[:160])
            db_final = sql("SELECT audit_status FROM %s WHERE id=%s" % (table, rowid))
            check("审核链路：审核通过后 audit_status=APPROVED（审核引擎写入）",
                  db_final == "APPROVED", "落库=%r（期望 APPROVED）" % db_final)
            # 用「可审字段白名单」内的字段验证写回（companyName 在 AuditFieldRegistry
            # 的 INVESTMENT 白名单内；financePerson 不在，故不会被写回）
            db_cn = sql("SELECT company_name FROM %s WHERE id=%s" % (table, rowid))
            check("审核链路：主表可审字段被审核结果写回", db_cn == "审核写回公司",
                  "company_name=%r" % db_cn)

# ══════════════════════════════════════════════════════════════
print("\n--- 1-A：权限改为后端驱动 ---")
# ══════════════════════════════════════════════════════════════
# 断言点：前端 store 的权限来源已切换到 /citms/user/info。
# ① 超管 admin → 后端 admin=true → 前端 hasPermi 应「全放行」
#    （实测 admin 的 permissions 仅 13 项，缺 recycle:restore / home:view / dc:* / stat:*，
#      若前端只查 permissions 集合，超管反而看不到菜单 → 必须走 admin 全放行分支）
op_admin, ja = sess("admin")
check("超管 admin 登录成功", ja.get("code") == 0, str(ja)[:120])
if ja.get("code") == 0:
    info = getj(op_admin, "/citms/user/info")
    data = info.get("data") or {}
    check("超管 admin 标记为 true", data.get("admin") is True, str(data.get("admin")))
    perms = data.get("permissions") or []
    check("超管 permissions 非空（后端确实下发了权限集）", len(perms) > 0, "n=%d" % len(perms))
    # 超管缺的关键权限位 —— 前端必须靠 admin:true 兜底放行
    missing = [p for p in ("citms:recycle:restore", "citms:home:view",
                            "citms:dc:invest", "citms:stat:invest") if p not in perms]
    check("超管 permissions 缺关键位（证实必须走 admin 全放行分支）",
          len(missing) > 0, "缺=%r" % missing)
    # 菜单树接口可用
    nav = getj(op_admin, "/citms/menu/nav")
    check("菜单树接口 code=0", nav.get("code") == 0, str(nav)[:120])

# ② 普通角色：前端权限源 = 后端 permissions（与 sys_role_menu 一致）
for u, role_key in (("reporter1", "citms_reporter"), ("viewer1", "citms_viewer")):
    op_u, ju = sess(u)
    if ju.get("code") != 0:
        check("%s 登录" % u, False, str(ju)[:120])
        continue
    info = getj(op_u, "/citms/user/info")
    d = info.get("data") or {}
    perms = set(d.get("permissions") or [])
    db_perms = set(x for x in sql(
        "SELECT DISTINCT m.perms FROM sys_menu m "
        "JOIN sys_role_menu rm ON rm.menu_id = m.menu_id "
        "JOIN sys_user_role ur ON ur.role_id = rm.role_id "
        "JOIN sys_role r ON r.role_id = ur.role_id "
        "JOIN sys_user u ON u.user_id = ur.user_id "
        "WHERE u.login_name='%s' AND m.perms IS NOT NULL AND m.perms <> ''" % u).split("\n") if x)
    check("%s 权限集与 sys_role_menu 一致" % u, perms == db_perms,
          "接口=%d 库=%d 差异=%r" % (len(perms), len(db_perms), sorted(perms ^ db_perms)[:5]))

# ③ 新建用户（不在 6 个演示账号内）→ 后端权限生效，不再一律 403
NEW_USER = "r2_new_%d" % PID
sql("INSERT INTO sys_user (user_name, login_name, password, salt, dept_id, user_id, "
    "status, del_flag, create_time) SELECT 'R2新用户', '%s', 'salt', 'salt', 201, "
    "COALESCE(MAX(user_id),0)+1, '0', '0', NOW() FROM sys_user" % NEW_USER)
new_id = sql("SELECT user_id FROM sys_user WHERE login_name='%s'" % NEW_USER)
check("新建用户入库", bool(new_id), "user_id=%r" % new_id)
if new_id:
    # 赋 viewer 角色（普通查看员）
    sql("INSERT INTO sys_user_role (user_id, role_id) VALUES (%s, 15)" % new_id)
    # 口令：RuoYi SysPasswordService.encryptPassword = md5(loginName + password + salt)
    # （salt 沿用 111111；不能复制 admin 的 hash —— hash 里含 loginName）
    import hashlib
    pwd_hash = hashlib.md5((NEW_USER + "admin123" + "111111").encode()).hexdigest()
    sql("UPDATE sys_user SET password='%s', salt='111111' WHERE user_id=%s" % (pwd_hash, new_id))
    op_new, jn = sess(NEW_USER)
    check("新建用户登录成功（此前会因不在演示账号表而落 403）",
          jn.get("code") == 0, str(jn)[:160])
    if jn.get("code") == 0:
        info = getj(op_new, "/citms/user/info")
        d = info.get("data") or {}
        check("新建用户拿到后端 permissions", len(d.get("permissions") or []) > 0,
              "n=%d" % len(d.get("permissions") or []))
        check("新建用户 admin 标记为 false", d.get("admin") is False, str(d.get("admin")))

# ══════════════════════════════════════════════════════════════
print("\n--- 清理本用例残留 ---")
# ══════════════════════════════════════════════════════════════
# 每个模块造了 2 行（1 行带 APPROVED + 1 行干净）→ 按唯一键前缀批量删，
# 只删 created 里记的那一行会漏。（唯一键不含 is_deleted，必须物理删）
for name, table, rowid, keycol, keyval in created:
    sql("DELETE FROM citms_audit_change_detail WHERE audit_id IN "
        "(SELECT id FROM citms_audit_record WHERE business_id IN "
        "(SELECT id FROM %s WHERE %s LIKE '%%R2P02%%'))" % (table, keycol))
    sql("DELETE FROM citms_audit_record WHERE business_id IN "
        "(SELECT id FROM %s WHERE %s LIKE '%%R2P02%%')" % (table, keycol))
    sql("DELETE FROM %s WHERE %s LIKE '%%R2P02%%'" % (table, keycol))
if new_id:
    sql("DELETE FROM sys_user_role WHERE user_id=%s" % new_id)
    sql("DELETE FROM sys_user WHERE user_id=%s" % new_id)
print("    → 业务行 %d 条 / 新建用户 1 个已清理" % len(created))

print(f"\n{'='*74}")
print(f"结果: {PASSED} passed, {FAILED} failed")
print(f"{'='*74}")
sys.exit(1 if FAILED else 0)
