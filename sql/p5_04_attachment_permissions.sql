-- =====================================================================
-- P5-修复 R-12: 附件权限泛化（专属权限接线）
-- 目标库：ry（MySQL 5.7 @ 3307）
-- 说明：
--   1. 附件（citms_attachment）为跨模块共享能力，原先借用招商引资权限
--      citms:invest:list / citms:invest:report，导致非招商模块（建设/土地/
--      税务/公告）的附件也依赖招商权限，语义错位。
--   2. 本脚本新增专属权限：读 citms:attachment:list、写 citms:attachment:report。
--   3. 本库 sys_menu 为传统列（url/target/is_refresh/menu_type），非 path/component，
--      与 p3_10 / p3_12 保持同一写法。
--   4. 授权范围与原先 citms:invest:* 一致，故前端行为不变（仅权限串泛化）。
-- 幂等：菜单与授权均用 ON DUPLICATE KEY UPDATE，可重复执行。
-- =====================================================================

USE ry;

-- 1) 读权限按钮 2107：附件读（列表/详情/下载）
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, url, target, menu_type, visible, is_refresh, perms, icon, create_by, create_time, update_by, update_time, remark)
VALUES (2107, '附件读操作', 2002, 8, '#', '', 'F', '0', '0', 'citms:attachment:list', '#', 'system', NOW(), 'system', NOW(), '附件列表/详情/鉴权下载（R-12 泛化）')
ON DUPLICATE KEY UPDATE menu_name=VALUES(menu_name), perms=VALUES(perms), remark=VALUES(remark);

-- 2) 写权限按钮 2108：附件写（登记/删除）
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, url, target, menu_type, visible, is_refresh, perms, icon, create_by, create_time, update_by, update_time, remark)
VALUES (2108, '附件写操作', 2002, 9, '#', '', 'F', '0', '0', 'citms:attachment:report', '#', 'system', NOW(), 'system', NOW(), '附件登记/删除（R-12 泛化）')
ON DUPLICATE KEY UPDATE menu_name=VALUES(menu_name), perms=VALUES(perms), remark=VALUES(remark);

-- 3) 读权限授予全部 citms 角色 + admin（与其它模块 list 权限口径一致）
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT role_id, 2107 FROM sys_role
WHERE role_key IN ('citms_reporter','citms_leader','citms_viewer','citms_auditor','citms_analyst','citms_admin','admin')
ON DUPLICATE KEY UPDATE menu_id=2107;

-- 4) 写权限仅授予 上报/主管/管理员（与其它模块 report 权限口径一致）
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT role_id, 2108 FROM sys_role
WHERE role_key IN ('citms_reporter','citms_leader','citms_admin','admin')
ON DUPLICATE KEY UPDATE menu_id=2108;

-- 5) 校验（可选）：应返回 7 行（list 全角色）与 4 行（report 四角色）
-- SELECT r.role_key, m.menu_id, m.perms
--   FROM sys_role_menu rm
--   JOIN sys_role r ON r.role_id = rm.role_id
--   JOIN sys_menu m ON m.menu_id = rm.menu_id
--  WHERE m.menu_id IN (2107, 2108)
--  ORDER BY m.menu_id, r.role_id;
