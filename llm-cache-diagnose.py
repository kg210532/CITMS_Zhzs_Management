#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""llm-cache-diagnose —— 本地 LLM 缓存与上下文诊断（CITMS 项目自用）

用途：当你觉得"LLM 又变慢了"时跑一次，定位是缓存被破坏，还是上下文堆太深。

用法：
    python3 llm-cache-diagnose.py                # 自动分析 Continue 遥测
    python3 llm-cache-diagnose.py <llama日志>    # 额外分析 llama-server 日志

依据：本地推理提效实测报告.md 第十一章（2026-09-13 实测）。
"""
import json
import os
import re
import sys
from collections import Counter

DEV = os.path.expanduser("~/.continue/dev_data/0.2.0/chatInteraction.jsonl")
TOK = os.path.expanduser("~/.continue/dev_data/0.2.0/tokensGenerated.jsonl")
BAR = "=" * 74


def lcp(a, b):
    n = min(len(a), len(b))
    i = 0
    while i < n and a[i] == b[i]:
        i += 1
    return i


def analyse_continue():
    if not os.path.exists(DEV):
        print("未找到 Continue 遥测文件，跳过客户端分析。")
        print(f"  预期路径：{DEV}")
        return
    rows = [json.loads(l) for l in open(DEV, encoding="utf-8") if l.strip()]
    print(BAR)
    print(f"一、Continue 真实请求分析（{len(rows)} 条）")
    print(BAR)

    # --- 上下文规模 ---
    if os.path.exists(TOK):
        tk = [json.loads(l) for l in open(TOK, encoding="utf-8") if l.strip()]
        pt = sorted(r.get("promptTokens", 0) for r in tk)
        gt = sorted(r.get("generatedTokens", 0) for r in tk)
        print(f"\n【上下文规模】基于 {len(tk)} 条 token 事件")
        print(f"  promptTokens    中位 {pt[len(pt)//2]:>7}   最大 {max(pt):>7}")
        print(f"  generatedTokens 中位 {gt[len(gt)//2]:>7}   最大 {max(gt):>7}")
        med = pt[len(pt) // 2]
        est = max(1.0, 14.04 - 0.032 * (med / 1000 - 3.6))
        print(f"  → 中位深度 {med} token 时，decode 估算约 {est:.1f} t/s")
        print(f"     （实测曲线：3.6k→14.04，21.6k→11.83，43k→11.14 t/s）")

    # --- 前缀稳定性 / 模式切换 ---
    print(f"\n【前缀稳定性】")
    prev = None
    bad = []
    for i, r in enumerate(rows):
        p = r.get("prompt", "")
        if prev is not None:
            L = lcp(prev, p)
            rate = L / min(len(prev), len(p)) * 100
            if rate < 90:
                bad.append((i, r.get("timestamp", "")[:19], L, rate, len(prev), len(p)))
        prev = p
    good = len(rows) - 1 - len(bad)
    print(f"  相邻请求 100%/近满命中：{good} 次")
    print(f"  缓存塌陷（<90%）      ：{len(bad)} 次")
    if bad:
        print(f"\n  {'#':>4} {'时间':<20} {'LCP':>8} {'命中率':>8}")
        for i, ts, L, rate, a, b in bad:
            print(f"  {i:>4} {ts:<20} {L:>8} {rate:>7.1f}%")
        print("\n  提示：LCP=40 且紧跟 'You are in X mode' → 是切换 Continue 模式所致；")
        print("        在 rules 段附近分叉 → 是中途改动 .continue/rules/ 所致。")

    modes = []
    for r in rows:
        m = re.search(r"You are in (\w+) mode", r.get("prompt", ""))
        modes.append(m.group(1) if m else "?")
    sw = [(i, rows[i].get("timestamp", "")[:19], modes[i - 1], modes[i], len(rows[i].get("prompt", "")))
          for i in range(1, len(modes)) if modes[i] != modes[i - 1]]
    print(f"\n【模式使用】{dict(Counter(modes))}")
    print(f"【模式切换】{len(sw)} 次，全量重算合计 {sum(s[4] for s in sw):,} 字符")
    if sw:
        for i, ts, a, b, L in sw:
            print(f"  {ts}  {a:>6} → {b:<6}  prompt {L:,} 字符")


def analyse_llama_log(path):
    print()
    print(BAR)
    print(f"二、llama-server 日志分析：{path}")
    print(BAR)
    try:
        txt = open(path, encoding="utf-8", errors="replace").read()
    except OSError as e:
        print(f"  无法读取：{e}")
        return
    # 「prompt processing, n_tokens = X」：本次实际需要计算的 token 数（峰值即全量）
    per_req, cur = [], 0
    for line in txt.splitlines():
        m = re.search(r"prompt processing, n_tokens =\s*(\d+)", line)
        if m:
            cur = max(cur, int(m.group(1)))
        if "prompt eval time" in line:
            m2 = re.search(r"/\s*(\d+) tokens", line)
            if m2:
                per_req.append(int(m2.group(1)))
            cur = 0
    if not per_req:
        print("  未解析到请求记录（日志可能未包含 print_timing 输出）。")
        return
    per_req = sorted(per_req)
    full = [n for n in per_req if n > 1000]
    part = [n for n in per_req if n <= 1000]
    print(f"\n  请求总数            ：{len(per_req)}")
    print(f"  全量重算（>1000 token）：{len(full)} 次，最大 {max(per_req)} token")
    print(f"  命中良好（<=1000）    ：{len(part)} 次")
    if per_req:
        hit = len(part) / len(per_req) * 100
        print(f"  → 缓存命中率约 {hit:.0f}%")
    if len(full) > len(part):
        print("\n  ⚠ 多数请求在全量重算。检查：① 是否频繁切模式 ② 是否改过 rules ③ 是否每次开新会话")


def main():
    print()
    print("本地 LLM 诊断（依据：本地推理提效实测报告.md 第十一章）")
    analyse_continue()
    if len(sys.argv) > 1:
        analyse_llama_log(sys.argv[1])
    else:
        print()
        print("提示：加上 llama-server 日志路径可进一步分析缓存命中率，例如")
        print("  python3 llm-cache-diagnose.py ~/llama-llm.log")
        print("  （启动时把输出留下：bash start-llm.sh 2>&1 | tee ~/llama-llm.log）")
    print()


if __name__ == "__main__":
    main()
