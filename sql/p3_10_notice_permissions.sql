-- P3 公告模块权限接线
-- 说明：本库 sys_menu 为传统列（url/target/is_refresh），非 path/component。

-- 1) 菜单 2016 的权限串确认为读权限（与建设/土地/税务一致：菜单用 list 权限）
UPDATE sys_menu SET perms = 'citms:notice:list' WHERE menu_id = 2016;

-- 2) 写按钮（新增/编辑/删除/发布/撤回统一用 citms:notice:report）
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, url, target, menu_type, visible, is_refresh, perms, icon, create_by, create_time, update_by, update_time, remark)
VALUES (2105, '公告写操作', 2016, 2, '#', '', 'F', '0', '0', 'citms:notice:report', '#', 'system', NOW(), 'system', NOW(), '公告新增/编辑/删除/发布/撤回')
ON DUPLICATE KEY UPDATE perms='citms:notice:report';

-- 3) 读权限授予全部角色 + admin（菜单可见、列表可查）
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT role_id, 2016 FROM sys_role
WHERE role_key IN ('citms_reporter','citms_leader','citms_viewer','citms_auditor','citms_analyst','citms_admin','admin')
ON DUPLICATE KEY UPDATE menu_id=2016;

-- 4) 写权限仅授予 上报/主管/管理员
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT role_id, 2105 FROM sys_role
WHERE role_key IN ('citms_reporter','citms_leader','citms_admin','admin')
ON DUPLICATE KEY UPDATE menu_id=2105;
