#!/bin/bash
# =============================================================================
# CITMS 本地 LLM 启动器 · llama.cpp（优化配置版）
# -----------------------------------------------------------------------------
# 配置依据：2026-09-13 本机实测（M1 Max 64GB / macOS 15.7.7 / b10865）
#   基线（关闭投机解码）            : prefill 98.6 t/s  decode  9.49 t/s
#   draft-mtp n=3  ← 本脚本默认     : prefill 95.1 t/s  decode 12.20 t/s  (1.29×)
#   draft-mtp n=2（原配置）         : prefill 97.2 t/s  decode 10.67 t/s  (1.12×)
#   ngram-mod n-max=64（原配置的一部分）: decode  8.98 t/s  (0.95×，净倒扣)
#   原完整配置（mtp n2 + ngram 64）  : decode 10.28 t/s  (1.08×)
#
# 相对原配置的三处改动与理由：
#   1) 去掉 ngram-mod 那一路        —— 它单独就是负收益（0.95×），
#      与 MTP 叠加还把 12.2 拖回 11.79
#   2) --spec-draft-n-max 2 → 3     —— 本机实测最优；2 档只拿到 10.67
#   3) -b 8192 → 2048               —— 纯省内存；llama-bench 实测 ub 512/1024/2048
#      对 prefill 与 decode 均无影响
#   （-t 6 → 8 无速度影响，仅保持一致）
#
# 上下文深度的真相（2026-09-13 续测 + 2026-09-14 P7 复核）：
#   -c 容量（64k/128k/256k）不影响速度 —— KV 按需分配，256k 保留即可
#     （P7 实测峰值 153,012 token，256k 是超长会话的安全垫，**不要降**）
#   实际填充深度强烈影响 decode：3.6k→14.04 t/s，21.6k→11.83，43k→11.14
#   真实负载 12.9 万 token → 约 8 t/s。控制会话长度比调参数有效得多。
#   **prefill 同样随深度衰减**（此前误记为"影响很小"，已更正）：
#     993 token→95.10 t/s ｜ 38,978→83.32 ｜ 深上下文下 2.5k→59.49（−38%）
#
# 用法：
#   bash start-llm.sh                  # 默认 quality 档，端口 8080
#   bash start-llm.sh --fast           # IQ4_XS 模型，32k 上下文（速度优先）
#   bash start-llm.sh --no-reasoning   # 关闭推理链（省输出 token）
#   bash start-llm.sh --port 8082      # 换端口
#   bash start-llm.sh --bench          # 只跑基准不启服务
#   bash start-llm.sh --status         # 看状态
#   bash start-llm.sh --stop           # 停服务
# =============================================================================
set -uo pipefail

LLAMA_DIR="$HOME/llama-b10865"
MODELS="$HOME/Models"
PORT=8080
PROFILE="quality"
REASONING="off"
ACTION="serve"

# 模型档位
Q6P="$MODELS/Qwen3.8-27B-Uncensored-HauhauCS-Aggressive-Q6_K_P.gguf"
Q6M="$MODELS/Qwen3.8-27B-UD-Q6_K_M.gguf"
Q8P="$MODELS/Qwen3.8-27B-Uncensored-HauhauCS-Aggressive-Q8_K_P.gguf"
IQ4="$MODELS/Qwen3.8-27B-Uncensored-HauhauCS-Aggressive-IQ4_XS.gguf"

while [ $# -gt 0 ]; do
  case "$1" in
    --fast)         PROFILE="fast"; shift ;;
    --quality)      PROFILE="quality"; shift ;;
    --max)          PROFILE="max"; shift ;;
    --reasoning)    REASONING="auto"; shift ;;
    --no-reasoning) REASONING="off"; shift ;;
    --port)         PORT="$2"; shift 2 ;;
    --bench)        ACTION="bench"; shift ;;
    --status)       ACTION="status"; shift ;;
    --stop)         ACTION="stop"; shift ;;
    -h|--help)      sed -n '2,32p' "$0" | sed 's/^# \{0,1\}//'; exit 0 ;;
    *) echo "未知参数: $1"; exit 1 ;;
  esac
done

if [ ! -x "$LLAMA_DIR/llama-server" ]; then
  echo "错误：未找到 llama.cpp 构建 $LLAMA_DIR/llama-server"
  exit 1
fi

# ---- 档位参数 ----
case "$PROFILE" in
  fast)    MODEL="$IQ4"; CTX=32768  ;;
  quality) MODEL="$Q6P"; CTX=262144 ;;
  max)     MODEL="$Q8P"; CTX=262144 ;;
esac

SPEC_ARGS=(--spec-type draft-mtp --spec-draft-n-max 3)

case "$ACTION" in
  status)
    if lsof -nP -iTCP:"${PORT}" -sTCP:LISTEN >/dev/null 2>&1; then
      echo "端口 ${PORT}：监听中 ✓"
      curl -s --noproxy '*' "http://127.0.0.1:${PORT}/health" && echo ""
    else
      echo "端口 ${PORT}：未监听"
    fi
    echo "--- llama 进程 ---"
    pgrep -fl "llama-server" || echo "(无)"
    ;;
  stop)
    PID=$(lsof -nP -iTCP:"${PORT}" -sTCP:LISTEN -t 2>/dev/null | head -1)
    if [ -n "${PID}" ]; then kill "${PID}" && echo "已停止 PID ${PID}（端口 ${PORT}）"
    else echo "端口 ${PORT} 无服务"; fi
    ;;
  bench)
    echo "跑基准：$PROFILE 档（约 3-5 分钟）"
    cd "$LLAMA_DIR" || exit 1
    ./llama-bench -m "$MODEL" -ngl 99 -fa 1 -t 8 -b 2048 -ub 512 \
      -ctk f16 -ctv f16 -p 512,4096 -n 128 -r 3 -o md
    ;;
  serve)
    echo "=============================================================="
    echo " CITMS 本地 LLM（llama.cpp b10865）"
    echo "   档位    : ${PROFILE}"
    echo "   模型    : $(basename "$MODEL")"
    echo "   上下文  : ${CTX}   （注意：填充深度显著拖慢 decode 与 prefill）"
    echo "   投机解码: draft-mtp n=3   ← 实测最优（1.29× 基线）"
    echo "   推理链  : ${REASONING}"
    echo "   端口    : ${PORT}"
    echo "   预期    : prefill ~95 t/s   decode ~12.2 t/s"
    echo "=============================================================="
    cd "$LLAMA_DIR" || exit 1
    exec ./llama-server \
      -m "$MODEL" \
      --jinja --reasoning "${REASONING}" --no-reasoning-preserve \
      -ngl 99 -fa on \
      -c "${CTX}" \
      -b 2048 -ub 512 \
      -t 8 \
      -ctk f16 -ctv f16 \
      "${SPEC_ARGS[@]}" \
      -np 1 \
      --host 0.0.0.0 --port "${PORT}" \
      --min-p 0.0 --repeat-penalty 1.0 \
      --temp 0.6 --top-k 40 --top-p 0.95
    ;;
esac
