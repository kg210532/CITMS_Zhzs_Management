#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""验收实测探针 第二组：修正请求格式（form-encoded）+ 权限清单核查"""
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


def post(op, path, data):
    d = urllib.parse.urlencode(data).encode()
    r = urllib.request.Request(BASE + path, data=d, method="POST")
    r.add_header("Content-Type", "application/x-www-form-urlencoded")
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


def perms(op):
    st, body = get(op, "/getInfo")
    if isinstance(body, dict):
        return set(body.get("permissions") or []), body.get("user", {}).get("userName") if isinstance(body.get("user"), dict) else ""
    return set(), ""


def main():
    admin = sess()
    r = login(admin, "admin")
    print("admin login:", r.get("code"))
    ap, an = perms(admin)
    print("admin 权限数:", len(ap), "含 citms:invest:report?", "citms:invest:report" in ap,
          "含 citms:stat:invest?", "citms:stat:invest" in ap)

    # T2 复测：form-encoded 新增，带 auditStatus=APPROVED
    form = {
        "projectName": "验收探针-审核状态伪造", "investmentAmount": "100.00",
        "receivedAmount": "10.00", "paidAmount": "5.00", "projectAddress": "验收街道",
        "financePerson": "验收员", "financePhone": "13800000000",
        "generalContractorPerson": "总包验收", "generalContractorProgress": "验收形象进度",
        "generalContractorContract": "50.00", "progressInvestment": "20.00",
        "isCompleted": "0", "projectStatus": "IN_TALK", "auditStatus": "APPROVED",
    }
    st, b = post(admin, "/citms/invest/add", form)
    code = b.get("code") if isinstance(b, dict) else b
    msg = (b.get("msg") if isinstance(b, dict) else "") or ""
    rec("T2-审核状态可伪造(复测)", "服务端强制置 DRAFT，忽略前端 auditStatus=APPROVED",
        expect="落库 DRAFT 或直接拒绝", actual=f"code={code} msg={msg[:120]}",
        verdict="写入成功" if code == 0 else "写入被拒")
    if code == 0:
        st, lst = get(admin, "/citms/invest/list?pageSize=50&projectName=验收探针")
        rows = lst.get("rows") or [] if isinstance(lst, dict) else []
        hit = [x for x in rows if "审核状态伪造" in (x.get("projectName") or "")]
        if hit:
            rec("T2b-落库审核状态(复测)", "落库 audit_status 应为 DRAFT",
                expect="DRAFT", actual=f"实际={hit[0].get('auditStatus')}",
                verdict="伪造成功" if hit[0].get("auditStatus") == "APPROVED" else "符合",
                note=f"id={hit[0].get('id')}")

    # T6 复测：土地出让新增
    land = {
        "plotName": "验收探针地块", "landNature": "GY", "supplyMethod": "ZB",
        "landLocation": "验收位置", "landArea": "10.50", "transferee": "验收受让单位",
        "transactionPrice": "100.00", "paidAmount": "50.00",
        "transferStatus": "LISTED", "paymentStatus": "PART",
    }
    st, bl = post(admin, "/citms/land/add", land)
    cl = bl.get("code") if isinstance(bl, dict) else bl
    ml = (bl.get("msg") if isinstance(bl, dict) else "") or ""
    rec("T6-土地上报可写(复测)", "PRD 2.2.3(3)：本期仅预留入口、不交付表单",
        expect="不可写入", actual=f"code={cl} msg={ml[:120]}",
        verdict="超范围交付(可写入)" if cl == 0 else "按预留拦截")

    # T7 复测：税务新增，taxPeriod 传 1999-01，年月传 2026-05
    tax = {
        "enterpriseName": "验收探针企业", "taxIdNumber": "91310115MA1K3XX60P",
        "taxPeriod": "1999-01", "taxType": "VAT", "taxAmount": "1.00",
        "districtAmount": "0.50", "taxYear": "2026", "taxMonth": "5",
    }
    st, bt = post(admin, "/citms/tax/add", tax)
    ct = bt.get("code") if isinstance(bt, dict) else bt
    mt = (bt.get("msg") if isinstance(bt, dict) else "") or ""
    detail = ""
    if ct == 0:
        st, lt = get(admin, "/citms/tax/list?pageSize=50&enterpriseName=验收探针")
        rows = lt.get("rows") if isinstance(lt, dict) else []
        if rows:
            detail = f"落库 taxPeriod={rows[0].get('taxPeriod')}"
    rec("T7-税务period是否派生(复测)", "B-04：tax_period 应由 tax_year+tax_month 派生",
        expect="2026-05", actual=f"code={ct} {detail} msg={mt[:80]}",
        verdict=("派生未生效(接受入参1999-01)" if "1999" in detail else
                 ("符合" if detail else "未写入/未知")))

    # T9 复核：数据中心税务端点真实响应
    st, bd = get(admin, "/citms/datacenter/tax/list")
    rec("T9-数据中心税务(复核)", "A-05：税务数据不进入数据中心",
        expect="端点不存在/无数据", actual=f"HTTP={st} body={str(bd)[:160]}",
        verdict="符合" if st in (403, 404) else "需判读响应体")

    # T12 权限清单：viewer1 是否持有统计权限（PRD 4.2 普通查看员无「数据统计」）
    for acc in ("viewer1", "leader1"):
        s = sess()
        rr = login(s, acc)
        if rr.get("code") != 0:
            rec(f"T12-{acc}权限", f"{acc} /getInfo", expect="code=0", actual=f"code={rr.get('code')}",
                verdict="BLOCK")
            continue
        ps, _ = perms(s)
        citms = sorted([p for p in ps if p.startswith("citms:")])
        rec(f"T12-{acc}权限清单", f"{acc} 持有的 citms 权限（PRD 4.2 对照）",
            expect="viewer1 不应有 stat/审核/上报权限",
            actual=f"共{len(citms)}项: {citms[:14]}",
            verdict="需对照 4.2")
        # 该账号能否读统计
        st2, b2 = get(s, "/citms/stat/investKpi")
        c2 = b2.get("code") if isinstance(b2, dict) else b2
        rec(f"T13-{acc}读统计", f"{acc} 调 /citms/stat/investKpi",
            expect="403（无权限角色）", actual=f"HTTP={st2} code={str(c2)[:30]}",
            verdict="越权可读" if c2 == 0 else "已拦截")

    with open("probe_results_2.json", "w", encoding="utf-8") as f:
        json.dump(OUT, f, ensure_ascii=False, indent=2)
    print(f"\n结果写入 probe_results_2.json，共 {len(OUT)} 项")


if __name__ == "__main__":
    main()
