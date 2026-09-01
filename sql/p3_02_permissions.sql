-- ============================================================
-- P3-2 招商引资模块 权限读/写分离（数据权限合规）
-- 说明：
--   原设计所有端点（含 list/getInfo）共用 citms:invest:report，
--   导致 viewer/auditor/analyst 等只读角色无法查看本部门/全部数据。
--   现按 RuoYi 规范拆分：
--     citms:invest:list  -> 查看（菜单 2003），授予全部 citms 角色 + admin
--     citms:invest:report-> 写操作（新增/编辑/删除/导入/导出，按钮 2101），授予 reporter/leader/admin
-- 对应后端改动：InvestProjectController 的 list/getInfo 改 @RequiresPermissions("citms:invest:list")
-- ============================================================

-- 1) 菜单 2003 改为仅承载“查看”权限
UPDATE sys_menu SET perms = 'citms:invest:list' WHERE menu_id = 2003;

-- 2) 新增“招商项目操作”写权限按钮（复用作原有 citms:invest:report 串）
INSERT IGNORE INTO sys_menu
  (menu_id, menu_name, parent_id, order_num, url, target, menu_type, visible, is_refresh, perms, icon, create_by, create_time, update_by, update_time, remark)
VALUES
  (2101, '招商项目操作', 2003, 1, '#', '', 'F', '0', '0', 'citms:invest:report', '#',
   'system', NOW(), 'system', NOW(), '招商项目新增/编辑/删除/导入/导出（写权限）');

-- 3) 读权限：菜单 2003 授予所有 citms 角色 + admin
--    role_id: 11 reporter, 14 leader, 15 viewer, 12 auditor, 13 analyst, 10 admin_citms, 1 admin
INSERT IGNORE INTO sys_role_menu (role_id, menu_id) VALUES
  (11,2003), (14,2003), (15,2003), (12,2003), (13,2003), (10,2003), (1,2003);

-- 4) 写权限：按钮 2101 授予 reporter / leader / admin_citms / admin
INSERT IGNORE INTO sys_role_menu (role_id, menu_id) VALUES
  (11,2101), (14,2101), (10,2101), (1,2101);
