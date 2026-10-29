#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""P7 土地+税务 端到端验证
  P7-2: 500 条导入实测 + 计时
  P7-3: 错误行可下载报告（土地+税务）
  P7-4: 税务三元组唯一验证
"""
import os
import urllib.request, urllib.parse, http.cookiejar, json, os, sys, time, io, uuid

os.environ["no_proxy"] = "*"; os.environ["NO_PROXY"] = "*"
BASE = os.environ.get("CITMS_BASE", "http://127.0.0.1:8081")
PASS = 0; FAIL = 0

def make_opener():
    cj = http.cookiejar.CookieJar()
    return urllib.request.build_opener(urllib.request.HTTPCookieProcessor(cj)), cj

def req(opener, method, path, form=None, data=None, headers=None):
    url = BASE + path
    body = None
    hdrs = {"X-Requested-With": "XMLHttpRequest"}
    if headers: hdrs.update(headers)
    if form is not None:
        body = urllib.parse.urlencode(form).encode("utf-8")
        hdrs["Content-Type"] = "application/x-www-form-urlencoded"
    elif data is not None:
        body = data
    r = urllib.request.Request(url, data=body, method=method, headers=hdrs)
    try:
        resp = opener.open(r, timeout=120)
        return resp.status, resp.read()
    except urllib.error.HTTPError as e:
        return e.code, e.read()

def login(opener, user="admin"):
    st, body = req(opener, "POST", "/login", form={"username": user, "password": "admin123", "rememberMe": "false"})
    j = json.loads(body)
    assert j.get("code") == 0, f"Login failed: {j}"
    print(f"  [OK] Login {user}")

def make_xlsx(rows, headers):
    """Minimal xlsx via openpyxl if available, else CSV fallback"""
    try:
        from openpyxl import Workbook
        wb = Workbook()
        ws = wb.active
        ws.append(headers)
        for r in rows:
            ws.append(r)
        buf = io.BytesIO()
        wb.save(buf)
        return buf.getvalue()
    except ImportError:
        # CSV fallback
        import csv
        buf = io.StringIO()
        w = csv.writer(buf)
        w.writerow(headers)
        for r in rows:
            w.writerow(r)
        return buf.getvalue().encode("utf-8")

def multipart_upload(opener, path, file_bytes, filename, extra_fields=None):
    """POST multipart/form-data with file"""
    boundary = "----P7Boundary" + uuid.uuid4().hex[:8]
    parts = []
    parts.append(f"--{boundary}\r\nContent-Disposition: form-data; name=\"file\"; filename=\"{filename}\"\r\nContent-Type: application/octet-stream\r\n\r\n".encode())
    parts.append(file_bytes)
    parts.append(b"\r\n")
    if extra_fields:
        for k, v in extra_fields.items():
            parts.append(f"--{boundary}\r\nContent-Disposition: form-data; name=\"{k}\"\r\n\r\n{v}\r\n".encode())
    parts.append(f"--{boundary}--\r\n".encode())
    body = b"".join(parts)
    hdrs = {"Content-Type": f"multipart/form-data; boundary={boundary}"}
    st, resp = req(opener, "POST", path, data=body, headers=hdrs)
    return st, resp

def check(label, cond, detail=""):
    global PASS, FAIL
    if cond:
        PASS += 1
        print(f"  [PASS] {label}")
    else:
        FAIL += 1
        print(f"  [FAIL] {label} {detail}")

# ─── P7-2: 500 条土地导入 ───
def test_land_500(opener):
    print("\n=== P7-2: 土地 500 条导入 ===")
    headers = ["地块名称","地块编号","所属建设项目ID","地块性质","供地方式","土地位置","土地面积(亩)","土地受让单位","预计拿地单位","出让总金额(万元)","已缴纳金额(万元)","出让状态","付款状态"]
    rows = []
    for i in range(500):
        rows.append([f"P7地块{i:04d}", f"P7TD{i:06d}", "", "国有", "挂牌", f"测试区{i%10}路{i%100}号", f"{100+i*0.5:.1f}", f"测试企业{i%50}有限公司", f"预计{i%20}集团", f"{5000+i*10:.2f}", f"{2500+i*5:.2f}", "LISTING", "UNPAID"])
    xlsx = make_xlsx(rows, headers)
    t0 = time.time()
    st, resp = multipart_upload(opener, "/citms/land/importData", xlsx, "land_500.xlsx")
    elapsed = time.time() - t0
    j = json.loads(resp)
    check("500条导入 HTTP 200", st == 200, f"got {st}")
    check("500条导入 code=0", j.get("code") == 0, f"got {j.get('code')}")
    check("500条导入 全部成功", "500" in j.get("msg",""), f"msg={j.get('msg','')[:80]}")
    print(f"  [INFO] 500条导入耗时: {elapsed:.2f}s")
    # Cleanup
    req(opener, "POST", "/citms/land/remove", form={"ids": ""})  # no-op
    # Use SQL to clean
    import subprocess
    subprocess.run(["docker","exec","citms-mysql","mysql","-uroot","-ppassword","ry","-e",
        "DELETE FROM citms_land_transfer WHERE plot_number LIKE 'P7TD%';"],
        capture_output=True)
    print(f"  [INFO] Cleaned P7TD% rows")

# ─── P7-3: 错误行报告（土地） ───
def test_land_error_report(opener):
    print("\n=== P7-3: 土地错误行报告 ===")
    headers = ["地块名称","地块编号","所属建设项目ID","地块性质","供地方式","土地位置","土地面积(亩)","土地受让单位","预计拿地单位","出让总金额(万元)","已缴纳金额(万元)","出让状态","付款状态"]
    # 3 rows: 1 valid, 2 with duplicate plot_number
    rows = [
        ["正常地块","P7ERR_UNIQUE","国有","挂牌","测试区1路1号","100.0","企业A","预计1","5000.00","2500.00","LISTING","UNPAID"],
        ["重复地块1","P7ERR_DUP","国有","挂牌","测试区2路2号","200.0","企业B","预计2","6000.00","3000.00","LISTING","UNPAID"],
        ["重复地块2","P7ERR_DUP","国有","挂牌","测试区3路3号","300.0","企业C","预计3","7000.00","3500.00","LISTING","UNPAID"],
    ]
    xlsx = make_xlsx(rows, headers)
    st, resp = multipart_upload(opener, "/citms/land/importData", xlsx, "land_err.xlsx")
    j = json.loads(resp)
    check("错误导入 code=0", j.get("code") == 0, f"got {j.get('code')}")
    check("错误导入 有失败", "导入失败" in j.get("msg",""), f"msg={j.get('msg','')[:80]}")
    check("errorReport flag", j.get("errorReport") == True, f"got {j.get('errorReport')}")
    # Download error report
    st2, resp2 = req(opener, "GET", "/citms/land/importErrorReport")
    check("错误报告下载 HTTP 200", st2 == 200, f"got {st2}")
    check("错误报告非空", len(resp2) > 100, f"size={len(resp2)}")
    # Cleanup
    import subprocess
    subprocess.run(["docker","exec","citms-mysql","mysql","-uroot","-ppassword","ry","-e",
        "DELETE FROM citms_land_transfer WHERE plot_number IN ('P7ERR_UNIQUE','P7ERR_DUP');"],
        capture_output=True)
    print(f"  [INFO] Cleaned P7ERR rows")

# ─── P7-2: 500 条税务导入 ───
def test_tax_500(opener):
    print("\n=== P7-2: 税务 500 条导入 ===")
    headers = ["企业ID","纳税人名称","纳税人识别号","税款所属期","税种","实缴金额(万元)","区县级金额(万元)","纳税年度","纳税月份","上报人ID","上报时间","审核状态"]
    rows = []
    for i in range(500):
        rows.append(["", f"P7纳税人{i:04d}", f"P7TAX{i:010d}", "2026-01", "增值税", f"{100+i*0.1:.2f}", f"{50+i*0.05:.2f}", "2026", "1", "", "", ""])
    xlsx = make_xlsx(rows, headers)
    t0 = time.time()
    st, resp = multipart_upload(opener, "/citms/tax/importData", xlsx, "tax_500.xlsx")
    elapsed = time.time() - t0
    j = json.loads(resp)
    check("500条导入 HTTP 200", st == 200, f"got {st}")
    check("500条导入 code=0", j.get("code") == 0, f"got {j.get('code')}")
    check("500条导入 全部成功", "500" in j.get("msg",""), f"msg={j.get('msg','')[:80]}")
    print(f"  [INFO] 500条导入耗时: {elapsed:.2f}s")
    import subprocess
    subprocess.run(["docker","exec","citms-mysql","mysql","-uroot","-ppassword","ry","-e",
        "DELETE FROM citms_tax_data WHERE tax_id_number LIKE 'P7TAX%';"],
        capture_output=True)
    print(f"  [INFO] Cleaned P7TAX% rows")

# ─── P7-4: 税务三元组去重 ───
def test_tax_triple_dedup(opener):
    print("\n=== P7-4: 税务三元组去重 ===")
    headers = ["企业ID","纳税人名称","纳税人识别号","税款所属期","税种","实缴金额(万元)","区县级金额(万元)","纳税年度","纳税月份","上报人ID","上报时间","审核状态"]
    # 3 rows: 1 unique, 2 with same triple
    rows = [
        ["","唯一纳税人","P7TRIPLE_UNIQUE","2026-01","增值税","100.00","50.00","2026","1","","",""],
        ["","重复纳税人A","P7TRIPLE_DUP","2026-01","增值税","200.00","100.00","2026","1","","",""],
        ["","重复纳税人B","P7TRIPLE_DUP","2026-01","增值税","300.00","150.00","2026","1","","",""],
    ]
    xlsx = make_xlsx(rows, headers)
    st, resp = multipart_upload(opener, "/citms/tax/importData", xlsx, "tax_triple.xlsx")
    j = json.loads(resp)
    check("三元组导入 code=0", j.get("code") == 0, f"got {j.get('code')}")
    check("三元组去重 有失败", "导入失败" in j.get("msg",""), f"msg={j.get('msg','')[:80]}")
    check("errorReport flag", j.get("errorReport") == True, f"got {j.get('errorReport')}")
    # Verify only 2 rows in DB (1 unique + 1 dup)
    import subprocess
    r = subprocess.run(["docker","exec","citms-mysql","mysql","-uroot","-ppassword","ry","-N","-e",
        "SELECT COUNT(*) FROM citms_tax_data WHERE tax_id_number IN ('P7TRIPLE_UNIQUE','P7TRIPLE_DUP');"],
        capture_output=True, text=True)
    count = int(r.stdout.strip()) if r.stdout.strip().isdigit() else -1
    check("DB 仅 2 行（去重生效）", count == 2, f"got {count}")
    # Download error report
    st2, resp2 = req(opener, "GET", "/citms/tax/importErrorReport")
    check("错误报告下载 HTTP 200", st2 == 200, f"got {st2}")
    check("错误报告非空", len(resp2) > 100, f"size={len(resp2)}")
    # Cleanup
    subprocess.run(["docker","exec","citms-mysql","mysql","-uroot","-ppassword","ry","-e",
        "DELETE FROM citms_tax_data WHERE tax_id_number IN ('P7TRIPLE_UNIQUE','P7TRIPLE_DUP');"],
        capture_output=True)
    print(f"  [INFO] Cleaned P7TRIPLE rows")

def main():
    opener, cj = make_opener()
    login(opener)
    test_land_500(opener)
    test_land_error_report(opener)
    test_tax_500(opener)
    test_tax_triple_dedup(opener)
    print(f"\n{'='*40}")
    print(f"结果: {PASS} PASS / {FAIL} FAIL")
    sys.exit(1 if FAIL > 0 else 0)

if __name__ == "__main__":
    main()
