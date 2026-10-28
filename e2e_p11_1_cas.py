#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""P11-1a 审核引擎并发加固 专项验收（DB 级 CAS + 状态回流补偿）

断言清单（对应任务书 4 项硬验收中的 1/3/4 项，第 2 项回归由既有脚本承担）：
  A. 并发双审：auditor1 与 leader1 同时对同一 audit_id POST /citms/audit/pass
     → 恰好 1 个 code=0，另一个报「已被他人审核」
     → 业务主表 version 只 +1（证明 writeBackOnPass 只执行一次）
     → citms_audit_change_detail.is_effective 全部为 1（且明细条数不变）
     → citms_audit_record 只被写一次（auditor_id 恰为其中一个账号）
  B. 事务回滚：伪造 business_id 不存在的 UPDATE 申请 → pass 时 writeBackOnPass 抛异常
     → audit_record.status 仍为 PENDING（CAS 更新被整体回滚，未被写成 APPROVED）
  C. 回流补偿：手工把业务表 audit_status 改回 PENDING 并落一行补偿记录
     → AuditCallbackRetryTask 1 分钟内自动纠正 → 补偿行被删除

原则：真实 HTTP + 真实 MySQL，不做 mock，脚本内不复制业务规则
（并发语义、CAS 判据全部由服务端产生，脚本只读结果）。

前提：后端以 --no-captcha 启动（stop-all.sh && start-all.sh --no-captcha）
数据库：MySQL 5.7 @ 3307（容器 citms-mysql），库 ry
"""
import http.cookiejar
import json
import os
import subprocess
import sys
import threading
import time
import urllib.error
import urllib.parse
import urllib.request

os.environ["no_proxy"] = "*"
os.environ["NO_PROXY"] = "*"
BASE = os.environ.get("CITMS_BASE", "http://127.0.0.1:8081")
PASSWORDS = ["admin123", "admin123"]
TAG = "E2E_P11_1"

# ---------- HTTP helpers ----------
def make_opener():
    cj = http.cookiejar.CookieJar()
    return urllib.request.build_opener(urllib.request.HTTPCookieProcessor(cj))


def req(opener, method, path, form=None):
    url = BASE + path
    data = None
    headers = {"X-Requested-With": "XMLHttpRequest"}
    if form is not None:
        data = urllib.parse.urlencode(form).encode("utf-8")
        headers["Content-Type"] = "application/x-www-form-urlencoded"
    r = urllib.request.Request(url, data=data, method=method, headers=headers)
    try:
        resp = opener.open(r, timeout=30)
        return resp.status, resp.read().decode("utf-8", "replace")
    except urllib.error.HTTPError as e:
        return e.code, e.read().decode("utf-8", "replace")


def jreq(opener, method, path, form=None):
    st, body = req(opener, method, path, form)
    try:
        return st, json.loads(body)
    except Exception:
        return st, {"_raw": body}


def login(opener, user):
    last = None
    for pwd in PASSWORDS:
        st, j = jreq(opener, "POST", "/login",
                     {"username": user, "password": pwd, "rememberMe": "false"})
        if j.get("code") == 0:
            return j.get("code"), j.get("msg")
        last = (j.get("code"), j.get("msg"))
    return last


# ---------- DB helpers ----------
def sql_query(sql):
    result = subprocess.run(
        ["docker", "exec", "citms-mysql", "mysql", "-uroot", "-ppassword", "-D", "ry",
         "--default-character-set=utf8mb4", "-B", "-e", sql],
        capture_output=True, text=True, timeout=60)
    lines = result.stdout.strip().split("\n")
    if len(lines) < 2:
        return []
    headers = lines[0].split("\t")
    return [dict(zip(headers, line.split("\t"))) for line in lines[1:]]


def sql_exec(sql):
    result = subprocess.run(
        ["docker", "exec", "citms-mysql", "mysql", "-uroot", "-ppassword", "-D", "ry",
         "--default-character-set=utf8mb4", "-e", sql],
        capture_output=True, text=True, timeout=60)
    if result.returncode != 0:
        print("  [sql] exec failed: %s" % (result.stderr or "").strip()[:300])
        return False
    return True


def scalar(sql, default=None):
    rows = sql_query(sql)
    if not rows:
        return default
    return list(rows[0].values())[0]


def is_null(v):
    """mysql -B 把 SQL NULL 打印成字符串 'NULL'，判空必须显式覆盖这种情况。"""
    return v is None or v == "" or v == "NULL" or v == "None"


# ---------- assertion tracking ----------
results = []


def check(desc, cond, detail=""):
    results.append((desc, bool(cond), detail))
    print("  [%s] %-58s %s" % ("PASS" if cond else "FAIL", desc, detail))
    return cond


# 测试对象状态（供结束还原；不在脚本里硬编码品牌名，避免覆盖其他用例的基线）
ORIG = {}


def cleanup():
    """删本用例制造的审核记录 / 补偿行，并把业务行还原到用例开始前的样子。"""
    sql_exec("DELETE d FROM citms_audit_change_detail d JOIN citms_audit_record r "
             "ON d.audit_id=r.audit_id WHERE r.apply_reason LIKE 'E2E_P11_1_%';")
    sql_exec("DELETE FROM citms_audit_record WHERE apply_reason LIKE 'E2E_P11_1_%';")
    sql_exec("DELETE FROM citms_audit_callback_retry WHERE business_type='INVESTMENT' "
             "AND business_id>=999999000;")
    if ORIG:
        sql_exec("DELETE FROM citms_audit_callback_retry WHERE business_type='INVESTMENT' "
                 "AND business_id=%d;" % ORIG["id"])
        sql_exec("UPDATE citms_investment_project SET project_name='%s', audit_status='%s' "
                 "WHERE id=%d;" % (ORIG["name"].replace("'", "''"),
                                   ORIG["audit_status"], ORIG["id"]))


print("=" * 78)
print("P11-1a 审核引擎并发加固 专项验收（CAS + 回流补偿）")
print("BASE = %s" % BASE)
print("=" * 78)

# ---------- 准备账号 ----------
op_rep, op_a1, op_l1 = make_opener(), make_opener(), make_opener()
for op, user in ((op_rep, "reporter1"), (op_a1, "auditor1"), (op_l1, "leader1")):
    code, msg = login(op, user)
    if code != 0:
        print("FATAL: %s 登录失败: %s" % (user, msg))
        sys.exit(1)
print("账号就绪：reporter1 / auditor1 / leader1")

cleanup()

# 找一个 reporter1 可见的真实投资项目作为审核对象
rows = sql_query("SELECT id, project_id, project_name FROM ry.citms_investment_project "
                 "WHERE is_deleted=0 AND dept_id=2031 LIMIT 1")
if not rows:
    rows = sql_query("SELECT id, project_id, project_name FROM ry.citms_investment_project "
                     "WHERE is_deleted=0 LIMIT 1")
if not rows:
    print("FATAL: 库中无可用投资项目")
    sys.exit(1)
BIZ_ID = int(rows[0]["id"])
BIZ_PID = rows[0]["project_id"]
base = sql_query("SELECT project_name, audit_status FROM ry.citms_investment_project "
                 "WHERE id=%d;" % BIZ_ID)[0]
ORIG["id"] = BIZ_ID
ORIG["name"] = base["project_name"]
ORIG["audit_status"] = base["audit_status"]
OLD_NAME = ORIG["name"]
NEW_NAME = "%s_并发通过后名称" % TAG
print("审核对象：investment id=%d project_id=%s（当前 audit_status=%s）"
      % (BIZ_ID, BIZ_PID, ORIG["audit_status"]))

# =====================================================================
print("\n--- A. 并发双审（auditor1 vs leader1，同一 audit_id 同时 pass）---")
# =====================================================================
st, j = jreq(op_rep, "POST", "/citms/audit/addAndSubmit", {
    "businessType": "INVESTMENT",
    "businessId": str(BIZ_ID),
    "applyType": "UPDATE",
    "applyReason": "%s_CONC" % TAG,
    "proposedData": json.dumps({"projectName": NEW_NAME}, ensure_ascii=False),
})
if j.get("code") != 0:
    print("FATAL: 提交审核失败: %s" % j)
    sys.exit(1)
AUDIT_ID = j.get("data")
print("  审核记录已提交 id=%s" % AUDIT_ID)

row = sql_query("SELECT version FROM ry.citms_investment_project WHERE id=%d;" % BIZ_ID)[0]
VER_BEFORE = int(row["version"])
DETAIL_CNT_BEFORE = int(scalar(
    "SELECT COUNT(1) FROM ry.citms_audit_change_detail WHERE audit_id="
    "(SELECT audit_id FROM ry.citms_audit_record WHERE id=%d);" % AUDIT_ID, 0))
print("  通过前：主表 version=%d，变更明细 %d 条" % (VER_BEFORE, DETAIL_CNT_BEFORE))

barrier = threading.Barrier(2)
outs = {}


def fire(key, opener):
    barrier.wait()
    outs[key] = jreq(opener, "POST", "/citms/audit/pass/%s" % AUDIT_ID)


t1 = threading.Thread(target=fire, args=("auditor1", op_a1))
t2 = threading.Thread(target=fire, args=("leader1", op_l1))
t1.start(); t2.start(); t1.join(); t2.join()

for k in ("auditor1", "leader1"):
    print("  %-9s -> HTTP %s  %s" % (k, outs[k][0], json.dumps(outs[k][1], ensure_ascii=False)[:160]))

ok_list = [k for k in outs if outs[k][1].get("code") == 0]
fail_list = [k for k in outs if outs[k][1].get("code") != 0]
fail_msg = outs[fail_list[0]][1].get("msg", "") if fail_list else ""

check("A1 恰好 1 个请求成功（code=0）", len(ok_list) == 1,
      "成功=%s" % ok_list)
check("A2 另 1 个请求报「已被他人审核」",
      len(fail_list) == 1 and "已被他人审核" in fail_msg,
      "失败=%s msg=%s" % (fail_list, fail_msg))

row = sql_query("SELECT status, audit_result, auditor_id FROM ry.citms_audit_record WHERE id=%d;" % AUDIT_ID)[0]
check("A3 审核记录状态 APPROVED / PASS", row["status"] == "APPROVED" and row["audit_result"] == "PASS",
      "status=%s result=%s" % (row["status"], row["audit_result"]))
uid_ok = sql_query("SELECT user_id FROM ry.sys_user WHERE login_name='%s';" % ok_list[0])[0]["user_id"] if ok_list else None
check("A4 落库 auditor_id 恰为成功方账号", str(row["auditor_id"]) == str(uid_ok),
      "auditor_id=%s 期望=%s(%s)" % (row["auditor_id"], uid_ok, ok_list[0] if ok_list else "-"))

row = sql_query("SELECT version, project_name FROM ry.citms_investment_project WHERE id=%d;" % BIZ_ID)[0]
VER_AFTER = int(row["version"])
check("A5 主表 version 只 +1（写回只执行一次）", VER_AFTER - VER_BEFORE == 1,
      "before=%d after=%d delta=%d" % (VER_BEFORE, VER_AFTER, VER_AFTER - VER_BEFORE))
check("A6 主表已写回新值", row["project_name"] == NEW_NAME, "project_name=%s" % row["project_name"])

d = sql_query("SELECT COUNT(1) c, SUM(is_effective) eff FROM ry.citms_audit_change_detail "
              "WHERE audit_id=(SELECT audit_id FROM ry.citms_audit_record WHERE id=%d);" % AUDIT_ID)[0]
check("A7 变更明细条数不变且全部 is_effective=1",
      int(d["c"]) == DETAIL_CNT_BEFORE and int(d["eff"] or 0) == int(d["c"]),
      "明细=%s 生效=%s（通过前明细=%d）" % (d["c"], d["eff"], DETAIL_CNT_BEFORE))

# =====================================================================
print("\n--- B. 事务回滚（writeBackOnPass 抛异常 → CAS 更新必须一起回滚）---")
# =====================================================================
FAKE_BIZ_ID = 999999001
st, j = jreq(op_rep, "POST", "/citms/audit/addAndSubmit", {
    "businessType": "INVESTMENT",
    "businessId": str(FAKE_BIZ_ID),
    "applyType": "UPDATE",
    "applyReason": "%s_ROLLBACK" % TAG,
    "proposedData": json.dumps({"projectName": "不存在的业务行"}, ensure_ascii=False),
})
check("B1 伪造 business_id 的审核单可提交（制造后续写回抛异常的前置）", j.get("code") == 0, str(j)[:160])
AUDIT_ID_B = j.get("data")

st, j = jreq(op_a1, "POST", "/citms/audit/pass/%s" % AUDIT_ID_B)
print("  pass 响应：HTTP %s %s" % (st, json.dumps(j, ensure_ascii=False)[:200]))
check("B2 pass 返回业务错误（写回失败）", j.get("code") != 0 and "无法写回" in (j.get("msg") or ""),
      "code=%s msg=%s" % (j.get("code"), j.get("msg")))

row = sql_query("SELECT status, audit_result, auditor_id FROM ry.citms_audit_record WHERE id=%s;" % AUDIT_ID_B)[0]
check("B3 审核记录仍为 PENDING（CAS 更新随事务回滚，未被写成 APPROVED）",
      row["status"] == "PENDING" and is_null(row["audit_result"]) and is_null(row["auditor_id"]),
      "status=%s result=%s auditor=%s" % (row["status"], row["audit_result"], row["auditor_id"]))

retry_rows = sql_query("SELECT business_id, target_status, retry_count FROM ry.citms_audit_callback_retry "
                       "WHERE business_type='INVESTMENT' AND business_id=%d;" % FAKE_BIZ_ID)
check("B4 提交阶段回流未命中已自动登记补偿行（补偿链路在真实失败路径上生效）",
      len(retry_rows) >= 1, "rows=%s" % retry_rows)

# =====================================================================
print("\n--- C. 回流补偿（定时任务 1 分钟内自动纠正）---")
# =====================================================================
sql_exec("UPDATE ry.citms_investment_project SET audit_status='PENDING' WHERE id=%d;" % BIZ_ID)
sql_exec("INSERT INTO ry.citms_audit_callback_retry "
         "(business_type, business_id, target_status, retry_count, status, last_error, create_time, update_time) "
         "VALUES ('INVESTMENT', %d, 'APPROVED', 0, 'WAITING', "
         "'E2E_P11_1 人为制造回流失败', NOW(), NOW());" % BIZ_ID)
print("  已制造不一致：业务表 audit_status=PENDING，补偿表登记 target_status=APPROVED")

t0 = time.time()
fixed = False
final_status = None
while time.time() - t0 < 90:
    time.sleep(5)
    final_status = scalar("SELECT audit_status FROM ry.citms_investment_project WHERE id=%d;" % BIZ_ID)
    left = int(scalar("SELECT COUNT(1) FROM ry.citms_audit_callback_retry "
                      "WHERE business_type='INVESTMENT' AND business_id=%d AND target_status='APPROVED';" % BIZ_ID, 1))
    if final_status == "APPROVED" and left == 0:
        fixed = True
        break
elapsed = time.time() - t0
left_final = int(scalar("SELECT COUNT(1) FROM ry.citms_audit_callback_retry "
                        "WHERE business_type='INVESTMENT' AND business_id=%d AND target_status='APPROVED';" % BIZ_ID, 1))
check("C1 定时任务自动纠正业务表 audit_status", final_status == "APPROVED",
      "audit_status=%s 耗时=%.0fs（上限 90s）" % (final_status, elapsed))
check("C2 补偿行在纠正后被删除（不再残留重试）", left_final == 0, "剩余补偿行=%d" % left_final)

# ---------- 汇总 ----------
print("\n" + "=" * 78)
passed = sum(1 for _, ok, _ in results if ok)
print("结果：%d/%d PASS" % (passed, len(results)))
for desc, ok, detail in results:
    if not ok:
        print("  FAIL: %s | %s" % (desc, detail))
print("=" * 78)

cleanup()
print("测试数据已清理（业务行 project_name / audit_status 已还原为用例开始前的值）")
sys.exit(0 if passed == len(results) else 1)
