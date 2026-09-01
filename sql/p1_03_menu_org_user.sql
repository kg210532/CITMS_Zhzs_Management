-- =====================================================================
-- P1-03 综合治税系统 组织/角色/用户/菜单 初始化
-- 目标库：ry（MySQL 5.7.31 @ 3307）
-- 说明：
--   1. 部门 ID 从 200 起（100 已被若依演示部门占用）
--   2. 角色 ID 从 10 起（1=admin 2=common 已占用）
--   3. 用户 ID 从 100 起（1/2 已占用）
--   4. 菜单 ID 从 2000 起（现有最大 1061）
--   5. 演示账号密码 = admin123，复用 login_name='admin' 的密码哈希
--   6. 幂等：先删自己 ID 段再插入
--   7. 最后隐藏若依原生演示部门（del_flag='2'），避免与业务树混淆
-- =====================================================================

-- ---------- 一、部门树（PRD 4.5 业务部门）----------
DELETE FROM sys_dept WHERE dept_id >= 200 AND dept_id < 300;
INSERT INTO sys_dept(dept_id, parent_id, ancestors, dept_name, order_num, leader, phone, email, status, del_flag, create_by, create_time)
VALUES
(200, 0,   '0',         '综合治税工作专班',   1, '', '', '', '0', '0', 'system', NOW()),
(201, 200, '0,200',     '税务局',             1, '', '', '', '0', '0', 'system', NOW()),
(2011,201, '0,200,201', '税源管理科',         1, '', '', '', '0', '0', 'system', NOW()),
(202, 200, '0,200',     '住建局',             2, '', '', '', '0', '0', 'system', NOW()),
(2021,202, '0,200,202', '建设管理科',         1, '', '', '', '0', '0', 'system', NOW()),
(203, 200, '0,200',     '投资促进部',         3, '', '', '', '0', '0', 'system', NOW()),
(2031,203, '0,200,203', '招商一科',           1, '', '', '', '0', '0', 'system', NOW()),
(2032,203, '0,200,203', '招商二科',           2, '', '', '', '0', '0', 'system', NOW()),
(204, 200, '0,200',     '城投集团',           4, '', '', '', '0', '0', 'system', NOW()),
(2041,204, '0,200,204', '项目管理部',         1, '', '', '', '0', '0', 'system', NOW()),
(205, 200, '0,200',     '大桥街道',           5, '', '', '', '0', '0', 'system', NOW()),
(2051,205, '0,200,205', '街道经济科',         1, '', '', '', '0', '0', 'system', NOW());

-- ---------- 二、角色（PRD 2.2 六种角色）----------
-- data_scope: 1全部 2自定义 3本部门 4本部门及下级 5仅本人
DELETE FROM sys_role WHERE role_id >= 10 AND role_id < 20;
INSERT INTO sys_role(role_id, role_name, role_key, role_sort, data_scope, status, del_flag, create_by, create_time, remark)
VALUES
(10, '系统管理员',   'citms_admin',    1, '1', '0', '0', 'system', NOW(), 'CITMS系统管理'),
(11, '信息上报员',   'citms_reporter', 2, '5', '0', '0', 'system', NOW(), '仅本人数据'),
(12, '审核专员',     'citms_auditor',  3, '1', '0', '0', 'system', NOW(), '审核全局待审+本部门已审'),
(13, '数据分析员',   'citms_analyst',  4, '1', '0', '0', 'system', NOW(), '统计需全量'),
(14, '部门领导',     'citms_leader',   5, '4', '0', '0', 'system', NOW(), '本部门及下级'),
(15, '普通查看员',   'citms_viewer',   6, '3', '0', '0', 'system', NOW(), '本部门只读');

-- ---------- 三、演示用户（密码统一 admin123；哈希 = MD5(loginName + password + salt)）----------
-- ⚠️ RuoYi 4.8.3 的 SysPasswordService.encryptPassword(loginName, password, salt)
--    = Md5Utils.hash(loginName + password + salt)，即单轮 MD5 且把 loginName 拼进哈希。
--    因此每个用户必须各自计算 MD5(loginName + 'admin123' + '111111')，不能复制 admin 的哈希。
DELETE FROM sys_user WHERE user_id >= 100 AND user_id < 200;
INSERT INTO sys_user(user_id, dept_id, login_name, user_name, user_type, email, phonenumber, sex, avatar, password, salt, status, del_flag, create_by, create_time, remark)
SELECT 100, 200, 'admin_citms', '系统管理员', '00', '', '', '0', '', MD5(CONCAT('admin_citms','admin123','111111')), '111111', '0', '0', 'system', NOW(), 'CITMS系统管理员';

INSERT INTO sys_user(user_id, dept_id, login_name, user_name, user_type, email, phonenumber, sex, avatar, password, salt, status, del_flag, create_by, create_time, remark)
SELECT 101, 2031, 'reporter1', '信息上报员', '00', '', '', '0', '', MD5(CONCAT('reporter1','admin123','111111')), '111111', '0', '0', 'system', NOW(), '招商一科上报员';

INSERT INTO sys_user(user_id, dept_id, login_name, user_name, user_type, email, phonenumber, sex, avatar, password, salt, status, del_flag, create_by, create_time, remark)
SELECT 102, 200, 'auditor1', '审核专员', '00', '', '', '0', '', MD5(CONCAT('auditor1','admin123','111111')), '111111', '0', '0', 'system', NOW(), '审核专员';

INSERT INTO sys_user(user_id, dept_id, login_name, user_name, user_type, email, phonenumber, sex, avatar, password, salt, status, del_flag, create_by, create_time, remark)
SELECT 103, 200, 'analyst1', '数据分析员', '00', '', '', '0', '', MD5(CONCAT('analyst1','admin123','111111')), '111111', '0', '0', 'system', NOW(), '数据分析员';

INSERT INTO sys_user(user_id, dept_id, login_name, user_name, user_type, email, phonenumber, sex, avatar, password, salt, status, del_flag, create_by, create_time, remark)
SELECT 104, 203, 'leader1', '部门领导', '00', '', '', '0', '', MD5(CONCAT('leader1','admin123','111111')), '111111', '0', '0', 'system', NOW(), '投促部领导';

INSERT INTO sys_user(user_id, dept_id, login_name, user_name, user_type, email, phonenumber, sex, avatar, password, salt, status, del_flag, create_by, create_time, remark)
SELECT 105, 201, 'viewer1', '普通查看员', '00', '', '', '0', '', MD5(CONCAT('viewer1','admin123','111111')), '111111', '0', '0', 'system', NOW(), '税务局查看员';

-- ---------- 四、业务菜单树（ID 从 2000 起，url/perms 为 P2 前端占位）----------
DELETE FROM sys_menu WHERE menu_id >= 2000;
INSERT INTO sys_menu(menu_id, menu_name, parent_id, order_num, url, target, menu_type, visible, is_refresh, perms, icon, create_by, create_time, remark)
VALUES
-- 顶级目录
(2000, '综合治税', 0, 1, '#', '', 'M', '0', '1', '', 'fa fa-sitemap', 'system', NOW(), 'CITMS顶级菜单'),
-- 首页
(2001, '首页看板', 2000, 1, '/citms/home', '', 'C', '0', '1', 'citms:home:view', 'fa fa-home', 'system', NOW(), ''),
-- 信息上报
(2002, '信息上报', 2000, 2, '#', '', 'M', '0', '1', '', 'fa fa-edit', 'system', NOW(), ''),
(2003, '招商引资项目', 2002, 1, '/citms/invest/report', '', 'C', '0', '1', 'citms:invest:report', 'fa fa-flag', 'system', NOW(), ''),
(2004, '建设项目', 2002, 2, '/citms/construct/report', '', 'C', '0', '1', 'citms:construct:report', 'fa fa-building', 'system', NOW(), ''),
(2005, '土地出让', 2002, 3, '/citms/land/report', '', 'C', '0', '1', 'citms:land:report', 'fa fa-map', 'system', NOW(), ''),
(2006, '税务数据', 2002, 4, '/citms/tax/report', '', 'C', '0', '1', 'citms:tax:report', 'fa fa-money', 'system', NOW(), ''),
-- 信息校对
(2007, '信息校对', 2000, 3, '#', '', 'M', '0', '1', '', 'fa fa-check-square-o', 'system', NOW(), ''),
(2008, '招商项目校对', 2007, 1, '/citms/invest/verify', '', 'C', '0', '1', 'citms:invest:verify', 'fa fa-flag', 'system', NOW(), ''),
(2009, '建设项目校对', 2007, 2, '/citms/construct/verify', '', 'C', '0', '1', 'citms:construct:verify', 'fa fa-building', 'system', NOW(), ''),
(2010, '土地校对', 2007, 3, '/citms/land/verify', '', 'C', '0', '1', 'citms:land:verify', 'fa fa-map', 'system', NOW(), ''),
-- 审核管理
(2011, '审核管理', 2000, 4, '/citms/audit', '', 'C', '0', '1', 'citms:audit:list', 'fa fa-gavel', 'system', NOW(), ''),
-- 数据中心
(2012, '数据中心', 2000, 5, '#', '', 'M', '0', '1', '', 'fa fa-database', 'system', NOW(), ''),
(2013, '招商数据中心', 2012, 1, '/citms/datacenter/invest', '', 'C', '0', '1', 'citms:dc:invest', 'fa fa-flag', 'system', NOW(), ''),
(2014, '建设数据中心', 2012, 2, '/citms/datacenter/construct', '', 'C', '0', '1', 'citms:dc:construct', 'fa fa-building', 'system', NOW(), ''),
(2015, '土地数据中心', 2012, 3, '/citms/datacenter/land', '', 'C', '0', '1', 'citms:dc:land', 'fa fa-map', 'system', NOW(), ''),
-- 通知公告
(2016, '通知公告', 2000, 6, '/citms/notice', '', 'C', '0', '1', 'citms:notice:list', 'fa fa-bullhorn', 'system', NOW(), ''),
-- 数据统计
(2017, '数据统计', 2000, 7, '#', '', 'M', '0', '1', '', 'fa fa-bar-chart', 'system', NOW(), ''),
(2018, '招商项目分析', 2017, 1, '/citms/stat/invest', '', 'C', '0', '1', 'citms:stat:invest', 'fa fa-flag', 'system', NOW(), ''),
(2019, '建设项目分析', 2017, 2, '/citms/stat/construct', '', 'C', '0', '1', 'citms:stat:construct', 'fa fa-building', 'system', NOW(), ''),
(2020, '土地出让分析', 2017, 3, '/citms/stat/land', '', 'C', '0', '1', 'citms:stat:land', 'fa fa-map', 'system', NOW(), ''),
-- 系统管理（仅管理员）
(2021, '系统管理', 2000, 8, '#', '', 'M', '0', '1', '', 'fa fa-cogs', 'system', NOW(), ''),
(2022, '用户管理', 2021, 1, '/system/user', '', 'C', '0', '1', 'system:user:list', 'fa fa-user', 'system', NOW(), ''),
(2023, '部门管理', 2021, 2, '/system/dept', '', 'C', '0', '1', 'system:dept:list', 'fa fa-sitemap', 'system', NOW(), ''),
(2024, '角色管理', 2021, 3, '/system/role', '', 'C', '0', '1', 'system:role:list', 'fa fa-users', 'system', NOW(), ''),
(2025, '菜单管理', 2021, 4, '/system/menu', '', 'C', '0', '1', 'system:menu:list', 'fa fa-list', 'system', NOW(), ''),
(2026, '操作日志', 2021, 5, '/monitor/operlog', '', 'C', '0', '1', 'monitor:operlog:list', 'fa fa-file-text-o', 'system', NOW(), ''),
(2027, '登录日志', 2021, 6, '/monitor/logininfor', '', 'C', '0', '1', 'monitor:logininfor:list', 'fa fa-sign-in', 'system', NOW(), ''),
(2028, '字典管理', 2021, 7, '/system/dict', '', 'C', '0', '1', 'system:dict:list', 'fa fa-book', 'system', NOW(), '');

-- ---------- 五、角色-菜单关联 ----------
DELETE FROM sys_role_menu WHERE role_id >= 10 AND role_id < 20;

-- 系统管理员(10)：全部菜单
INSERT INTO sys_role_menu(role_id, menu_id)
SELECT 10, menu_id FROM sys_menu WHERE menu_id >= 2000;

-- 信息上报员(11)：首页 + 信息上报全部 + 通知公告
INSERT INTO sys_role_menu(role_id, menu_id) VALUES
(11,2001),(11,2002),(11,2003),(11,2004),(11,2005),(11,2006),(11,2016);

-- 审核专员(12)：首页 + 审核管理 + 通知公告
INSERT INTO sys_role_menu(role_id, menu_id) VALUES
(12,2001),(12,2011),(12,2016);

-- 数据分析员(13)：首页 + 数据中心全部 + 数据统计全部 + 通知公告
INSERT INTO sys_role_menu(role_id, menu_id) VALUES
(13,2001),(13,2012),(13,2013),(13,2014),(13,2015),(13,2017),(13,2018),(13,2019),(13,2020),(13,2016);

-- 部门领导(14)：首页 + 信息上报 + 信息校对 + 审核管理 + 通知公告 + 数据中心只读
INSERT INTO sys_role_menu(role_id, menu_id) VALUES
(14,2001),(14,2002),(14,2003),(14,2004),(14,2005),(14,2006),
(14,2007),(14,2008),(14,2009),(14,2010),(14,2011),(14,2016),
(14,2012),(14,2013),(14,2014),(14,2015);

-- 普通查看员(15)：首页 + 数据中心只读 + 通知公告
INSERT INTO sys_role_menu(role_id, menu_id) VALUES
(15,2001),(15,2012),(15,2013),(15,2014),(15,2015),(15,2016);

-- ---------- 六、用户-角色关联 ----------
DELETE FROM sys_user_role WHERE user_id >= 100 AND user_id < 200;
INSERT INTO sys_user_role(user_id, role_id) VALUES
(100,10),(101,11),(102,12),(103,13),(104,14),(105,15);

-- ---------- 七、隐藏若依原生演示部门（避免与业务树混淆）----------
UPDATE sys_dept SET del_flag='2' WHERE dept_id IN (100,101,102,103,104,105,106,107,108,109);

-- =====================================================================
-- P1-03 组织/角色/用户/菜单 脚本结束
-- 登录账号（密码均为 admin123）：
--   admin_citms / reporter1 / auditor1 / analyst1 / leader1 / viewer1
-- =====================================================================
