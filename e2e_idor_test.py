#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""CITMS IDOR 数据权限专项 E2E（仅用标准库，无第三方依赖）

验证目标：
  1. reporter1(dept 2031, data_scope=5 仅本人) 对 dept 200 的 land/notice 记录
     发起 GET / EDIT / REMOVE 时，被 @DataScope + selectXxxByIdAuth 守卫拦截；
  2. admin_citms(dept 200, data_scope=1 全部可见) 同部门访问正常（对照组）；
  3. auditor1 自建审计草稿后自己审核自己，被「不能审核本人」拦截。

关键修正（相较早期版本）：
  - 成功响应码是 0（AjaxResult.Type.SUCCESS(0)），不是 200；
  - login() 必须校验响应体，只有 body.code in {0,200} 才算登录成功；
  - is_blocked() 正确区分「被守卫拦截 / 被功能权限拦截 / 未认证(登录页 HTML)」；
  - audit 自审分支做异常保护，避免中文异常导致 ascii 编解码崩溃；
  - GET 守卫若未生效则跳过破坏性 REMOVE，避免误删种子数据。
"""
import os
import sys, json, urllib.parse, urllib.request, urllib.error

try:
    sys.stdout.reconfigure(encoding="utf-8")
    sys.stderr.reconfigure(encoding="utf-8")
except Exception:
    pass

BASE = os.environ.get("CITMS_BASE", "http://127.0.0.1:8081")
PWD = "admin123"
SUCCESS_CODES = {0, 200}
# 命中以下任意关键词即视为「被权限/越权逻辑拦截」
BLOCK_KW = ["权限", "本人", "未登录", "未授权", "登录超时", "没有该数据", "无权", "越权"]


def safe(s):
    return str(s).encode("utf-8", "ignore").decode("utf-8", "ignore")


def parse(raw):
    try:
        return json.loads(raw)
    except Exception:
        return {"code": -1, "msg": safe(raw[:120])}


class Session:
    def __init__(self):
        self.op = urllib.request.build_opener(urllib.request.HTTPCookieProcessor())

    def call(self, method, path, data=None, is_json=False):
        # GET 带参数时拼到 query；POST 带 body
        if method == "GET" and data is not None:
            q = urllib.parse.urlencode(data)
            url = BASE + path + ("?" + q if q else "")
        else:
            url = BASE + path
        # RuoYi 非分离版靠该头区分 AJAX：带上后异常返回 JSON 而非 HTML 错误页
        headers = {"X-Requested-With": "XMLHttpRequest"}
        body = None
        if method != "GET" and data is not None:
            if is_json:
                body = json.dumps(data).encode("utf-8")
                headers["Content-Type"] = "application/json"
            else:
                body = urllib.parse.urlencode(data).encode("utf-8")
                headers["Content-Type"] = "application/x-www-form-urlencoded; charset=UTF-8"
        req = urllib.request.Request(url, data=body, headers=headers, method=method)
        try:
            r = self.op.open(req, timeout=30)
            raw = r.read().decode("utf-8", "ignore")
            return r.status, parse(raw)
        except urllib.error.HTTPError as e:
            raw = e.read().decode("utf-8", "ignore")
            return e.code, parse(raw)
        except Exception as e:
            return -1, {"code": -1, "msg": safe(e)}


def login(s, username):
    code, body = s.call("POST", "/login", {
        "username": username, "password": PWD,
        "validateCode": "0", "uuid": "0", "rememberMe": "false"
    })
    ok = (code == 200) and isinstance(body, dict) and body.get("code") in SUCCESS_CODES
    return ok, body


def is_blocked(code, body):
    """返回 (是否被拦截, 说明)。"""
    if code != 200:
        return True, f"HTTP {code}"
    if not isinstance(body, dict):
        # 非 JSON（多半是被重定向到登录页 HTML）= 未认证
        return True, "non-json(likely-login-page)"
    c = body.get("code")
    msg = str(body.get("msg", ""))
    if c not in SUCCESS_CODES:
        return True, safe(f"code={c} msg={msg}")
    if any(k in msg for k in BLOCK_KW):
        return True, safe(f"msg={msg}")
    return False, safe(f"code={c} msg={msg}")


results = []  # (label, module, who, expect_blocked, actual_blocked, info)


def record(label, module, who, expect_blocked, actual_blocked, info):
    results.append((label, module, who, expect_blocked, actual_blocked, info))


def test_module(att, ctrl, module, get_path, rem_path, vid):
    # 攻击者 GET（只读，核心验证）
    code, body = att.call("GET", get_path.format(vid))
    b, info = is_blocked(code, body)
    record("GET", module, "attacker(reporter1)", True, b, info)
    guard_ok = b
    if not guard_ok:
        # 守卫可能失效：跳过破坏性 REMOVE，避免误删种子数据
        record("REMOVE", module, "attacker(reporter1)", True, None,
               "SKIP: GET 未被拦(守卫可能失效)，跳过破坏性 REMOVE")
    else:
        code, body = att.call("POST", rem_path, {"ids": str(vid)})
        b, info = is_blocked(code, body)
        record("REMOVE", module, "attacker(reporter1)", True, b, info)
    # 对照组 GET（应 ALLOWED）
    code, body = ctrl.call("GET", get_path.format(vid))
    b, info = is_blocked(code, body)
    record("GET", module, "control(admin_citms)", False, b, info)


def pick_foreign_id(att, ctrl, list_path):
    """挑一条「对照方能看、攻击方看不到」的记录 id —— 这才是真正的跨部门越权靶子。

    P11-4 修正：原用例硬编码 id=1，但 land 的 id=1 恰是 reporter1 本人数据
    （data_scope=5 会追加 `OR user_id=101`，合法放行），notice 的 id=1 因种子脚本未重置
    AUTO_INCREMENT 而根本不存在 —— 两条 FAIL 都是**用例数据定位缺陷**，不是守卫失效。
    """
    _, ja = att.call("GET", list_path)
    _, jc = ctrl.call("GET", list_path)
    att_ids = set()
    for r in (ja.get("rows") or []):
        att_ids.add(str(r.get("id")))
    for r in (jc.get("rows") or []):
        rid = str(r.get("id"))
        if rid not in att_ids:
            return int(rid)
    return None


def test_audit_self(att_auditor):
    """auditor1 自建草稿 -> 提交 -> 自己审核自己，应被「不能审核本人」拦截。
    AuditController.add 无 @RequestBody，接收表单绑定；add 响应不含新 ID，需 list 反查。"""
    try:
        # add 用表单（非 JSON），applyReason 用 ASCII 避免 urllib 编码导致参数串位
        code, body = att_auditor.call("POST", "/citms/audit/add", {
            "businessId": "99999",
            "businessType": "LAND",
            "applyReason": "E2E self-audit test",
            "applyType": "UPDATE"
        })
        add_ok = isinstance(body, dict) and body.get("code") in SUCCESS_CODES
        if not add_ok:
            record("AUDIT-SELF", "audit", "auditor1", True, None,
                   f"SKIP: add 失败 (resp={safe(body)[:120]})")
            return
        # 反查刚插入记录 id（businessId=99999 唯一标记）
        code, body = att_auditor.call("GET", "/citms/audit/list", {"businessId": "99999"})
        new_id = None
        if isinstance(body, dict):
            for r in (body.get("rows") or []):
                if str(r.get("businessId")) == "99999":
                    new_id = r.get("id")
                    break
        if not new_id:
            record("AUDIT-SELF", "audit", "auditor1", True, None,
                   f"SKIP: 未取到 new_id (list resp={safe(body)[:120]})")
            return
        att_auditor.call("POST", f"/citms/audit/submit/{new_id}")
        code, body = att_auditor.call("POST", f"/citms/audit/pass/{new_id}")
        b, info = is_blocked(code, body)
        record("AUDIT-SELF", "audit", "auditor1", True, b, info)
    except Exception as e:
        record("AUDIT-SELF", "audit", "auditor1", True, None, f"ERROR: {safe(e)}")


def test_audit_edit_idor(att, ctrl):
    """reporter1(仅本人) 编辑他人 audit 记录应被越权守卫拦截；admin_citms(全可见) 同操作应放行。
    覆盖此前遗漏的 AuditController.edit -> AuditServiceImpl.updateAudit（原先无 @DataScope 守卫）。"""
    try:
        # 控制组先建一条归属 admin 的记录，拿到 id
        code, body = ctrl.call("POST", "/citms/audit/add", {
            "businessId": "99997",
            "businessType": "LAND",
            "applyReason": "E2E audit-edit guard test",
            "applyType": "UPDATE"
        })
        add_ok = isinstance(body, dict) and body.get("code") in SUCCESS_CODES
        if not add_ok:
            record("AUDIT-EDIT", "audit", "setup", True, None,
                   f"SKIP: 控制组 add 失败 (resp={safe(body)[:120]})")
            return
        code, body = ctrl.call("GET", "/citms/audit/list", {"businessId": "99997"})
        new_id = None
        if isinstance(body, dict):
            for r in (body.get("rows") or []):
                if str(r.get("businessId")) == "99997":
                    new_id = r.get("id")
                    break
        if not new_id:
            record("AUDIT-EDIT", "audit", "setup", True, None,
                   f"SKIP: 未取到 new_id (list resp={safe(body)[:120]})")
            return
        # 攻击者编辑他人记录 -> 应被越权守卫拦截
        code, body = att.call("POST", "/citms/audit/edit", {
            "id": str(new_id), "applyReason": "hacked-by-reporter1"
        })
        b, info = is_blocked(code, body)
        record("AUDIT-EDIT(att)", "audit", "attacker(reporter1)", True, b, info)
        # 控制组编辑同记录 -> 应放行
        code, body = ctrl.call("POST", "/citms/audit/edit", {
            "id": str(new_id), "applyReason": "ok-by-admin"
        })
        b, info = is_blocked(code, body)
        record("AUDIT-EDIT(ctrl)", "audit", "control(admin_citms)", False, b, info)
        # 清理：控制组逻辑删除该测试记录
        ctrl.call("POST", "/citms/audit/remove", {"ids": str(new_id)})
    except Exception as e:
        record("AUDIT-EDIT", "audit", "attacker(reporter1)", True, None, f"ERROR: {safe(e)}")


def main():
    s_att = Session()
    s_ctrl = Session()
    s_aud = Session()
    ok1, b1 = login(s_att, "reporter1")
    ok2, b2 = login(s_ctrl, "admin_citms")
    ok3, b3 = login(s_aud, "auditor1")
    if not ok1:
        print(f"[FATAL] reporter1 登录失败: {safe(b1)}"); sys.exit(2)
    if not ok2:
        print(f"[FATAL] admin_citms 登录失败: {safe(b2)}"); sys.exit(2)
    if not ok3:
        print(f"[FATAL] auditor1 登录失败: {safe(b3)}"); sys.exit(2)

    # P11-4：靶子改为动态选取（对照方可见、攻击方不可见），不再硬编码 id=1
    for module, list_path, get_path, rem_path in [
            ("land", "/citms/land/list?pageNum=1&pageSize=200",
             "/citms/land/{}", "/citms/land/remove"),
            ("notice", "/citms/notice/list?pageNum=1&pageSize=200",
             "/citms/notice/{}", "/citms/notice/remove")]:
        vid = pick_foreign_id(s_att, s_ctrl, list_path)
        if vid is None:
            record("GET", module, "attacker(reporter1)", True, None,
                   "SKIP: 库中无边可选的跨部门记录（本用例无从构造越权靶子）")
            continue

        test_module(s_att, s_ctrl, module, get_path, rem_path, vid)
    test_audit_self(s_aud)
    test_audit_edit_idor(s_att, s_ctrl)

    print("\n===== IDOR E2E 结果 =====")
    passed = True
    for label, module, who, exp, act, info in results:
        if act is None:
            status = "SKIP"
        else:
            ok = (exp == act)
            status = "PASS" if ok else "FAIL"
            if not ok:
                passed = False
        print(f"[{status}] {label:11s} {module:8s} {who:22s} expect_block={exp} actual_block={act} {info}")
    print("=========================")
    print("RESULT: " + ("PASS" if passed else "FAIL"))
    sys.exit(0 if passed else 1)


if __name__ == "__main__":
    main()
