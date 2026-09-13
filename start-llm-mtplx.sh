#!/bin/bash
# =============================================================================
# CITMS 本地 LLM 启动器 · MTPLX 运行时（MLX + 原生 MTP 投机解码）
# -----------------------------------------------------------------------------
# 依据：2026-09-13 本机实测
#   调优基准（2026-09-07 本机 MTPLX tune，suite=cold-long-code-192）
#     AR 10.73 / D1 18.72 / D2 18.99 / D3 26.67 tok/s   ← D3 为最优（2.49× AR）
#   真实会话（2026-09-13 request-log-8000.jsonl）
#     prefill ~80 tok/s；decode 中位 ~20 tok/s；前缀缓存命中时 TTFT 8s → 0.7s
#
# 用法：
#   bash start-llm-mtplx.sh              # 默认 turbo + D3，端口 8000
#   bash start-llm-mtplx.sh --port 8001  # 换端口
#   bash start-llm-mtplx.sh --status     # 看状态
#   bash start-llm-mtplx.sh --stop       # 停服务
# =============================================================================
set -uo pipefail

MTPLX_BIN="$HOME/.mtplx/bin/mtplx"
MODEL_DIR="$HOME/Models/Youssofal:Qwen3.8-27B-MTPLX-Optimized-Quality"
PORT=8000
MODEL_ID="Youssofal/Qwen3.8-27B-MTPLX-Optimized-Quality"

# ---- 参数解析 ----
MODE="serve"
while [ $# -gt 0 ]; do
  case "$1" in
    --port)   PORT="$2"; shift 2 ;;
    --model)  MODEL_DIR="$2"; shift 2 ;;
    --status) MODE="status"; shift ;;
    --stop)   MODE="stop"; shift ;;
    --tune)   MODE="tune"; shift ;;
    -h|--help)
      sed -n '2,20p' "$0" | sed 's/^# \{0,1\}//'
      exit 0 ;;
    *) echo "未知参数: $1"; exit 1 ;;
  esac
done

if [ ! -x "$MTPLX_BIN" ]; then
  echo "错误：未找到 MTPLX 运行时 $MTPLX_BIN"
  echo "安装：pip install mtplx   或  访问 https://mtplx.com"
  exit 1
fi

case "$MODE" in
  status)
    "$MTPLX_BIN" status
    echo "---"
    if lsof -nP -iTCP:"${PORT}" -sTCP:LISTEN >/dev/null 2>&1; then
      echo "端口 ${PORT}：监听中 ✓"
    else
      echo "端口 ${PORT}：未监听"
    fi
    ;;
  stop)
    echo "停止端口 ${PORT} 上的 MTPLX 服务..."
    "$MTPLX_BIN" stop --port "${PORT}" 2>/dev/null || {
      PID=$(lsof -nP -iTCP:"${PORT}" -sTCP:LISTEN -t 2>/dev/null | head -1)
      [ -n "${PID}" ] && kill "${PID}" && echo "已终止 PID ${PID}" || echo "该端口无服务"
    }
    ;;
  tune)
    # 在本机重跑调优（AR + D1..D3），结果写入 ~/.mtplx/tuning.json
    echo "开始本机调优（约 3-5 分钟，会占满 GPU）..."
    "$MTPLX_BIN" tune --model "$MODEL_DIR" --profile turbo --depths 1,2,3 --yes
    ;;
  serve)
    echo "=============================================="
    echo " MTPLX 本地 LLM 服务"
    echo "   模型  : ${MODEL_DIR}"
    echo "   档位  : turbo（官方推荐；勿用 sustained，实测更慢）"
    echo "   MTP 深度: D3（本机实测最优，2.49× AR）"
    echo "   端口  : ${PORT}"
    echo "   接口  : OpenAI / Anthropic 兼容"
    echo "=============================================="
    # 说明：mtplx_runtime.json 内已固化 depth=3 / turbo / 采样参数，运行时自动读取
    exec "$MTPLX_BIN" serve --model "${MODEL_DIR}" --port "${PORT}" --profile turbo
    ;;
esac
