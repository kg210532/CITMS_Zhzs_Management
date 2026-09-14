#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
WorkBuddy 本地模型负载诊断
=========================
回答一个问题：**在 WorkBuddy 里跑本地模型，时间到底花在哪了？**

用法：
    python3 wb-diagnose.py                # 全量诊断
    python3 wb-diagnose.py --json         # 输出 JSON（便于二次处理）
    python3 wb-diagnose.py --prefill-tps 90.2   # 指定本机实测 prefill 速度（默认 90.2）

数据全部来自 WorkBuddy 本地文件，无需改任何配置、不联网、不读取对话内容：
    ~/.workbuddy/traces/<pid>/trace_*.json     调用次数 / token / 缓存 / 单次耗时
    ~/.workbuddy/workbuddy.db                  会话上下文占用
    ~/.workbuddy/models.json                   自定义模型配置
    ~/.workbuddy/projects/**/*.jsonl           工具结果规模（只统计长度，不读内容）
    ~/.workbuddy/settings.json                 已启用插件
"""

import argparse
import glob
import json
import os
import sqlite3
import sys
from collections import Counter, defaultdict

WB = os.path.expanduser("~/.workbuddy")
DEFAULT_PREFILL_TPS = 90.2  # M1 Max 64G / Qwen3.8-27B Q6_K / llama.cpp b10865 实测
# 应用内置 skills（旧版漏统计 —— 它同样进固定前缀）
# ⚠️ 根取整个 workbuddy-builtin 树（55 个 SKILL.md），不是它的 skills/ 子目录（仅 29 个）
APP_BUILTIN_SKILLS = (
    "/Applications/WorkBuddy.app/Contents/Resources/app.asar.unpacked"
    "/resources/plugins/workbuddy-builtin"
)
# 工作区 memory/MEMORY.md 的注入上限（超出即被静默截断，尾部规则丢失）
MEM_LIMIT = 3000


# ---------------------------------------------------------------- 工具
def hr(title="", w=92):
    if title:
        print(f"\n{'=' * w}\n{title}\n{'=' * w}")
    else:
        print("-" * w)


def is_local_model(name):
    s = str(name).lower()
    return s.endswith(".gguf") or s.startswith("custom-local") or "/models/" in s


def short(name, n=30):
    b = os.path.basename(str(name))
    return b[: n - 1] + "…" if len(b) > n else b


def parse_description(txt):
    """取 SKILL.md frontmatter 里 description 的**全文**。

    ⚠️ 旧版只取 `description:` 所在行的单行值 → 对 `description: |` / `description: >`
    这类 YAML 块标量只统计到第一行，严重低估（实测低估约 35%）。此处按 YAML 块标量
    的缩进规则收集后续行，并折叠为单行返回。
    """
    if not txt.startswith("---"):
        return ""
    fm = txt[3:].split("\n---", 1)[0]
    lines = fm.splitlines()
    for i, ln in enumerate(lines):
        s = ln.strip()
        if not s.startswith("description:"):
            continue
        val = s[len("description:"):].strip()
        if val[:1] in ("|", ">"):          # 块标量：内容在后续缩进行
            block = []
            for nxt in lines[i + 1:]:
                if not nxt.strip():
                    continue
                if not nxt.startswith((" ", "\t")):   # 回到同级键 → 块结束
                    break
                block.append(nxt.strip())
            return " ".join(block)
        return val
    return ""


# ---------------------------------------------------------------- 1. traces
def load_traces():
    rows = []
    for f in glob.glob(f"{WB}/traces/*/trace_*.json"):
        try:
            d = json.load(open(f, encoding="utf-8"))
        except Exception:
            continue
        t = d.get("trace", {})
        mi = t.get("modelInfo") or {}
        ms = mi.get("models") or []
        if not ms:
            continue
        gens = sorted(
            [s for s in d.get("spans", []) if s.get("name") == "generation"],
            key=lambda s: str(s.get("startedAt", "")),
        )
        rows.append(
            {
                "started": str(t.get("startedAt", ""))[:19],
                "model": str(ms[0]),
                "calls": mi.get("callCount", 0),
                "inp": mi.get("totalInputTokens", 0),
                "out": mi.get("totalOutputTokens", 0),
                "cached": mi.get("totalCachedTokens", 0),
                "gens": [(g.get("duration") or 0) / 1000 for g in gens],
                "spans": d.get("spans", []),
            }
        )
    rows.sort(key=lambda r: r["started"])
    return rows


def report_overview(rows):
    hr("一、总览：本地模型 vs 云端模型")
    grp = defaultdict(lambda: {"ses": 0, "calls": 0, "inp": 0, "out": 0, "cached": 0})
    for r in rows:
        g = grp[r["model"]]
        g["ses"] += 1
        g["calls"] += r["calls"]
        g["inp"] += r["inp"]
        g["out"] += r["out"]
        g["cached"] += r["cached"]
    print(f"{'模型':<34}{'会话':>6}{'调用':>7}{'输入tok':>14}{'缓存率':>9}{'均次输入':>11}")
    print("-" * 92)
    local_calls = cloud_calls = 0
    for m, g in sorted(grp.items(), key=lambda x: -x[1]["calls"]):
        tag = ""
        if is_local_model(m):
            local_calls += g["calls"]
            tag = " ←本地"
        else:
            cloud_calls += g["calls"]
        avg = g["inp"] / max(1, g["calls"])
        lc = g["cached"] / max(1, g["inp"]) * 100
        print(f"{short(m, 32):<34}{g['ses']:>6}{g['calls']:>7,}{g['inp']:>14,}{lc:>8.1f}%{avg:>11,.0f}{tag}")
    print("-" * 92)
    print(f"本地模型调用 {local_calls:,} 次 | 云端模型调用 {cloud_calls:,} 次")
    return grp


# ---------------------------------------------------------------- 2. 冷启动
def report_coldstart(rows, tps):
    hr("二、【核心】冷启动 vs 稳态 —— prefill 成本真正在哪")
    loc = [r for r in rows if is_local_model(r["model"]) and r["gens"]]
    if not loc:
        print("未发现本地模型的 generation 记录。")
        return None
    print(f"{'会话起始':<21}{'首调耗时':>11}{'反推固定开销':>15}{'后续中位':>10}{'调用':>6}{'缓存率':>8}")
    print("-" * 92)
    firsts, rows_out = [], []
    for r in loc:
        ds = r["gens"]
        rest = sorted(ds[1:])
        med = rest[len(rest) // 2] if rest else 0.0
        est = ds[0] * tps
        firsts.append(ds[0])
        rows_out.append((r, ds[0], est, med))
        lc = r["cached"] / max(1, r["inp"]) * 100
        print(f"{r['started']:<21}{ds[0]:>10.1f}s{est:>15,.0f}{med:>9.1f}s{len(ds):>6}{lc:>7.1f}%")
    fs = sorted(firsts)
    mid = fs[len(fs) // 2]
    print("-" * 92)
    print(f"首次调用耗时: 中位 {mid:.1f}s ({mid/60:.1f} 分钟) | 均值 {sum(fs)/len(fs):.1f}s | 最大 {max(fs):.1f}s")
    print(f"反推客户端固定开销: 中位 {mid*tps:,.0f} token | 最大 {max(fs)*tps:,.0f} token")
    print(f"\n>>> {len(fs)} 个会话的冷启动累计 {sum(fs)/60:.1f} 分钟，"
          f"约 {sum(fs)/60/60:.1f} 小时\n>>> 按 {tps} t/s 换算，每减少 1 万 token 固定开销 ≈ 省 {10000/tps/60:.1f} 分钟/次冷启动")
    return dict(n=len(fs), median=mid, total_s=sum(fs), est_tokens=mid * tps)


# ---------------------------------------------------------------- 3. 固定开销
def report_fixed_cost():
    hr("三、固定开销由什么构成")
    # skill 描述
    tot_n = tot_ch = 0
    groups = {}
    roots = [
        (f"{WB}/skills", "用户级 ~/.workbuddy/skills/"),
        (f"{WB}/plugins/cache", "已装插件（cache）"),
        (APP_BUILTIN_SKILLS, "应用内置 skills"),
    ]
    for root, label in roots:
        n = ch = 0
        for f in glob.glob(f"{root}/**/SKILL.md", recursive=True):
            try:
                txt = open(f, encoding="utf-8", errors="replace").read()
            except Exception:
                continue
            d = parse_description(txt)
            n += 1
            ch += len(d)
        groups[label] = (n, ch)
        tot_n += n
        tot_ch += ch
    print(f"{'来源':<34}{'SKILL.md 数':>12}{'description 字符':>18}{'≈token':>10}")
    print("-" * 92)
    for k, (n, ch) in sorted(groups.items(), key=lambda x: -x[1][1]):
        print(f"{k:<34}{n:>12}{ch:>18,}{ch/2.2:>10,.0f}")
    print("-" * 92)
    print(f"{'合计':<34}{tot_n:>12}{tot_ch:>18,}{tot_ch/2.2:>10,.0f}")

    # 已启用插件
    try:
        s = json.load(open(f"{WB}/settings.json", encoding="utf-8"))
        ep = s.get("enabledPlugins") or {}
        on = [k for k, v in ep.items() if v]
        print(f"\n已启用插件（{len(on)} 个，每个都在往固定前缀里加工具定义）:")
        for k in on:
            print(f"  · {k}")
    except Exception:
        print("\n(未读取到 settings.json)")

    # MCP 工具枚举频次
    n_mcp = 0
    for f in glob.glob(f"{WB}/traces/*/trace_*.json"):
        try:
            d = json.load(open(f, encoding="utf-8"))
        except Exception:
            continue
        n_mcp += sum(1 for s in d.get("spans", []) if s.get("name") == "mcp_tools")
    print(f"\ntrace 中 `mcp_tools` span 共 {n_mcp:,} 次 —— 数值越高，说明每轮都在重新序列化工具清单。")
    return tot_ch / 2.2


# ---------------------------------------------------------------- 4. 每轮新增
def report_tool_outputs(top=14):
    hr("四、稳态：每轮新增内容的成本（工具结果规模）")
    stat = defaultdict(lambda: {"n": 0, "ch": 0, "max": 0})
    tot_ch = tot_n = 0
    big = []
    for f in glob.glob(f"{WB}/projects/**/*.jsonl", recursive=True):
        try:
            fh = open(f, encoding="utf-8", errors="replace")
        except Exception:
            continue
        for line in fh:
            line = line.strip()
            if not line:
                continue
            try:
                d = json.loads(line)
            except Exception:
                continue
            if not isinstance(d, dict) or d.get("type") != "function_call_result":
                continue
            out = d.get("output")
            if isinstance(out, (dict, list)):
                out = json.dumps(out, ensure_ascii=False)
            if not isinstance(out, str):
                continue
            L = len(out)
            name = d.get("name") or "?"
            s = stat[name]
            s["n"] += 1
            s["ch"] += L
            s["max"] = max(s["max"], L)
            tot_ch += L
            tot_n += 1
            big.append((L, name, d.get("timestamp", "")))
        fh.close()
    if not tot_n:
        print("未找到 projects/*.jsonl 记录。")
        return
    print(f"工具结果共 {tot_n:,} 次 | 总字符 {tot_ch:,} ≈ {tot_ch/2.2:,.0f} token\n")
    print(f"{'工具':<22}{'次数':>7}{'均token':>9}{'最大token':>11}{'占比':>8}")
    print("-" * 92)
    for k, v in sorted(stat.items(), key=lambda x: -x[1]["ch"])[:top]:
        avg = v["ch"] / max(1, v["n"])
        print(f"{k[:20]:<22}{v['n']:>7,}{avg/2.2:>9,.0f}{v['max']/2.2:>11,.0f}{v['ch']/tot_ch*100:>7.1f}%")
    print("-" * 92)
    print(f"\n最贵的 {min(8, len(big))} 次（单轮 prefill 成本 @90.2 t/s）：")
    for L, name, ts in sorted(big, reverse=True)[: min(8, len(big))]:
        tok = L / 2.2
        print(f"  {tok:>9,.0f} token ({L:,} 字符)  ≈ {tok/90.2:>6.1f}s  {name[:18]:<20}{str(ts)[:19]}")
    print("\n→ 优化：Read 带 offset/limit；Bash 加 `| head -N`；Grep 限 head_limit；禁止重复读同一文件")


# ---------------------------------------------------------------- 5. 配置
def report_config():
    hr("五、模型配置检查")
    try:
        ms = json.load(open(f"{WB}/models.json", encoding="utf-8"))
    except Exception:
        print("(未读取到 models.json)")
        return
    for m in ms:
        miss = [k for k in ("maxInputTokens", "maxOutputTokens") if not m.get(k)]
        flag = "  ⚠ 缺 " + " / ".join(miss) if miss else ""
        print(f"· {m.get('name') or m.get('id')}")
        print(f"    url={m.get('url')}  maxInput={m.get('maxInputTokens')}  "
              f"maxOutput={m.get('maxOutputTokens')}  toolCall={m.get('supportsToolCall')}{flag}")
    try:
        con = sqlite3.connect(f"file:{WB}/workbuddy.db?mode=ro", uri=True)
        rows = con.execute(
            "SELECT u.session_id, u.used, u.size, s.model FROM session_usage u "
            "LEFT JOIN sessions s ON s.id = u.session_id ORDER BY u.updated_at DESC LIMIT 10"
        ).fetchall()
        print(f"\n最近 10 个会话的上下文占用：")
        print(f"  {'used':>9}{'size':>9}{'占用率':>8}  模型")
        for sid, used, size, model in rows:
            print(f"  {used:>9,}{size:>9,}{(used/max(1,size))*100:>7.1f}%  {short(model or '?', 34)}")
        con.close()
    except Exception as e:
        print(f"\n(sqlite 读取失败: {e})")


# ---------------------------------------------------------------- 6. 本项目记忆
def report_project_memory():
    """本项目（工作区）自身的固定成本 —— 只有 MEMORY.md 会被自动注入。

    这是"本项目"唯一能自己砍的一块钱：工具定义的 skill/插件是全局的，
    而 memory/MEMORY.md 属于本项目，每会话都随前缀注入一次。
    """
    hr("六、本项目记忆开销（唯一由本项目贡献的每会话固定成本）")
    mdir = os.path.join(os.path.dirname(os.path.abspath(__file__)), ".workbuddy", "memory")
    if not os.path.isdir(mdir):
        print(f"(未找到 {mdir})")
        return
    mem = os.path.join(mdir, "MEMORY.md")

    def nchars(p):
        try:
            return len(open(p, encoding="utf-8", errors="replace").read())
        except Exception:
            return 0

    mch = nchars(mem)
    logs = [
        f for f in sorted(glob.glob(os.path.join(mdir, "*.md")))
        if os.path.basename(f) != "MEMORY.md"
    ]
    print(f"{'文件':<30}{'字符':>10}   性质")
    print("-" * 92)
    print(f"{'MEMORY.md':<30}{mch:>10,}   🔴 每会话随前缀注入")
    ltot = 0
    for f in logs:
        c = nchars(f)
        ltot += c
        print(f"{os.path.basename(f):<30}{c:>10,}   按需读取（不注入）")
    print("-" * 92)
    print(f"{'日志合计（不注入）':<30}{ltot:>10,}")
    print(f"\n本项目每会话固定成本 ≈ MEMORY.md 注入量 = {mch:,} 字符"
          f" ≈ {mch/1.4:,.0f} token ≈ {mch/1.4/90.2:,.1f} 秒冷启动")
    if mch > MEM_LIMIT:
        print(f"  ⚠ 超出注入上限（约 {MEM_LIMIT:,} 字符）{mch-MEM_LIMIT:,} 字符"
              f" → 尾部会被**静默截断**，靠后的规则不进模型！")
    else:
        print(f"  ✅ 在上限（约 {MEM_LIMIT:,} 字符）内，全文可注入，无截断")
    print("→ 砍本项目这一块：把细则移到外部文档，MEMORY.md 只留「必守规则」。")
    print("→ 日志不注入，但整读一次很贵：先 Grep 定位再带 offset/limit，别整读 400 行的日志。")


# ---------------------------------------------------------------- main
def main():
    ap = argparse.ArgumentParser(description="WorkBuddy 本地模型负载诊断")
    ap.add_argument("--prefill-tps", type=float, default=DEFAULT_PREFILL_TPS,
                    help=f"本机实测 prefill 速度（默认 {DEFAULT_PREFILL_TPS}）")
    ap.add_argument("--json", action="store_true", help="输出 JSON")
    a = ap.parse_args()

    if not os.path.isdir(WB):
        sys.exit(f"未找到 {WB}")

    rows = load_traces()
    if not rows:
        sys.exit("未找到 trace 数据。")

    if a.json:
        loc = [r for r in rows if is_local_model(r["model"]) and r["gens"]]
        out = {
            "local_sessions": len(loc),
            "cold_start_s": sorted(r["gens"][0] for r in loc),
            "prefill_tps": a.prefill_tps,
        }
        print(json.dumps(out, ensure_ascii=False, indent=2))
        return

    print("WorkBuddy 本地模型负载诊断")
    print(f"数据源: {WB}   |  换算基准: prefill {a.prefill_tps} t/s")
    report_overview(rows)
    report_coldstart(rows, a.prefill_tps)
    report_fixed_cost()
    report_tool_outputs()
    report_config()
    report_project_memory()

    hr("结论")
    print("""  1) prefill 的成本集中在【会话冷启动】，不是每轮缓存失效。稳态轮次中位仅 20–60 秒。
  2) 唯一能真正改善 prefill 的动作 = 降低固定开销。
     ⚠ 注意收益差异：关闭几个【插件】通常只省 1–2 千 token；
       真正有效的是禁用用不到的【skill 类别】（本机 skill 描述占固定开销约 57%）。
       而 ~/.workbuddy/skills/ 目录通常只占 1% 左右，删它基本无效 —— 先看上面的数字再动手。
  3) 稳态下每轮等的是【工具结果新增的 token】→ 限制 Read/Bash/Grep 输出规模，
     尤其是避免重复读同一个大文件（一次 4 万字符 = 203 秒）。
  4) 只升级 llama.cpp 版本不改善 prefill（b10865 → b10938 实测 90.2 → 90.8 t/s）。
  5) 多子 agent 拆分 = 每个子 agent 各付一次冷启动，是净负收益。
  6) 全局 skill / 插件是"别人的钱"（需动客户端开关）；本项目唯一能自己砍的是
     memory/MEMORY.md。它超上限会被静默截断 → 不只是浪费 token，靠后的规则干脆进不了模型。""")


if __name__ == "__main__":
    main()
