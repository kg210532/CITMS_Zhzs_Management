#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""验收实测探针 第三组：回查落库值 + 角色菜单授权取证"""
import json
import urllib.request
import urllib.parse
import http.cookiejar

BASE = "http://127.0.0.1:8081"
OUT = []


def rec(tid, name, expect, actual, verdict, note=""):
    OUT.append({"id": tid, "name": name, "expect": expect, "actual": actual,
                "verdict": verdict, "note": note})
    print(f"[{verdict}] {tid} {name}\n    期望: {expect}\n    实测: {actual}" + (f"\n    注: {note}" if note else ""))


def sess():
    cj = http.cookiejar.CookieJar()
    return urllib.request.build_opener(urllib.request.HTTPCookieProcessor(cj))


def login(op, u, p="admin123"):
    d = urllib.parse.urlencode({"username": u, "password": p, "rememberMe": "false"}).encode()
    r = urllib.request.Request(BASE + "/login", data=d, method="POST")
    r.add_header("Content-Type", "application/x-www-form-urlencoded")
    try:
        with op.open(r, timeout=20) as resp:
            return json.loads(resp.read().decode())
    except Exception as e:
        return {"code": -1, "msg": str(e)}


def get(op, path):
    r = urllib.request.Request(BASE + path, method="GET")
    try:
        with op.open(r, timeout=30) as resp:
            raw = resp.read().decode("utf-8", "replace")
            try:
                return resp.status, json.loads(raw)
            except Exception:
                return resp.status, raw[:300]
    except urllib.error.HTTPError as e:
        return e.code, e.read().decode("utf-8", "replace")[:300]
    except Exception as e:
        return -1, str(e)


def main():
    a = sess()
    print("login:", login(a, "admin").get("code"))

    # 1) /getInfo 真实结构
    st, g = get(a, "/getInfo")
    if isinstance(g, dict):
        rec("T14-getInfo结构", "取当前账号权限清单用于对照 PRD 4.2",
            expect="permissions 数组非空", actual=f"顶层键={list(g.keys())}",
            verdict="结构需判读")
        ps = g.get("permissions") or (g.get("data") or {}).get("permissions") if isinstance(g.get("data"), dict) else g.get("permissions")
        rec("T14b-admin权限数", "admin 应有 citms:*", expect=">0",
            actual=f"permissions={len(ps) if ps else 0}", verdict="需判读")

    # 2) 招商：回查最近记录（含探针）落库 auditStatus
    st, lst = get(a, "/citms/invest/list?pageSize=100&orderByColumn=id&isAsc=desc")
    rows = (lst.get("rows") if isinstance(lst, dict) else []) or []
    probes = [x for x in rows if "验收探针" in (x.get("projectName") or "")]
    if probes:
        p = probes[0]
        rec("T2b-落库审核状态", "上报人对 auditStatus 无控制权，新增应为 DRAFT/PENDING",
            expect="DRAFT", actual=f"projectName={p.get('projectName')} auditStatus={p.get('auditStatus')} id={p.get('id')}",
            verdict="伪造成功(审核可绕过)" if p.get("auditStatus") == "APPROVED" else "符合")
    else:
        rec("T2b-落库审核状态", "回查探针记录", expect="能查到", actual=f"未查到（total={lst.get('total') if isinstance(lst,dict) else '?'}）",
            verdict="未取证")

    # 3) 税务：回查 taxPeriod 是否被派生
    st, lt = get(a, "/citms/tax/list?pageSize=100")
    trows = (lt.get("rows") if isinstance(lt, dict) else []) or []
    tp = [x for x in trows if "验收探针" in (x.get("enterpriseName") or "")]
    if tp:
        t = tp[0]
        rec("T7b-税务period派生", "B-04：tax_period 由 tax_year+tax_month 派生",
            expect="2026-05", actual=f"taxPeriod={t.get('taxPeriod')} taxYear={t.get('taxYear')} taxMonth={t.get('taxMonth')}",
            verdict="派生未生效(接受任意入参)" if str(t.get("taxPeriod")).startswith("1999") else "符合")
    else:
        rec("T7b-税务period派生", "回查税务探针记录", expect="能查到", actual="未查到", verdict="未取证")

    # 4) 角色授权取证：viewer1 的角色是否被授予 数据统计
    st, rl = get(a, "/system/role/list?pageSize=50")
    roles = (rl.get("rows") if isinstance(rl, dict) else []) or []
    brief = [(r.get("roleId"), r.get("roleKey"), r.get("roleName")) for r in roles]
    rec("T15-角色清单", "对照 PRD 4.1 六类角色", expect="ADMIN/AUDITOR/REPORTER/ANALYST/LEADER/VIEWER",
        actual=f"实际={brief}", verdict="需对照")

    v = sess()
    if login(v, "viewer1").get("code") == 0:
        st, gi = get(v, "/getInfo")
        vroles = []
        if isinstance(gi, dict):
            vroles = gi.get("roles") or []
        rec("T16-viewer1角色", "viewer1 的角色编码", expect="ROLE_VIEWER/viewer",
            actual=f"roles={vroles}", verdict="需判读")
        # 逐个角色取菜单权限，查是否含数据统计
        for rid in [r for r in vroles if isinstance(r, (int, str))]:
            st, mt = get(v, f"/system/menu/roleMenuTreeselect/{rid}")
            if isinstance(mt, dict):
                ids = mt.get("checkedKeys") or []
                rec(f"T16b-角色{rid}菜单", "该角色被授予的菜单数（判断是否含数据统计）",
                    expect="普通查看员不应含数据统计菜单",
                    actual=f"checkedKeys={len(ids)} 个（明细需菜单表解析）", verdict="需判读")

    with open("probe_results_3.json", "w", encoding="utf-8") as f:
        json.dump(OUT, f, ensure_ascii=False, indent=2)
    print(f"\n写入 probe_results_3.json，共 {len(OUT)} 项")


if __name__ == "__main__":
    main()
