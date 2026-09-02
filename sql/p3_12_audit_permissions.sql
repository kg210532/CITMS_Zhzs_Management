-- ============================================================
-- P3-12 审核模块 权限读/写分离（数据权限合规）
-- 说明：
--   菜单 2011(审核管理) 承载查看权限 citms:audit:list，授予所有 citms 角色 + admin
--   按钮 2106(审核操作) 承载写权限 citms:audit:report，授予 reporter/leader/auditor/admin_citms/admin
--   只读角色 viewer/analyst 仅有查看权限，不能提交/审核/删除
-- 对应后端：AuditController 的 list/getInfo 用 citms:audit:list，
--           add/edit/remove/submit/pass/reject/export 用 citms:audit:report
-- 角色对照：11 reporter / 14 leader / 15 viewer / 12 auditor / 13 analyst / 10 admin_citms / 1 admin
-- ============================================================

-- 1) 菜单 2011 明确承载“查看”权限（幂等）
UPDATE sys_menu SET perms = 'citms:audit:list' WHERE menu_id = 2011;

-- 2) 新增“审核操作”写权限按钮（复用 citms:audit:report 串）
INSERT IGNORE INTO sys_menu
  (menu_id, menu_name, parent_id, order_num, url, target, menu_type, visible, is_refresh, perms, icon, create_by, create_time, update_by, update_time, remark)
VALUES
  (2106, '审核操作', 2011, 1, '#', '', 'F', '0', '0', 'citms:audit:report', '#',
   'system', NOW(), 'system', NOW(), '审核提交/通过/驳回/删除（写权限）');

-- 3) 读权限：菜单 2011 授予所有 citms 角色 + admin
INSERT IGNORE INTO sys_role_menu (role_id, menu_id) VALUES
  (11,2011), (14,2011), (15,2011), (12,2011), (13,2011), (10,2011), (1,2011);

-- 4) 写权限：按钮 2106 授予 reporter / leader / auditor / admin_citms / admin
INSERT IGNORE INTO sys_role_menu (role_id, menu_id) VALUES
  (11,2106), (14,2106), (12,2106), (10,2106), (1,2106);
