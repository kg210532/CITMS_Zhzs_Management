-- =====================================================================
-- CITMS P4：审核引擎 —— 变更明细输入源字段
--
-- 背景：
--   citms_audit_record 原本只有 change_detail（一段自由文本说明），
--   无法支撑 P4 的「逐字段前后对比 + 审核通过后才写回主表」。
--   新增 proposed_data 存放申请人提交的逐字段新值（JSON），
--   作为 diff 引擎的输入源，也是 pass() 写回业务主表的数据来源。
--
-- 说明：
--   审核变更明细表 citms_audit_change_detail、消息表 citms_message、
--   消息接收关系表 citms_message_receiver 均已在 P1 建表脚本
--   （sql/p1_01_schema.sql）中创建，本脚本不重复建表。
--
-- 执行库：ry   MySQL 5.7.31 @3307
-- 回滚：ALTER TABLE citms_audit_record DROP COLUMN proposed_data;
-- =====================================================================

ALTER TABLE citms_audit_record
  ADD COLUMN proposed_data TEXT
  COMMENT '申请人提交的新值(JSON: {字段名: 新值})，P4 diff/写回输入源'
  AFTER change_detail;

-- 校验：确认列已就位
-- SHOW COLUMNS FROM citms_audit_record LIKE 'proposed_data';
