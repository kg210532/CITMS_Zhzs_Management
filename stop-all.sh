#!/bin/bash
# 若依本地一键停止脚本（macOS）
pkill -f "ruoyi-admin.jar" 2>/dev/null && echo "若依已停止" || echo "若依未运行"
pkill -f "mysql@5.7/bin/mysqld" 2>/dev/null && echo "MySQL 5.7 已停止" || echo "MySQL 5.7 未运行"
