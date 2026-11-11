#!/bin/bash
# =============================================================================
#  CITMS 综合治税系统 · 一键启动脚本
#  适用环境：Apple Silicon macOS 15.x（迁移后环境）
# -----------------------------------------------------------------------------
#  用法：
#     bash start-all.sh                 # 启动 后端(8081) + 前端(5173)
#     bash start-all.sh --backend       # 只启动后端
#     bash start-all.sh --frontend      # 只启动前端
#     bash start-all.sh --status        # 只看运行状态，不做任何启停
#     bash start-all.sh --rebuild       # 启动前先重新编译后端 jar（mvn package）
#     bash start-all.sh --no-captcha    # 关闭登录验证码（仅供自动化测试，勿用于演示）
#     bash start-all.sh -h              # 显示本帮助
#
#  停止：bash stop-all.sh
# -----------------------------------------------------------------------------
#  环境依赖（均为本机实际路径，无需额外安装）：
#     JDK 17      ~/.sdkman/candidates/java/current           （Temurin 17.0.20.1）
#     Maven 3.9   ~/.sdkman/candidates/maven/current/bin/mvn  （仅 --rebuild 时用）
#     Node 22     /Users/macbook/.workbuddy/binaries/node/versions/22.22.2-3/bin
#     MySQL 5.7   Docker 容器 citms-mysql → 127.0.0.1:3307    （库 ry / root:password）
#     后端端口    8081  来源：RuoYi-4.8.3/ruoyi-admin/src/main/resources/config/application.properties
#     前端端口    5173  Vite dev，/dev-api 代理到 127.0.0.1:8081（同源规避跨域）
#
#  特性：
#     · 幂等——端口已在监听时自动跳过，不会重复拉起导致端口冲突
#     · 预检——JDK / jar / MySQL 容器逐项校验，缺失时给出可直接复制的修复命令
#     · 就绪等待——轮询 HTTP 直到服务真正可用；失败自动打印日志末尾便于定位
#     · 日志轮转——单文件超过 20MB 自动归档为 .1，避免无限膨胀
# =============================================================================

# ---------- 路径与端口（如需迁移目录/改端口，只改这一段即可） ----------
BASE="$(cd "$(dirname "$0")" && pwd)"

JAVA_HOME_SDK="$HOME/.sdkman/candidates/java/current"
JAVA_BIN="$JAVA_HOME_SDK/bin/java"
MVN_BIN="$HOME/.sdkman/candidates/maven/current/bin/mvn"
NODE_BIN="/Users/macbook/.workbuddy/binaries/node/versions/22.22.2-3/bin"

BACKEND_PORT=8081
FRONTEND_PORT=5173
DB_CONTAINER="citms-mysql"
DB_PORT=3307

JAR="$BASE/RuoYi-4.8.3/ruoyi-admin/target/ruoyi-admin.jar"
FRONTEND_DIR="$BASE/citms-ui"
BACKEND_LOG="$BASE/backend_8081.log"
FRONTEND_LOG="$BASE/frontend_5173.log"
BACKEND_PIDFILE="$BASE/backend_8081.pid"
FRONTEND_PIDFILE="$BASE/frontend_5173.pid"

LOG_MAX_BYTES=$((20 * 1024 * 1024))   # 单日志超过 20MB 归档
WAIT_BACKEND=90                       # 后端就绪等待上限（秒）
WAIT_FRONTEND=60                      # 前端就绪等待上限（秒）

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

# HTTP 就绪等待：任何非 000 的响应码即视为服务已起来（RuoYi 根路径可能 302/404）
# 成功时把响应码写入全局 HTTP_CODE，供调用方输出
wait_http() {
  local url="$1" limit="${2:-60}" i=0 code dots=0
  HTTP_CODE=""
  while [ "$i" -lt "$limit" ]; do
    code=$(curl --noproxy '*' -s -o /dev/null -w '%{http_code}' --max-time 2 "$url" 2>/dev/null)
    if [ -n "$code" ] && [ "$code" != "000" ]; then
      [ "$dots" = "1" ] && printf '\n'
      HTTP_CODE="$code"
      return 0
    fi
    sleep 1
    i=$((i + 1))
    if [ $((i % 5)) -eq 0 ]; then
      printf '.'
      dots=1
    fi
  done
  [ "$dots" = "1" ] && printf '\n'
  return 1
}

# 等待端口释放
wait_port_free() {
  local port="$1" limit="${2:-15}" i=0
  while [ "$i" -lt "$limit" ]; do
    is_listening "$port" || return 0
    sleep 1
    i=$((i + 1))
  done
  return 1
}

rotate_log() {
  local f="$1" sz
  [ -f "$f" ] || return 0
  sz=$(wc -c < "$f" 2>/dev/null | tr -d ' ')
  [ -n "$sz" ] || return 0
  if [ "$sz" -gt "$LOG_MAX_BYTES" ]; then
    mv -f "$f" "$f.1"
    warn "日志已轮转：$(basename "$f") → $(basename "$f").1（原 $((sz / 1024 / 1024))MB）"
  fi
}

usage() {
  sed -n '/用法：/,/^# -\{5,\}/p' "$0" | sed 's/^# \{0,1\}//' | sed '$d'
}

# ---------- 参数解析 ----------
ONLY_BACKEND=0; ONLY_FRONTEND=0; CAPTCHA_OFF=0; REBUILD=0; STATUS_ONLY=0
while [ $# -gt 0 ]; do
  case "$1" in
    --backend)     ONLY_BACKEND=1 ;;
    --frontend)    ONLY_FRONTEND=1 ;;
    --no-captcha)  CAPTCHA_OFF=1 ;;
    --rebuild)     REBUILD=1 ;;
    -s|--status)   STATUS_ONLY=1 ;;
    -h|--help)     usage; exit 0 ;;
    *)             err "未知参数：$1"; say ""; usage; exit 1 ;;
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
print_status() {
  step "CITMS 运行状态"
  if command -v docker >/dev/null 2>&1 && [ "$(docker inspect -f '{{.State.Running}}' "$DB_CONTAINER" 2>/dev/null)" = "true" ]; then
    ok "数据库    容器 $DB_CONTAINER 运行中（127.0.0.1:${DB_PORT}）"
  elif tcp_reachable "$DB_PORT"; then
    ok "数据库    127.0.0.1:$DB_PORT 可达（非 Docker 托管）"
  else
    warn "数据库    容器 $DB_CONTAINER 未运行，且 $DB_PORT 不可达"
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
}

if [ "$STATUS_ONLY" = "1" ]; then
  print_status
  exit 0
fi

say "${C_B}CITMS 启动脚本${C_0}  ${C_D}$(date '+%Y-%m-%d %H:%M:%S')${C_0}"
say "${C_D}项目目录 $BASE${C_0}"

# =============================================================================
# 0) 预检：JDK / jar / Node
# =============================================================================
step "预检运行依赖"

if [ ! -x "$JAVA_BIN" ]; then
  err "未找到 JDK 17：$JAVA_BIN"
  dim "修复：sdk install java 17.0.20.1-tem   （或检查 ~/.sdkman/candidates/java/current 软链）"
  exit 1
fi
JDK_VER=$("$JAVA_BIN" -version 2>&1 | head -1 | tr -d '"' | sed 's/.*version[ ]*//; s/[ ].*//')
ok "JDK       ${JDK_VER}  (${JAVA_HOME_SDK})"

# 已知环境陷阱（2026-09-15 实测）：Homebrew 版 openjdk@17 在本机无法完成文本排版，
# POI 建 sheet 走 SheetUtil.getDefaultCharWidth → sun.font.SunLayoutEngine.createFace
# 时原生崩溃（SIGABRT），会把「导出 Excel / 下载导入模板」的 JVM 直接打死，全站随之 502。
# 该 JDK 能正常启动应用，故此处只告警、不中断。
JAVA_REAL=$(readlink "$JAVA_HOME_SDK" 2>/dev/null || printf '')
case "$JAVA_REAL" in
  *[Hh]omebrew*)
    warn "JDK 指向 Homebrew 构建 —— 本机实测其文本排版会原生崩溃：导出/导入模板端点必挂 JVM"
    dim "修复：装 Temurin 17，再 rm -f \"$JAVA_HOME_SDK\" && ln -s <temurin-home> \"$JAVA_HOME_SDK\""
    dim "秒级自检：cd ~/.workbuddy/citms-local-llm/bench/bench/jvm-font-probe && \$JAVA_HOME/bin/java -cp . FontProbe   （须输出 ALL OK）"
    ;;
esac

if [ "$REBUILD" = "1" ]; then
  step "重新编译后端（mvn clean package -DskipTests）"
  if [ ! -x "$MVN_BIN" ]; then
    err "未找到 Maven：$MVN_BIN"
    dim "修复：sdk install maven"
    exit 1
  fi
  export JAVA_HOME="$JAVA_HOME_SDK"
  dim "首次尝试离线编译（-o）..."
  if ( cd "$BASE/RuoYi-4.8.3" && "$MVN_BIN" -o clean package -DskipTests -q ); then
    ok "离线编译成功"
  else
    warn "离线编译失败，回退为联网编译..."
    if ( cd "$BASE/RuoYi-4.8.3" && "$MVN_BIN" clean package -DskipTests -q ); then
      ok "联网编译成功"
    else
      err "编译失败，请检查上面的 Maven 输出"
      exit 1
    fi
  fi

  # ---- 重建运行期依赖目录（2026-11-11 修复）----
  # 启动后端用的是 `-cp target/classes:target/lib/*`，而 `mvn clean` 会把 target/lib 一起删掉，
  # 且本工程 pom 里没有任何插件会在 package 阶段重建它（无 maven-dependency-plugin）。
  # 后果：--rebuild 后 target/lib 为空 → 启动报
  #   Exception in thread "main" java.lang.NoClassDefFoundError: org/springframework/boot/SpringApplication
  # 然后干等 90s 超时（现象极像代码坏了，实际是 classpath 缺 jar）。
  # 修法：直接从刚打好的 fat jar 里解出 BOOT-INF/lib，保证与运行时依赖完全一致、纯离线。
  # ⚠️ 必须排除 ruoyi-common/framework/system/quartz 的模块 jar：这几个模块的 target/classes
  #    已在 classpath 里，jar 再进 lib 会让 MyBatis 把同一份 Mapper XML 扫两遍 →
  #    "Result Maps collection already contains key ... SysConfigResult" 启动即崩。
  step "重建运行期依赖目录 target/lib（从 fat jar 解出）"
  rm -rf "$BASE/RuoYi-4.8.3/ruoyi-admin/target/lib"
  mkdir -p "$BASE/RuoYi-4.8.3/ruoyi-admin/target/lib"
  ( cd "$BASE/RuoYi-4.8.3/ruoyi-admin/target/lib" \
    && unzip -j -o ../ruoyi-admin.jar 'BOOT-INF/lib/*.jar' \
         -x 'BOOT-INF/lib/ruoyi-common-*' 'BOOT-INF/lib/ruoyi-framework-*' \
            'BOOT-INF/lib/ruoyi-system-*' 'BOOT-INF/lib/ruoyi-quartz-*' >/dev/null 2>&1 )
  LIB_CNT=$(ls "$BASE/RuoYi-4.8.3/ruoyi-admin/target/lib" 2>/dev/null | wc -l | tr -d ' ')
  if [ "$LIB_CNT" -gt 0 ]; then
    ok "target/lib 已重建（${LIB_CNT} 个 jar）"
  else
    err "target/lib 重建失败（0 个 jar），后端必然起不来"
    dim "手动修复：cd $BASE/RuoYi-4.8.3/ruoyi-admin/target && mkdir -p lib && (cd lib && unzip -j -o ../ruoyi-admin.jar 'BOOT-INF/lib/*.jar')"
    exit 1
  fi
fi

if [ "$DO_BACKEND" = "1" ] && [ ! -f "$JAR" ]; then
  err "未找到后端 jar：$JAR"
  dim "修复：bash start-all.sh --rebuild"
  exit 1
fi

# 预检：启动用的 classpath 依赖 target/lib，为空则直接失败（不要干等 90s 超时）
if [ "$DO_BACKEND" = "1" ]; then
  LIB_CNT=$(ls "$BASE/RuoYi-4.8.3/ruoyi-admin/target/lib" 2>/dev/null | wc -l | tr -d ' ')
  if [ "$LIB_CNT" -eq 0 ]; then
    err "运行期依赖目录为空：RuoYi-4.8.3/ruoyi-admin/target/lib"
    dim "现象会是 NoClassDefFoundError: org/springframework/boot/SpringApplication，然后 90s 超时"
    dim "修复：cd RuoYi-4.8.3/ruoyi-admin/target && mkdir -p lib && (cd lib && unzip -j -o ../ruoyi-admin.jar 'BOOT-INF/lib/*.jar')"
    exit 1
  fi
fi

if [ "$DO_FRONTEND" = "1" ]; then
  if [ -d "$NODE_BIN" ]; then
    export PATH="$NODE_BIN:$PATH"
  fi
  if ! command -v node >/dev/null 2>&1; then
    err "未找到 node（期望路径：${NODE_BIN}）"
    exit 1
  fi
  ok "Node      $(node -v)  (npm $(npm -v 2>/dev/null))"
fi

# =============================================================================
# 1) 数据库：Docker 容器 citms-mysql → 127.0.0.1:3307
# =============================================================================
step "检查数据库（容器 $DB_CONTAINER → 127.0.0.1:${DB_PORT}）"

DOCKER_BIN="$(command -v docker 2>/dev/null || echo /Users/macbook/.docker/bin/docker)"
if [ ! -x "$DOCKER_BIN" ]; then
  warn "未找到 docker 命令，跳过容器状态检查，仅校验端口连通性"
else
  DB_STATE="$("$DOCKER_BIN" inspect -f '{{.State.Running}}' "$DB_CONTAINER" 2>/dev/null)"
  if [ "$DB_STATE" = "true" ]; then
    ok "容器 $DB_CONTAINER 运行中"
  elif [ -n "$DB_STATE" ]; then
    warn "容器 $DB_CONTAINER 已停止，正在拉起..."
    if "$DOCKER_BIN" start "$DB_CONTAINER" >/dev/null 2>&1; then
      ok "容器已启动"
    else
      err "容器启动失败，请手动执行：docker start $DB_CONTAINER"
      exit 1
    fi
  else
    err "未找到容器 $DB_CONTAINER"
    dim "修复：docker start $DB_CONTAINER   （容器不存在则需先按迁移文档导入）"
    exit 1
  fi
fi

i=0
while [ "$i" -lt 30 ]; do
  tcp_reachable "$DB_PORT" && break
  sleep 1
  i=$((i + 1))
done
if tcp_reachable "$DB_PORT"; then
  ok "MySQL 端口 $DB_PORT 可达"
else
  err "无法连接 127.0.0.1:${DB_PORT}（等待 30s 超时）"
  exit 1
fi

# =============================================================================
# 2) 后端：RuoYi jar，端口 8081
# =============================================================================
if [ "$DO_BACKEND" = "1" ]; then
  step "启动后端（端口 ${BACKEND_PORT}）"

  if is_listening "$BACKEND_PORT"; then
    warn "端口 $BACKEND_PORT 已在监听（PID=$(port_pids "$BACKEND_PORT" | tr '\n' ' ')），跳过启动"
    dim "如需重启：bash stop-all.sh --backend && bash start-all.sh --backend"
  else
    rotate_log "$BACKEND_LOG"

    EXTRA_ARGS=""
    if [ "$CAPTCHA_OFF" = "1" ]; then
      EXTRA_ARGS="--shiro.user.captchaEnabled=false"
    fi

    CP="$BASE/RuoYi-4.8.3/ruoyi-common/target/classes:$BASE/RuoYi-4.8.3/ruoyi-framework/target/classes:$BASE/RuoYi-4.8.3/ruoyi-system/target/classes:$BASE/RuoYi-4.8.3/ruoyi-quartz/target/classes:$BASE/RuoYi-4.8.3/ruoyi-admin/target/classes:$BASE/RuoYi-4.8.3/ruoyi-admin/target/lib/*"

    nohup "$JAVA_BIN" -cp "$CP" com.ruoyi.RuoYiApplication --server.port="$BACKEND_PORT" $EXTRA_ARGS >>"$BACKEND_LOG" 2>&1 &
    BPID=$!
    echo "$BPID" > "$BACKEND_PIDFILE"
    ok "进程已拉起（PID=${BPID}），等待就绪（上限 ${WAIT_BACKEND}s）"

    START_AT=$SECONDS
    if wait_http "http://localhost:$BACKEND_PORT/" "$WAIT_BACKEND"; then
      ok "后端就绪  http://localhost:$BACKEND_PORT/  （HTTP ${HTTP_CODE}，耗时 $((SECONDS - START_AT))s）"
    else
      say ""
      err "后端在 ${WAIT_BACKEND}s 内未就绪，日志末尾 30 行："
      tail -30 "$BACKEND_LOG" | sed 's/^/      /'
      dim "完整日志：$BACKEND_LOG"
      exit 1
    fi
  fi
fi

# =============================================================================
# 3) 前端：Vite dev，端口 5173
# =============================================================================
if [ "$DO_FRONTEND" = "1" ]; then
  step "启动前端（Vite dev · 端口 ${FRONTEND_PORT}）"

  if [ ! -d "$FRONTEND_DIR" ]; then
    warn "未找到前端目录：${FRONTEND_DIR}，跳过"
  elif is_listening "$FRONTEND_PORT"; then
    warn "端口 $FRONTEND_PORT 已在监听（PID=$(port_pids "$FRONTEND_PORT" | tr '\n' ' ')），跳过启动"
    dim "如需重启：bash stop-all.sh --frontend && bash start-all.sh --frontend"
  else
    if [ ! -d "$FRONTEND_DIR/node_modules" ]; then
      warn "缺少 node_modules，执行 npm install（需联网，可能较慢）..."
      if ( cd "$FRONTEND_DIR" && npm install --no-audit --no-fund ) >>"$FRONTEND_LOG" 2>&1; then
        ok "依赖安装完成"
      else
        err "npm install 失败，详见 $FRONTEND_LOG"
        exit 1
      fi
    fi

    rotate_log "$FRONTEND_LOG"
    cd "$FRONTEND_DIR"
    nohup npm run dev >>"$FRONTEND_LOG" 2>&1 &
    FPID=$!
    echo "$FPID" > "$FRONTEND_PIDFILE"
    cd "$BASE"
    ok "进程已拉起（PID=${FPID}），等待就绪（上限 ${WAIT_FRONTEND}s）"

    START_AT=$SECONDS
    if wait_http "http://localhost:$FRONTEND_PORT/" "$WAIT_FRONTEND"; then
      ok "前端就绪  http://localhost:$FRONTEND_PORT/  （HTTP ${HTTP_CODE}，耗时 $((SECONDS - START_AT))s）"
    else
      say ""
      err "前端在 ${WAIT_FRONTEND}s 内未就绪，日志末尾 30 行："
      tail -30 "$FRONTEND_LOG" | sed 's/^/      /'
      dim "完整日志：$FRONTEND_LOG"
      exit 1
    fi
  fi
fi

# =============================================================================
# 4) 汇总
# =============================================================================
say ""
say "${C_G}✅ 启动流程完成${C_0}"
say ""
if is_listening "$FRONTEND_PORT"; then
  say "  前端入口   ${C_B}http://localhost:$FRONTEND_PORT${C_0}   （账号 admin / admin123）"
fi
if is_listening "$BACKEND_PORT"; then
  say "  后端服务   http://localhost:$BACKEND_PORT"
fi
say "  数据库     127.0.0.1:$DB_PORT  （容器 $DB_CONTAINER / 库 ry）"
if [ "$CAPTCHA_OFF" = "1" ]; then
  say "  ${C_Y}注意：登录验证码已关闭（--no-captcha），仅供自动化测试，勿用于交付演示${C_0}"
fi
say ""
say "  日志     后端 $BACKEND_LOG"
say "           前端 $FRONTEND_LOG"
say "  停止     bash $BASE/stop-all.sh"
say "  状态     bash $BASE/start-all.sh --status"
