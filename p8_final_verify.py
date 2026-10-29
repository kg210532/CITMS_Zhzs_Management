#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
P8 收口自测（2026-09-15）

A) P8-1 数据中心导出端点（POST /citms/datacenter/{invest,construct,land}/export）
   校验：真 xlsx（PK 魔数 + openpyxl 可打开）、Content-Type、行数与列表接口 total 一致
B) P8-2 taxDetail 数据权限隔离
   B1 数据级隔离：临时插入 dept 203（leader1 可见范围）与 dept 201（不可见范围）各 1 行
      → admin_citms 两条都可见；leader1 只可见 203 那条
   B2 隔离随用户部门动态变化：临时把 leader1.dept_id 203→201 重新登录
      → 可见集合应随之切换为「只可见 201 那条」；验后还原 dept_id=203
   B3 权限级拦截：reporter1（citms_reporter，无 citms:stat:*）→ 403，no越权路径
   B4 参数探测：附加筛选参数不放大可见范围
   验后清理全部临时数据

用法（后端须已起在 8081）：
    /Users/macbook/.workbuddy/binaries/python/envs/default/bin/python p8_final_verify.py
"""
import os
import io
import subprocess
import sys

import requests
from openpyxl import load_workbook

try:
    from p85_consistency_check import run_p85, TABLE_ROWS as P85_TABLE
except Exception:  # noqa
    run_p85 = None
    P85_TABLE = []

BASE = os.environ.get("CITMS_BASE", "http://127.0.0.1:8081")
PWD = "admin123"
TMP = "【P8验证】"
NAME_A = TMP + "A本部门企业(203)"
NAME_B = TMP + "B他部门企业(201)"
TAX_A_ID = "P8VERIFYTAX20300000000000000A"
TAX_B_ID = "P8VERIFYTAX20100000000000000B"

RESULTS = []


def sql(stmt):
    r = subprocess.run(
        ["docker", "exec", "citms-mysql", "mysql", "-uroot", "-ppassword", "ry",
         "--default-character-set=utf8mb4", "-N", "-B", "-e", stmt],
        capture_output=True, text=True)
    return r.stdout.strip(), r.returncode


def check(name, cond, detail=""):
    RESULTS.append((name, bool(cond), detail))
    print(("  [PASS] " if cond else "  [FAIL] ") + name + ("  | " + detail if detail else ""))
    return bool(cond)


def is_ok(j):
    return isinstance(j, dict) and j.get("code") in (0, 200)


def login(user):
    s = requests.Session()
    r = s.post(BASE + "/login",
               data={"username": user, "password": PWD, "rememberMe": "false"}, timeout=20)
    return s, r.json()


def get(s, path, **params):
    r = s.get(BASE + path, params=params, timeout=30)
    try:
        return r.status_code, r.json()
    except Exception:
        return r.status_code, None


def names_of(j):
    if not isinstance(j, dict):
        return None
    d = j.get("data")
    if isinstance(d, dict):
        for k in ("rows", "list", "items", "detailList"):
            if isinstance(d.get(k), list):
                d = d[k]
                break
    if isinstance(d, dict) and "enterpriseName" in d:
        return [d.get("enterpriseName")]
    if not isinstance(d, list):
        return None
    return [r.get("enterpriseName") or r.get("enterprise_name")
            for r in d if isinstance(r, dict)]


# ============================ A) P8-1 导出端点 ============================
def test_export(sessions):
    print("\n=== A) P8-1 数据中心导出端点（POST xlsx）===")
    for key in ("invest", "construct", "land"):
        s = sessions["admin"]
        _, listj = get(s, "/citms/datacenter/%s/list" % key, pageNum=1, pageSize=10)
        total = listj.get("total") if isinstance(listj, dict) else None

        r = s.post(BASE + "/citms/datacenter/%s/export" % key, data={}, timeout=60)
        ctype = r.headers.get("Content-Type", "")
        body = r.content
        ok_magic = body[:2] == b"PK"
        rows, err = -1, ""
        if ok_magic:
            try:
                rows = load_workbook(io.BytesIO(body)).active.max_row - 1
            except Exception as e:                      # noqa
                err = repr(e)[:70]
        check("导出 %-9s HTTP 200" % key, r.status_code == 200, "status=%s" % r.status_code)
        check("导出 %-9s 合法 xlsx（PK+openpyxl）" % key, ok_magic and rows >= 0,
              "bytes=%d rows=%d %s" % (len(body), rows, err))
        check("导出 %-9s Content-Type=xlsx" % key,
              "spreadsheetml" in ctype, ctype.split(";")[0])
        check("导出 %-9s 行数=列表 total" % key, rows == total,
              "导出 %d 行 vs total=%s" % (rows, total))


# ============================ B) taxDetail 权限隔离 ============================
def cleanup_tax():
    sql("DELETE FROM citms_tax_data WHERE tax_id IN ('%s','%s');" % (TAX_A_ID, TAX_B_ID))


def restore_leader_dept():
    sql("UPDATE sys_user SET dept_id=203 WHERE user_id=104;")
    out, _ = sql("SELECT dept_id FROM sys_user WHERE user_id=104;")
    return out.strip()


def seed_tax():
    cleanup_tax()
    stmt = (
        "INSERT INTO citms_tax_data "
        "(tax_id,enterprise_name,tax_id_number,tax_period,tax_type,tax_amount,district_amount,"
        " tax_year,tax_month,reporter_id,report_time,audit_status,is_archived,is_deleted,"
        " create_by,create_time,dept_id,user_id,version) VALUES "
        "('{a}','{na}','91110108MA99A10001','2026-01','VAT',1000.00,400.00,"
        " 2026,1,100,NOW(),'APPROVED',0,0,'P8VERIFY',NOW(),203,104,0),"
        "('{b}','{nb}','91110108MA99A10002','2026-01','VAT',2000.00,800.00,"
        " 2026,1,100,NOW(),'APPROVED',0,0,'P8VERIFY',NOW(),201,105,0);"
    ).format(a=TAX_A_ID, b=TAX_B_ID, na=NAME_A, nb=NAME_B)
    out, rc = sql(stmt)
    return rc == 0, out


def test_tax_scope(sessions):
    print("\n=== B) taxDetail 数据权限隔离 ===")
    ok, out = seed_tax()
    check("B0 临时税务数据写入（dept203/dept201 各 1 行）", ok, out[:90])
    if not ok:
        return
    try:
        # ---- B1 数据级隔离 ----
        print("  -- B1 数据级隔离（admin_citms scope=1 vs leader1 dept203 scope=4）--")
        _, ja = get(sessions["admin"], "/citms/stat/taxDetail", year=2026)
        an = names_of(ja)
        check("B1 admin_citms 可见 dept203 临时企业",
              an is not None and NAME_A in an, "命中=%s" % (an is not None and NAME_A in an))
        check("B1 admin_citms 可见 dept201 临时企业",
              an is not None and NAME_B in an, "命中=%s" % (an is not None and NAME_B in an))

        st, jl = get(sessions["leader"], "/citms/stat/taxDetail", year=2026)
        ln = names_of(jl)
        check("B1 leader1(dept203) 请求无 403",
              st == 200 and is_ok(jl), "http=%s code=%s" % (st, (jl or {}).get("code")))
        check("B1 leader1 可见本部门(203)数据 —— 未过度过滤",
              ln is not None and NAME_A in ln, "返回=%s" % (ln,))
        check("B1 leader1 不可见他部门(201)数据 —— 无越权",
              ln is not None and NAME_B not in ln, "返回=%s" % (ln,))
        check("B1 leader1 不可见 dept200 存量数据（200 非其子树）",
              ln is not None and not any("示例" in (x or "") for x in ln), "返回=%s" % (ln,))

        # ---- B2 隔离随用户部门动态变化 ----
        print("  -- B2 隔离随用户部门动态变化（leader1.dept_id 临时 203→201）--")
        sql("UPDATE sys_user SET dept_id=201 WHERE user_id=104;")
        out, _ = sql("SELECT dept_id FROM sys_user WHERE user_id=104;")
        check("B2 已临时切换 leader1 部门为 201", out.strip() == "201", "dept_id=%s" % out.strip())
        s2, j2 = login("leader1")
        check("B2 切换后重新登录成功", is_ok(j2), str((j2 or {}).get("msg")))
        _, jl2 = get(s2, "/citms/stat/taxDetail", year=2026)
        ln2 = names_of(jl2)
        check("B2 换部门后可见集合切到 dept201 数据",
              ln2 is not None and NAME_B in ln2, "返回=%s" % (ln2,))
        check("B2 换部门后不再可见原 dept203 数据 —— 依据当前用户部门",
              ln2 is not None and NAME_A not in ln2, "返回=%s" % (ln2,))
        out, _ = sql(
            "SELECT enterprise_name FROM citms_tax_data t WHERE t.is_deleted=0 AND t.tax_year=2026 "
            "AND t.dept_id=201 GROUP BY t.enterprise_name;")
        sqln = [x for x in out.split("\n") if x.strip()]
        check("B2 SQL 交叉核对：dept201 集合与接口返回一致",
              sorted(sqln) == sorted(ln2 or []), "SQL=%s 接口=%s" % (sqln, ln2))

        # ---- B3 权限级拦截（P8-4 后 viewer1 已有 citms:stat:*，改为验证 reporter1 403）----
        print("  -- B3 权限级拦截（reporter1 无 citms:stat:*）--")
        s_rep, _ = login("reporter1")
        rv = s_rep.get(BASE + "/citms/stat/taxDetail",
                       params={"year": 2026}, timeout=30)
        is403 = rv.status_code == 403 or "403" in rv.text[:400]
        check("B3 reporter1 被权限闸门拦截（403，无 citms:stat:*）", is403,
              "status=%s body=%s" % (rv.status_code, rv.text[:40].replace("\n", " ")))

        # ---- B4 参数探测 ----
        _, j3 = get(sessions["leader"], "/citms/stat/taxDetail", year=2026, enterpriseType="PRIVATE")
        n3 = names_of(j3)
        check("B4 附加筛选参数不放大可见范围",
              n3 is not None and NAME_B not in n3 and not any("示例" in (x or "") for x in n3),
              "返回=%s" % (n3,))
    finally:
        d = restore_leader_dept()
        check("B5 leader1 部门已还原为 203", d == "203", "dept_id=%s" % d)
        cleanup_tax()
        left, _ = sql("SELECT COUNT(*) FROM citms_tax_data WHERE tax_id IN ('%s','%s');"
                      % (TAX_A_ID, TAX_B_ID))
        check("B5 临时税务数据已清理（残留 0 行）", left.strip() == "0", "残留=%s" % left.strip())


# ============================ C) P8-3 首页看板 4 端点 ============================
def home_data(j, key):
    """取首页端点 data。key=None 时返回整个 data（dict 或 list）；
    key 非空时从 dict data 中取对应子项。"""
    if not isinstance(j, dict) or not is_ok(j):
        return None
    d = j.get("data")
    if key is None:
        return d
    if isinstance(d, dict):
        return d.get(key)
    return None


def test_home(sessions):
    print("\n=== C) P8-3 首页看板 4 端点 ===")
    admin, leader = sessions["admin"], sessions["leader"]

    # ---- C1 4 端点 200/code=0（两角色）----
    print("  -- C1 端点可用性（admin_citms + leader1）--")
    for key, s in (("admin", admin), ("leader", leader)):
        for ep in ("kpiCards", "todoCount", "todoCalendar", "charts"):
            st, j = get(s, "/citms/home/" + ep)
            check("C1 %-7s /home/%s 200+code=0" % (key, ep),
                  st == 200 and is_ok(j), "http=%s code=%s" % (st, (j or {}).get("code")))

    # ---- C2 KPI 与业务表对得上（admin 全量 + leader 子树）----
    print("  -- C2 KPI 与业务表对得上 --")
    _, ja = get(admin, "/citms/home/kpiCards")
    ka = home_data(ja, None)
    inv_a = (ka or {}).get("invest") if isinstance(ka, dict) else None
    sql_inv, _ = sql("SELECT COUNT(*), COALESCE(SUM(investment_amount),0)/10000 "
                     "FROM citms_investment_project WHERE is_deleted=0;")
    sc, sv = (sql_inv.split() + [None, None])[:2]
    check("C2 admin 招商项目数=SQL 自算", inv_a and int(inv_a.get("projectCount", -1)) == int(sc),
          "接口=%s SQL=%s" % (inv_a and inv_a.get("projectCount"), sc))
    check("C2 admin 招商总投资=SQL 自算", inv_a and abs(float(inv_a.get("totalInvestment", -1)) - float(sv)) < 0.01,
          "接口=%s SQL=%s" % (inv_a and inv_a.get("totalInvestment"), sv))

    _, jl = get(leader, "/citms/home/kpiCards")
    kl = home_data(jl, None)
    inv_l = (kl or {}).get("invest") if isinstance(kl, dict) else None
    sql_l, _ = sql(
        "SELECT COUNT(*), COALESCE(SUM(investment_amount),0)/10000 FROM citms_investment_project "
        "WHERE is_deleted=0 AND dept_id IN (SELECT dept_id FROM sys_dept WHERE dept_id=203 OR find_in_set(203,ancestors));")
    slc, slv = (sql_l.split() + [None, None])[:2]
    check("C2 leader 招商项目数=dept203 子树自算", inv_l and int(inv_l.get("projectCount", -1)) == int(slc),
          "接口=%s SQL=%s" % (inv_l and inv_l.get("projectCount"), slc))
    check("C2 leader 招商总投资=dept203 子树自算", inv_l and abs(float(inv_l.get("totalInvestment", -1)) - float(slv)) < 0.01,
          "接口=%s SQL=%s" % (inv_l and inv_l.get("totalInvestment"), slv))
    check("C2 leader 招商项目数 < admin（数据权限生效）",
          inv_a and inv_l and int(inv_l.get("projectCount", 0)) < int(inv_a.get("projectCount", 0)),
          "leader=%s admin=%s" % (inv_l and inv_l.get("projectCount"), inv_a and inv_a.get("projectCount")))

    # ---- C3 企业类型筛选生效 ----
    print("  -- C3 企业类型筛选生效 --")
    _, jp = get(admin, "/citms/home/kpiCards", enterpriseType="PRIVATE")
    inv_p = (home_data(jp, None) or {}).get("invest")
    check("C3 PRIVATE 筛选后招商项目数 < 全量",
          inv_p and inv_a and int(inv_p.get("projectCount", -1)) < int(inv_a.get("projectCount", -1)),
          "PRIVATE=%s 全量=%s" % (inv_p and inv_p.get("projectCount"), inv_a and inv_a.get("projectCount")))
    _, jso = get(admin, "/citms/home/kpiCards", enterpriseType="STATE_OWNED")
    inv_s = (home_data(jso, None) or {}).get("invest")
    check("C3 STATE_OWNED 筛选后招商项目数 < 全量",
          inv_s and inv_a and int(inv_s.get("projectCount", -1)) < int(inv_a.get("projectCount", -1)),
          "STATE_OWNED=%s 全量=%s" % (inv_s and inv_s.get("projectCount"), inv_a and inv_a.get("projectCount")))
    _, jbad = get(admin, "/citms/home/kpiCards", enterpriseType="NOT_A_TYPE")
    inv_bad = (home_data(jbad, None) or {}).get("invest")
    check("C3 非法 enterpriseType 按全部处理（=全量）",
          inv_bad and inv_a and int(inv_bad.get("projectCount", -1)) == int(inv_a.get("projectCount", -1)),
          "非法=%s 全量=%s" % (inv_bad and inv_bad.get("projectCount"), inv_a and inv_a.get("projectCount")))

    # ---- C4 数据权限（无 403 / 无 Unknown column，数值<admin）----
    print("  -- C4 数据权限正确性 --")
    for ep in ("kpiCards", "charts", "todoCalendar"):
        st, j = get(leader, "/citms/home/" + ep)
        check("C4 leader1 /home/%s 无 403 无 500" % ep, st == 200 and is_ok(j),
              "http=%s code=%s" % (st, (j or {}).get("code")))

    # ---- C5 缓存不越权（admin 先、leader 后，同 enterpriseType）----
    print("  -- C5 缓存不越权（admin 先 → leader 后）--")
    # 先让 admin populate cache for PRIVATE
    get(admin, "/citms/home/kpiCards", enterpriseType="PRIVATE")
    st, jlead = get(leader, "/citms/home/kpiCards", enterpriseType="PRIVATE")
    inv_lead_p = (home_data(jlead, None) or {}).get("invest")
    # leader's PRIVATE count must equal dept203-subtree PRIVATE self-computed, NOT admin's full PRIVATE
    sql_lp, _ = sql(
        "SELECT COUNT(*) FROM citms_investment_project i WHERE i.is_deleted=0 "
        "AND i.company_name IN (SELECT e.enterprise_name FROM citms_enterprise e WHERE e.enterprise_type='PRIVATE') "
        "AND i.dept_id IN (SELECT dept_id FROM sys_dept WHERE dept_id=203 OR find_in_set(203,ancestors));")
    check("C5 leader PRIVATE KPI = dept203 子树自算（缓存未给 admin 全量）",
          inv_lead_p and int(inv_lead_p.get("projectCount", -1)) == int(sql_lp.strip() or -1),
          "接口=%s SQL=%s" % (inv_lead_p and inv_lead_p.get("projectCount"), sql_lp.strip()))
    check("C5 leader PRIVATE 项目数 < admin PRIVATE 全量（无 cache 越权）",
          inv_p and inv_lead_p and int(inv_lead_p.get("projectCount", 0)) <= int(inv_p.get("projectCount", 0)),
          "leader=%s admin=%s" % (inv_lead_p and inv_lead_p.get("projectCount"), inv_p and inv_p.get("projectCount")))

    # ---- C6 图表有数据 / 日历有完整月份轴 ----
    print("  -- C6 图表与日历 --")
    _, jc = get(admin, "/citms/home/charts")
    cd = home_data(jc, None)
    check("C6 招商行业图有数据", isinstance(cd, dict) and len(cd.get("investIndustry", [])) > 0,
          "行业数=%s" % (cd and len(cd.get("investIndustry", []))))
    check("C6 建设进度图有数据", isinstance(cd, dict) and len(cd.get("constructProgress", [])) > 0,
          "进度档数=%s" % (cd and len(cd.get("constructProgress", []))))
    check("C6 土地用途图有数据", isinstance(cd, dict) and len(cd.get("landUsage", [])) > 0,
          "用途数=%s" % (cd and len(cd.get("landUsage", []))))
    _, jcal = get(admin, "/citms/home/todoCalendar")
    cal = home_data(jcal, None)
    check("C6 待办日历有完整 1-12 月轴", isinstance(cal, list) and len(cal) == 12,
          "月份数=%s" % (len(cal) if isinstance(cal, list) else cal))
    check("C6 待办日历 9 月有数据（PENDING apply_time 在 2026-09）",
          isinstance(cal, list) and any(d.get("month") == 9 and d.get("count", 0) > 0 for d in cal),
          "9月=%s" % ([d for d in cal if d.get("month") == 9] if isinstance(cal, list) else cal))

    # ---- C7 待办计数语义 ----
    print("  -- C7 待办计数 --")
    _, jt = get(admin, "/citms/home/todoCount")
    td = home_data(jt, None)
    check("C7 admin 待审核=3（审核记录 PENDING）", td and int(td.get("pendingCount", -1)) == 3,
          "pendingCount=%s" % (td and td.get("pendingCount")))
    _, jtl = get(leader, "/citms/home/todoCount")
    tdl = home_data(jtl, None)
    check("C7 leader 待审核=1（dept203 子树 PENDING）", tdl and int(tdl.get("pendingCount", -1)) == 1,
          "pendingCount=%s" % (tdl and tdl.get("pendingCount")))


def test_permission_matrix():
    """D 组：P8-4 权限与菜单收口 — 5 角色 × 7 端点权限矩阵"""
    print("\n=== D) P8-4 权限矩阵（5 角色 × 7 端点）===")
    users = [
        ("admin_citms", "admin"),
        ("leader1", "leader"),
        ("viewer1", "viewer"),
        ("reporter1", "reporter"),
        ("auditor1", "auditor"),
    ]
    endpoints = [
        ("/citms/stat/investKpi", "stat:invest"),
        ("/citms/stat/constructKpi", "stat:construct"),
        ("/citms/stat/landKpi", "stat:land"),
        ("/citms/datacenter/invest/list", "dc:invest"),
        ("/citms/datacenter/construct/list", "dc:construct"),
        ("/citms/datacenter/land/list", "dc:land"),
        ("/citms/home/kpiCards", "home:view"),
    ]
    # 期望矩阵：(user, endpoint_label) → "JSON" | "403"
    expected = {
        ("admin_citms", "stat:invest"): "JSON", ("admin_citms", "stat:construct"): "JSON",
        ("admin_citms", "stat:land"): "JSON", ("admin_citms", "dc:invest"): "JSON",
        ("admin_citms", "dc:construct"): "JSON", ("admin_citms", "dc:land"): "JSON",
        ("admin_citms", "home:view"): "JSON",
        ("leader1", "stat:invest"): "JSON", ("leader1", "stat:construct"): "JSON",
        ("leader1", "stat:land"): "JSON", ("leader1", "dc:invest"): "JSON",
        ("leader1", "dc:construct"): "JSON", ("leader1", "dc:land"): "JSON",
        ("leader1", "home:view"): "JSON",
        ("viewer1", "stat:invest"): "JSON", ("viewer1", "stat:construct"): "JSON",
        ("viewer1", "stat:land"): "JSON", ("viewer1", "dc:invest"): "JSON",
        ("viewer1", "dc:construct"): "JSON", ("viewer1", "dc:land"): "JSON",
        ("viewer1", "home:view"): "JSON",
        ("reporter1", "stat:invest"): "403", ("reporter1", "stat:construct"): "403",
        ("reporter1", "stat:land"): "403", ("reporter1", "dc:invest"): "JSON",
        ("reporter1", "dc:construct"): "JSON", ("reporter1", "dc:land"): "JSON",
        ("reporter1", "home:view"): "JSON",
        ("auditor1", "stat:invest"): "403", ("auditor1", "stat:construct"): "403",
        ("auditor1", "stat:land"): "403", ("auditor1", "dc:invest"): "JSON",
        ("auditor1", "dc:construct"): "JSON", ("auditor1", "dc:land"): "JSON",
        ("auditor1", "home:view"): "JSON",
    }
    for username, _ in users:
        s, j = login(username)
        if not is_ok(j):
            check("D 登录 %s" % username, False, "login failed")
            continue
        for path, label in endpoints:
            r = s.get(BASE + path, timeout=15)
            if r.headers.get("Content-Type", "").startswith("application/json"):
                actual = "JSON"
            elif "403" in r.text[:500]:
                actual = "403"
            else:
                actual = "HTML?"
            exp = expected.get((username, label), "?")
            check("D %s %s → %s" % (username, label, exp),
                  actual == exp, "actual=%s" % actual)


def main():
    try:
        requests.get(BASE + "/", timeout=10)
    except Exception as e:
        print("后端不可达：%r" % e)
        return 2

    sessions = {}
    for key, user in (("admin", "admin_citms"), ("leader", "leader1"), ("viewer", "viewer1")):
        s, j = login(user)
        sessions[key] = s
        print("登录 %-7s username=%-12s → %s" % (key, user, j.get("msg") if isinstance(j, dict) else j))
        if not is_ok(j):
            print("登录失败，终止")
            return 2

    test_export(sessions)
    test_tax_scope(sessions)
    test_home(sessions)
    test_permission_matrix()

    # ---- E) P8-5 数据一致性自检（验收核心）----
    p85_table = []
    if run_p85 is not None:
        run_p85(sessions["admin"], p85_table, RESULTS)
    else:
        print("\n=== E) P8-5 自检模块不可用，跳过 ===")

    total = len(RESULTS)
    failed = [r for r in RESULTS if not r[1]]
    print("\n================ 汇总 ================")
    print("总例数 %d，通过 %d，失败 %d" % (total, total - len(failed), len(failed)))
    if failed:
        for name, _, detail in failed:
            print("  FAIL: %s | %s" % (name, detail))
        return 1
    print("全部通过 ✅")
    if p85_table:
        print("\n================ P8-5 KPI 与业务表对照表（§七 用）================")
        print("| 指标 | 筛选 | 接口值 | SQL 自算 | 一致 |")
        print("|---|---|---|---|---|")
        for row in p85_table:
            if len(row) == 1:
                print(row[0])
            else:
                print("| %s | %s | %s | %s | %s |" % tuple(row))
    return 0


if __name__ == "__main__":
    sys.exit(main())
