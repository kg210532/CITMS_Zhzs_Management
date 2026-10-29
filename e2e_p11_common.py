#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""CITMS e2e 公共骨架（P11-4）：BASE 读环境变量 + 登录/请求/断言helper

背景（评审 P11-4 ③「e2e 统一读 CITMS_BASE，便于容器化」）：
  原先 20 个 e2e 脚本里有 16 个把 `http://127.0.0.1:8081` 写死，另有 2 个写 `localhost`
  （IPv6 下可能走 ::1 而连不上）。本模块统一提供 BASE 与请求骨架，新脚本一律
  `from e2e_p11_common import ...`，不要再复制粘贴。

自检（证明环境变量真的生效，而不是被忽略）：
    python3 e2e_p11_common.py --selfcheck
    CITMS_BASE=http://127.0.0.1:9999 python3 e2e_p11_common.py --selfcheck   # 应报不可达
"""
import http.cookiejar
import json
import os
import sys
import urllib.error
import urllib.parse
import urllib.request

os.environ.setdefault("no_proxy", "*")
os.environ.setdefault("NO_PROXY", "*")

#: 被测服务基址。容器化时用 CITMS_BASE 覆盖（默认本机 8081）
BASE = os.environ.get("CITMS_BASE", "http://127.0.0.1:8081")

#: 演示口令候选（P11-3 起已从构建产物移除，但种子数据仍用它做登录固件）
PASSWORDS = ["admin123", "admin123"]


def make_opener():
    """独立会话（各自 CookieJar），多账号并发测试必须各用一个"""
    cj = http.cookiejar.CookieJar()
    return urllib.request.build_opener(urllib.request.HTTPCookieProcessor(cj))


def request(opener, method, path, form=None, headers=None, timeout=120, raw=None):
    """发请求，返回 (status, bytes)"""
    hdrs = {"X-Requested-With": "XMLHttpRequest"}
    data = raw
    if form is not None:
        data = urllib.parse.urlencode(form).encode("utf-8")
        hdrs["Content-Type"] = "application/x-www-form-urlencoded"
    if headers:
        hdrs.update(headers)
    req = urllib.request.Request(BASE + path, data=data, method=method, headers=hdrs)
    try:
        resp = opener.open(req, timeout=timeout)
        return resp.status, resp.read()
    except urllib.error.HTTPError as e:
        return e.code, e.read()
    except Exception as e:
        return 0, json.dumps({"code": -1, "msg": str(e)}).encode()


def jrequest(opener, method, path, form=None, **kw):
    """发请求并解析 JSON，返回 (status, dict)"""
    st, body = request(opener, method, path, form=form, **kw)
    try:
        return st, json.loads(body.decode("utf-8", "replace"))
    except Exception:
        return st, {"_raw": body.decode("utf-8", "replace")}


def login(opener, user, password=None):
    """登录；成功码是 code=0（不是 200）。返回 (code, msg)"""
    candidates = [password] if password else PASSWORDS
    last = (None, None)
    for pwd in candidates:
        st, j = jrequest(opener, "POST", "/login",
                         {"username": user, "password": pwd, "rememberMe": "false"})
        if j.get("code") == 0:
            return j.get("code"), j.get("msg")
        last = (j.get("code"), j.get("msg"))
    return last


def assert_true(cond, desc, detail=""):
    """统一断言输出；返回 bool 便于汇总"""
    print("  [%s] %-56s %s" % ("PASS" if cond else "FAIL", desc, detail))
    return bool(cond)


def _selfcheck():
    print("CITMS_BASE = %s" % BASE)
    op = make_opener()
    st, body = request(op, "GET", "/captchaImage", timeout=10)
    print("GET /captchaImage -> HTTP %s, %d bytes" % (st, len(body)))
    if st == 0:
        print("结果：目标不可达（若你改了 CITMS_BASE，这正是期望行为）")
        return 1
    code, msg = login(op, "admin_citms")
    print("登录 admin_citms -> code=%s msg=%s" % (code, msg))
    print("结果：%s" % ("可达且登录成功" if code == 0 else "可达但登录失败"))
    return 0 if code == 0 else 2


if __name__ == "__main__":
    if "--selfcheck" in sys.argv:
        sys.exit(_selfcheck())
    print(__doc__)
