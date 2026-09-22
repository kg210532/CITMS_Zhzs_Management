#!/usr/bin/env bash
# CITMS P10-2 验收脚本 · 编排器
#
# 本目录是 P10-2 的独立验收门禁：**允许执行；改动须与实现方分离**
# （门禁若由被验收的改动自行修改，就失去了把关意义）。
#
# 设计要点：
#   1. 先**批量编译磁盘上的 citms 源文件**并复制 source 目录下的 mapper XML 到临时目录，
#      再把临时目录放在 classpath 最前面 —— 保证测的是**源文件**，而不是可能陈旧的 target/classes。
#   2. 单元层用「独立推导的期望值 + 宽裕区间」，**不复刻被测算法**
#      —— 测试里出现被测逻辑的第二份实现时，它就不构成门禁。
#   3. 集成层通过最小 MyBatis 装置反射调用**真实** AuditTimeoutTask.remindPendingAudit() 并查库。
#
# 数据库连接（可用环境变量覆盖；缺省＝本地开发库）：
#   CITMS_DB_URL   缺省 jdbc:mysql://127.0.0.1:3307/ry?useUnicode=true&characterEncoding=utf8...
#   CITMS_DB_USER  缺省 root
#   CITMS_DB_PWD   缺省 password

set -uo pipefail

SELF="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT="$(cd "$SELF/.." && pwd)"
PROJ="$ROOT/RuoYi-4.8.3"
LIB="$PROJ/ruoyi-admin/target/lib"
CITMS_SRC="$PROJ/ruoyi-admin/src/main/java/com/ruoyi/citms"
CITMS_RES="$PROJ/ruoyi-admin/src/main/resources/mapper"

JAVAC="${JAVAC:-$(command -v javac || echo /usr/bin/javac)}"
JAVA="${JAVA:-$(command -v java || echo /usr/bin/java)}"
PY="${PY:-$(command -v python3 || echo /usr/bin/python3)}"

# 🔴 本机常设 HTTP_PROXY（沙箱代理）→ 会把本地端口的 502/401 变成伪影，必须绕过
unset HTTP_PROXY HTTPS_PROXY http_proxy https_proxy
export NO_PROXY='*' no_proxy='*'

CP="$PROJ/ruoyi-common/target/classes:$PROJ/ruoyi-framework/target/classes:$PROJ/ruoyi-system/target/classes:$PROJ/ruoyi-quartz/target/classes:$PROJ/ruoyi-admin/target/classes:$LIB/*"

WORK="$(mktemp -d /tmp/p10acc.XXXXXX)"
trap 'rm -rf "$WORK"' EXIT

echo "======================================================"
echo "P10-2 验收门禁（独立于实现方维护）"
echo "javac: $("$JAVAC" -version 2>&1)   java: $("$JAVA" -version 2>&1 | head -1)"
echo "======================================================"

echo ""
echo "=== [0/5] DB 可达性前置断言（数据库不可达时快速失败，避免下游模糊报错）==="
DB_URL="${CITMS_DB_URL:-jdbc:mysql://127.0.0.1:3307/ry}"
DB_HOST="$(printf '%s' "$DB_URL" | sed -E 's#^jdbc:mysql://([^:/]+)(:[0-9]+)?/.*#\1#')"
DB_PORT="$(printf '%s' "$DB_URL" | sed -E 's#^jdbc:mysql://([^:/]+):([0-9]+)/.*#\2#')"
DB_PORT="${DB_PORT:-3306}"
if [ -z "$DB_HOST" ] || [ -z "$DB_PORT" ]; then
  echo "FAIL: 无法从 CITMS_DB_URL 解析 host/port: $DB_URL"; exit 2
fi
if [ -z "${CITMS_DB_USER:-}" ]; then
  echo "FAIL: 未设置 CITMS_DB_USER（DB 可达性无法验证身份）"; exit 2
fi
if ! (exec 3<>"dev/tcp/$DB_HOST/$DB_PORT") 2>/dev/null; then
  echo "FAIL: 数据库不可达 $DB_HOST:$DB_PORT（请确认 MySQL 已启动且监听该端口；连接参数见 CITMS_DB_URL/CITMS_DB_USER/CITMS_DB_PWD）"; exit 2
fi
echo "     OK: $DB_HOST:$DB_PORT 可达（用户=${CITMS_DB_USER}）"

echo ""
echo "=== [1/5] 编译磁盘上的 citms 源文件（不依赖自述结论、不用陈旧 class）==="
if [ ! -d "$CITMS_SRC" ]; then echo "FAIL: 找不到 $CITMS_SRC"; exit 2; fi
find "$CITMS_SRC" -name '*.java' > "$WORK/srcs.txt"
echo "     源文件数: $(wc -l < "$WORK/srcs.txt" | tr -d ' ')"
if ! "$JAVAC" -nowarn -cp "$CP" -d "$WORK" @"$WORK/srcs.txt" 2>"$WORK/src.err"; then
  echo "FAIL: citms 源文件编译失败（签名或语法不符合规格）："
  sed 's/^/    /' "$WORK/src.err" | head -30
  exit 2
fi
echo "     OK: 编译通过"

echo ""
echo "=== [2/5] 复制 source 目录下的 mapper XML（避免测到陈旧资源）==="
mkdir -p "$WORK/mapper"
cp -R "$CITMS_RES/." "$WORK/mapper/" 2>/dev/null
ls "$WORK/mapper/citms/" 2>/dev/null | tr '\n' ' '
echo ""
if [ -f "$WORK/mapper/citms/HolidayMapper.xml" ]; then
  echo "     OK: HolidayMapper.xml 已就位（来自 src/main/resources）"
else
  echo "     WARN: source 目录里没有 HolidayMapper.xml"
fi

echo ""
echo "=== [3/5] 编译验收脚本 ==="
"$JAVAC" -d "$WORK" "$SELF/Acceptance.java" || { echo "FAIL: Acceptance.java 编译失败"; exit 2; }
"$JAVAC" -cp "$WORK:$CP" -d "$WORK" "$SELF/TaskProbe.java" || { echo "FAIL: TaskProbe.java 编译失败"; exit 2; }
echo "     OK"

echo ""
echo "=== [4/5] 单元层 A1 / A2 / A4 + S0 / S1 ==="
"$JAVA" -cp "$WORK:$CP" Acceptance
UNIT=$?

echo ""
echo "=== [5/5] 集成层 A3 + S2（真实 AuditTimeoutTask 落库）==="
( cd "$SELF" && "$JAVA" -cp ".:$WORK:$CP" TaskProbe )
INT=$?

echo ""
echo "=== [附] A5 回归 e2e_p4_audit_test.py（后端由本脚本自管）==="
REG=0
STARTED=0
BEPID=""
if ! lsof -nP -iTCP:8081 -sTCP:LISTEN >/dev/null 2>&1; then
  echo "     8081 未监听 → 按 classpath 直启后端（不依赖 start-all.sh）"
  "$JAVA" -cp "$PROJ/ruoyi-common/target/classes:$PROJ/ruoyi-framework/target/classes:$PROJ/ruoyi-system/target/classes:$PROJ/ruoyi-quartz/target/classes:$PROJ/ruoyi-admin/target/classes:$LIB/*" \
      com.ruoyi.RuoYiApplication --server.port=8081 --shiro.user.captchaEnabled=false \
      > /tmp/p10acc_backend.log 2>&1 &
  BEPID=$!
  STARTED=1
  for i in $(seq 1 45); do
    lsof -nP -iTCP:8081 -sTCP:LISTEN >/dev/null 2>&1 && { echo "     后端就绪（等待 $((i*2)) 秒）"; break; }
    kill -0 "$BEPID" 2>/dev/null || break
    sleep 2
  done
fi
if lsof -nP -iTCP:8081 -sTCP:LISTEN >/dev/null 2>&1; then
  "$PY" "$ROOT/e2e_p4_audit_test.py" 2>&1 | tail -6
  REG=${PIPESTATUS[0]}
else
  echo "FAIL: 8081 不可达 —— 后端未能启动，详见 /tmp/p10acc_backend.log"
  REG=1
fi
if [ "$STARTED" = "1" ] && [ -n "$BEPID" ]; then
  kill "$BEPID" 2>/dev/null; sleep 2; kill -9 "$BEPID" 2>/dev/null
  echo "     已停止本脚本启动的后端"
fi

echo ""
echo "======================================================"
U=$([ $UNIT -eq 0 ] && echo PASS || echo FAIL)
I=$([ $INT -eq 0 ] && echo PASS || echo FAIL)
R=$([ $REG -eq 0 ] && echo PASS || echo SKIP)
echo "总判定: 单元层=$U   集成层=$I   回归=$R"
echo "======================================================"
if [ $UNIT -eq 0 ] && [ $INT -eq 0 ] && [ $REG -eq 0 ]; then exit 0; else exit 1; fi
