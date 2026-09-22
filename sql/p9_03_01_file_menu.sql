-- P9-3 附件收口：菜单 + 权限
-- 幂等：ON DUPLICATE KEY UPDATE
-- 前置：p5_04_attachment_permissions.sql 已创建 2107 (citms:attachment:list) / 2108 (citms:attachment:report)

-- 1) 新增菜单：附件管理 (2033) — 挂在 通知公告(2016) 目录下
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, url, target, menu_type, visible, is_refresh, perms, icon, create_by, create_time)
VALUES (2033, '附件管理', 2016, 4, '/citms/file', '_self', 'C', '0', '1', 'citms:attachment:list', 'paperclip', 'system', NOW())
ON DUPLICATE KEY UPDATE
  menu_name = VALUES(menu_name),
  parent_id = VALUES(parent_id),
  url = VALUES(url),
  perms = VALUES(perms);

-- 2) 角色授权：附件管理 (2033) → all citms roles
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, 2033
FROM sys_role r
WHERE r.role_key IN ('citms_admin','citms_reporter','citms_auditor','citms_analyst','citms_leader','citms_viewer')
ON DUPLICATE KEY UPDATE menu_id = VALUES(menu_id);
