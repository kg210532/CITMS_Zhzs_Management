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
   B3 权限级拦截：viewer1（citms_viewer，无 citms:stat:*）→ 403，无越权路径
   B4 参数探测：附加筛选参数不放大可见范围
   验后清理全部临时数据

用法（后端须已起在 8081）：
    /Users/macbook/.workbuddy/binaries/python/envs/default/bin/python p8_final_verify.py
"""
import io
import subprocess
import sys

import requests
from openpyxl import load_workbook

BASE = "http://localhost:8081"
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

        # ---- B3 权限级拦截 ----
        print("  -- B3 权限级拦截（viewer1 无 citms:stat:*）--")
        rv = sessions["viewer"].get(BASE + "/citms/stat/taxDetail",
                                    params={"year": 2026}, timeout=30)
        is403 = rv.status_code == 403 or "403" in rv.text[:400]
        check("B3 viewer1 被权限闸门拦截（403，未返回任何数据）", is403,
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

    total = len(RESULTS)
    failed = [r for r in RESULTS if not r[1]]
    print("\n================ 汇总 ================")
    print("总例数 %d，通过 %d，失败 %d" % (total, total - len(failed), len(failed)))
    if failed:
        for name, _, detail in failed:
            print("  FAIL: %s | %s" % (name, detail))
        return 1
    print("全部通过 ✅")
    return 0


if __name__ == "__main__":
    sys.exit(main())
