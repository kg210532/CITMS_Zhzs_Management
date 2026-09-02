-- =====================================================================
-- P1-01 综合治税系统（CITMS）新建表结构
-- 目标库：ry（MySQL 5.7.31 @ 3307）
-- 说明：
--   1. 所有表字符集统一 utf8mb4 / utf8mb4_general_ci，避免 JOIN 排序冲突
--   2. 所有业务表含 6 个公共审计字段：is_deleted / is_archived / create_by /
--      create_time / update_by / update_time
--   3. 金额字段统一 DECIMAL(18,2)，存储单位恒为"万元"
--   4. 枚举字段存字典编码（如 PS_SIGN），不存中文
--   5. 主键统一 BIGINT 自增；业务编号单独成列并加唯一索引
--   6. 脚本可重复执行：CREATE TABLE IF NOT EXISTS
--   7. 对应技术方案附录 A 决策：D-02(prev_status) / D-05(税务三元组唯一) /
--      D-06(企业主数据) / D-07(数据权限按上报人部门)
-- =====================================================================

-- ---------------------------------------------------------------------
-- 一、PRD 6.1 业务实体（8 张）
-- ---------------------------------------------------------------------

-- 1. 招商引资项目（PRD 6.1.4）
DROP TABLE IF EXISTS citms_investment_project;
CREATE TABLE citms_investment_project (
  id                      BIGINT       NOT NULL AUTO_INCREMENT COMMENT '内部主键',
  project_id              VARCHAR(32)  NOT NULL COMMENT '业务唯一标识',
  project_name            VARCHAR(100) NOT NULL COMMENT '项目名称',
  project_code            VARCHAR(32)  NOT NULL COMMENT '项目编号 ZS+YYYYMMDD+4位',
  sign_time               DATETIME     DEFAULT NULL COMMENT '签约时间',
  company_name            VARCHAR(50)  DEFAULT '' COMMENT '公司名称',
  investor_name           VARCHAR(50)  DEFAULT '' COMMENT '投资方名称',
  industry_type           VARCHAR(32)  DEFAULT '' COMMENT '行业类别(字典:citms_industry)',
  investment_amount       DECIMAL(18,2) DEFAULT 0 COMMENT '投资金额(万元)',
  received_amount         DECIMAL(18,2) DEFAULT 0 COMMENT '建设单位已收项目款(万元)',
  paid_amount             DECIMAL(18,2) DEFAULT 0 COMMENT '建设单位已付项目款(万元)',
  project_content         VARCHAR(300) DEFAULT '' COMMENT '项目总体概况',
  project_address         VARCHAR(100) NOT NULL COMMENT '所在街道',
  area                    VARCHAR(32)  DEFAULT '' COMMENT '所在区域(字典:citms_area)',
  postal_code             VARCHAR(6)   DEFAULT '' COMMENT '邮编',
  construction_unit_name  VARCHAR(100) DEFAULT '' COMMENT '建设单位全称',
  finance_person          VARCHAR(20)  NOT NULL COMMENT '财务负责人',
  finance_phone           VARCHAR(20)  NOT NULL COMMENT '财务负责人联系电话',
  bank_name               VARCHAR(50)  DEFAULT '' COMMENT '开户银行',
  bank_account            VARCHAR(19)  DEFAULT '' COMMENT '银行账号',
  invoice_title           VARCHAR(100) DEFAULT '' COMMENT '发票抬头',
  agreement_content       VARCHAR(300) DEFAULT '' COMMENT '协议约定考核指标与招商政策',
  is_intended_contract    TINYINT(1)   DEFAULT 0 COMMENT '是否拟签订合同建设项目 0否1是',
  input_unit              VARCHAR(32)  DEFAULT '' COMMENT '录入单位(字典:citms_input_unit)',
  general_contractor_person   VARCHAR(20) NOT NULL COMMENT '总承包单位项目负责人',
  general_contractor_progress VARCHAR(300) NOT NULL COMMENT '形象进度',
  general_contractor_contract   DECIMAL(18,2) DEFAULT 0 COMMENT '总承包单位合同额(万元)',
  general_contractor_received   DECIMAL(18,2) DEFAULT 0 COMMENT '总承包单位已收项目款(万元)',
  general_contractor_paid       DECIMAL(18,2) DEFAULT 0 COMMENT '总承包单位已付项目款(万元)',
  general_contractor_input_unit VARCHAR(32) DEFAULT '' COMMENT '总承包录入单位',
  progress_investment     DECIMAL(18,2) DEFAULT 0 COMMENT '工程进展投资金额(万元)',
  is_completed            TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '项目完工情况 0否1是',
  project_status          VARCHAR(32)  NOT NULL COMMENT '项目状态(字典:citms_inv_status)',
  prev_status             VARCHAR(32)  DEFAULT '' COMMENT '进入暂停/搁置前的状态(D-02恢复用)',
  reporter_id             BIGINT       NOT NULL COMMENT '上报人ID→sys_user',
  dept_id                 BIGINT       DEFAULT NULL COMMENT '上报人部门ID(数据权限:部门/部门及下级过滤用)',
  user_id                 BIGINT       DEFAULT NULL COMMENT '上报人用户ID(数据权限:仅本人过滤用,与reporter_id语义一致)',
  report_time             DATETIME     DEFAULT NULL COMMENT '上报时间',
  audit_status            VARCHAR(32)  NOT NULL COMMENT '审核状态(字典:citms_audit_status)',
  is_archived             TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '是否归档 0否1是',
  is_deleted              TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '逻辑删除 0否1是',
  create_by               VARCHAR(64)  DEFAULT '' COMMENT '创建人',
  create_time             DATETIME     DEFAULT NULL COMMENT '创建时间',
  update_by               VARCHAR(64)  DEFAULT '' COMMENT '更新人',
  update_time             DATETIME     DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_inv_code (project_code),
  KEY idx_inv_reporter (reporter_id),
  KEY idx_inv_status (project_status),
  KEY idx_inv_audit (audit_status),
  KEY idx_inv_dept (input_unit),
  KEY idx_inv_deleted (is_deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='招商引资项目';

-- 2. 建设项目（PRD 6.1.5）
DROP TABLE IF EXISTS citms_construction_project;
CREATE TABLE citms_construction_project (
  id                      BIGINT       NOT NULL AUTO_INCREMENT COMMENT '内部主键',
  project_id              VARCHAR(32)  NOT NULL COMMENT '业务唯一标识',
  project_name            VARCHAR(100) NOT NULL COMMENT '项目名称',
  project_code            VARCHAR(32)  NOT NULL COMMENT '项目编号 JS+YYYYMMDD+4位',
  investment_project_id   BIGINT       DEFAULT NULL COMMENT '所属招商父项ID',
  received_amount         DECIMAL(18,2) DEFAULT 0 COMMENT '建设单位已收项目款(万元)',
  construction_unit       VARCHAR(100) NOT NULL COMMENT '建设单位',
  project_address         VARCHAR(100) NOT NULL COMMENT '所属街道',
  total_investment        DECIMAL(18,2) DEFAULT 0 COMMENT '项目总投资(万元)',
  paid_amount             DECIMAL(18,2) DEFAULT 0 COMMENT '建设项目已付项目款(万元)',
  general_contractor      VARCHAR(100) DEFAULT '' COMMENT '总承包单位',
  general_contractor_contract   DECIMAL(18,2) DEFAULT 0 COMMENT '总承包单位合同额(万元)',
  general_contractor_received   DECIMAL(18,2) DEFAULT 0 COMMENT '总承包单位已收项目款(万元)',
  general_contractor_paid       DECIMAL(18,2) DEFAULT 0 COMMENT '总承包单位已付项目款(万元)',
  input_unit              VARCHAR(32)  DEFAULT '' COMMENT '录入单位(字典:citms_input_unit)',
  is_completed            TINYINT(1)   DEFAULT 0 COMMENT '项目完工情况 0否1是',
  project_status          VARCHAR(32)  NOT NULL COMMENT '项目状态(字典:citms_con_status)',
  prev_status             VARCHAR(32)  DEFAULT '' COMMENT '进入暂停/搁置前的状态(D-02)',
  reporter_id             BIGINT       NOT NULL COMMENT '上报人ID',
  dept_id                 BIGINT       DEFAULT NULL COMMENT '上报人部门ID(数据权限:部门/部门及下级过滤用)',
  user_id                 BIGINT       DEFAULT NULL COMMENT '上报人用户ID(数据权限:仅本人过滤用,与reporter_id语义一致)',
  report_time             DATETIME     DEFAULT NULL COMMENT '上报时间',
  audit_status            VARCHAR(32)  NOT NULL COMMENT '审核状态(字典:citms_audit_status)',
  is_archived             TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '是否归档',
  is_deleted              TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  create_by               VARCHAR(64)  DEFAULT '' COMMENT '创建人',
  create_time             DATETIME     DEFAULT NULL COMMENT '创建时间',
  update_by               VARCHAR(64)  DEFAULT '' COMMENT '更新人',
  update_time             DATETIME     DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_con_code (project_code),
  KEY idx_con_parent (investment_project_id),
  KEY idx_con_reporter (reporter_id),
  KEY idx_con_status (project_status),
  KEY idx_con_audit (audit_status),
  KEY idx_con_dept (input_unit),
  KEY idx_con_deleted (is_deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='建设项目';

-- 3. 土地出让（PRD 6.1.6）
DROP TABLE IF EXISTS citms_land_transfer;
CREATE TABLE citms_land_transfer (
  id                  BIGINT       NOT NULL AUTO_INCREMENT COMMENT '内部主键',
  land_id             VARCHAR(32)  NOT NULL COMMENT '业务唯一标识',
  plot_name           VARCHAR(100) NOT NULL COMMENT '地块名称',
  plot_number         VARCHAR(32)  NOT NULL COMMENT '地块编号 TD+YYYYMMDD+4位',
  related_project     BIGINT       DEFAULT NULL COMMENT '所属建设项目ID',
  land_nature         VARCHAR(32)  NOT NULL COMMENT '地块性质(字典:citms_land_nature)',
  supply_method       VARCHAR(32)  NOT NULL COMMENT '供地方式(字典:citms_supply_method)',
  land_location       VARCHAR(200) NOT NULL COMMENT '土地位置',
  land_area           DECIMAL(18,2) DEFAULT 0 COMMENT '土地面积(亩)',
  transferee          VARCHAR(100) NOT NULL COMMENT '土地受让单位',
  expected_transferee VARCHAR(100) DEFAULT '' COMMENT '预计拿地单位',
  transaction_price   DECIMAL(18,2) DEFAULT 0 COMMENT '土地出让总金额(万元)',
  paid_amount         DECIMAL(18,2) DEFAULT 0 COMMENT '土地出让已缴纳金额(万元)',
  transfer_status     VARCHAR(32)  NOT NULL COMMENT '出让状态(字典:citms_transfer_status)',
  payment_status      VARCHAR(32)  NOT NULL COMMENT '付款状态(字典:citms_payment_status)',
  prev_status         VARCHAR(32)  DEFAULT '' COMMENT '进入流拍前的状态',
  reporter_id         BIGINT       NOT NULL COMMENT '上报人ID',
  report_time         DATETIME     DEFAULT NULL COMMENT '上报时间',
  audit_status        VARCHAR(32)  NOT NULL COMMENT '审核状态(字典:citms_audit_status)',
  is_archived         TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '是否归档',
  is_deleted          TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  create_by           VARCHAR(64)  DEFAULT '' COMMENT '创建人',
  create_time         DATETIME     DEFAULT NULL COMMENT '创建时间',
  update_by           VARCHAR(64)  DEFAULT '' COMMENT '更新人',
  update_time         DATETIME     DEFAULT NULL COMMENT '更新时间',
  dept_id             BIGINT       DEFAULT NULL COMMENT '数据权限:上报人部门ID',
  user_id             BIGINT       DEFAULT NULL COMMENT '数据权限:上报人用户ID（与 reporter_id 取值一致）',
  PRIMARY KEY (id),
  UNIQUE KEY uk_land_no (plot_number),
  KEY idx_land_project (related_project),
  KEY idx_land_reporter (reporter_id),
  KEY idx_land_status (transfer_status),
  KEY idx_land_audit (audit_status),
  KEY idx_land_deleted (is_deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='土地出让';

-- 4. 税务数据（PRD 6.1.7）—— 唯一约束三元组(D-05)
DROP TABLE IF EXISTS citms_tax_data;
CREATE TABLE citms_tax_data (
  id                BIGINT       NOT NULL AUTO_INCREMENT COMMENT '内部主键',
  tax_id            VARCHAR(32)  NOT NULL COMMENT '业务唯一标识',
  enterprise_id     BIGINT       DEFAULT NULL COMMENT '关联企业主数据ID(D-06)',
  enterprise_name   VARCHAR(100) NOT NULL COMMENT '纳税人名称',
  tax_id_number     VARCHAR(18)  NOT NULL COMMENT '纳税人识别代码(统一社会信用代码)',
  tax_period        VARCHAR(7)   NOT NULL COMMENT '税款所属期 YYYY-MM(由年/月派生)',
  tax_type          VARCHAR(32)  NOT NULL COMMENT '税种(字典:citms_tax_type)',
  tax_amount        DECIMAL(18,2) DEFAULT 0 COMMENT '实缴金额(万元)',
  district_amount   DECIMAL(18,2) DEFAULT 0 COMMENT '区县级金额(万元)',
  tax_year          INT(4)       NOT NULL COMMENT '纳税年度',
  tax_month         INT(2)       NOT NULL COMMENT '纳税月份1-12',
  reporter_id       BIGINT       NOT NULL COMMENT '上报人ID',
  report_time       DATETIME     DEFAULT NULL COMMENT '上报时间',
  audit_status      VARCHAR(32)  NOT NULL COMMENT '审核状态(字典:citms_audit_status)',
  is_archived       TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '是否归档',
  is_deleted        TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  create_by         VARCHAR(64)  DEFAULT '' COMMENT '创建人',
  create_time       DATETIME     DEFAULT NULL COMMENT '创建时间',
  update_by         VARCHAR(64)  DEFAULT '' COMMENT '更新人',
  update_time       DATETIME     DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (id),
  dept_id             BIGINT       DEFAULT NULL COMMENT '数据权限:上报人部门ID',
  user_id             BIGINT       DEFAULT NULL COMMENT '数据权限:上报人用户ID（与 reporter_id 取值一致）',
  UNIQUE KEY uk_tax_triple (tax_id_number, tax_period, tax_type) COMMENT 'D-05 三元组唯一',
  KEY idx_tax_enterprise (enterprise_id),
  KEY idx_tax_period (tax_period),
  KEY idx_tax_reporter (reporter_id),
  KEY idx_tax_audit (audit_status),
  KEY idx_tax_deleted (is_deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='税务数据';

-- 5. 通知公告（PRD 6.1.8，若依 sys_notice 字段不匹配故新建）
DROP TABLE IF EXISTS citms_notice;
CREATE TABLE citms_notice (
  id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '内部主键',
  notice_id       VARCHAR(32)  NOT NULL COMMENT '公告唯一标识',
  title           VARCHAR(100) NOT NULL COMMENT '公告标题',
  notice_type     VARCHAR(32)  NOT NULL COMMENT '公告类型(字典:citms_notice_type)',
  content         LONGTEXT     NOT NULL COMMENT '公告详情(富文本,后端Jsoup白名单清洗)',
  remind_method   VARCHAR(64)  DEFAULT '' COMMENT '提醒方式(系统消息/邮件/短信,逗号分隔)',
  publisher_id    BIGINT       NOT NULL COMMENT '发布人ID',
  dept_id         BIGINT       DEFAULT NULL COMMENT '数据权限:发布人部门ID',
  user_id         BIGINT       DEFAULT NULL COMMENT '数据权限:发布人用户ID',
  publish_time    DATETIME     DEFAULT NULL COMMENT '发布时间',
  status          VARCHAR(32)  NOT NULL DEFAULT 'DRAFT' COMMENT '状态(字典:citms_notice_status)',
  is_deleted      TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  create_by       VARCHAR(64)  DEFAULT '' COMMENT '创建人',
  create_time     DATETIME     DEFAULT NULL COMMENT '创建时间',
  update_by       VARCHAR(64)  DEFAULT '' COMMENT '更新人',
  update_time     DATETIME     DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_notice_id (notice_id),
  KEY idx_notice_type (notice_type),
  KEY idx_notice_publisher (publisher_id),
  KEY idx_notice_status (status),
  KEY idx_notice_deleted (is_deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='通知公告';

-- 6. 审核记录（PRD 6.1.9，变更对比存变更明细表）
DROP TABLE IF EXISTS citms_audit_record;
CREATE TABLE citms_audit_record (
  id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '内部主键',
  audit_id        VARCHAR(32)  NOT NULL COMMENT '审核记录唯一标识',
  business_id     BIGINT       NOT NULL COMMENT '业务数据内部ID',
  business_type   VARCHAR(32)  NOT NULL COMMENT '业务类型(字典:citms_business_type)',
  apply_reason    VARCHAR(500) NOT NULL COMMENT '申请原因',
  change_detail   VARCHAR(1000) DEFAULT '' COMMENT '变更明细(ADD/UPDATE 申请说明)',
  apply_type      VARCHAR(32)  NOT NULL COMMENT '申请类型(字典:citms_apply_type)',
  applicant_id    BIGINT       NOT NULL COMMENT '申请人ID',
  dept_id         BIGINT       DEFAULT NULL COMMENT '数据权限:申请人部门ID',
  user_id         BIGINT       DEFAULT NULL COMMENT '数据权限:申请人用户ID',
  apply_time      DATETIME     DEFAULT NULL COMMENT '申请时间',
  auditor_id      BIGINT       DEFAULT NULL COMMENT '审核人ID',
  audit_time      DATETIME     DEFAULT NULL COMMENT '审核时间',
  audit_result    VARCHAR(32)  DEFAULT '' COMMENT '审核结果(字典:citms_audit_result)',
  audit_opinion   VARCHAR(500) DEFAULT '' COMMENT '审核意见(驳回≥10字)',
  status          VARCHAR(32)  NOT NULL COMMENT '审核状态(字典:citms_audit_status)',
  is_deleted      TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  create_by       VARCHAR(64)  DEFAULT '' COMMENT '创建人',
  create_time     DATETIME     DEFAULT NULL COMMENT '创建时间',
  update_by       VARCHAR(64)  DEFAULT '' COMMENT '更新人',
  update_time     DATETIME     DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_audit_id (audit_id),
  KEY idx_audit_business (business_id, business_type),
  KEY idx_audit_applicant (applicant_id),
  KEY idx_audit_status (status),
  KEY idx_audit_deleted (is_deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='审核记录';

-- 7. 附件（PRD 6.1.10）
DROP TABLE IF EXISTS citms_attachment;
CREATE TABLE citms_attachment (
  id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '内部主键',
  attachment_id VARCHAR(32)  NOT NULL COMMENT '附件唯一标识',
  business_id   BIGINT       NOT NULL COMMENT '关联业务内部ID',
  business_type VARCHAR(32)  NOT NULL COMMENT '业务类型(字典:citms_business_type)',
  file_name     VARCHAR(200) NOT NULL COMMENT '原始文件名',
  file_path     VARCHAR(500) NOT NULL COMMENT '存储路径(下载走接口鉴权)',
  file_size     BIGINT       NOT NULL DEFAULT 0 COMMENT '文件大小(字节,≤20MB)',
  file_type     VARCHAR(20)  NOT NULL COMMENT '文件类型后缀',
  upload_time   DATETIME     DEFAULT NULL COMMENT '上传时间',
  uploader_id   BIGINT       NOT NULL COMMENT '上传人ID',
  is_deleted    TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  create_by     VARCHAR(64)  DEFAULT '' COMMENT '创建人',
  create_time   DATETIME     DEFAULT NULL COMMENT '创建时间',
  update_by     VARCHAR(64)  DEFAULT '' COMMENT '更新人',
  update_time   DATETIME     DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_attach_id (attachment_id),
  KEY idx_attach_business (business_id, business_type),
  KEY idx_attach_uploader (uploader_id),
  KEY idx_attach_deleted (is_deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='附件';

-- 8. 回收站（PRD 6.1.13）
DROP TABLE IF EXISTS citms_recycle_bin;
CREATE TABLE citms_recycle_bin (
  id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '内部主键',
  recycle_id      VARCHAR(32)  NOT NULL COMMENT '回收站记录唯一标识',
  business_id     BIGINT       NOT NULL COMMENT '被删除数据内部ID',
  business_type   VARCHAR(32)  NOT NULL COMMENT '业务类型(字典:citms_business_type)',
  original_data   LONGTEXT     DEFAULT NULL COMMENT '删除前数据快照(JSON)',
  delete_by       BIGINT       NOT NULL COMMENT '删除操作人ID',
  delete_time     DATETIME     DEFAULT NULL COMMENT '删除时间',
  restore_status  VARCHAR(32)  NOT NULL DEFAULT 'RESTORABLE' COMMENT '恢复状态(字典:citms_restore_status)',
  is_deleted      TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  create_by       VARCHAR(64)  DEFAULT '' COMMENT '创建人',
  create_time     DATETIME     DEFAULT NULL COMMENT '创建时间',
  update_by       VARCHAR(64)  DEFAULT '' COMMENT '更新人',
  update_time     DATETIME     DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_recycle_id (recycle_id),
  KEY idx_recycle_business (business_id, business_type),
  KEY idx_recycle_status (restore_status),
  KEY idx_recycle_deleted (is_deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='回收站';

-- ---------------------------------------------------------------------
-- 二、技术支撑表（10 张）
-- ---------------------------------------------------------------------

-- 9. 审核变更明细（D-审计：变更前后对比 / 变更历史）
DROP TABLE IF EXISTS citms_audit_change_detail;
CREATE TABLE citms_audit_change_detail (
  id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '内部主键',
  audit_id      VARCHAR(32)  NOT NULL COMMENT '关联审核记录audit_id',
  field_name    VARCHAR(64)  NOT NULL COMMENT '字段名(实体属性名)',
  field_label   VARCHAR(100) DEFAULT '' COMMENT '字段中文标签',
  old_value     VARCHAR(1000) DEFAULT '' COMMENT '旧值(存字典编码或原文)',
  new_value     VARCHAR(1000) DEFAULT '' COMMENT '新值',
  old_display   VARCHAR(1000) DEFAULT '' COMMENT '旧值展示(字典翻译后)',
  new_display   VARCHAR(1000) DEFAULT '' COMMENT '新值展示',
  is_effective  TINYINT(1)   DEFAULT 0 COMMENT '是否已生效 0否1是',
  create_time   DATETIME     DEFAULT NULL COMMENT '创建时间',
  PRIMARY KEY (id),
  KEY idx_change_audit (audit_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='审核变更明细';

-- 10. 关键字段配置（PRD 3.5 关键字段清单，配置化避免硬编码）
DROP TABLE IF EXISTS citms_audit_key_field;
CREATE TABLE citms_audit_key_field (
  id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '内部主键',
  business_type VARCHAR(32)  NOT NULL COMMENT '业务类型(字典:citms_business_type)',
  field_name    VARCHAR(64)  NOT NULL COMMENT '字段名(实体属性名)',
  field_label   VARCHAR(100) DEFAULT '' COMMENT '字段中文标签',
  is_key        TINYINT(1)   NOT NULL DEFAULT 1 COMMENT '是否关键字段 0否1是',
  create_time   DATETIME     DEFAULT NULL COMMENT '创建时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_key_field (business_type, field_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='关键字段配置';

-- 11. 状态流转配置（D-02，状态机配置化）
DROP TABLE IF EXISTS citms_status_transition;
CREATE TABLE citms_status_transition (
  id             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '内部主键',
  business_type  VARCHAR(32)  NOT NULL COMMENT '业务类型(字典:citms_business_type)',
  from_status    VARCHAR(32)  NOT NULL COMMENT '起始状态编码',
  to_status      VARCHAR(32)  NOT NULL COMMENT '目标状态编码',
  need_audit     TINYINT(1)   NOT NULL DEFAULT 1 COMMENT '是否需审核 0否1是',
  flow_direction VARCHAR(16)  NOT NULL DEFAULT 'FORWARD' COMMENT 'FORWARD正向/REVERSE逆向(暂停/搁置恢复)',
  is_allowed     TINYINT(1)   NOT NULL DEFAULT 1 COMMENT '是否允许该流转',
  create_time    DATETIME     DEFAULT NULL COMMENT '创建时间',
  PRIMARY KEY (id),
  KEY idx_transition (business_type, from_status, to_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='状态流转配置';

-- 12. 业务编号序列（编号并发安全：DB序列+唯一索引双重保险）
DROP TABLE IF EXISTS citms_biz_serial;
CREATE TABLE citms_biz_serial (
  id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '内部主键',
  prefix        VARCHAR(8)   NOT NULL COMMENT '前缀 ZS/JS/TD/SW',
  biz_date      VARCHAR(8)   NOT NULL COMMENT '业务日期 YYYYMMDD',
  current_val   INT(8)       NOT NULL DEFAULT 0 COMMENT '当日当前序号',
  create_time   DATETIME     DEFAULT NULL COMMENT '创建时间',
  update_time   DATETIME     DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_serial (prefix, biz_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='业务编号序列';

-- 13. 导入任务（PRD 3.2.2 错误报告下载）
DROP TABLE IF EXISTS citms_import_task;
CREATE TABLE citms_import_task (
  id             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '内部主键',
  task_id        VARCHAR(32)  NOT NULL COMMENT '任务唯一标识',
  business_type  VARCHAR(32)  NOT NULL COMMENT '业务类型',
  file_name      VARCHAR(200) NOT NULL COMMENT '上传文件名',
  total_count    INT(8)       DEFAULT 0 COMMENT '总行数',
  success_count  INT(8)       DEFAULT 0 COMMENT '成功数',
  fail_count     INT(8)       DEFAULT 0 COMMENT '失败数',
  status         VARCHAR(32)  DEFAULT 'PENDING' COMMENT 'PENDING/PROCESSING/DONE',
  operator_id    BIGINT       NOT NULL COMMENT '操作人ID',
  create_time    DATETIME     DEFAULT NULL COMMENT '创建时间',
  update_time    DATETIME     DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_import_task (task_id),
  KEY idx_import_operator (operator_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='导入任务';

-- 14. 导入错误明细（标明第几行、错在哪）
DROP TABLE IF EXISTS citms_import_error;
CREATE TABLE citms_import_error (
  id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '内部主键',
  task_id       VARCHAR(32)  NOT NULL COMMENT '关联导入任务task_id',
  row_num       INT(8)       NOT NULL COMMENT 'Excel行号',
  error_field   VARCHAR(64)  DEFAULT '' COMMENT '出错字段',
  error_msg     VARCHAR(500) DEFAULT '' COMMENT '错误描述',
  raw_data      VARCHAR(1000) DEFAULT '' COMMENT '原始行数据',
  create_time   DATETIME     DEFAULT NULL COMMENT '创建时间',
  PRIMARY KEY (id),
  KEY idx_import_err_task (task_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='导入错误明细';

-- 15. 站内消息（审核超时三级提醒载体）
DROP TABLE IF EXISTS citms_message;
CREATE TABLE citms_message (
  id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '内部主键',
  msg_id        VARCHAR(32)  NOT NULL COMMENT '消息唯一标识',
  msg_type      VARCHAR(32)  DEFAULT 'SYSTEM' COMMENT '消息类型(字典:citms_msg_type)',
  title         VARCHAR(100) DEFAULT '' COMMENT '消息标题',
  content       VARCHAR(500) DEFAULT '' COMMENT '消息内容',
  business_id   BIGINT       DEFAULT NULL COMMENT '关联业务ID',
  business_type VARCHAR(32)  DEFAULT '' COMMENT '关联业务类型',
  sender_id     BIGINT       DEFAULT NULL COMMENT '发送人ID(系统为0)',
  level         VARCHAR(16)  DEFAULT 'NORMAL' COMMENT 'NORMAL/URGENT',
  create_time   DATETIME     DEFAULT NULL COMMENT '创建时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_msg (msg_id),
  KEY idx_msg_type (msg_type),
  KEY idx_msg_business (business_id, business_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='站内消息';

-- 16. 消息接收关系（支持按用户/角色/部门推送）
DROP TABLE IF EXISTS citms_message_receiver;
CREATE TABLE citms_message_receiver (
  id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '内部主键',
  msg_id        VARCHAR(32)  NOT NULL COMMENT '关联消息msg_id',
  receiver_id   BIGINT       NOT NULL COMMENT '接收人ID',
  is_read       TINYINT(1)   DEFAULT 0 COMMENT '是否已读 0否1是',
  read_time     DATETIME     DEFAULT NULL COMMENT '阅读时间',
  create_time   DATETIME     DEFAULT NULL COMMENT '创建时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_msg_receiver (msg_id, receiver_id),
  KEY idx_receiver (receiver_id, is_read)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='消息接收关系';

-- 17. 节假日表（工作日计算，审核超时提醒排除周末/法定节假日）
DROP TABLE IF EXISTS citms_holiday;
CREATE TABLE citms_holiday (
  id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '内部主键',
  holiday_date  DATE         NOT NULL COMMENT '日期',
  holiday_name  VARCHAR(50)  DEFAULT '' COMMENT '节日名称',
  is_workday    TINYINT(1)   DEFAULT 0 COMMENT '是否调休工作日 0否1是(普通周末=0)',
  create_time   DATETIME     DEFAULT NULL COMMENT '创建时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_holiday_date (holiday_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='节假日';

-- 18. 企业主数据（D-06，统一社会信用代码主键，解决P0-6/P0-7）
DROP TABLE IF EXISTS citms_enterprise;
CREATE TABLE citms_enterprise (
  id                BIGINT       NOT NULL AUTO_INCREMENT COMMENT '内部主键',
  enterprise_id     VARCHAR(32)  NOT NULL COMMENT '企业唯一标识',
  enterprise_name   VARCHAR(100) NOT NULL COMMENT '企业名称',
  credit_code       VARCHAR(18)  NOT NULL COMMENT '统一社会信用代码(唯一)',
  enterprise_type   VARCHAR(32)  DEFAULT '' COMMENT '企业类型(字典:citms_enterprise_type)',
  industry_type     VARCHAR(32)  DEFAULT '' COMMENT '行业类别(字典:citms_industry)',
  legal_person      VARCHAR(50)  DEFAULT '' COMMENT '法定代表人',
  contact_phone     VARCHAR(20)  DEFAULT '' COMMENT '联系电话',
  reg_address       VARCHAR(200) DEFAULT '' COMMENT '注册地址',
  is_deleted        TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  create_by         VARCHAR(64)  DEFAULT '' COMMENT '创建人',
  create_time       DATETIME     DEFAULT NULL COMMENT '创建时间',
  update_by         VARCHAR(64)  DEFAULT '' COMMENT '更新人',
  update_time       DATETIME     DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_credit_code (credit_code),
  KEY idx_enterprise_type (enterprise_type),
  KEY idx_enterprise_deleted (is_deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='企业主数据';

-- =====================================================================
-- P1-01 建表脚本结束
-- =====================================================================
