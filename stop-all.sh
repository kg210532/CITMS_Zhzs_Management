#!/bin/bash
# CITMS 一键停止脚本（迁移后专用）
#
# 停止本机后端（ruoyi-admin.jar，端口 8081）与前端（Vite dev，端口 5173）。
# 注：MySQL 由 Docker 容器 citms-mysql 提供，不在此脚本停止范围内，
#     如需停止数据库请单独执行：docker stop citms-mysql
BASE=/Users/macbook/WorkBuddy/2026-08-27-10-52-31
BACKEND_PIDFILE="$BASE/backend_8081.pid"
FRONTEND_PIDFILE="$BASE/frontend_5173.pid"

echo ">>> 停止 CITMS 后端（ruoyi-admin.jar）..."
if pkill -f "ruoyi-admin.jar"; then
  echo "    若依后端已发送停止信号"
else
  echo "    若依后端未运行"
fi
if [ -f "$BACKEND_PIDFILE" ]; then
  BPID=$(cat "$BACKEND_PIDFILE")
  kill "$BPID" 2>/dev/null || true
  rm -f "$BACKEND_PIDFILE"
fi

echo ">>> 停止 CITMS 前端（Vite dev 5173）..."
# 精确匹配本项目的 vite 进程（命令含 citms-ui 路径），避免误伤其他 vite 项目
if pkill -f "citms-ui"; then
  echo "    前端已发送停止信号"
else
  echo "    前端未运行"
fi
if [ -f "$FRONTEND_PIDFILE" ]; then
  FPID=$(cat "$FRONTEND_PIDFILE")
  kill "$FPID" 2>/dev/null || true
  rm -f "$FRONTEND_PIDFILE"
fi

# 等待端口释放
for i in $(seq 1 10); do
  if lsof -iTCP:8081 -sTCP:LISTEN -P >/dev/null 2>&1 || lsof -iTCP:5173 -sTCP:LISTEN -P >/dev/null 2>&1; then
    sleep 1
  else
    echo "    端口 8081 / 5173 已释放 ✅"
    break
  fi
done

echo "提示：MySQL(Docker citms-mysql) 仍运行；如需停止请执行 docker stop citms-mysql"
