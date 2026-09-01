-- ============================================================
-- P3-8 税务数据模块 权限读/写分离（数据权限合规）
-- 说明：
--   原设计菜单 2006 承载 citms:tax:report（写串）作为查看权限，
--   导致 viewer/auditor/analyst 等只读角色无法查看本部门/全部数据。
--   现按 RuoYi 规范拆分：
--     citms:tax:list  -> 查看（菜单 2006），授予全部 citms 角色 + admin
--     citms:tax:report-> 写操作（新增/编辑/删除/导入/导出，按钮 2104），授予 reporter/leader/admin
-- 对应后端改动：TaxDataController 的 list/getInfo 改 @RequiresPermissions("citms:tax:list")
-- ============================================================

-- 1) 菜单 2006 改为仅承载“查看”权限
UPDATE sys_menu SET perms = 'citms:tax:list' WHERE menu_id = 2006;

-- 2) 新增“税务数据操作”写权限按钮（复用作原有 citms:tax:report 串）
INSERT IGNORE INTO sys_menu
  (menu_id, menu_name, parent_id, order_num, url, target, menu_type, visible, is_refresh, perms, icon, create_by, create_time, update_by, update_time, remark)
VALUES
  (2104, '税务数据操作', 2006, 1, '#', '', 'F', '0', '0', 'citms:tax:report', '#',
   'system', NOW(), 'system', NOW(), '税务数据新增/编辑/删除/导入/导出（写权限）');

-- 3) 读权限：菜单 2006 授予所有 citms 角色 + admin
--    role_id: 11 reporter, 14 leader, 15 viewer, 12 auditor, 13 analyst, 10 admin_citms, 1 admin
INSERT IGNORE INTO sys_role_menu (role_id, menu_id) VALUES
  (11,2006), (14,2006), (15,2006), (12,2006), (13,2006), (10,2006), (1,2006);

-- 4) 写权限：按钮 2104 授予 reporter / leader / admin_citms / admin
INSERT IGNORE INTO sys_role_menu (role_id, menu_id) VALUES
  (11,2104), (14,2104), (10,2104), (1,2104);
