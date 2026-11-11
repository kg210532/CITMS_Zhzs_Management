#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""R2 验收修复 · 批次 4-E 验收脚本（P1-9 状态流转矩阵按 C-01 收窄）

裁决 C-01：不允许跨级回退；暂停/搁置只能回到「挂起前的那个正向状态」。

落地机制（两处缺一不可，本脚本同时验证）：
  ① 配置表 `citms_status_transition` 收窄：每个挂起态只剩一条 `to_status='PREV'` 的逆向规则
     （`sql/r4_03_transition_narrow.sql`）；
  ② 服务层 `StatusTransitionGuard` 真正读表拦截（此前这张表在代码里**无人读取**，
     所以「暂停→任意正向态」只是数据上的一句话，没有任何实际拦截能力）。

覆盖断言：
  【INVESTMENT】在谈→签约 ✅ / 在谈→投产 ❌跨级正向 / 签约→暂停 ✅记 prev / 暂停→投产 ❌跨级回退 /
                暂停→签约 ✅清 prev / 无 prev 时回退 ❌
  【CONSTRUCTION】建设中→完结 ✅ / 暂停→完结 ❌跨级回退 / 暂停→建设中 ✅
  【配置表】每个挂起态的 REVERSE 行数恒为 1；无 PAUSED/SHELVED → 任意正向态 的残留规则
  【不牵连】只改其他字段（状态未提交）不受影响

判定原则：真实 HTTP + 真实 MySQL，不 mock。
"""
import os
os.environ["no_proxy"] = "*"; os.environ["NO_PROXY"] = "*"
import urllib.request, urllib.parse, http.cookiejar, json, subprocess, time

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


def jpost(op, path, form):
    b = urllib.parse.urlencode(form).encode()
    q = urllib.request.Request(BASE + path, data=b, method="POST")
    q.add_header("Content-Type", "application/x-www-form-urlencoded")
    q.add_header("X-Requested-With", "XMLHttpRequest")
    try:
        resp = op.open(q, timeout=30)
        return resp.status, json.loads(resp.read().decode("utf-8", "replace"))
    except urllib.error.HTTPError as e:
        try:
            return e.code, json.loads(e.read().decode("utf-8", "replace"))
        except Exception:
            return e.code, {"code": -1, "msg": "http %s" % e.code}
    except Exception as e:
        return 0, {"code": -1, "msg": str(e)}


def getj(op, path):
    q = urllib.request.Request(BASE + path, method="GET")
    q.add_header("X-Requested-With", "XMLHttpRequest")
    try:
        resp = op.open(q, timeout=30)
        return json.loads(resp.read().decode("utf-8", "replace"))
    except urllib.error.HTTPError as e:
        try:
            return json.loads(e.read().decode("utf-8", "replace"))
        except Exception:
            return {"code": -1}
    except Exception as e:
        return {"code": -1, "msg": str(e)}


def set_status(op, path, rid, status):
    """提交编辑，只改状态一个字段（其余字段不传 → 服务端按非空覆盖语义保留库内值）"""
    return jpost(op, path, {"id": str(rid), "projectStatus": status})


def find_id(op, list_path, field, code):
    """按业务编号反查主键（construct/add 只回 toAjax，不回传 id —— P2-2 的 useGeneratedKeys 回传只在招商侧）"""
    j = getj(op, "%s?pageNum=1&pageSize=10&%s=%s" % (list_path, field, urllib.parse.quote(str(code))))
    rows = (j or {}).get("rows") or []
    return rows[0].get("id") if rows else None


print("=" * 78)
print("R2 批次 4-E 验收：P1-9 状态流转（禁止跨级回退）   BASE=%s" % BASE)
print("=" * 78)

op, j = sess("admin_citms")
if j.get("code") != 0:
    print("  ✗ 登录失败：%s" % j)
    raise SystemExit(1)

# ────────────────────────── 【0】配置表形状 ──────────────────────────
print("\n【0】配置表收窄结果（sql/r4_03_transition_narrow.sql）")
bad_reverse = sql("SELECT COUNT(*) FROM citms_status_transition WHERE flow_direction='REVERSE' AND to_status<>'PREV';")
check("残留「挂起态→任意正向态」规则为 0 条", bad_reverse.strip() == "0", "实际=%s" % bad_reverse)
cnt = sql("SELECT GROUP_CONCAT(CONCAT(business_type,'/',from_status,'=',c)) FROM "
          "(SELECT business_type,from_status,COUNT(*) c FROM citms_status_transition "
          "WHERE flow_direction='REVERSE' GROUP BY business_type,from_status) t;")
check("每个挂起态只有 1 条逆向规则（PREV 哨兵）", cnt.count("=1") == 4 and cnt.count("=2") == 0, "实际=%s" % cnt)
sentinel = sql("SELECT COUNT(*) FROM citms_status_transition WHERE flow_direction='REVERSE' AND to_status='PREV';")
check("PREV 哨兵规则共 4 条（INVESTMENT/CONSTRUCTION × PAUSED/SHELVED）", sentinel.strip() == "4", "实际=%s" % sentinel)

# ────────────────────────── 【1】INVESTMENT 全链路 ──────────────────────────
print("\n【1】INVESTMENT：正向推进 / 跨级拦截 / 挂起往返")
code_ts = "R4E%d" % (int(time.time()) % 100000)
st, j = jpost(op, "/citms/invest/add", {
    "projectName": "R4E状态流转测试-" + code_ts, "projectCode": code_ts,
    "investmentAmount": "100", "projectAddress": "测试街道", "financePerson": "张三",
    "financePhone": "13800000002", "generalContractorPerson": "李四",
    "generalContractorProgress": "前期", "projectStatus": "IN_TALK",
})
check("造数：新增招商项目(status=IN_TALK)", j.get("code") == 0, str(j)[:200])
rid = j.get("data") or find_id(op, "/citms/invest/list", "projectCode", code_ts)
check("取到招商项目主键", bool(rid), "data=%s" % j.get("data"))

if rid:
    # 正向：在谈 → 签约
    st, j1 = set_status(op, "/citms/invest/edit", rid, "SIGNED")
    check("正向推进 在谈→签约 允许", j1.get("code") == 0, str(j1)[:200])

    # 跨级正向：签约 → 投产（跳过开工）
    st, j2 = set_status(op, "/citms/invest/edit", rid, "PRODUCING")
    check("跨级正向 签约→投产 被拒", j2.get("code") != 0, "code=%s" % j2.get("code"))
    check("拒绝文案含「不允许的状态流转」", "不允许的状态流转" in (j2.get("msg") or ""), j2.get("msg"))
    check("拒绝文案列出可用目标（开工）", "开工(STARTED)" in (j2.get("msg") or ""), j2.get("msg"))
    db_st = sql("SELECT project_status FROM citms_investment_project WHERE id=%s;" % rid)
    check("被拒后库内状态未被改写（仍为 SIGNED）", db_st.strip() == "SIGNED", "实际=%s" % db_st)

    # 进入挂起：签约 → 暂停，应记 prev_status=SIGNED
    st, j3 = set_status(op, "/citms/invest/edit", rid, "PAUSED")
    check("进入挂起 签约→暂停 允许", j3.get("code") == 0, str(j3)[:200])
    prev_db = sql("SELECT IFNULL(prev_status,'NULL') FROM citms_investment_project WHERE id=%s;" % rid)
    check("进入挂起后 prev_status 记录为 SIGNED", prev_db.strip() == "SIGNED", "实际=%s" % prev_db)

    # 跨级回退：暂停 → 投产（投产是合法正向态，但不是挂起前状态）
    st, j4 = set_status(op, "/citms/invest/edit", rid, "PRODUCING")
    check("跨级回退 暂停→投产 被拒", j4.get("code") != 0, "code=%s" % j4.get("code"))
    check("拒绝文案含「不允许跨级回退」", "不允许跨级回退" in (j4.get("msg") or ""), j4.get("msg"))
    check("拒绝文案指出唯一可回状态（签约）", "签约(SIGNED)" in (j4.get("msg") or ""), j4.get("msg"))

    # 合法回退：暂停 → 签约（挂起前状态）
    st, j5 = set_status(op, "/citms/invest/edit", rid, "SIGNED")
    check("回退到挂起前状态 暂停→签约 允许", j5.get("code") == 0, str(j5)[:200])
    prev_after = sql("SELECT IFNULL(prev_status,'NULL') FROM citms_investment_project WHERE id=%s;" % rid)
    check("回到挂起前状态后 prev_status 已清空", prev_after.strip() == "NULL", "实际=%s" % prev_after)

    # 只改其他字段（不提交状态）不受流转规则牵连
    st, j6 = jpost(op, "/citms/invest/edit", {"id": str(rid), "financePhone": "13800000003"})
    check("只改财务电话（未提交状态）允许", j6.get("code") == 0, str(j6)[:200])
    bank_db = sql("SELECT CONCAT(project_status,'/',IFNULL(prev_status,'NULL')) FROM citms_investment_project WHERE id=%s;" % rid)
    check("未提交状态时状态与 prev 均不变", bank_db.strip() == "SIGNED/NULL", "实际=%s" % bank_db)

    # 无 prev 记录时回退：手工清掉 prev_status 再尝试回退
    set_status(op, "/citms/invest/edit", rid, "PAUSED")
    sql("UPDATE citms_investment_project SET prev_status=NULL WHERE id=%s;" % rid)
    st, j7 = set_status(op, "/citms/invest/edit", rid, "SIGNED")
    check("无 prev_status 记录时回退被拒", j7.get("code") != 0, "code=%s" % j7.get("code"))
    check("拒绝文案含「未记录挂起前的状态」", "未记录挂起前的状态" in (j7.get("msg") or ""), j7.get("msg"))

    # 收尾清理：/remove 是逻辑删除（is_deleted=1），须再物理删一次避免残留占位
    jpost(op, "/citms/invest/remove", {"ids": str(rid)})
    del_flag = sql("SELECT is_deleted FROM citms_investment_project WHERE id=%s;" % rid)
    check("收尾：招商记录已逻辑删除(is_deleted=1)", del_flag.strip() == "1", "实际=%s" % del_flag)
    sql("DELETE FROM citms_investment_project WHERE id=%s;" % rid)
    left = sql("SELECT COUNT(*) FROM citms_investment_project WHERE id=%s;" % rid)
    check("收尾：招商造数已物理清理", left.strip() == "0", "残留=%s" % left)

# ────────────────────────── 【2】CONSTRUCTION 挂起往返 ──────────────────────────
print("\n【2】CONSTRUCTION：建设中→完结 允许 / 暂停→完结 拒绝")
code_c = "R4EC%d" % (int(time.time()) % 100000)
st, j = jpost(op, "/citms/construct/add", {
    "projectName": "R4E建设状态测试-" + code_c, "projectCode": code_c,
    "constructionUnit": "测试建设单位", "projectAddress": "测试街道",
    "projectStatus": "IN_PROGRESS",
})
cid = j.get("data") or find_id(op, "/citms/construct/list", "projectCode", code_c)
check("造数：新增建设项目(status=IN_PROGRESS)", j.get("code") == 0, str(j)[:200])
check("取到建设项目主键", bool(cid), "data=%s" % j.get("data"))

if cid:
    st, k1 = jpost(op, "/citms/construct/edit", {"id": str(cid), "projectStatus": "PAUSED"})
    check("进入挂起 建设中→暂停 允许", k1.get("code") == 0, str(k1)[:200])
    prev_c = sql("SELECT IFNULL(prev_status,'NULL') FROM citms_construction_project WHERE id=%s;" % cid)
    check("建设 prev_status 记录为 IN_PROGRESS", prev_c.strip() == "IN_PROGRESS", "实际=%s" % prev_c)

    st, k2 = jpost(op, "/citms/construct/edit", {"id": str(cid), "projectStatus": "COMPLETED"})
    check("跨级回退 暂停→完结 被拒", k2.get("code") != 0, "code=%s" % k2.get("code"))
    check("建设拒绝文案含「不允许跨级回退」", "不允许跨级回退" in (k2.get("msg") or ""), k2.get("msg"))

    st, k3 = jpost(op, "/citms/construct/edit", {"id": str(cid), "projectStatus": "IN_PROGRESS"})
    check("回退到挂起前状态 暂停→建设中 允许", k3.get("code") == 0, str(k3)[:200])

    jpost(op, "/citms/construct/remove", {"ids": str(cid)})
    del_flag = sql("SELECT is_deleted FROM citms_construction_project WHERE id=%s;" % cid)
    check("收尾：建设记录已逻辑删除(is_deleted=1)", del_flag.strip() == "1", "实际=%s" % del_flag)
    sql("DELETE FROM citms_construction_project WHERE id=%s;" % cid)
    left = sql("SELECT COUNT(*) FROM citms_construction_project WHERE id=%s;" % cid)
    check("收尾：建设造数已物理清理", left.strip() == "0", "残留=%s" % left)

print("\n" + "=" * 78)
print("结果：%d passed, %d failed" % (PASSED, FAILED))
print("=" * 78)
raise SystemExit(1 if FAILED else 0)
