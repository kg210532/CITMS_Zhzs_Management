-- =====================================================================
-- P1-02 综合治税系统 业务字典数据
-- 目标库：ry（MySQL 5.7.31 @ 3307）
-- 说明：
--   1. 字典类型名统一 citms_ 前缀（R2：避免与若依原生字典冲突）
--   2. dict_id / dict_code 从 100 起（现有最大 10），永不相撞
--   3. 幂等：先删自己 ID 段（>=100）再插入，可重复执行
--   4. 枚举值存编码，界面展示由前端根据 dict_type 翻译
-- =====================================================================

DELETE FROM sys_dict_data WHERE dict_code >= 100;
DELETE FROM sys_dict_type WHERE dict_id >= 100;

-- ---------- 100 行业类别 ----------
INSERT INTO sys_dict_type(dict_id, dict_name, dict_type, status, create_by, create_time, remark)
VALUES (100, '行业类别', 'citms_industry', '0', 'system', '2026-09-01 09:00:00', 'PRD 10.1');
INSERT INTO sys_dict_data(dict_code, dict_sort, dict_label, dict_value, dict_type, is_default, status, create_by, create_time)
VALUES
(100, 1, '制造业', 'MANUFACTURING', 'citms_industry', 'Y', '0', 'system', '2026-09-01 09:00:00'),
(101, 2, '信息技术', 'INFORMATION_TECH', 'citms_industry', 'N', '0', 'system', '2026-09-01 09:00:00'),
(102, 3, '生物医药', 'BIOMEDICINE', 'citms_industry', 'N', '0', 'system', '2026-09-01 09:00:00'),
(103, 4, '新能源', 'NEW_ENERGY', 'citms_industry', 'N', '0', 'system', '2026-09-01 09:00:00'),
(104, 5, '现代服务业', 'MODERN_SERVICE', 'citms_industry', 'N', '0', 'system', '2026-09-01 09:00:00'),
(105, 6, '房地产业', 'REAL_ESTATE', 'citms_industry', 'N', '0', 'system', '2026-09-01 09:00:00'),
(106, 7, '其他', 'OTHER', 'citms_industry', 'N', '0', 'system', '2026-09-01 09:00:00');

-- ---------- 101 所在区域 ----------
INSERT INTO sys_dict_type(dict_id, dict_name, dict_type, status, create_by, create_time, remark)
VALUES (101, '所在区域', 'citms_area', '0', 'system', '2026-09-01 09:00:00', 'PRD 6.1.4 area');
INSERT INTO sys_dict_data(dict_code, dict_sort, dict_label, dict_value, dict_type, is_default, status, create_by, create_time)
VALUES
(107, 1, '高新区', 'HITECH', 'citms_area', 'Y', '0', 'system', '2026-09-01 09:00:00'),
(108, 2, '凤山区', 'FENGSHAN', 'citms_area', 'N', '0', 'system', '2026-09-01 09:00:00'),
(109, 3, '泰山区', 'TAISHAN', 'citms_area', 'N', '0', 'system', '2026-09-01 09:00:00'),
(110, 4, '南部山区', 'SOUTH_MOUNTAIN', 'citms_area', 'N', '0', 'system', '2026-09-01 09:00:00');

-- ---------- 102 录入单位 ----------
INSERT INTO sys_dict_type(dict_id, dict_name, dict_type, status, create_by, create_time, remark)
VALUES (102, '录入单位', 'citms_input_unit', '0', 'system', '2026-09-01 09:00:00', 'PRD 6.1.4 input_unit');
INSERT INTO sys_dict_data(dict_code, dict_sort, dict_label, dict_value, dict_type, is_default, status, create_by, create_time)
VALUES
(111, 1, '住建局', 'ZJ', 'citms_input_unit', 'Y', '0', 'system', '2026-09-01 09:00:00'),
(112, 2, '社工部', 'SG', 'citms_input_unit', 'N', '0', 'system', '2026-09-01 09:00:00'),
(113, 3, '发改部', 'FG', 'citms_input_unit', 'N', '0', 'system', '2026-09-01 09:00:00'),
(114, 4, '大桥街道', 'DQ', 'citms_input_unit', 'N', '0', 'system', '2026-09-01 09:00:00'),
(115, 5, '城投公司', 'CT', 'citms_input_unit', 'N', '0', 'system', '2026-09-01 09:00:00');

-- ---------- 103 招商项目状态 ----------
INSERT INTO sys_dict_type(dict_id, dict_name, dict_type, status, create_by, create_time, remark)
VALUES (103, '招商项目状态', 'citms_inv_status', '0', 'system', '2026-09-01 09:00:00', 'PRD 6.1.4 project_status / 10.1.16');
INSERT INTO sys_dict_data(dict_code, dict_sort, dict_label, dict_value, dict_type, is_default, status, create_by, create_time)
VALUES
(116, 1, '在谈', 'IN_TALK', 'citms_inv_status', 'Y', '0', 'system', '2026-09-01 09:00:00'),
(117, 2, '签约', 'SIGNED', 'citms_inv_status', 'N', '0', 'system', '2026-09-01 09:00:00'),
(118, 3, '开工', 'STARTED', 'citms_inv_status', 'N', '0', 'system', '2026-09-01 09:00:00'),
(119, 4, '投产', 'PRODUCING', 'citms_inv_status', 'N', '0', 'system', '2026-09-01 09:00:00'),
(120, 5, '完结', 'COMPLETED', 'citms_inv_status', 'N', '0', 'system', '2026-09-01 09:00:00'),
(121, 6, '搁置', 'SHELVED', 'citms_inv_status', 'N', '0', 'system', '2026-09-01 09:00:00'),
(122, 7, '暂停', 'PAUSED', 'citms_inv_status', 'N', '0', 'system', '2026-09-01 09:00:00');

-- ---------- 104 建设项目状态 ----------
INSERT INTO sys_dict_type(dict_id, dict_name, dict_type, status, create_by, create_time, remark)
VALUES (104, '建设项目状态', 'citms_con_status', '0', 'system', '2026-09-01 09:00:00', 'PRD 6.1.5 project_status');
INSERT INTO sys_dict_data(dict_code, dict_sort, dict_label, dict_value, dict_type, is_default, status, create_by, create_time)
VALUES
(123, 1, '在建', 'IN_PROGRESS', 'citms_con_status', 'Y', '0', 'system', '2026-09-01 09:00:00'),
(124, 2, '完工', 'COMPLETED', 'citms_con_status', 'N', '0', 'system', '2026-09-01 09:00:00'),
(125, 3, '暂停', 'PAUSED', 'citms_con_status', 'N', '0', 'system', '2026-09-01 09:00:00'),
(126, 4, '搁置', 'SHELVED', 'citms_con_status', 'N', '0', 'system', '2026-09-01 09:00:00');

-- ---------- 105 土地出让状态 ----------
INSERT INTO sys_dict_type(dict_id, dict_name, dict_type, status, create_by, create_time, remark)
VALUES (105, '土地出让状态', 'citms_land_transfer_status', '0', 'system', '2026-09-01 09:00:00', 'PRD 6.1.6 transfer_status');
INSERT INTO sys_dict_data(dict_code, dict_sort, dict_label, dict_value, dict_type, is_default, status, create_by, create_time)
VALUES
(127, 1, '挂牌', 'LISTING', 'citms_land_transfer_status', 'Y', '0', 'system', '2026-09-01 09:00:00'),
(128, 2, '成交', 'DEAL', 'citms_land_transfer_status', 'N', '0', 'system', '2026-09-01 09:00:00'),
(129, 3, '签约', 'SIGNED', 'citms_land_transfer_status', 'N', '0', 'system', '2026-09-01 09:00:00'),
(130, 4, '付款', 'PAYMENT', 'citms_land_transfer_status', 'N', '0', 'system', '2026-09-01 09:00:00'),
(131, 5, '完结', 'COMPLETED', 'citms_land_transfer_status', 'N', '0', 'system', '2026-09-01 09:00:00'),
(132, 6, '流拍', 'FAILED', 'citms_land_transfer_status', 'N', '0', 'system', '2026-09-01 09:00:00');

-- ---------- 106 付款状态 ----------
INSERT INTO sys_dict_type(dict_id, dict_name, dict_type, status, create_by, create_time, remark)
VALUES (106, '付款状态', 'citms_payment_status', '0', 'system', '2026-09-01 09:00:00', 'PRD 6.1.6 payment_status');
INSERT INTO sys_dict_data(dict_code, dict_sort, dict_label, dict_value, dict_type, is_default, status, create_by, create_time)
VALUES
(133, 1, '未付款', 'UNPAID', 'citms_payment_status', 'Y', '0', 'system', '2026-09-01 09:00:00'),
(134, 2, '部分付款', 'PARTIAL', 'citms_payment_status', 'N', '0', 'system', '2026-09-01 09:00:00'),
(135, 3, '已付清', 'PAID', 'citms_payment_status', 'N', '0', 'system', '2026-09-01 09:00:00');

-- ---------- 107 地块性质 ----------
INSERT INTO sys_dict_type(dict_id, dict_name, dict_type, status, create_by, create_time, remark)
VALUES (107, '地块性质', 'citms_land_nature', '0', 'system', '2026-09-01 09:00:00', 'PRD 6.1.6 land_nature');
INSERT INTO sys_dict_data(dict_code, dict_sort, dict_label, dict_value, dict_type, is_default, status, create_by, create_time)
VALUES
(136, 1, '公共设施用地', 'PUBLIC', 'citms_land_nature', 'Y', '0', 'system', '2026-09-01 09:00:00'),
(137, 2, '商业用地', 'COMMERCIAL', 'citms_land_nature', 'N', '0', 'system', '2026-09-01 09:00:00'),
(138, 3, '工业用地', 'INDUSTRIAL', 'citms_land_nature', 'N', '0', 'system', '2026-09-01 09:00:00'),
(139, 4, '住宅用地', 'RESIDENTIAL', 'citms_land_nature', 'N', '0', 'system', '2026-09-01 09:00:00'),
(140, 5, '其他用地', 'OTHER', 'citms_land_nature', 'N', '0', 'system', '2026-09-01 09:00:00');

-- ---------- 108 供地方式 ----------
INSERT INTO sys_dict_type(dict_id, dict_name, dict_type, status, create_by, create_time, remark)
VALUES (108, '供地方式', 'citms_supply_method', '0', 'system', '2026-09-01 09:00:00', 'PRD 6.1.6 supply_method');
INSERT INTO sys_dict_data(dict_code, dict_sort, dict_label, dict_value, dict_type, is_default, status, create_by, create_time)
VALUES
(141, 1, '招标', 'TENDER', 'citms_supply_method', 'Y', '0', 'system', '2026-09-01 09:00:00'),
(142, 2, '拍卖', 'AUCTION', 'citms_supply_method', 'N', '0', 'system', '2026-09-01 09:00:00'),
(143, 3, '挂牌', 'LISTING', 'citms_supply_method', 'N', '0', 'system', '2026-09-01 09:00:00'),
(144, 4, '协议出让', 'AGREEMENT', 'citms_supply_method', 'N', '0', 'system', '2026-09-01 09:00:00');

-- ---------- 109 税种 ----------
INSERT INTO sys_dict_type(dict_id, dict_name, dict_type, status, create_by, create_time, remark)
VALUES (109, '税种', 'citms_tax_type', '0', 'system', '2026-09-01 09:00:00', 'PRD 6.1.7 tax_type');
INSERT INTO sys_dict_data(dict_code, dict_sort, dict_label, dict_value, dict_type, is_default, status, create_by, create_time)
VALUES
(145, 1, '增值税', 'VAT', 'citms_tax_type', 'Y', '0', 'system', '2026-09-01 09:00:00'),
(146, 2, '企业所得税', 'CORP_INCOME', 'citms_tax_type', 'N', '0', 'system', '2026-09-01 09:00:00'),
(147, 3, '个人所得税', 'INDIVIDUAL_INCOME', 'citms_tax_type', 'N', '0', 'system', '2026-09-01 09:00:00'),
(148, 4, '城市维护建设税', 'URBAN_CONSTRUCTION', 'citms_tax_type', 'N', '0', 'system', '2026-09-01 09:00:00'),
(149, 5, '房产税', 'HOUSE_PROPERTY', 'citms_tax_type', 'N', '0', 'system', '2026-09-01 09:00:00'),
(150, 6, '城镇土地使用税', 'LAND_USE', 'citms_tax_type', 'N', '0', 'system', '2026-09-01 09:00:00'),
(151, 7, '印花税', 'STAMP_DUTY', 'citms_tax_type', 'N', '0', 'system', '2026-09-01 09:00:00'),
(152, 8, '其他', 'OTHER', 'citms_tax_type', 'N', '0', 'system', '2026-09-01 09:00:00');

-- ---------- 110 审核状态 ----------
INSERT INTO sys_dict_type(dict_id, dict_name, dict_type, status, create_by, create_time, remark)
VALUES (110, '审核状态', 'citms_audit_status', '0', 'system', '2026-09-01 09:00:00', 'PRD 6.1.4/6.1.9 audit_status');
INSERT INTO sys_dict_data(dict_code, dict_sort, dict_label, dict_value, dict_type, is_default, status, create_by, create_time)
VALUES
(153, 1, '草稿', 'DRAFT', 'citms_audit_status', 'Y', '0', 'system', '2026-09-01 09:00:00'),
(154, 2, '待审核', 'PENDING', 'citms_audit_status', 'N', '0', 'system', '2026-09-01 09:00:00'),
(155, 3, '已通过', 'APPROVED', 'citms_audit_status', 'N', '0', 'system', '2026-09-01 09:00:00'),
(156, 4, '已驳回', 'REJECTED', 'citms_audit_status', 'N', '0', 'system', '2026-09-01 09:00:00');

-- ---------- 111 业务类型 ----------
INSERT INTO sys_dict_type(dict_id, dict_name, dict_type, status, create_by, create_time, remark)
VALUES (111, '业务类型', 'citms_business_type', '0', 'system', '2026-09-01 09:00:00', '业务模块标识');
INSERT INTO sys_dict_data(dict_code, dict_sort, dict_label, dict_value, dict_type, is_default, status, create_by, create_time)
VALUES
(157, 1, '招商项目', 'INVESTMENT', 'citms_business_type', 'Y', '0', 'system', '2026-09-01 09:00:00'),
(158, 2, '建设项目', 'CONSTRUCTION', 'citms_business_type', 'N', '0', 'system', '2026-09-01 09:00:00'),
(159, 3, '土地出让', 'LAND', 'citms_business_type', 'N', '0', 'system', '2026-09-01 09:00:00'),
(160, 4, '税务数据', 'TAX', 'citms_business_type', 'N', '0', 'system', '2026-09-01 09:00:00'),
(161, 5, '公告', 'NOTICE', 'citms_business_type', 'N', '0', 'system', '2026-09-01 09:00:00'),
(162, 6, '用户', 'USER', 'citms_business_type', 'N', '0', 'system', '2026-09-01 09:00:00');

-- ---------- 112 申请类型 ----------
INSERT INTO sys_dict_type(dict_id, dict_name, dict_type, status, create_by, create_time, remark)
VALUES (112, '申请类型', 'citms_apply_type', '0', 'system', '2026-09-01 09:00:00', 'PRD 6.1.9 apply_type');
INSERT INTO sys_dict_data(dict_code, dict_sort, dict_label, dict_value, dict_type, is_default, status, create_by, create_time)
VALUES
(163, 1, '新增', 'ADD', 'citms_apply_type', 'Y', '0', 'system', '2026-09-01 09:00:00'),
(164, 2, '修改', 'UPDATE', 'citms_apply_type', 'N', '0', 'system', '2026-09-01 09:00:00');

-- ---------- 113 审核结果 ----------
INSERT INTO sys_dict_type(dict_id, dict_name, dict_type, status, create_by, create_time, remark)
VALUES (113, '审核结果', 'citms_audit_result', '0', 'system', '2026-09-01 09:00:00', 'PRD 6.1.9 audit_result');
INSERT INTO sys_dict_data(dict_code, dict_sort, dict_label, dict_value, dict_type, is_default, status, create_by, create_time)
VALUES
(165, 1, '通过', 'PASS', 'citms_audit_result', 'Y', '0', 'system', '2026-09-01 09:00:00'),
(166, 2, '驳回', 'REJECT', 'citms_audit_result', 'N', '0', 'system', '2026-09-01 09:00:00');

-- ---------- 114 公告类型 ----------
INSERT INTO sys_dict_type(dict_id, dict_name, dict_type, status, create_by, create_time, remark)
VALUES (114, '公告类型', 'citms_notice_type', '0', 'system', '2026-09-01 09:00:00', 'PRD 2.2.5');
INSERT INTO sys_dict_data(dict_code, dict_sort, dict_label, dict_value, dict_type, is_default, status, create_by, create_time)
VALUES
(167, 1, '通知公告', 'NOTICE', 'citms_notice_type', 'Y', '0', 'system', '2026-09-01 09:00:00'),
(168, 2, '政策文件', 'POLICY', 'citms_notice_type', 'N', '0', 'system', '2026-09-01 09:00:00'),
(169, 3, '公示信息', 'PUBLICITY', 'citms_notice_type', 'N', '0', 'system', '2026-09-01 09:00:00'),
(170, 4, '其他', 'OTHER', 'citms_notice_type', 'N', '0', 'system', '2026-09-01 09:00:00');

-- ---------- 115 公告状态 ----------
INSERT INTO sys_dict_type(dict_id, dict_name, dict_type, status, create_by, create_time, remark)
VALUES (115, '公告状态', 'citms_notice_status', '0', 'system', '2026-09-01 09:00:00', 'PRD 6.1.8 status');
INSERT INTO sys_dict_data(dict_code, dict_sort, dict_label, dict_value, dict_type, is_default, status, create_by, create_time)
VALUES
(171, 1, '草稿', 'DRAFT', 'citms_notice_status', 'Y', '0', 'system', '2026-09-01 09:00:00'),
(172, 2, '已发布', 'PUBLISHED', 'citms_notice_status', 'N', '0', 'system', '2026-09-01 09:00:00'),
(173, 3, '已撤回', 'WITHDRAWN', 'citms_notice_status', 'N', '0', 'system', '2026-09-01 09:00:00');

-- ---------- 116 企业类型 ----------
INSERT INTO sys_dict_type(dict_id, dict_name, dict_type, status, create_by, create_time, remark)
VALUES (116, '企业类型', 'citms_enterprise_type', '0', 'system', '2026-09-01 09:00:00', 'PRD 4.6');
INSERT INTO sys_dict_data(dict_code, dict_sort, dict_label, dict_value, dict_type, is_default, status, create_by, create_time)
VALUES
(174, 1, '国有企业', 'STATE_OWNED', 'citms_enterprise_type', 'Y', '0', 'system', '2026-09-01 09:00:00'),
(175, 2, '民营企业', 'PRIVATE', 'citms_enterprise_type', 'N', '0', 'system', '2026-09-01 09:00:00'),
(176, 3, '外资企业', 'FOREIGN', 'citms_enterprise_type', 'N', '0', 'system', '2026-09-01 09:00:00'),
(177, 4, '合资企业', 'JOINT', 'citms_enterprise_type', 'N', '0', 'system', '2026-09-01 09:00:00'),
(178, 5, '其他', 'OTHER', 'citms_enterprise_type', 'N', '0', 'system', '2026-09-01 09:00:00');

-- ---------- 117 回收站恢复状态 ----------
INSERT INTO sys_dict_type(dict_id, dict_name, dict_type, status, create_by, create_time, remark)
VALUES (117, '回收站恢复状态', 'citms_restore_status', '0', 'system', '2026-09-01 09:00:00', 'PRD 6.1.13 restore_status');
INSERT INTO sys_dict_data(dict_code, dict_sort, dict_label, dict_value, dict_type, is_default, status, create_by, create_time)
VALUES
(179, 1, '可恢复', 'RESTORABLE', 'citms_restore_status', 'Y', '0', 'system', '2026-09-01 09:00:00'),
(180, 2, '已恢复', 'RESTORED', 'citms_restore_status', 'N', '0', 'system', '2026-09-01 09:00:00'),
(181, 3, '已清空', 'CLEARED', 'citms_restore_status', 'N', '0', 'system', '2026-09-01 09:00:00');

-- ---------- 118 消息类型 ----------
INSERT INTO sys_dict_type(dict_id, dict_name, dict_type, status, create_by, create_time, remark)
VALUES (118, '消息类型', 'citms_msg_type', '0', 'system', '2026-09-01 09:00:00', '站内消息分类');
INSERT INTO sys_dict_data(dict_code, dict_sort, dict_label, dict_value, dict_type, is_default, status, create_by, create_time)
VALUES
(182, 1, '系统消息', 'SYSTEM', 'citms_msg_type', 'Y', '0', 'system', '2026-09-01 09:00:00'),
(183, 2, '审核提醒', 'AUDIT', 'citms_msg_type', 'N', '0', 'system', '2026-09-01 09:00:00'),
(184, 3, '超时提醒', 'REMIND', 'citms_msg_type', 'N', '0', 'system', '2026-09-01 09:00:00'),
(185, 3, '其他', 'OTHER', 'citms_msg_type', 'N', '0', 'system', '2026-09-01 09:00:00');

-- =====================================================================
-- P1-02 字典数据脚本结束（共 19 类字典类型 / 86 条字典值）
-- =====================================================================
