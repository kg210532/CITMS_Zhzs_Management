#!/bin/bash
# 若依本地一键启动脚本（macOS）
# 说明：本机 Spring Boot 4.0.3 环境下，jar 内 application.yml 的 server.port 绑定异常，
#       因此用 --server.port=8080 显式指定端口。MySQL 5.7 因旧 MySQL 8 占用 3306，
#       改用 3307 端口，若依已配置连接 3307。
set -e
export JAVA_HOME=/usr/local/opt/jdk17/Contents/Home
export PATH=$JAVA_HOME/bin:$PATH
BASE=/Users/chen_mac/WorkBuddy/2026-08-27-10-52-31
LOGDIR=/Users/chen_mac/ruoyi/logs
mkdir -p "$LOGDIR"

echo ">>> 启动 MySQL 5.7（端口 3307）..."
nohup /usr/local/opt/mysql@5.7/bin/mysqld \
  --defaults-file=/usr/local/etc/my.cnf \
  --port=3307 --socket=/tmp/mysql57.sock \
  --pid-file=/usr/local/var/mysql/mysql57.pid \
  --log-error=/usr/local/var/mysql/mysqld57.err \
  > "$LOGDIR/mysql57.out" 2>&1 &
echo "    MySQL 5.7 PID=$!"

# 等待 MySQL 就绪
for i in $(seq 1 15); do
  if /usr/local/opt/mysql@5.7/bin/mysqladmin -u root -ppassword -P 3307 -h 127.0.0.1 ping >/dev/null 2>&1; then
    echo "    MySQL 5.7 已就绪"
    break
  fi
  sleep 1
done

echo ">>> 启动 若依（端口 8080）..."
cd "$BASE/RuoYi-4.8.3/ruoyi-admin/target"
nohup java -jar ruoyi-admin.jar --server.port=8080 > "$LOGDIR/app.out" 2>&1 &
echo "    若依 PID=$!"
echo ""
echo "完成！浏览器访问 http://localhost:8080 （账号 admin / admin123）"
echo "日志：MySQL=$LOGDIR/mysql57.out  若依=$LOGDIR/app.out"
