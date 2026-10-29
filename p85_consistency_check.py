#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
P8-5 数据一致性自检（验收核心，2026-09-16）

口径来源：StatMapper.xml（SQL 列映射）+ 端点实测响应字段名。
admin_citms = data_scope=1（全量，无 dataScope 注入）→ 接口值应 == 直接业务表 SELECT。

E1  KPI 与业务表对得上：9 个统计端点 + 首页 4 KPI 卡，直接 SQL COUNT/SUM 交叉核对
E2  切换企业类型筛选生效：PRIVATE 下 KPI（招商/建设/土地）随之变化
E3  每个图表有数据：trend 序列 / 分布图非空且骨架完整

用法（后端须已起在 8081，且 --no-captcha）：
    python p85_consistency_check.py
"""
import os
import json
import subprocess

import requests

BASE = os.environ.get("CITMS_BASE", "http://127.0.0.1:8081")
RESULTS = []
TABLE_ROWS = []   # (指标, 筛选, 接口值, SQL自算, 一致)


def sql(stmt):
    r = subprocess.run(
        ["docker", "exec", "citms-mysql", "mysql", "-uroot", "-ppassword", "ry",
         "--default-character-set=utf8mb4", "-N", "-B", "-e", stmt],
        capture_output=True, text=True)
    return r.stdout.strip()


def check(name, cond, detail=""):
    RESULTS.append((name, bool(cond), detail))
    print(("  [PASS] " if cond else "  [FAIL] ") + name + ("  | " + detail if detail else ""))
    return bool(cond)


def is_ok(j):
    return isinstance(j, dict) and j.get("code") in (0, 200)


def login(user, pwd="admin123"):
    s = requests.Session()
    s.post(BASE + "/login", data={"username": user, "password": pwd, "rememberMe": "false"}, timeout=20)
    return s


def data(s, path, **params):
    r = s.get(BASE + path, params=params or None, timeout=30)
    try:
        j = r.json()
    except Exception:
        return None
    if not is_ok(j):
        return None
    return j.get("data")


def close(a, b, tol=0.01):
    try:
        return abs(float(a) - float(b)) <= tol
    except (TypeError, ValueError):
        return False


# 企业类型 JOIN 片段（复现 Mapper 的 JOIN 方式，保证与端点同口径）
ET_INVEST = ("LEFT JOIN citms_enterprise e ON i.company_name = e.enterprise_name "
             "AND e.enterprise_type = '%s' AND i.is_deleted = 0")
ET_CONSTRUCT = ("JOIN citms_investment_project ip ON ip.id = c.investment_project_id AND ip.is_deleted = 0 "
                "JOIN citms_enterprise e ON ip.company_name = e.enterprise_name AND e.enterprise_type = '%s'")
ET_LAND = ("LEFT JOIN citms_enterprise e ON l.transferee = e.enterprise_name "
           "AND e.enterprise_type = '%s' AND l.is_deleted = 0")


def e1_invest_kpi(s, table):
    """招商 KPI：无参 + enterpriseType=PRIVATE"""
    table.append(["--- 招商 KPI（citms_investment_project）---"])
    # 无参
    d = data(s, "/citms/stat/investKpi")
    inv = d if isinstance(d, dict) else {}
    q = ("SELECT COUNT(*), COALESCE(SUM(investment_amount),0)/10000, "
         "COALESCE(SUM(received_amount),0)/10000, COALESCE(SUM(paid_amount),0)/10000, "
         "SUM(CASE WHEN is_completed=1 THEN 1 ELSE 0 END) FROM citms_investment_project WHERE is_deleted=0;")
    cnt, tinv, trece, tpaid, comp = sql(q).split()
    rows = [
        ("investKpi 项目数", "无参", inv.get("projectCount"), cnt,
         int(inv.get("projectCount", -1)) == int(cnt)),
        ("investKpi 总投资(万)", "无参", inv.get("totalInvestment"), tinv, close(inv.get("totalInvestment"), tinv)),
        ("investKpi 到位(万)", "无参", inv.get("totalReceived"), trece, close(inv.get("totalReceived"), trece)),
        ("investKpi 支付(万)", "无参", inv.get("totalPaid"), tpaid, close(inv.get("totalPaid"), tpaid)),
        ("investKpi 完成数", "无参", inv.get("completedCount"), comp,
         int(inv.get("completedCount", -1)) == int(comp)),
    ]
    for label, cond_sql, iface, ssql, ok in rows:
        table.append([label, cond_sql, iface, ssql, "✅" if ok else "❌"])
        check("E1 %s = SQL 自算" % label, ok, "接口=%s SQL=%s" % (iface, ssql))
    # PRIVATE
    d = data(s, "/citms/stat/investKpi", enterpriseType="PRIVATE")
    inv = d if isinstance(d, dict) else {}
    q = ("SELECT COUNT(*), COALESCE(SUM(i.investment_amount),0)/10000 FROM citms_investment_project i "
         "LEFT JOIN citms_enterprise e ON i.company_name=e.enterprise_name "
         "WHERE i.is_deleted=0 AND e.enterprise_type='PRIVATE';")
    cnt, tinv = sql(q).split()
    table.append(["investKpi 项目数", "PRIVATE", inv.get("projectCount"), cnt,
                  "✅" if int(inv.get("projectCount", -1)) == int(cnt) else "❌"])
    table.append(["investKpi 总投资(万)", "PRIVATE", inv.get("totalInvestment"), tinv,
                  "✅" if close(inv.get("totalInvestment"), tinv) else "❌"])
    check("E1 investKpi 项目数(PRIVATE)=SQL", int(inv.get("projectCount", -1)) == int(cnt),
          "接口=%s SQL=%s" % (inv.get("projectCount"), cnt))
    check("E1 investKpi 总投资(PRIVATE)=SQL", close(inv.get("totalInvestment"), tinv),
          "接口=%s SQL=%s" % (inv.get("totalInvestment"), tinv))
    return inv.get("projectCount")


def e1_construct_kpi(s, table):
    table.append(["--- 建设 KPI（citms_construction_project）---"])
    d = data(s, "/citms/stat/constructKpi")
    c = d if isinstance(d, dict) else {}
    q = ("SELECT COUNT(*), COALESCE(SUM(total_investment),0)/10000, "
         "COALESCE(SUM(paid_amount),0)/10000, SUM(CASE WHEN is_completed=1 THEN 1 ELSE 0 END) "
         "FROM citms_construction_project WHERE is_deleted=0;")
    cnt, tinv, tpaid, comp = sql(q).split()
    for label, iface, ssql, ok in [
        ("constructKpi 项目数", c.get("projectCount"), cnt, int(c.get("projectCount", -1)) == int(cnt)),
        ("constructKpi 总投资(万)", c.get("totalInvestment"), tinv, close(c.get("totalInvestment"), tinv)),
        ("constructKpi 支付(万)", c.get("totalPaid"), tpaid, close(c.get("totalPaid"), tpaid)),
        ("constructKpi 完成数", c.get("completedCount"), comp, int(c.get("completedCount", -1)) == int(comp)),
    ]:
        table.append([label, "无参", iface, ssql, "✅" if ok else "❌"])
        check("E1 %s = SQL 自算" % label, ok, "接口=%s SQL=%s" % (iface, ssql))
    # PRIVATE
    d = data(s, "/citms/stat/constructKpi", enterpriseType="PRIVATE")
    c = d if isinstance(d, dict) else {}
    q = ("SELECT COUNT(*), COALESCE(SUM(c.total_investment),0)/10000 FROM citms_construction_project c "
         "JOIN citms_investment_project ip ON ip.id=c.investment_project_id AND ip.is_deleted=0 "
         "JOIN citms_enterprise e ON ip.company_name=e.enterprise_name "
         "WHERE c.is_deleted=0 AND e.enterprise_type='PRIVATE';")
    cnt, tinv = sql(q).split()
    table.append(["constructKpi 项目数", "PRIVATE", c.get("projectCount"), cnt,
                  "✅" if int(c.get("projectCount", -1)) == int(cnt) else "❌"])
    check("E1 constructKpi 项目数(PRIVATE)=SQL", int(c.get("projectCount", -1)) == int(cnt),
          "接口=%s SQL=%s" % (c.get("projectCount"), cnt))
    check("E1 constructKpi 总投资(PRIVATE)=SQL", close(c.get("totalInvestment"), tinv),
          "接口=%s SQL=%s" % (c.get("totalInvestment"), tinv))
    return c.get("projectCount")


def e1_land_kpi(s, table):
    table.append(["--- 土地 KPI（citms_land_transfer）---"])
    d = data(s, "/citms/stat/landKpi")
    l = d if isinstance(d, dict) else {}
    q = ("SELECT COUNT(*), COALESCE(SUM(land_area),0), "
         "COALESCE(SUM(transaction_price),0)/10000, COALESCE(SUM(paid_amount),0)/10000 "
         "FROM citms_land_transfer WHERE is_deleted=0;")
    cnt, area, price, paid = sql(q).split()
    for label, iface, ssql, ok in [
        ("landKpi 宗数", l.get("landCount"), cnt, int(l.get("landCount", -1)) == int(cnt)),
        ("landKpi 面积", l.get("totalArea"), area, close(l.get("totalArea"), area)),
        ("landKpi 成交额(万)", l.get("totalTransactionPrice"), price, close(l.get("totalTransactionPrice"), price)),
        ("landKpi 支付(万)", l.get("totalPaid"), paid, close(l.get("totalPaid"), paid)),
    ]:
        table.append([label, "无参", iface, ssql, "✅" if ok else "❌"])
        check("E1 %s = SQL 自算" % label, ok, "接口=%s SQL=%s" % (iface, ssql))
    # PRIVATE
    d = data(s, "/citms/stat/landKpi", enterpriseType="PRIVATE")
    l = d if isinstance(d, dict) else {}
    q = ("SELECT COUNT(*), COALESCE(SUM(l.land_area),0) FROM citms_land_transfer l "
         "LEFT JOIN citms_enterprise e ON l.transferee=e.enterprise_name "
         "WHERE l.is_deleted=0 AND e.enterprise_type='PRIVATE';")
    cnt, area = sql(q).split()
    table.append(["landKpi 宗数", "PRIVATE", l.get("landCount"), cnt,
                  "✅" if int(l.get("landCount", -1)) == int(cnt) else "❌"])
    check("E1 landKpi 宗数(PRIVATE)=SQL", int(l.get("landCount", -1)) == int(cnt),
          "接口=%s SQL=%s" % (l.get("landCount"), cnt))
    check("E1 landKpi 面积(PRIVATE)=SQL", close(l.get("totalArea"), area),
          "接口=%s SQL=%s" % (l.get("totalArea"), area))
    return l.get("landCount")


def e1_tax_detail(s, table):
    table.append(["--- 税务明细（citms_tax_data）---"])
    d = data(s, "/citms/stat/taxDetail")
    d = d if isinstance(d, list) else []
    q = ("SELECT COUNT(DISTINCT enterprise_name), COALESCE(SUM(tax_amount),0)/10000, "
         "COALESCE(SUM(district_amount),0)/10000 FROM citms_tax_data WHERE is_deleted=0;")
    ec, tax, dist = sql(q).split()
    s_tax = round(sum(float(r.get("taxAmount", 0)) for r in d), 4)
    s_dist = round(sum(float(r.get("districtAmount", 0)) for r in d), 4)
    ok1 = len(d) == int(ec)
    ok2 = close(s_tax, tax)
    ok3 = close(s_dist, dist)
    table.append(["taxDetail 企业数", "无参", len(d), ec, "✅" if ok1 else "❌"])
    table.append(["taxDetail 税额合计(万)", "无参", round(s_tax, 4), tax, "✅" if ok2 else "❌"])
    table.append(["taxDetail 区级合计(万)", "无参", round(s_dist, 4), dist, "✅" if ok3 else "❌"])
    check("E1 taxDetail 企业数=SQL", ok1, "接口=%s SQL=%s" % (len(d), ec))
    check("E1 taxDetail 税额合计=SQL", ok2, "接口=%s SQL=%s" % (s_tax, tax))
    check("E1 taxDetail 区级合计=SQL", ok3, "接口=%s SQL=%s" % (s_dist, dist))


def e1_construct_progress(s, table):
    table.append(["--- 建设进度分布 ---"])
    d = data(s, "/citms/stat/constructProgress")
    dist = (d or {}).get("progress") if isinstance(d, dict) else None
    dist = dist if isinstance(dist, list) else []
    total = sum(int(r.get("count", 0)) for r in dist)
    q = "SELECT COUNT(*) FROM citms_construction_project WHERE is_deleted=0;"
    cnt = sql(q)
    ok = total == int(cnt)
    table.append(["constructProgress 进度档合计", "无参", total, cnt, "✅" if ok else "❌"])
    check("E1 constructProgress 进度档合计=SQL 总项目数", ok, "接口=%s SQL=%s" % (total, cnt))


def e1_industry_analysis(s, table):
    table.append(["--- 行业分析（建设 → 招商行业）---"])
    d = data(s, "/citms/stat/industryAnalysis")
    d = d if isinstance(d, list) else []
    total = sum(int(r.get("count", 0)) for r in d)
    q = ("SELECT COUNT(*) FROM citms_construction_project c JOIN citms_investment_project i "
         "ON i.id=c.investment_project_id AND i.is_deleted=0 WHERE c.is_deleted=0;")
    cnt = sql(q)
    ok = total == int(cnt)
    table.append(["industryAnalysis 行业合计", "无参", total, cnt, "✅" if ok else "❌"])
    check("E1 industryAnalysis 行业合计=SQL 建设×招商 JOIN 数", ok, "接口=%s SQL=%s" % (total, cnt))


def e1_land_usage(s, table):
    table.append(["--- 土地用途结构 ---"])
    d = data(s, "/citms/stat/landUsage")
    nat = (d or {}).get("landNature") if isinstance(d, dict) else None
    nat = nat if isinstance(nat, list) else []
    total = sum(int(r.get("count", 0)) for r in nat)
    q = "SELECT COUNT(*) FROM citms_land_transfer WHERE is_deleted=0;"
    cnt = sql(q)
    ok = total == int(cnt)
    table.append(["landUsage 用途档合计", "无参", total, cnt, "✅" if ok else "❌"])
    check("E1 landUsage 用途档合计=SQL 总宗数", ok, "接口=%s SQL=%s" % (total, cnt))


def e1_home_kpi(s, table):
    table.append(["--- 首页 KPI 卡（/citms/home/kpiCards，复用业务表口径）---"])
    d = data(s, "/citms/home/kpiCards")
    d = d if isinstance(d, dict) else {}
    inv = d.get("invest") or {}
    con = d.get("construct") or {}
    land = d.get("land") or {}
    tax = d.get("tax") or {}
    # invest
    q = ("SELECT COUNT(*), COALESCE(SUM(investment_amount),0)/10000 FROM citms_investment_project WHERE is_deleted=0;")
    cnt, tinv = sql(q).split()
    table.append(["home invest 项目数", "无参", inv.get("projectCount"), cnt,
                  "✅" if int(inv.get("projectCount", -1)) == int(cnt) else "❌"])
    check("E1 home invest 项目数=SQL", int(inv.get("projectCount", -1)) == int(cnt),
          "接口=%s SQL=%s" % (inv.get("projectCount"), cnt))
    # construct
    q = "SELECT COUNT(*) FROM citms_construction_project WHERE is_deleted=0;"
    cnt = sql(q)
    table.append(["home construct 项目数", "无参", con.get("projectCount"), cnt,
                  "✅" if int(con.get("projectCount", -1)) == int(cnt) else "❌"])
    check("E1 home construct 项目数=SQL", int(con.get("projectCount", -1)) == int(cnt),
          "接口=%s SQL=%s" % (con.get("projectCount"), cnt))
    # land
    q = "SELECT COUNT(*) FROM citms_land_transfer WHERE is_deleted=0;"
    cnt = sql(q)
    table.append(["home land 宗数", "无参", land.get("landCount"), cnt,
                  "✅" if int(land.get("landCount", -1)) == int(cnt) else "❌"])
    check("E1 home land 宗数=SQL", int(land.get("landCount", -1)) == int(cnt),
          "接口=%s SQL=%s" % (land.get("landCount"), cnt))
    # tax (enterprise count)
    q = "SELECT COUNT(DISTINCT enterprise_name) FROM citms_tax_data WHERE is_deleted=0;"
    ec = sql(q)
    table.append(["home tax 企业数", "无参", tax.get("enterpriseCount"), ec,
                  "✅" if int(tax.get("enterpriseCount", -1)) == int(ec) else "❌"])
    check("E1 home tax 企业数=SQL", int(tax.get("enterpriseCount", -1)) == int(ec),
          "接口=%s SQL=%s" % (tax.get("enterpriseCount"), ec))


def e1_trend_skeleton(s, table):
    """趋势骨架：无参应返回 12 行、月份 1-12；各月值之和 = 全年聚合"""
    table.append(["--- 趋势骨架（X 轴固定 1-12 月）---"])
    for ep, key, label, sqlsum in [
        ("/citms/stat/investTrend", "signAmount", "investTrend 签约额",
         "SELECT COALESCE(SUM(investment_amount),0)/10000 FROM citms_investment_project WHERE is_deleted=0 AND sign_time IS NOT NULL;"),
        ("/citms/stat/landTrend", "amount", "landTrend 成交额",
         "SELECT COALESCE(SUM(transaction_price),0)/10000 FROM citms_land_transfer WHERE is_deleted=0 AND report_time IS NOT NULL;"),
    ]:
        d = data(s, ep)
        d = d if isinstance(d, list) else []
        months = [r.get("month") for r in d]
        total = round(sum(float(r.get(key, 0)) for r in d), 3)
        ssum = float(sql(sqlsum) or 0)
        ok_skel = months == list(range(1, 13))
        ok_sum = close(total, ssum, tol=0.5)
        table.append([label, "无参(骨架)", "%d 行/月%s" % (len(d), months[:3] and "1..12"),
                      "Σ=%s" % ssum, "✅" if (ok_skel and ok_sum) else "❌"])
        check("E1 %s 12 行骨架完整(1-12月)" % label, ok_skel, "月份=%s" % months)
        check("E1 %s 各月之和=全年聚合(±0.5)" % label, ok_sum, "Σ接口=%s ΣSQL=%s" % (total, ssum))


def e2_filter_changes(s, table):
    """企业类型筛选生效：PRIVATE 下 KPI 变化（且与 SQL 自算一致）"""
    table.append(["--- 企业类型筛选生效（PRIVATE vs 全量）---"])
    cases = [
        ("/citms/stat/investKpi", "projectCount", "招商项目数",
         "SELECT COUNT(*) FROM citms_investment_project i LEFT JOIN citms_enterprise e "
         "ON i.company_name=e.enterprise_name WHERE i.is_deleted=0 AND e.enterprise_type='PRIVATE';"),
        ("/citms/stat/constructKpi", "projectCount", "建设项目数",
         "SELECT COUNT(*) FROM citms_construction_project c JOIN citms_investment_project ip "
         "ON ip.id=c.investment_project_id AND ip.is_deleted=0 JOIN citms_enterprise e "
         "ON ip.company_name=e.enterprise_name WHERE c.is_deleted=0 AND e.enterprise_type='PRIVATE';"),
        ("/citms/stat/landKpi", "landCount", "土地宗数",
         "SELECT COUNT(*) FROM citms_land_transfer l LEFT JOIN citms_enterprise e "
         "ON l.transferee=e.enterprise_name WHERE l.is_deleted=0 AND e.enterprise_type='PRIVATE';"),
    ]
    for ep, field, label, q in cases:
        full = data(s, ep)
        priv = data(s, ep, enterpriseType="PRIVATE")
        fv = (full or {}).get(field)
        pv = (priv or {}).get(field)
        ssv = int(sql(q))
        changed = pv is not None and fv is not None and pv < fv
        match = pv == ssv
        table.append(["%s 筛选生效" % label, "PRIVATE", pv, "全量=%s/SQL=%s" % (fv, ssv),
                      "✅" if (changed and match) else "❌"])
        check("E2 %s PRIVATE 筛选生效且=SQL" % label, changed and match,
              "全量=%s PRIVATE=%s SQL=%s" % (fv, pv, ssv))
    # 首页 KPI 卡筛选也生效
    full = (data(s, "/citms/home/kpiCards") or {}).get("invest") or {}
    priv = (data(s, "/citms/home/kpiCards", enterpriseType="PRIVATE") or {}).get("invest") or {}
    fv, pv = full.get("projectCount"), priv.get("projectCount")
    changed = pv is not None and fv is not None and pv < fv
    table.append(["home KPI 招商项目数", "PRIVATE", pv, "全量=%s" % fv, "✅" if changed else "❌"])
    check("E2 首页 KPI 卡 PRIVATE 筛选生效", changed, "全量=%s PRIVATE=%s" % (fv, pv))


def e3_charts_have_data(s, table):
    """每个图表有数据（非空）；空档给出 emptyHint 而非白屏"""
    table.append(["--- 图表有数据（非空）---"])
    # 首页图表
    d = data(s, "/citms/home/charts")
    d = d if isinstance(d, dict) else {}
    for key, label in [("investIndustry", "首页 招商行业图"), ("constructProgress", "首页 建设进度图"),
                       ("landUsage", "首页 土地用途图")]:
        lst = d.get(key)
        lst = lst if isinstance(lst, list) else []
        ok = len(lst) > 0
        table.append([label, "无参", "非空(%d 项)" % len(lst), "—", "✅" if ok else "❌"])
        check("E3 %s 有数据" % label, ok, "项数=%d" % len(lst))
    # 建设进度空档提示
    cp = data(s, "/citms/stat/constructProgress")
    hint = (cp or {}).get("emptyHint") if isinstance(cp, dict) else None
    check("E3 建设进度空档给出 emptyHint（非白屏）", isinstance(hint, str) and len(hint) > 0,
          "hint=%s" % (hint,))
    table.append(["建设进度 emptyHint", "无参", "有提示" if hint else "缺失", "—",
                  "✅" if hint else "❌"])
    # 趋势 12 行骨架（每个趋势图有完整轴）
    for ep, label in [("/citms/stat/investTrend", "招商趋势图"), ("/citms/stat/landTrend", "土地趋势图")]:
        d = data(s, ep)
        d = d if isinstance(d, list) else []
        ok = len(d) == 12
        table.append([label, "无参", "%d 行" % len(d), "12 行", "✅" if ok else "❌"])
        check("E3 %s 有完整 12 行轴" % label, ok, "行数=%d" % len(d))


def run_p85(s, table=None, result_sink=None):
    """table: 累积对照行的列表；result_sink: 父脚本的 RESULTS（被 import 时传入以合并计数）。"""
    global TABLE_ROWS, RESULTS
    print("\n=== E) P8-5 数据一致性自检（admin 全量 vs 业务表直接 SQL）===")
    if table is None:
        table = []
    TABLE_ROWS = table
    if result_sink is not None:
        RESULTS = result_sink
    e1_invest_kpi(s, table)
    e1_construct_kpi(s, table)
    e1_land_kpi(s, table)
    e1_tax_detail(s, table)
    e1_construct_progress(s, table)
    e1_industry_analysis(s, table)
    e1_land_usage(s, table)
    e1_home_kpi(s, table)
    e1_trend_skeleton(s, table)
    e2_filter_changes(s, table)
    e3_charts_have_data(s, table)
    return RESULTS, table


if __name__ == "__main__":
    s = login("admin_citms")
    res, table = run_p85(s)
    total = len(res)
    failed = [r for r in res if not r[1]]
    print("\n================ P8-5 汇总 ================")
    print("总例数 %d，通过 %d，失败 %d" % (total, total - len(failed), len(failed)))
    if failed:
        for name, _, detail in failed:
            print("  FAIL: %s | %s" % (name, detail))
    print("\n================ KPI 与业务表对照表（§七 用）================")
    print("| 指标 | 筛选 | 接口值 | SQL 自算 | 一致 |")
    print("|---|---|---|---|---|")
    for row in TABLE_ROWS:
        if len(row) == 1:
            print(row[0])
        else:
            print("| %s | %s | %s | %s | %s |" % tuple(row))
