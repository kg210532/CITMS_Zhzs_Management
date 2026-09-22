-- =====================================================================
-- P8-4 权限与菜单收口：补齐 P8 新页面角色授权
-- 目标库：ry（MySQL 5.7 @ 3307）
-- 说明：
--   P8-1/P8-2 新建了 6 个页面（数据中心 3 + 统计 3），权限标识
--   citms:dc:{invest,construct,land} / citms:stat:{invest,construct,land}
--   已与后端 @RequiresPermissions 对齐（任务书 §二 裁决）。
--
--   现状问题（2026-09-16 实测）：
--     · citms_viewer(15)「只读访客」有 citms:dc:* 但无 citms:stat:*
--       → 访问统计端点 403，与"只读访客可浏览已发布内容"角色语义矛盾
--     · citms_reporter(11)「信息上报员」/ citms_auditor(12)「信息审核员」
--       无 citms:dc:* → 无法查看数据中心只读库
--
--   本脚本补齐：
--     1) citms:stat:* → citms_viewer（只读访客应可看统计）
--     2) citms:dc:*   → citms_reporter + citms_auditor（上报/审核员应可查数据中心）
--
--   幂等：ON DUPLICATE KEY UPDATE，可重复执行。
-- =====================================================================

USE ry;

-- 1) 统计权限（2018/2019/2020）→ citms_viewer
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id
FROM sys_role r
JOIN sys_menu m ON m.perms IN ('citms:stat:invest','citms:stat:construct','citms:stat:land')
WHERE r.role_key = 'citms_viewer'
ON DUPLICATE KEY UPDATE menu_id = VALUES(menu_id);

-- 2) 数据中心权限（2013/2014/2015）→ citms_reporter + citms_auditor
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id
FROM sys_role r
JOIN sys_menu m ON m.perms IN ('citms:dc:invest','citms:dc:construct','citms:dc:land')
WHERE r.role_key IN ('citms_reporter','citms_auditor')
ON DUPLICATE KEY UPDATE menu_id = VALUES(menu_id);

-- 3) 校验（可选）：
-- SELECT r.role_key, m.menu_id, m.perms
-- FROM sys_role r
-- JOIN sys_role_menu rm ON r.role_id = rm.role_id
-- JOIN sys_menu m ON rm.menu_id = m.menu_id
-- WHERE m.perms LIKE 'citms:dc%' OR m.perms LIKE 'citms:stat%'
-- ORDER BY m.perms, r.role_key;
