-- =====================================================================
-- CITMS P11-1：审核状态回流补偿表
--
-- 背景（P11 评审 P1-4）：
--   AuditServiceImpl.callbackAuditStatus() 捕获异常后仅 log.error，
--   导致「审核已通过、业务表 audit_status 仍停在旧值」的静默不一致，
--   无告警、无补偿，只能事后翻日志人工修数。
--
-- 做法（最小闭环）：
--   回流失败时落一行补偿记录；AuditCallbackRetryTask 每分钟重试一次，
--   成功即删行；连续失败 5 次置 status='DEAD' 并 log.error 留痕待人工介入。
--
-- 幂等：CREATE TABLE IF NOT EXISTS，可重复执行。
-- 执行库：ry   MySQL 5.7.31 @3307（容器 citms-mysql）
-- 回滚：DROP TABLE citms_audit_callback_retry;
-- =====================================================================

CREATE TABLE IF NOT EXISTS citms_audit_callback_retry (
  id             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  business_type  VARCHAR(32)  NOT NULL                COMMENT '业务类型 INVESTMENT/CONSTRUCTION/LAND/TAX',
  business_id    BIGINT       NOT NULL                COMMENT '业务主表主键',
  target_status  VARCHAR(16)  NOT NULL                COMMENT '未送达的目标审核状态 APPROVED/REJECTED/PENDING',
  retry_count    INT          NOT NULL DEFAULT 0      COMMENT '已重试次数（达 5 次置 DEAD）',
  status         VARCHAR(16)  NOT NULL DEFAULT 'WAITING' COMMENT '补偿状态 WAITING=待重试 DEAD=已放弃',
  last_error     VARCHAR(500) DEFAULT NULL            COMMENT '最近一次失败原因（截断至 500 字符）',
  create_time    DATETIME     DEFAULT NULL            COMMENT '首次落表时间',
  update_time    DATETIME     DEFAULT NULL            COMMENT '最近一次重试时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_type_biz_status (business_type, business_id, target_status),
  KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='审核状态回流补偿（P11-1，定时重试）';

-- 校验：确认表已就位
-- SHOW CREATE TABLE citms_audit_callback_retry;
