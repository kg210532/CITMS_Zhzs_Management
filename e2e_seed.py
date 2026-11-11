#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""CITMS e2e 造数助手：土地 / 税务只能经「导入」写入

背景（R2 P1-3 / 批次 4-F）：按裁决 A-03 方案①，土地出让与税务数据的**手填新增入口
已关闭**（`POST /citms/{land,tax}/add` 直接返回「本期不开放手填表单，请使用导入」），
导入是本期唯一的写入口。因此任何需要土地/税务数据的用例都必须改走导入。

做法要点：
  · 列序不硬编码 —— 先 `GET /citms/{module}/importTemplate` 拿**服务端生成的模板**，
    再用表头文案映射填值。模板由 ExcelUtil 依实体 @Excel 注解生成，列序可能随实体调整，
    硬编码列序会静默把数据写串列。
  · 越权用例要复用**有权限的会话**下载模板 —— 用无权限会话下载会拿到 403 页面而不是
    xlsx，openpyxl 会抛 BadZipFile，把「权限校验」误测成「文件格式异常」。
  · 导入不回传主键（`importData` 只回条数），需要 id 时用 `find_id` 按业务键回查。

用法：
    from e2e_seed import import_rows, find_id
    code, msg = import_rows(op, "land", [{"地块名称": "X", "土地受让单位": "Y", ...}])
    rid = find_id(op, "/citms/land/list", "plotName", "X")
"""
import io
import json
import os
import urllib.error
import urllib.parse
import urllib.request

os.environ.setdefault("no_proxy", "*")
os.environ.setdefault("NO_PROXY", "*")

BASE = os.environ.get("CITMS_BASE", "http://127.0.0.1:8081")


def _open(opener, req, timeout=30):
    """返回 (status, bytes)；HTTPError 也按 bytes 返回，便于判 403 页面"""
    try:
        resp = opener.open(req, timeout=timeout)
        return resp.status, resp.read()
    except urllib.error.HTTPError as e:
        return e.code, e.read()
    except Exception as e:
        return 0, str(e).encode("utf-8")


def template_bytes(opener, module):
    """下载导入模板；拿到的不是 zip（被 403 拦下）时返回 None"""
    r = urllib.request.Request(BASE + "/citms/%s/importTemplate" % module, method="GET")
    r.add_header("X-Requested-With", "XMLHttpRequest")
    st, body = _open(opener, r)
    return body if body[:2] == b"PK" else None


def _multipart(file_name, data, update_support=False):
    boundary = "----citmse2eseed"
    parts = [
        b"--" + boundary.encode(),
        ('Content-Disposition: form-data; name="file"; filename="%s"' % file_name).encode(),
        b"Content-Type: application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        b"",
        data,
        b"--" + boundary.encode(),
        b'Content-Disposition: form-data; name="updateSupport"',
        b"",
        b"true" if update_support else b"false",
        b"--" + boundary.encode() + b"--",
        b"",
    ]
    return b"\r\n".join(parts), boundary


def import_rows(opener, module, rows, update_support=False, tmpl=None):
    """按模板表头填行并导入。

    :param opener: 已登录的 urllib opener
    :param module: "land" / "tax"
    :param rows:   list[dict(表头文案 -> 值)]
    :param tmpl:   模板字节（越权用例应复用有权限会话下载的那份）
    :return: (code, msg)；openpyxl 不可用或模板缺失时 code=None
    """
    try:
        import openpyxl
    except Exception:
        return None, "openpyxl 不可用"
    body = tmpl if tmpl is not None else template_bytes(opener, module)
    if body is None:
        return None, "模板下载失败（无权限或服务不可用）"
    wb = openpyxl.load_workbook(io.BytesIO(body))
    ws = wb.active
    headers = [("" if c.value is None else str(c.value)).strip() for c in ws[1]]
    for row in rows:
        ws.append([row.get(h, "") for h in headers])
    buf = io.BytesIO()
    wb.save(buf)
    payload, boundary = _multipart("%s_import.xlsx" % module, buf.getvalue(), update_support)
    req = urllib.request.Request(BASE + "/citms/%s/importData" % module, data=payload, method="POST",
                                 headers={"X-Requested-With": "XMLHttpRequest",
                                          "Content-Type": "multipart/form-data; boundary=" + boundary})
    st, raw = _open(opener, req)
    try:
        j = json.loads(raw.decode("utf-8", "replace"))
        return j.get("code"), j.get("msg")
    except Exception:
        return None, raw.decode("utf-8", "replace")[:200]


def getj(opener, path):
    """GET 并解析 JSON（失败返回 {'code': -1}）"""
    r = urllib.request.Request(BASE + path, method="GET")
    r.add_header("X-Requested-With", "XMLHttpRequest")
    st, raw = _open(opener, r)
    try:
        return json.loads(raw.decode("utf-8", "replace"))
    except Exception:
        return {"code": -1, "msg": raw.decode("utf-8", "replace")[:200]}


def find_id(opener, list_path, field, value, page_size=50):
    """按业务键在列表里回查主键（导入不回传 id）"""
    q = "%s?pageNum=1&pageSize=%d&%s=%s" % (list_path, page_size, field,
                                            urllib.parse.quote(str(value)))
    j = getj(opener, q)
    for row in (j.get("rows") or []):
        if str(row.get(field)) == str(value):
            return row.get("id")
    return None


#: 表单载荷字段名 → 导入模板表头文案（供既有用例「一行改造」：把 add 换成 import_from_payload）
FIELD_MAP = {
    "land": {
        "plotName": "地块名称",
        "plotNumber": "地块编号",
        "landNature": "地块性质",
        "supplyMethod": "供地方式",
        "landLocation": "土地位置",
        "landArea": "土地面积(亩)",
        "transferee": "土地受让单位",
        "expectedTransferee": "预计拿地单位",
        "transactionPrice": "出让总金额(万元)",
        "paidAmount": "已缴纳金额(万元)",
        "transferStatus": "出让状态",
        "paymentStatus": "付款状态",
    },
    "tax": {
        "enterpriseName": "纳税人名称",
        "taxIdNumber": "纳税人识别号",
        "taxPeriod": "税款所属期",
        "taxType": "税种",
        "taxAmount": "实缴金额(万元)",
        "districtAmount": "区县级金额(万元)",
        "taxYear": "纳税年度",
        "taxMonth": "纳税月份",
        "auditStatus": "审核状态",
    },
}


def import_from_payload(opener, module, payload, update_support=False, tmpl=None):
    """把「表单载荷」直接改走导入（字段名按 FIELD_MAP 换成模板表头）。

    用途：既有用例原本 `POST /citms/{land,tax}/add` 造数，4-F 后手填关闭，
    只需把这一行换成 `import_from_payload(op, "land", payload)` 即可，断言无需改动。
    """
    mapping = FIELD_MAP.get(module)
    if mapping is None:
        return None, "不支持的业务类型：%s" % module
    row = {}
    for key, value in (payload or {}).items():
        header = mapping.get(key)
        if header and value not in (None, ""):
            row[header] = value
    return import_rows(opener, module, [row], update_support=update_support, tmpl=tmpl)
