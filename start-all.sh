#!/bin/bash
# CITMS 一键启动脚本（迁移后专用，Apple Silicon macOS 15.7.7）
#
# 启动顺序：检查 Docker MySQL(3307) 连通性 → 启动后端(8081) → 启动前端(5173)
#
# 环境说明：
#   - JDK：SDKMAN 管理的 Temurin 17.0.20.1（路径 ~/.sdkman/candidates/java/current）
#   - MySQL：由 Docker 容器 citms-mysql 提供（端口 3307 / 库 ry / root:password），
#            本脚本不自行启动 MySQL，仅做 3307 连通性检查；若不通会提示如何拉起容器。
#   - 后端端口：8081（8080 有意空出，不占用）
#   - 前端端口：5173（Vite dev server，代理 /dev-api -> 127.0.0.1:8081，同源规避跨域）
#   - 验证码已修复（jhlabs 滤镜 + 输出改为 png），保持完整校验。
set -e

BASE=/Users/macbook/WorkBuddy/2026-08-27-10-52-31

# 1) JDK（SDKMAN 管理的 Temurin 17）
export JAVA_HOME="$HOME/.sdkman/candidates/java/current"
if [ ! -x "$JAVA_HOME/bin/java" ]; then
  echo "✗ 未找到 SDKMAN JDK：$JAVA_HOME" >&2
  echo "  请先执行：sdk install java 17.0.20.1-tem" >&2
  exit 1
fi
export PATH="$JAVA_HOME/bin:$PATH"

# 2) Node（前端 Vite 用；优先本机托管版本，缺失则不强制）
NODE_BIN="/Users/macbook/.workbuddy/binaries/node/versions/22.22.2-3/bin"
if [ -d "$NODE_BIN" ]; then
  export PATH="$NODE_BIN:$PATH"
fi

# 后端 jar 与日志
JAR="$BASE/RuoYi-4.8.3/ruoyi-admin/target/ruoyi-admin.jar"
BACKEND_LOG="$BASE/backend_8081.log"
FRONTEND_DIR="$BASE/citms-ui"
FRONTEND_LOG="$BASE/frontend_5173.log"
BACKEND_PIDFILE="$BASE/backend_8081.pid"
FRONTEND_PIDFILE="$BASE/frontend_5173.pid"

if [ ! -f "$JAR" ]; then
  echo "✗ 未找到后端 jar：$JAR" >&2
  echo "  请先编译：cd $BASE/RuoYi-4.8.3 && mvn clean package -DskipTests" >&2
  exit 1
fi

# 3) 检查 MySQL（Docker citms-mysql，端口 3307）连通性
echo ">>> 检查 MySQL(3307) 连通性..."
if ! (exec 3<>/dev/tcp/127.0.0.1/3307) 2>/dev/null; then
  echo "✗ 无法连接 127.0.0.1:3307" >&2
  echo "  请确认 Docker 容器 citms-mysql 已启动：docker start citms-mysql" >&2
  exit 1
fi
exec 3<&- 3>&-
echo "    MySQL(3307) 可达 ✅"

# 4) 启动 若依后端（端口 8081）
echo ">>> 启动 CITMS 后端（端口 8081）..."
nohup "$JAVA_HOME/bin/java" -jar "$JAR" --server.port=8081 >>"$BACKEND_LOG" 2>&1 &
BACKEND_PID=$!
echo "     后端 PID=$BACKEND_PID"
echo "$BACKEND_PID" > "$BACKEND_PIDFILE"

# 5) 等待后端就绪
BACKEND_OK=0
for i in $(seq 1 45); do
  code=$(curl --noproxy '*' -s -o /dev/null -w "%{http_code}" --max-time 2 http://localhost:8081/ 2>/dev/null)
  if [ -n "$code" ] && [ "$code" != "000" ]; then
    echo "     后端已就绪（HTTP $code），约 $((i*2))s"
    BACKEND_OK=1
    break
  fi
  sleep 2
done
if [ "$BACKEND_OK" -eq 0 ]; then
  echo "⚠ 后端未在预期时间内就绪，请检查 $BACKEND_LOG；仍将尝试启动前端。"
fi

# 6) 启动 前端（Vite dev，端口 5173）
if [ ! -d "$FRONTEND_DIR" ]; then
  echo "⚠ 未找到前端目录：$FRONTEND_DIR，跳过前端启动。"
else
  echo ">>> 启动 CITMS 前端（Vite dev，端口 5173）..."
  if [ ! -d "$FRONTEND_DIR/node_modules" ]; then
    echo "     未检测到 node_modules，先执行 npm install（可能需要联网）..."
    ( cd "$FRONTEND_DIR" && npm install ) >>"$FRONTEND_LOG" 2>&1 || echo "     npm install 失败，尝试直接 dev..."
  fi
  cd "$FRONTEND_DIR"
  nohup npm run dev >"$FRONTEND_LOG" 2>&1 &
  FRONTEND_PID=$!
  echo "     前端 PID=$FRONTEND_PID"
  echo "$FRONTEND_PID" > "$FRONTEND_PIDFILE"
  cd "$BASE"

  # 7) 等待前端就绪
  FRONTEND_OK=0
  for i in $(seq 1 40); do
    code=$(curl --noproxy '*' -s -o /dev/null -w "%{http_code}" --max-time 2 http://localhost:5173/ 2>/dev/null)
    if [ -n "$code" ] && [ "$code" != "000" ]; then
      echo "     前端已就绪（HTTP $code），约 $((i*2))s"
      FRONTEND_OK=1
      break
    fi
    sleep 2
  done
  if [ "$FRONTEND_OK" -eq 0 ]; then
    echo "⚠ 前端未在预期时间内就绪，请检查 $FRONTEND_LOG"
  fi
fi

echo ""
echo "完成！"
echo "  前端：http://localhost:5173 （账号 admin / admin123，API 经 /dev-api 代理到 8081）"
echo "  后端：http://localhost:8081"
echo "日志："
echo "  后端 $BACKEND_LOG"
echo "  前端 $FRONTEND_LOG"
echo "停止：bash $BASE/stop-all.sh"
