#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""一期需求验收实测探针：只读为主 + 少量可控写入（写入后不清理，供证据留存）
用法：python3 probe_acceptance.py
"""
import json
import urllib.request
import urllib.parse
import http.cookiejar

BASE = "http://127.0.0.1:8081"
RESULTS = []


def rec(tid, name, expect, actual, verdict, note=""):
    RESULTS.append({
        "id": tid, "name": name, "expect": expect,
        "actual": actual, "verdict": verdict, "note": note,
    })
    print(f"[{verdict}] {tid} {name}\n    期望: {expect}\n    实测: {actual}" + (f"\n    注: {note}" if note else ""))


def make_session():
    cj = http.cookiejar.CookieJar()
    op = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(cj))
    return op


def login(op, username, password="admin123"):
    data = urllib.parse.urlencode({
        "username": username, "password": password, "rememberMe": "false",
    }).encode()
    req = urllib.request.Request(BASE + "/login", data=data, method="POST")
    req.add_header("Content-Type", "application/x-www-form-urlencoded")
    try:
        with op.open(req, timeout=20) as r:
            return json.loads(r.read().decode("utf-8"))
    except Exception as e:
        return {"code": -1, "msg": f"登录异常 {e}"}


def api(op, path, payload=None, method=None):
    if payload is None:
        req = urllib.request.Request(BASE + path, method=method or "GET")
    else:
        body = json.dumps(payload).encode()
        req = urllib.request.Request(BASE + path, data=body, method=method or "POST")
        req.add_header("Content-Type", "application/json")
    try:
        with op.open(req, timeout=30) as r:
            raw = r.read().decode("utf-8", "replace")
            try:
                return r.status, json.loads(raw)
            except Exception:
                return r.status, raw[:400]
    except urllib.error.HTTPError as e:
        return e.code, e.read().decode("utf-8", "replace")[:400]
    except Exception as e:
        return -1, str(e)


def form(op, path, data):
    body = urllib.parse.urlencode(data).encode()
    req = urllib.request.Request(BASE + path, data=body, method="POST")
    req.add_header("Content-Type", "application/x-www-form-urlencoded")
    try:
        with op.open(req, timeout=30) as r:
            raw = r.read().decode("utf-8", "replace")
            try:
                return r.status, json.loads(raw)
            except Exception:
                return r.status, raw[:400]
    except urllib.error.HTTPError as e:
        return e.code, e.read().decode("utf-8", "replace")[:400]
    except Exception as e:
        return -1, str(e)


def main():
    admin = make_session()
    r = login(admin, "admin")
    rec("T0-admin登录", "admin 登录成功", "code=0", f"code={r.get('code')} msg={r.get('msg')}",
        "PASS" if r.get("code") == 0 else "BLOCK")
    if r.get("code") != 0:
        dump()
        return

    # T1 首页 KPI 卡片口径：PRD 要求 6 卡（在建项目单位/纳税企业/全口径纳税额/区级入库额/招商引资企业/注册纳税企业）
    st, body = api(admin, "/citms/home/kpiCards")
    keys = []
    if isinstance(body, dict):
        d = body.get("data")
        if isinstance(d, list):
            keys = [x.get("title") or x.get("key") or x.get("name") for x in d]
        elif isinstance(d, dict):
            keys = list(d.keys())
    rec("T1-首页KPI", "PRD 6 张卡片：在建项目单位/纳税企业/全口径纳税额/区级入库额/招商引资企业/注册纳税企业",
        expect="6 个业务口径卡片", actual=f"实际 key={keys}", verdict="偏差" if keys else "未取到",
        note="见报告 B2-首页/2.2.2")

    # T2 招商上报可伪造审核状态（PRD: audit_status 由流程驱动，新增应为草稿/待审核）
    payload = {
        "projectName": "验收探针-审核状态伪造",
        "investmentAmount": 100.00, "receivedAmount": 10.00, "paidAmount": 5.00,
        "projectAddress": "验收街道", "financePerson": "验收员", "financePhone": "13800000000",
        "generalContractorPerson": "总包验收", "generalContractorProgress": "验收形象进度",
        "generalContractorContract": 50.00, "progressInvestment": 20.00,
        "isCompleted": 0, "projectStatus": "IN_TALK",
        "auditStatus": "APPROVED",
    }
    st, body = api(admin, "/citms/invest/add", payload)
    ok = isinstance(body, dict) and body.get("code") == 0
    rec("T2-审核状态可伪造", "新增上报时 audit_status 不得由前端指定（应为 DRAFT/PENDING）",
        expect="服务端强制置 DRAFT/PENDING，忽略前端传入",
        actual=f"add 返回 code={body.get('code') if isinstance(body,dict) else body} msg={body.get('msg') if isinstance(body,dict) else ''}",
        verdict="通过=存在伪造通道" if ok else "被拦截(需看 msg 判断是校验失败还是安全拦截)",
        note="payload 已带 auditStatus=APPROVED")
    if ok:
        st, lst = api(admin, "/citms/invest/list?projectName=验收探针")
        rows = (lst.get("rows") if isinstance(lst, dict) else None) or []
        hit = [x for x in rows if x.get("projectName") == "验收探针-审核状态伪造"]
        if hit:
            rec("T2b-落库审核状态", "落库 audit_status 应为 DRAFT",
                expect="DRAFT", actual=f"实际={hit[0].get('auditStatus')}",
                verdict="伪造成功" if hit[0].get("auditStatus") == "APPROVED" else "正常",
                note=f"id={hit[0].get('id')}")
            globals()["PROBE_INVEST_ID"] = hit[0].get("id")

    # T3 越权：viewer1（普通查看员，PRD 4.2 无上报权限）尝试新增
    v = make_session()
    rv = login(v, "viewer1")
    rec("T3a-viewer1登录", "viewer1 可登录", "code=0", f"code={rv.get('code')} msg={rv.get('msg')}",
        "PASS" if rv.get("code") == 0 else "BLOCK")
    if rv.get("code") == 0:
        payload2 = dict(payload)
        payload2["projectName"] = "验收探针-viewer越权新增"
        payload2["auditStatus"] = "DRAFT"
        st, b2 = api(v, "/citms/invest/add", payload2)
        code2 = b2.get("code") if isinstance(b2, dict) else b2
        rec("T3b-viewer越权新增", "无上报权限角色不得新增（应 403/业务拒绝）",
            expect="403 或业务拒绝", actual=f"code={str(code2)[:60]}",
            verdict="越权成功" if code2 == 0 else "已拦截", note="viewer1 = 普通查看员")

        # T4 越权删除：viewer1 删除 admin 的上报数据
        pid = globals().get("PROBE_INVEST_ID")
        if pid:
            st, b3 = api(v, "/citms/invest/remove", {"id": pid})
            code3 = b3.get("code") if isinstance(b3, dict) else b3
            rec("T4-viewer越权删除", "删除仅管理员（D-04 OP_DELETE），viewer1 应被拒",
                expect="403 或业务拒绝", actual=f"code={str(code3)[:60]}",
                verdict="越权成功" if code3 == 0 else "已拦截", note=f"目标id={pid}")

        # T5 viewer1 可读取统计（PRD 4.2 普通查看员无数据统计权限）
        st, b4 = api(v, "/citms/stat/investKpi")
        code4 = b4.get("code") if isinstance(b4, dict) else b4
        rec("T5-viewer读统计", "普通查看员无数据统计权限（D-02 仅分析师/领导/管理员）",
            expect="403", actual=f"HTTP={st} code={str(code4)[:40]}",
            verdict="越权可读" if code4 == 0 else "已拦截")

    # T6 土地出让上报是否仍可写入（PRD：本期仅预留，按钮置灰不交付表单）
    land = {
        "plotName": "验收探针-地块", "plotNumber": "", "landNature": "GY",
        "supplyMethod": "ZB", "landLocation": "验收位置", "landArea": 10.5,
        "transferee": "验收受让单位", "transactionPrice": 100.00, "paidAmount": 50.00,
        "transferStatus": "LISTED", "paymentStatus": "PART",
    }
    st, bl = api(admin, "/citms/land/add", land)
    codel = bl.get("code") if isinstance(bl, dict) else bl
    rec("T6-土地上报可写", "PRD 2.2.3(3)：本期仅预留入口，不交付表单",
        expect="入口置灰/不可写入", actual=f"code={codel} msg={bl.get('msg') if isinstance(bl,dict) else ''}",
        verdict="超范围交付" if codel == 0 else "已按预留拦截")

    # T7 税务上报：taxPeriod 是否由后端派生（B-04）
    tax = {
        "enterpriseName": "验收探针企业", "taxIdNumber": "91310115MA1K3XX60P",
        "taxPeriod": "1999-01", "taxType": "VAT", "taxAmount": 1.00,
        "districtAmount": 0.50, "taxYear": 2026, "taxMonth": 5,
    }
    st, bt = api(admin, "/citms/tax/add", tax)
    codet = bt.get("code") if isinstance(bt, dict) else bt
    derived = ""
    if codet == 0:
        st, lt = api(admin, "/citms/tax/list?enterpriseName=验收探针")
        rows = (lt.get("rows") if isinstance(lt, dict) else None) or []
        if rows:
            derived = f"落库 taxPeriod={rows[0].get('taxPeriod')} (入参 1999-01, 年月 2026-05)"
    rec("T7-税务period派生", "B-04：tax_period 由 tax_year+tax_month 派生",
        expect="落库 taxPeriod=2026-05（覆盖入参 1999-01）", actual=f"code={codet} {derived}",
        verdict="派生未生效" if derived and "1999" in derived else "符合/未写入")

    # T8 回收站是否提供恢复/彻底删除（PRD §1.5 + C-02 + 6.1.13）
    st, br = api(admin, "/citms/recycle/list")
    coder = br.get("code") if isinstance(br, dict) else br
    st2, br2 = api(admin, "/citms/recycle/restore/1", {"id": 1})
    rec("T8-回收站恢复", "PRD §1.5 + C-02：管理员可恢复/彻底删除被删数据",
        expect="存在 restore / clear 接口", actual=f"list code={str(coder)[:20]}; restore HTTP={st2} code={str(br2)[:40]}",
        verdict="缺失恢复接口" if st2 in (404, 405) else "存在，需细查")

    # T9 数据中心是否包含税务（A-05：不进数据中心）
    st, bd = api(admin, "/citms/datacenter/tax/list")
    rec("T9-数据中心税务", "A-05：税务数据不进入数据中心（应无该端点）",
        expect="404/403", actual=f"HTTP={st}", verdict="符合" if st in (404, 403) else "疑似存在税务数据入口")

    # T10 统计 KPI 口径字段（E-04）
    st, bs = api(admin, "/citms/stat/investKpi")
    d = bs.get("data") if isinstance(bs, dict) else None
    rec("T10-统计KPI结构", "PRD 2.2.7 KPI 六项口径",
        expect="累计招商引资企业/累计签约项目/今日提交项目/今日登录用户/累计投资金额/缴纳占比",
        actual=f"实际字段={list(d.keys()) if isinstance(d, dict) else d}",
        verdict="偏差" if isinstance(d, dict) else "未取到")

    # T11 招商列表数据权限：leader1（dept203，data_scope=4 本部门及以下）
    l = make_session()
    rl = login(l, "leader1")
    if rl.get("code") == 0:
        st, blist = api(l, "/citms/invest/list?pageSize=200")
        rows = (blist.get("rows") if isinstance(blist, dict) else None) or []
        st2, balist = api(admin, "/citms/invest/list?pageSize=200")
        arows = (balist.get("rows") if isinstance(balist, dict) else None) or []
        rec("T11-数据权限", "leader1(dept203,scope=4) 仅见本部门及以下",
            expect="leader1.total < admin.total", 
            actual=f"leader1 total={blist.get('total') if isinstance(blist,dict) else '?'} / admin total={balist.get('total') if isinstance(balist,dict) else '?'}",
            verdict="需人工判读")

    dump()


def dump():
    path = "probe_results.json"
    with open(path, "w", encoding="utf-8") as f:
        json.dump(RESULTS, f, ensure_ascii=False, indent=2)
    print(f"\n结果已写入 {path}，共 {len(RESULTS)} 项")


if __name__ == "__main__":
    main()
