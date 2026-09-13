#!/bin/bash
# CITMS 后台启动脚本（迁移后专用）
# 端口 8081（不占用 8080）；验证码已修复（见下方说明），保持完整校验（不再关闭验证码）。
# 验证码修复：① 补入缺失的 jhlabs 滤镜库（kaptcha ShadowGimpy 的依赖，迁移包漏带）；
#            ② 本机 JDK17 的 JPEG 原生编码库(libjavajpeg.dylib)损坏，故将验证码输出由 jpg 改为 png（纯Java编码）。
# 数据源见 RuoYi-4.8.3/ruoyi-admin/src/main/resources/application-druid.yml（MySQL 127.0.0.1:3307 / ry / root:password）
set -e
JAVA_HOME=/Users/macbook/.sdkman/candidates/java/current
JAR=/Users/macbook/WorkBuddy/2026-08-27-10-52-31/RuoYi-4.8.3/ruoyi-admin/target/ruoyi-admin.jar
LOG=/Users/macbook/WorkBuddy/2026-08-27-10-52-31/backend_8081.log
cd /Users/macbook/WorkBuddy/2026-08-27-10-52-31/RuoYi-4.8.3
exec "$JAVA_HOME/bin/java" -jar "$JAR" --server.port=8081 >>"$LOG" 2>&1
