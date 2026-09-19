-- =====================================================================
-- P9-5 菜单/权限收口：回收站菜单 + 权限授权
-- 目标库：ry（MySQL 5.7 @ 3307）
-- 说明：
--   新增「回收站」(menu_id 2034) 作为 通知公告(2016) 目录的子菜单，
--   权限标识与后端 RecycleController 对齐：
--     · 菜单/列表 → citms:recycle:list
--     · 详情      → citms:recycle:query
--     · 恢复      → citms:recycle:restore
--     · 彻底删除  → citms:recycle:purge
--   角色授权（回收站仅管理员可见）：
--     · citms_admin(10)：菜单 + 全部按钮
--     · 其余 citms 角色（11-15）：不授权
--     · 内置 admin：Shiro 直接放行，无需 sys_role_menu
--
--   幂等：ON DUPLICATE KEY UPDATE，可重复执行。
--   前置：p9_01_01_notice_type_menu.sql 已将 2016 升级为 M 目录。
--   注意：RuoYi 4.8.3 sys_menu 用 url/target（非 path/component）。
-- =====================================================================

USE ry;

-- 1) 新增子菜单：回收站 (2034)
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, url, target, menu_type, visible, is_refresh, perms, icon, create_by, create_time)
VALUES (2034, '回收站', 2016, 5, '/citms/recycle', '_self', 'C', '0', '1', 'citms:recycle:list', 'fa fa-trash-o', 'system', NOW())
ON DUPLICATE KEY UPDATE
  menu_name = VALUES(menu_name),
  parent_id = VALUES(parent_id),
  order_num = VALUES(order_num),
  url = VALUES(url),
  menu_type = VALUES(menu_type),
  perms = VALUES(perms);

-- 2) 新增权限按钮 (F)：详情 / 恢复 / 彻底删除 — 挂在回收站下
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, url, target, menu_type, visible, is_refresh, perms, icon, create_by, create_time)
VALUES (2035, '回收站详情', 2034, 1, '#', '_self', 'F', '0', '1', 'citms:recycle:query', '', 'system', NOW())
ON DUPLICATE KEY UPDATE perms = VALUES(perms);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, url, target, menu_type, visible, is_refresh, perms, icon, create_by, create_time)
VALUES (2036, '回收站恢复', 2034, 2, '#', '_self', 'F', '0', '1', 'citms:recycle:restore', '', 'system', NOW())
ON DUPLICATE KEY UPDATE perms = VALUES(perms);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, url, target, menu_type, visible, is_refresh, perms, icon, create_by, create_time)
VALUES (2037, '回收站彻底删除', 2034, 3, '#', '_self', 'F', '0', '1', 'citms:recycle:purge', '', 'system', NOW())
ON DUPLICATE KEY UPDATE perms = VALUES(perms);

-- 3) 角色授权：回收站 (2034) + 按钮 (2035/2036/2037) → 仅 citms_admin(10)
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id
FROM sys_role r
CROSS JOIN (SELECT 2034 AS menu_id UNION ALL SELECT 2035 UNION ALL SELECT 2036 UNION ALL SELECT 2037) m
WHERE r.role_key = 'citms_admin'
ON DUPLICATE KEY UPDATE menu_id = VALUES(menu_id);

-- 4) Defensive cleanup：ensure no other citms role holds the recycle menus
DELETE rm FROM sys_role_menu rm
JOIN sys_role r ON r.role_id = rm.role_id
JOIN sys_menu m ON m.menu_id = rm.menu_id
WHERE m.menu_id IN (2034, 2035, 2036, 2037)
  AND r.role_key <> 'citms_admin';

-- =====================================================================
-- 校验（可选）：
-- SELECT m.menu_id, m.menu_name, m.menu_type, m.perms, r.role_key
-- FROM sys_menu m
-- LEFT JOIN sys_role_menu rm ON rm.menu_id = m.menu_id
-- LEFT JOIN sys_role r ON r.role_id = rm.role_id
-- WHERE m.menu_id IN (2034, 2035, 2036, 2037)
-- ORDER BY m.menu_id, r.role_key;
-- =====================================================================
