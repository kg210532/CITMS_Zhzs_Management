#!/bin/bash
# =============================================================================
#  CITMS 综合治税系统 · 一键停止脚本
#  适用环境：Apple Silicon macOS 15.x（迁移后环境）
# -----------------------------------------------------------------------------
#  用法：
#     bash stop-all.sh                  # 停止 后端(8081) + 前端(5173)
#     bash stop-all.sh --backend        # 只停后端
#     bash stop-all.sh --frontend       # 只停前端
#     bash stop-all.sh --status         # 只看运行状态，不做任何停止
#     bash stop-all.sh --with-mysql     # 连 Docker 容器 citms-mysql 一起停
#     bash stop-all.sh -h               # 显示本帮助
#
#  启动：bash start-all.sh
# -----------------------------------------------------------------------------
#  停止策略（三重兜底，任一生效即可）：
#     ① PID 文件  backend_8081.pid / frontend_5173.pid（脚本自己启动时写入）
#     ② 进程特征  jar 名 / 本项目 vite 路径（手工或用其他方式启动的也能命中）
#     ③ 端口占用  按监听 8081 / 5173 的 PID 收尾（前两者失效时兜底）
#  先 SIGTERM 优雅停止，超过等待时间仍未释放才 SIGKILL。
#  说明：MySQL 容器默认不停（数据在容器卷中，长期运行更省事）；
#        需要一并停止请加 --with-mysql。
# =============================================================================

BASE="$(cd "$(dirname "$0")" && pwd)"

BACKEND_PORT=8081
FRONTEND_PORT=5173
DB_CONTAINER="citms-mysql"

BACKEND_PIDFILE="$BASE/backend_8081.pid"
FRONTEND_PIDFILE="$BASE/frontend_5173.pid"

WAIT_RELEASE=15   # 等待端口释放上限（秒），超时后 SIGKILL

# ---------- 输出着色（非终端自动降级为纯文本） ----------
if [ -t 1 ]; then
  C_R=$'\033[31m'; C_G=$'\033[32m'; C_Y=$'\033[33m'; C_B=$'\033[36m'; C_D=$'\033[2m'; C_0=$'\033[0m'
else
  C_R=''; C_G=''; C_Y=''; C_B=''; C_D=''; C_0=''
fi
say()  { printf '%s\n' "$*"; }
step() { printf '\n%s>>> %s%s\n' "$C_B" "$*" "$C_0"; }
ok()   { printf '    %s✓%s %s\n' "$C_G" "$C_0" "$*"; }
warn() { printf '    %s!%s %s\n' "$C_Y" "$C_0" "$*"; }
err()  { printf '    %s✗%s %s\n' "$C_R" "$C_0" "$*" >&2; }
dim()  { printf '      %s%s%s\n' "$C_D" "$*" "$C_0"; }

# ---------- 基础工具函数 ----------
port_pids()    { lsof -tiTCP:"$1" -sTCP:LISTEN -P -n 2>/dev/null; }
is_listening() { lsof -iTCP:"$1" -sTCP:LISTEN -P -n >/dev/null 2>&1; }
tcp_reachable(){ (exec 3<>/dev/tcp/127.0.0.1/"$1") 2>/dev/null; }

wait_port_free() {
  local port="$1" limit="${2:-15}" i=0
  while [ "$i" -lt "$limit" ]; do
    is_listening "$port" || return 0
    sleep 1
    i=$((i + 1))
  done
  return 1
}

# 按 PID 文件停止
kill_by_pidfile() {
  local pf="$1" label="$2" p
  [ -f "$pf" ] || return 1
  p=$(tr -d ' \n' < "$pf" 2>/dev/null)
  rm -f "$pf"
  if [ -n "$p" ] && kill -0 "$p" 2>/dev/null; then
    kill "$p" 2>/dev/null && ok "${label}：已向 PID=${p}（PID 文件）发送 SIGTERM"
    return 0
  fi
  return 1
}

usage() {
  sed -n '/用法：/,/^# -\{5,\}/p' "$0" | sed 's/^# \{0,1\}//' | sed '$d'
}

# ---------- 参数解析 ----------
ONLY_BACKEND=0; ONLY_FRONTEND=0; WITH_MYSQL=0; STATUS_ONLY=0
while [ $# -gt 0 ]; do
  case "$1" in
    --backend)    ONLY_BACKEND=1 ;;
    --frontend)   ONLY_FRONTEND=1 ;;
    --with-mysql) WITH_MYSQL=1 ;;
    -s|--status)  STATUS_ONLY=1 ;;
    -h|--help)    usage; exit 0 ;;
    *)            err "未知参数：$1"; say ""; usage; exit 1 ;;
  esac
  shift
done

if [ "$ONLY_BACKEND" = "1" ] && [ "$ONLY_FRONTEND" = "1" ]; then
  DO_BACKEND=1; DO_FRONTEND=1
elif [ "$ONLY_BACKEND" = "1" ]; then
  DO_BACKEND=1; DO_FRONTEND=0
elif [ "$ONLY_FRONTEND" = "1" ]; then
  DO_BACKEND=0; DO_FRONTEND=1
else
  DO_BACKEND=1; DO_FRONTEND=1
fi

# ---------- 状态查询模式 ----------
if [ "$STATUS_ONLY" = "1" ]; then
  step "CITMS 运行状态"
  DOCKER_BIN="$(command -v docker 2>/dev/null || echo /Users/macbook/.docker/bin/docker)"
  if [ -x "$DOCKER_BIN" ] && [ "$("$DOCKER_BIN" inspect -f '{{.State.Running}}' "$DB_CONTAINER" 2>/dev/null)" = "true" ]; then
    ok "数据库    容器 $DB_CONTAINER 运行中（不随本脚本停止）"
  elif tcp_reachable 3307; then
    ok "数据库    127.0.0.1:3307 可达（非 Docker 托管）"
  else
    warn "数据库    容器 $DB_CONTAINER 未运行，且 3307 不可达"
  fi
  if is_listening "$BACKEND_PORT"; then
    ok "后端      $BACKEND_PORT 监听中（PID=$(port_pids "$BACKEND_PORT" | tr '\n' ' ')）"
  else
    warn "后端      $BACKEND_PORT 未运行"
  fi
  if is_listening "$FRONTEND_PORT"; then
    ok "前端      $FRONTEND_PORT 监听中（PID=$(port_pids "$FRONTEND_PORT" | tr '\n' ' ')）"
  else
    warn "前端      $FRONTEND_PORT 未运行"
  fi
  say ""
  exit 0
fi

say "${C_B}CITMS 停止脚本${C_0}  ${C_D}$(date '+%Y-%m-%d %H:%M:%S')${C_0}"
say "${C_D}项目目录 $BASE${C_0}"

# =============================================================================
# 1) 后端（端口 8081）
# =============================================================================
if [ "$DO_BACKEND" = "1" ]; then
  step "停止后端（端口 ${BACKEND_PORT}）"

  kill_by_pidfile "$BACKEND_PIDFILE" "后端"

  if pgrep -f 'ruoyi-admin\.jar' >/dev/null 2>&1; then
    pkill -f 'ruoyi-admin\.jar' 2>/dev/null && ok "后端：按 jar 特征匹配到进程，已发送 SIGTERM"
  fi

  if is_listening "$BACKEND_PORT"; then
    for p in $(port_pids "$BACKEND_PORT"); do
      kill "$p" 2>/dev/null && ok "后端：按端口占用者 PID=$p 发送 SIGTERM"
    done
  fi

  if wait_port_free "$BACKEND_PORT" "$WAIT_RELEASE"; then
    if is_listening "$BACKEND_PORT"; then
      warn "端口 $BACKEND_PORT 仍被占用"
    else
      ok "端口 $BACKEND_PORT 已释放"
    fi
  else
    warn "等待 ${WAIT_RELEASE}s 未释放，强制结束（SIGKILL）"
    for p in $(port_pids "$BACKEND_PORT"); do
      kill -9 "$p" 2>/dev/null && ok "已强制结束 PID=$p"
    done
    sleep 1
    is_listening "$BACKEND_PORT" && err "端口 $BACKEND_PORT 仍被占用，请手动排查：lsof -iTCP:$BACKEND_PORT -sTCP:LISTEN" \
                                 || ok "端口 $BACKEND_PORT 已释放"
  fi

  rm -f "$BACKEND_PIDFILE"
fi

# =============================================================================
# 2) 前端（端口 5173）
# =============================================================================
if [ "$DO_FRONTEND" = "1" ]; then
  step "停止前端（端口 ${FRONTEND_PORT}）"

  kill_by_pidfile "$FRONTEND_PIDFILE" "前端(npm)"

  # npm run dev 会派生子进程（sh -c vite → node vite），
  # 只按 PID 文件杀 npm 会留下孤儿 vite 继续占用 5173，故按本项目路径特征一并清理
  if pgrep -f 'citms-ui/node_modules' >/dev/null 2>&1; then
    pkill -f 'citms-ui/node_modules' 2>/dev/null && ok "前端：按 vite 路径特征匹配到进程，已发送 SIGTERM"
  fi

  if is_listening "$FRONTEND_PORT"; then
    for p in $(port_pids "$FRONTEND_PORT"); do
      kill "$p" 2>/dev/null && ok "前端：按端口占用者 PID=$p 发送 SIGTERM"
    done
  fi

  if wait_port_free "$FRONTEND_PORT" "$WAIT_RELEASE"; then
    if is_listening "$FRONTEND_PORT"; then
      warn "端口 $FRONTEND_PORT 仍被占用"
    else
      ok "端口 $FRONTEND_PORT 已释放"
    fi
  else
    warn "等待 ${WAIT_RELEASE}s 未释放，强制结束（SIGKILL）"
    for p in $(port_pids "$FRONTEND_PORT"); do
      kill -9 "$p" 2>/dev/null && ok "已强制结束 PID=$p"
    done
    sleep 1
    is_listening "$FRONTEND_PORT" && err "端口 $FRONTEND_PORT 仍被占用，请手动排查：lsof -iTCP:$FRONTEND_PORT -sTCP:LISTEN" \
                                  || ok "端口 $FRONTEND_PORT 已释放"
  fi

  rm -f "$FRONTEND_PIDFILE"
fi

# =============================================================================
# 3) 数据库（可选）
# =============================================================================
if [ "$WITH_MYSQL" = "1" ]; then
  step "停止数据库容器 $DB_CONTAINER"
  DOCKER_BIN="$(command -v docker 2>/dev/null || echo /Users/macbook/.docker/bin/docker)"
  if [ ! -x "$DOCKER_BIN" ]; then
    warn "未找到 docker 命令，跳过"
  elif [ "$("$DOCKER_BIN" inspect -f '{{.State.Running}}' "$DB_CONTAINER" 2>/dev/null)" = "true" ]; then
    if "$DOCKER_BIN" stop "$DB_CONTAINER" >/dev/null 2>&1; then
      ok "容器 $DB_CONTAINER 已停止"
    else
      err "容器停止失败，请手动执行：docker stop $DB_CONTAINER"
    fi
  else
    warn "容器 $DB_CONTAINER 本就未运行"
  fi
fi

# =============================================================================
# 4) 汇总
# =============================================================================
say ""
say "${C_G}✅ 停止流程完成${C_0}"
say ""
BACKEND_RUNNING=0; FRONTEND_RUNNING=0
is_listening "$BACKEND_PORT"  && BACKEND_RUNNING=1
is_listening "$FRONTEND_PORT" && FRONTEND_RUNNING=1
say "  后端 ${BACKEND_PORT}：$([ "$BACKEND_RUNNING" = "1" ] && echo '仍在运行' || echo '已停止')"
say "  前端 ${FRONTEND_PORT}：$([ "$FRONTEND_RUNNING" = "1" ] && echo '仍在运行' || echo '已停止')"

if [ "$WITH_MYSQL" != "1" ]; then
  DOCKER_BIN="$(command -v docker 2>/dev/null || echo /Users/macbook/.docker/bin/docker)"
  if [ -x "$DOCKER_BIN" ] && [ "$("$DOCKER_BIN" inspect -f '{{.State.Running}}' "$DB_CONTAINER" 2>/dev/null)" = "true" ]; then
    say "  数据库   容器 $DB_CONTAINER 仍运行（如需停止：bash $BASE/stop-all.sh --with-mysql）"
  fi
fi
say ""
say "  重新启动  bash $BASE/start-all.sh"
say "  查看状态  bash $BASE/start-all.sh --status"
