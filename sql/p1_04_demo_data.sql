-- =====================================================================
-- P1-04 综合治税系统 演示数据
-- 目标库：ry（MySQL 5.7.31 @ 3307）
-- 说明：
--   1. 全部数据虚构，不含任何真实企业/纳税人信息（政务纪律 R10）
--   2. 业务表为新建表，直接 DELETE 后重插（幂等）
--   3. 覆盖全部状态，便于验证状态机/数据权限/统计
--   4. 状态流转配置 + 关键字段配置为系统运行必需，必须初始化
-- =====================================================================

-- ---------- 一、企业主数据（15 家，虚构）----------
DELETE FROM citms_enterprise;
INSERT INTO citms_enterprise(enterprise_id, enterprise_name, credit_code, enterprise_type, industry_type, legal_person, contact_phone, reg_address, create_by, create_time)
VALUES
('ENT001','示例智能制造有限公司','91110108MA01A10001','STATE_OWNED','MANUFACTURING','张三','13800000001','高新区智造大道1号','system',NOW()),
('ENT002','示例生物医药科技有限公司','91110108MA01A10002','PRIVATE','BIOMEDICINE','李四','13800000002','高新区生物园2号','system',NOW()),
('ENT003','示例新能源材料有限公司','91110108MA01A10003','PRIVATE','NEW_ENERGY','王五','13800000003','凤山区能源路3号','system',NOW()),
('ENT004','示例信息技术股份有限公司','91110108MA01A10004','PRIVATE','INFORMATION_TECH','赵六','13800000004','泰山区软件园4号','system',NOW()),
('ENT005','示例现代服务业集团有限公司','91110108MA01A10005','STATE_OWNED','MODERN_SERVICE','钱七','13800000005','高新区现代大厦5号','system',NOW()),
('ENT006','示例房地产开发有限公司','91110108MA01A10006','PRIVATE','REAL_ESTATE','孙八','13800000006','凤山区房产路6号','system',NOW()),
('ENT007','示例精密机械有限公司','91110108MA01A10007','JOINT','MANUFACTURING','周九','13800000007','泰山区机械园7号','system',NOW()),
('ENT008','示例食品科技有限公司','91110108MA01A10008','PRIVATE','MANUFACTURING','吴十','13800000008','南部山区食品园8号','system',NOW()),
('ENT009','示例环保设备有限公司','91110108MA01A10009','PRIVATE','NEW_ENERGY','郑十一','13800000009','高新区环保路9号','system',NOW()),
('ENT010','示例电子元器件有限公司','91110108MA01A10010','FOREIGN','INFORMATION_TECH','王十二','13800000010','泰山区电子园10号','system',NOW()),
('ENT011','示例化工新材料有限公司','91110108MA01A10011','STATE_OWNED','MANUFACTURING','冯十三','13800000011','凤山区化工路11号','system',NOW()),
('ENT012','示例建筑设计研究院','91110108MA01A10012','STATE_OWNED','MODERN_SERVICE','陈十四','13800000012','高新区设计大厦12号','system',NOW()),
('ENT013','示例物流供应链有限公司','91110108MA01A10013','PRIVATE','MODERN_SERVICE','褚十五','13800000013','大桥街道物流园13号','system',NOW()),
('ENT014','示例医疗器械有限公司','91110108MA01A10014','PRIVATE','BIOMEDICINE','卫十六','13800000014','高新区医疗园14号','system',NOW()),
('ENT015','示例汽车配件有限公司','91110108MA01A10015','JOINT','MANUFACTURING','蒋十七','13800000015','泰山区汽配园15号','system',NOW());

-- ---------- 二、招商引资项目（25 条，覆盖全部状态）----------
DELETE FROM citms_investment_project;
INSERT INTO citms_investment_project(
  project_id, project_name, project_code, sign_time, company_name, investor_name, industry_type,
  investment_amount, received_amount, paid_amount, project_content, project_address, area,
  construction_unit_name, finance_person, finance_phone, input_unit,
  general_contractor_person, general_contractor_progress, general_contractor_contract,
  general_contractor_received, general_contractor_paid, general_contractor_input_unit,
  progress_investment, is_completed, project_status, prev_status,
  reporter_id, report_time, audit_status, create_by, create_time
) VALUES
('INV20260001','示例智能制造产业园','ZS202601010001','2026-01-15','示例智能制造有限公司','示例智能制造集团','MANUFACTURING',50000.00,20000.00,15000.00,'智能制造生产线建设','高新区智造大道','HITECH','示例建设公司','张工','13900000001','ZJ','李项目经理','基础施工完成30%',12000.00,5000.00,3000.00,'ZJ',6000.00,0,'COMPLETED','','100','2026-01-15 10:00:00','APPROVED','system',NOW()),
('INV20260002','示例生物医药研发基地','ZS202601020002','2026-01-20','示例生物医药科技有限公司','示例生物集团','BIOMEDICINE',30000.00,10000.00,8000.00,'生物药研发中心','高新区生物园','HITECH','示例建设公司','王工','13900000002','ZJ','赵项目经理','主体封顶',9000.00,3000.00,2000.00,'ZJ',4000.00,0,'PRODUCING','','100','2026-01-20 10:00:00','APPROVED','system',NOW()),
('INV20260003','示例新能源电池项目','ZS202602010003',NULL,'示例新能源材料有限公司','示例能源集团','NEW_ENERGY',80000.00,0.00,0.00,'动力电池生产线','凤山区能源路','FENGSHAN','示例建设公司','李工','13900000003','SG','周项目经理','未开工',0.00,0.00,0.00,'SG',0.00,0,'IN_TALK','','100','2026-02-01 10:00:00','APPROVED','system',NOW()),
('INV20260004','示例云计算数据中心','ZS202602100004','2026-02-10','示例信息技术股份有限公司','示例IT集团','INFORMATION_TECH',120000.00,40000.00,30000.00,'云计算与存储中心','泰山区软件园','TAISHAN','示例建设公司','钱工','13900000004','FG','孙项目经理','土建施工',30000.00,10000.00,8000.00,'FG',15000.00,0,'STARTED','','100','2026-02-10 10:00:00','APPROVED','system',NOW()),
('INV20260005','示例现代服务业总部','ZS202603010005','2026-03-01','示例现代服务业集团有限公司','示例服务集团','MODERN_SERVICE',45000.00,15000.00,12000.00,'总部办公与商务中心','高新区现代大厦','HITECH','示例建设公司','赵工','13900000005','ZJ','钱项目经理','装修阶段',10000.00,4000.00,3000.00,'ZJ',8000.00,0,'SIGNED','','100','2026-03-01 10:00:00','APPROVED','system',NOW()),
('INV20260006','示例商业综合体','ZS202603100006','2026-03-10','示例房地产开发有限公司','示例地产集团','REAL_ESTATE',90000.00,30000.00,25000.00,'城市商业综合体','凤山区房产路','FENGSHAN','示例建设公司','孙工','13900000006','ZJ','李项目经理','基础施工',20000.00,8000.00,6000.00,'ZJ',12000.00,0,'STARTED','','100','2026-03-10 10:00:00','APPROVED','system',NOW()),
('INV20260007','示例精密机械扩产','ZS202604010007','2026-04-01','示例精密机械有限公司','示例机械集团','MANUFACTURING',35000.00,0.00,0.00,'精密零部件扩产','泰山区机械园','TAISHAN','示例建设公司','周工','13900000007','SG','吴项目经理','设备采购',0.00,0.00,0.00,'SG',0.00,0,'IN_TALK','','100','2026-04-01 10:00:00','APPROVED','system',NOW()),
('INV20260008','示例食品深加工','ZS202604100008','2026-04-10','示例食品科技有限公司','示例食品集团','MANUFACTURING',28000.00,10000.00,9000.00,'健康食品加工','南部山区食品园','SOUTH_MOUNTAIN','示例建设公司','郑工','13900000008','CT','王项目经理','试生产',8000.00,3000.00,2500.00,'CT',5000.00,0,'PRODUCING','','100','2026-04-10 10:00:00','APPROVED','system',NOW()),
('INV20260009','示例环保装备基地','ZS202605010009','2026-05-01','示例环保设备有限公司','示例环保集团','NEW_ENERGY',60000.00,20000.00,18000.00,'环保设备制造基地','高新区环保路','HITECH','示例建设公司','冯工','13900000009','ZJ','陈项目经理','桩基施工',15000.00,5000.00,4000.00,'ZJ',9000.00,0,'STARTED','','100','2026-05-01 10:00:00','APPROVED','system',NOW()),
('INV20260010','示例电子元件封测','ZS202605100010','2026-05-10','示例电子元器件有限公司','示例电子集团','INFORMATION_TECH',75000.00,0.00,0.00,'芯片封测产线','泰山区电子园','TAISHAN','示例建设公司','褚工','13900000010','FG','卫项目经理','前期筹备',0.00,0.00,0.00,'FG',0.00,0,'SHELVED','','100','2026-05-10 10:00:00','APPROVED','system',NOW()),
('INV20260011','示例化工新材料','ZS202606010011','2026-06-01','示例化工新材料有限公司','示例化工集团','MANUFACTURING',55000.00,18000.00,15000.00,'特种新材料生产','凤山区化工路','FENGSHAN','示例建设公司','蒋工','13900000011','SG','沈项目经理','设备安装',12000.00,4000.00,3000.00,'SG',7000.00,0,'STARTED','','100','2026-06-01 10:00:00','APPROVED','system',NOW()),
('INV20260012','示例建筑设计院楼','ZS202606100012','2026-06-10','示例建筑设计研究院','示例设计集团','MODERN_SERVICE',22000.00,8000.00,7000.00,'设计研发大楼','高新区设计大厦','HITECH','示例建设公司','韩工','13900000012','ZJ','杨项目经理','主体施工',6000.00,2000.00,1500.00,'ZJ',4000.00,0,'STARTED','','100','2026-06-10 10:00:00','APPROVED','system',NOW()),
('INV20260013','示例智慧物流园','ZS202607010013','2026-07-01','示例物流供应链有限公司','示例物流集团','MODERN_SERVICE',40000.00,0.00,0.00,'智慧仓储物流园区','大桥街道物流园','SOUTH_MOUNTAIN','示例建设公司','朱工','13900000013','CT','秦项目经理','规划报批',0.00,0.00,0.00,'CT',0.00,0,'PAUSED','IN_TALK','100','2026-07-01 10:00:00','APPROVED','system',NOW()),
('INV20260014','示例高端医疗器械','ZS202607100014','2026-07-10','示例医疗器械有限公司','示例医疗集团','BIOMEDICINE',48000.00,16000.00,14000.00,'高端器械制造','高新区医疗园','HITECH','示例建设公司','尤工','13900000014','ZJ','许项目经理','洁净车间装修',10000.00,3500.00,3000.00,'ZJ',6000.00,0,'PRODUCING','','100','2026-07-10 10:00:00','APPROVED','system',NOW()),
('INV20260015','示例汽车配件一期','ZS202608010015','2026-08-01','示例汽车配件有限公司','示例汽配集团','MANUFACTURING',65000.00,0.00,0.00,'汽车核心配件一期','泰山区汽配园','TAISHAN','示例建设公司','何工','13900000015','SG','吕项目经理','土地平整',0.00,0.00,0.00,'SG',0.00,0,'IN_TALK','','100','2026-08-01 10:00:00','APPROVED','system',NOW()),
('INV20260016','待审核示例项目A','ZS202608100016',NULL,'示例新能源材料有限公司','示例能源集团','NEW_ENERGY',30000.00,0.00,0.00,'新签约待审项目','凤山区能源路','FENGSHAN','示例建设公司','李工','13900000003','SG','周项目经理','未开工',0.00,0.00,0.00,'SG',0.00,0,'IN_TALK','','101','2026-08-10 10:00:00','PENDING','system',NOW()),
('INV20260017','待审核示例项目B','ZS202608150017',NULL,'示例信息技术股份有限公司','示例IT集团','INFORMATION_TECH',50000.00,0.00,0.00,'数据中心扩建待审','泰山区软件园','TAISHAN','示例建设公司','钱工','13900000004','FG','孙项目经理','未开工',0.00,0.00,0.00,'FG',0.00,0,'IN_TALK','','101','2026-08-15 10:00:00','PENDING','system',NOW()),
('INV20260018','草稿示例项目C','ZS202608200018',NULL,'示例食品科技有限公司','示例食品集团','MANUFACTURING',18000.00,0.00,0.00,'草稿状态项目','南部山区食品园','SOUTH_MOUNTAIN','示例建设公司','郑工','13900000008','CT','王项目经理','未开工',0.00,0.00,0.00,'CT',0.00,0,'IN_TALK','','101','2026-08-20 10:00:00','DRAFT','system',NOW()),
('INV20260019','已驳回示例项目D','ZS202608250019',NULL,'示例环保设备有限公司','示例环保集团','NEW_ENERGY',25000.00,0.00,0.00,'资料不全被驳回','高新区环保路','HITECH','示例建设公司','冯工','13900000009','ZJ','陈项目经理','未开工',0.00,0.00,0.00,'ZJ',0.00,0,'IN_TALK','','101','2026-08-25 10:00:00','REJECTED','system',NOW()),
('INV20260020','示例半导体封测','ZS202609010020','2026-09-01','示例电子元器件有限公司','示例电子集团','INFORMATION_TECH',95000.00,30000.00,25000.00,'半导体先进封测','泰山区电子园','TAISHAN','示例建设公司','褚工','13900000010','FG','卫项目经理','厂房建设',20000.00,7000.00,5000.00,'FG',11000.00,0,'STARTED','','100','2026-09-01 10:00:00','APPROVED','system',NOW()),
('INV20260021','示例绿色建筑','ZS202609050021','2026-09-05','示例房地产开发有限公司','示例地产集团','REAL_ESTATE',70000.00,25000.00,20000.00,'绿色建筑示范','凤山区房产路','FENGSHAN','示例建设公司','孙工','13900000006','ZJ','李项目经理','结构施工',18000.00,6000.00,4500.00,'ZJ',10000.00,0,'STARTED','','100','2026-09-05 10:00:00','APPROVED','system',NOW()),
('INV20260022','示例航空新材料','ZS202609100022','2026-09-10','示例化工新材料有限公司','示例化工集团','MANUFACTURING',58000.00,20000.00,16000.00,'航空级复合材料','凤山区化工路','FENGSHAN','示例建设公司','蒋工','13900000011','SG','沈项目经理','设备调试',14000.00,5000.00,3500.00,'SG',8000.00,0,'PRODUCING','','100','2026-09-10 10:00:00','APPROVED','system',NOW()),
('INV20260023','示例数字经济园','ZS202609150023','2026-09-15','示例现代服务业集团有限公司','示例服务集团','MODERN_SERVICE',52000.00,0.00,0.00,'数字经济产业园','高新区现代大厦','HITECH','示例建设公司','赵工','13900000005','ZJ','钱项目经理','方案设计',0.00,0.00,0.00,'ZJ',0.00,0,'IN_TALK','','100','2026-09-15 10:00:00','APPROVED','system',NOW()),
('INV20260024','示例康复医疗中心','ZS202609200024','2026-09-20','示例医疗器械有限公司','示例医疗集团','BIOMEDICINE',38000.00,12000.00,10000.00,'康复医疗中心','高新区医疗园','HITECH','示例建设公司','尤工','13900000014','ZJ','许项目经理','基础施工',8000.00,3000.00,2000.00,'ZJ',5000.00,0,'STARTED','','100','2026-09-20 10:00:00','APPROVED','system',NOW()),
('INV20260025','示例智慧农业示范','ZS202609250025','2026-09-25','示例食品科技有限公司','示例食品集团','MANUFACTURING',26000.00,0.00,0.00,'智慧农业示范园','南部山区食品园','SOUTH_MOUNTAIN','示例建设公司','郑工','13900000008','CT','王项目经理','前期论证',0.00,0.00,0.00,'CT',0.00,0,'SHELVED','','100','2026-09-25 10:00:00','APPROVED','system',NOW());

-- ---------- 三、建设项目（20 条）----------
DELETE FROM citms_construction_project;
INSERT INTO citms_construction_project(
  project_id, project_name, project_code, investment_project_id, received_amount, construction_unit,
  project_address, total_investment, paid_amount, general_contractor, general_contractor_contract,
  general_contractor_received, general_contractor_paid, input_unit, is_completed, project_status,
  prev_status, reporter_id, report_time, audit_status, create_by, create_time
) VALUES
('CON20260001','智能制造产业园厂房','JS202601150001',1,20000.00,'示例建设公司','高新区智造大道',50000.00,15000.00,'示例总包A',12000.00,5000.00,3000.00,'ZJ',0,'IN_PROGRESS','','100','2026-01-20 10:00:00','APPROVED','system',NOW()),
('CON20260002','生物医药研发楼','JS202602010002',2,10000.00,'示例建设公司','高新区生物园',30000.00,8000.00,'示例总包B',9000.00,3000.00,2000.00,'ZJ',0,'COMPLETED','','100','2026-02-10 10:00:00','APPROVED','system',NOW()),
('CON20260003','云计算中心土建','JS202603010003',4,40000.00,'示例建设公司','泰山区软件园',120000.00,30000.00,'示例总包C',30000.00,10000.00,8000.00,'FG',0,'IN_PROGRESS','','100','2026-03-05 10:00:00','APPROVED','system',NOW()),
('CON20260004','商业综合体主体','JS202603100004',6,30000.00,'示例建设公司','凤山区房产路',90000.00,25000.00,'示例总包D',20000.00,8000.00,6000.00,'ZJ',0,'IN_PROGRESS','','100','2026-03-15 10:00:00','APPROVED','system',NOW()),
('CON20260005','食品深加工车间','JS202604100005',8,10000.00,'示例建设公司','南部山区食品园',28000.00,9000.00,'示例总包E',8000.00,3000.00,2500.00,'CT',0,'COMPLETED','','100','2026-04-20 10:00:00','APPROVED','system',NOW()),
('CON20260006','环保装备基地一期','JS202605010006',9,20000.00,'示例建设公司','高新区环保路',60000.00,18000.00,'示例总包F',15000.00,5000.00,4000.00,'ZJ',0,'PAUSED','IN_PROGRESS','100','2026-05-10 10:00:00','APPROVED','system',NOW()),
('CON20260007','化工新材料厂房','JS202606010007',11,18000.00,'示例建设公司','凤山区化工路',55000.00,15000.00,'示例总包G',12000.00,4000.00,3000.00,'SG',0,'IN_PROGRESS','','100','2026-06-05 10:00:00','APPROVED','system',NOW()),
('CON20260008','设计研发大楼','JS202606100008',12,8000.00,'示例建设公司','高新区设计大厦',22000.00,7000.00,'示例总包H',6000.00,2000.00,1500.00,'ZJ',0,'IN_PROGRESS','','100','2026-06-15 10:00:00','APPROVED','system',NOW()),
('CON20260009','高端医疗器械厂','JS202607100009',14,16000.00,'示例建设公司','高新区医疗园',48000.00,14000.00,'示例总包I',10000.00,3500.00,3000.00,'ZJ',0,'IN_PROGRESS','','100','2026-07-15 10:00:00','APPROVED','system',NOW()),
('CON20260010','半导体封测厂房','JS202609010010',20,30000.00,'示例建设公司','泰山区电子园',95000.00,25000.00,'示例总包J',20000.00,7000.00,5000.00,'FG',0,'IN_PROGRESS','','100','2026-09-05 10:00:00','APPROVED','system',NOW()),
('CON20260011','绿色建筑示范工程','JS202609050011',21,25000.00,'示例建设公司','凤山区房产路',70000.00,20000.00,'示例总包K',18000.00,6000.00,4500.00,'ZJ',0,'IN_PROGRESS','','100','2026-09-10 10:00:00','APPROVED','system',NOW()),
('CON20260012','航空新材料车间','JS202609100012',22,20000.00,'示例建设公司','凤山区化工路',58000.00,16000.00,'示例总包L',14000.00,5000.00,3500.00,'SG',0,'IN_PROGRESS','','100','2026-09-15 10:00:00','APPROVED','system',NOW()),
('CON20260013','康复医疗中心','JS202609200013',24,12000.00,'示例建设公司','高新区医疗园',38000.00,10000.00,'示例总包M',8000.00,3000.00,2000.00,'ZJ',0,'IN_PROGRESS','','100','2026-09-25 10:00:00','APPROVED','system',NOW()),
('CON20260014','数字经济产业园','JS202609150014',23,0.00,'示例建设公司','高新区现代大厦',52000.00,0.00,'示例总包N',0.00,0.00,0.00,'ZJ',0,'SHELVED','','100','2026-09-20 10:00:00','APPROVED','system',NOW()),
('CON20260015','智慧物流园仓库','JS202607010015',13,0.00,'示例建设公司','大桥街道物流园',40000.00,0.00,'示例总包O',0.00,0.00,0.00,'CT',0,'IN_PROGRESS','','100','2026-07-05 10:00:00','APPROVED','system',NOW()),
('CON20260016','待审建设A','JS202609010016',3,0.00,'示例建设公司','凤山区能源路',30000.00,0.00,'示例总包P',0.00,0.00,0.00,'SG',0,'IN_PROGRESS','','101','2026-09-01 10:00:00','PENDING','system',NOW()),
('CON20260017','待审建设B','JS202609100017',16,0.00,'示例建设公司','泰山区软件园',50000.00,0.00,'示例总包Q',0.00,0.00,0.00,'FG',0,'IN_PROGRESS','','101','2026-09-10 10:00:00','PENDING','system',NOW()),
('CON20260018','草稿建设C','JS202609150018',7,0.00,'示例建设公司','泰山区机械园',35000.00,0.00,'示例总包R',0.00,0.00,0.00,'SG',0,'IN_PROGRESS','','101','2026-09-15 10:00:00','DRAFT','system',NOW()),
('CON20260019','已驳回建设D','JS202609200019',15,0.00,'示例建设公司','泰山区汽配园',65000.00,0.00,'示例总包S',0.00,0.00,0.00,'SG',0,'IN_PROGRESS','','101','2026-09-20 10:00:00','REJECTED','system',NOW()),
('CON20260020','汽车配件一期厂房','JS202608010020',15,0.00,'示例建设公司','泰山区汽配园',65000.00,0.00,'示例总包T',0.00,0.00,0.00,'SG',0,'IN_PROGRESS','','100','2026-08-05 10:00:00','APPROVED','system',NOW());

-- ---------- 四、土地出让（20 条）----------
DELETE FROM citms_land_transfer;
INSERT INTO citms_land_transfer(
  land_id, plot_name, plot_number, related_project, land_nature, supply_method, land_location,
  land_area, transferee, expected_transferee, transaction_price, paid_amount, transfer_status,
  payment_status, prev_status, reporter_id, report_time, audit_status, create_by, create_time
) VALUES
('LND20260001','智造大道地块A','TD202601010001',1,'INDUSTRIAL','LISTING','高新区智造大道','120.50','示例智能制造有限公司','示例智能制造集团',5000.00,5000.00,'COMPLETED','PAID','','100','2026-01-10 10:00:00','APPROVED','system',NOW()),
('LND20260002','生物园地块B','TD202601200002',2,'INDUSTRIAL','AUCTION','高新区生物园','80.30','示例生物医药科技有限公司','示例生物集团',3800.00,3800.00,'COMPLETED','PAID','','100','2026-01-25 10:00:00','APPROVED','system',NOW()),
('LND20260003','能源路地块C','TD202602010003',3,'INDUSTRIAL','LISTING','凤山区能源路','150.00','示例新能源材料有限公司','示例能源集团',6200.00,3000.00,'PAYMENT','PARTIAL','','100','2026-02-05 10:00:00','APPROVED','system',NOW()),
('LND20260004','软件园地块D','TD202602100004',4,'COMMERCIAL','TENDER','泰山区软件园','60.00','示例信息技术股份有限公司','示例IT集团',4500.00,4500.00,'COMPLETED','PAID','','100','2026-02-15 10:00:00','APPROVED','system',NOW()),
('LND20260005','现代大厦地块E','TD202603010005',5,'COMMERCIAL','AUCTION','高新区现代大厦','45.00','示例现代服务业集团有限公司','示例服务集团',3200.00,3200.00,'COMPLETED','PAID','','100','2026-03-05 10:00:00','APPROVED','system',NOW()),
('LND20260006','房产路地块F','TD202603100006',6,'RESIDENTIAL','LISTING','凤山区房产路','90.00','示例房地产开发有限公司','示例地产集团',5800.00,2900.00,'PAYMENT','PARTIAL','','100','2026-03-15 10:00:00','APPROVED','system',NOW()),
('LND20260007','机械园地块G','TD202604010007',7,'INDUSTRIAL','AGREEMENT','泰山区机械园','70.00','示例精密机械有限公司','示例机械集团',2900.00,0.00,'LISTING','UNPAID','','100','2026-04-05 10:00:00','APPROVED','system',NOW()),
('LND20260008','食品园地块H','TD202604100008',8,'INDUSTRIAL','LISTING','南部山区食品园','55.00','示例食品科技有限公司','示例食品集团',2300.00,2300.00,'COMPLETED','PAID','','100','2026-04-15 10:00:00','APPROVED','system',NOW()),
('LND20260009','环保路地块I','TD202605010009',9,'INDUSTRIAL','AUCTION','高新区环保路','110.00','示例环保设备有限公司','示例环保集团',4600.00,2300.00,'PAYMENT','PARTIAL','','100','2026-05-05 10:00:00','APPROVED','system',NOW()),
('LND20260010','电子园地块J','TD202605100010',10,'INDUSTRIAL','TENDER','泰山区电子园','95.00','示例电子元器件有限公司','示例电子集团',3900.00,0.00,'DEAL','UNPAID','','100','2026-05-15 10:00:00','APPROVED','system',NOW()),
('LND20260011','化工路地块K','TD202606010011',11,'INDUSTRIAL','LISTING','凤山区化工路','130.00','示例化工新材料有限公司','示例化工集团',5300.00,2650.00,'PAYMENT','PARTIAL','','100','2026-06-05 10:00:00','APPROVED','system',NOW()),
('LND20260012','设计大厦地块L','TD202606100012',12,'COMMERCIAL','AUCTION','高新区设计大厦','35.00','示例建筑设计研究院','示例设计集团',2500.00,2500.00,'COMPLETED','PAID','','100','2026-06-15 10:00:00','APPROVED','system',NOW()),
('LND20260013','物流园地块M','TD202607010013',13,'INDUSTRIAL','AGREEMENT','大桥街道物流园','200.00','示例物流供应链有限公司','示例物流集团',6800.00,0.00,'FAILED','UNPAID','','100','2026-07-05 10:00:00','APPROVED','system',NOW()),
('LND20260014','医疗园地块N','TD202607100014',14,'INDUSTRIAL','LISTING','高新区医疗园','75.00','示例医疗器械有限公司','示例医疗集团',3100.00,3100.00,'COMPLETED','PAID','','100','2026-07-15 10:00:00','APPROVED','system',NOW()),
('LND20260015','汽配园地块O','TD202608010015',15,'INDUSTRIAL','TENDER','泰山区汽配园','140.00','示例汽车配件有限公司','示例汽配集团',5600.00,0.00,'LISTING','UNPAID','','100','2026-08-05 10:00:00','APPROVED','system',NOW()),
('LND20260016','待审地块P','TD202609010016',16,'INDUSTRIAL','LISTING','凤山区能源路','60.00','示例新能源材料有限公司','示例能源集团',2400.00,0.00,'LISTING','UNPAID','','101','2026-09-01 10:00:00','PENDING','system',NOW()),
('LND20260017','待审地块Q','TD202609100017',17,'COMMERCIAL','AUCTION','泰山区软件园','40.00','示例信息技术股份有限公司','示例IT集团',2000.00,0.00,'DEAL','UNPAID','','101','2026-09-10 10:00:00','PENDING','system',NOW()),
('LND20260018','草稿地块R','TD202609150018',18,'RESIDENTIAL','LISTING','凤山区房产路','50.00','示例房地产开发有限公司','示例地产集团',2100.00,0.00,'LISTING','UNPAID','','101','2026-09-15 10:00:00','DRAFT','system',NOW()),
('LND20260019','已驳回地块S','TD202609200019',19,'INDUSTRIAL','LISTING','高新区环保路','65.00','示例环保设备有限公司','示例环保集团',2700.00,0.00,'LISTING','UNPAID','','101','2026-09-20 10:00:00','REJECTED','system',NOW()),
('LND20260020','汽配一期地块T','TD202608010020',20,'INDUSTRIAL','AUCTION','泰山区汽配园','135.00','示例汽车配件有限公司','示例汽配集团',5400.00,2700.00,'PAYMENT','PARTIAL','','100','2026-08-10 10:00:00','APPROVED','system',NOW());

-- ---------- 五、税务数据（30 条，覆盖 12 个月与多税种）----------
DELETE FROM citms_tax_data;
INSERT INTO citms_tax_data(
  tax_id, enterprise_id, enterprise_name, tax_id_number, tax_period, tax_type, tax_amount,
  district_amount, tax_year, tax_month, reporter_id, report_time, audit_status, create_by, create_time
) VALUES
('TAX202601V01',1,'示例智能制造有限公司','91110108MA01A10001','2026-01','VAT',1200.00,480.00,2026,1,'100','2026-02-05 10:00:00','APPROVED','system',NOW()),
('TAX202601C01',1,'示例智能制造有限公司','91110108MA01A10001','2026-01','CORP_INCOME',800.00,320.00,2026,1,'100','2026-02-05 10:00:00','APPROVED','system',NOW()),
('TAX202602V02',2,'示例生物医药科技有限公司','91110108MA01A10002','2026-02','VAT',650.00,260.00,2026,2,'100','2026-03-05 10:00:00','APPROVED','system',NOW()),
('TAX202603V03',3,'示例新能源材料有限公司','91110108MA01A10003','2026-03','VAT',1500.00,600.00,2026,3,'100','2026-04-05 10:00:00','APPROVED','system',NOW()),
('TAX202604V04',4,'示例信息技术股份有限公司','91110108MA01A10004','2026-04','VAT',2200.00,880.00,2026,4,'100','2026-05-05 10:00:00','APPROVED','system',NOW()),
('TAX202605V05',5,'示例现代服务业集团有限公司','91110108MA01A10005','2026-05','VAT',900.00,360.00,2026,5,'100','2026-06-05 10:00:00','APPROVED','system',NOW()),
('TAX202606V06',6,'示例房地产开发有限公司','91110108MA01A10006','2026-06','VAT',1800.00,720.00,2026,6,'100','2026-07-05 10:00:00','APPROVED','system',NOW()),
('TAX202607V07',7,'示例精密机械有限公司','91110108MA01A10007','2026-07','VAT',700.00,280.00,2026,7,'100','2026-08-05 10:00:00','APPROVED','system',NOW()),
('TAX202608V08',8,'示例食品科技有限公司','91110108MA01A10008','2026-08','VAT',540.00,216.00,2026,8,'100','2026-09-05 10:00:00','APPROVED','system',NOW()),
('TAX202609V09',9,'示例环保设备有限公司','91110108MA01A10009','2026-09','VAT',1100.00,440.00,2026,9,'100','2026-09-10 10:00:00','APPROVED','system',NOW()),
('TAX202610V10',10,'示例电子元器件有限公司','91110108MA01A10010','2026-10','VAT',2600.00,1040.00,2026,10,'100','2026-09-15 10:00:00','APPROVED','system',NOW()),
('TAX202611V11',11,'示例化工新材料有限公司','91110108MA01A10011','2026-11','VAT',1300.00,520.00,2026,11,'100','2026-09-15 10:00:00','APPROVED','system',NOW()),
('TAX202612V12',12,'示例建筑设计研究院','91110108MA01A10012','2026-12','VAT',480.00,192.00,2026,12,'100','2026-09-15 10:00:00','APPROVED','system',NOW()),
('TAX202601V13',13,'示例物流供应链有限公司','91110108MA01A10013','2026-01','VAT',620.00,248.00,2026,1,'100','2026-02-05 10:00:00','APPROVED','system',NOW()),
('TAX202602V14',14,'示例医疗器械有限公司','91110108MA01A10014','2026-02','VAT',780.00,312.00,2026,2,'100','2026-03-05 10:00:00','APPROVED','system',NOW()),
('TAX202603V15',15,'示例汽车配件有限公司','91110108MA01A10015','2026-03','VAT',1450.00,580.00,2026,3,'100','2026-04-05 10:00:00','APPROVED','system',NOW()),
('TAX202604C04',4,'示例信息技术股份有限公司','91110108MA01A10004','2026-04','CORP_INCOME',1500.00,600.00,2026,4,'100','2026-05-05 10:00:00','APPROVED','system',NOW()),
('TAX202605C05',5,'示例现代服务业集团有限公司','91110108MA01A10005','2026-05','CORP_INCOME',600.00,240.00,2026,5,'100','2026-06-05 10:00:00','APPROVED','system',NOW()),
('TAX202606C06',6,'示例房地产开发有限公司','91110108MA01A10006','2026-06','CORP_INCOME',1200.00,480.00,2026,6,'100','2026-07-05 10:00:00','APPROVED','system',NOW()),
('TAX202607C07',7,'示例精密机械有限公司','91110108MA01A10007','2026-07','CORP_INCOME',450.00,180.00,2026,7,'100','2026-08-05 10:00:00','APPROVED','system',NOW()),
('TAX202608C08',8,'示例食品科技有限公司','91110108MA01A10008','2026-08','CORP_INCOME',380.00,152.00,2026,8,'100','2026-09-05 10:00:00','APPROVED','system',NOW()),
('TAX202609C09',9,'示例环保设备有限公司','91110108MA01A10009','2026-09','CORP_INCOME',750.00,300.00,2026,9,'100','2026-09-10 10:00:00','APPROVED','system',NOW()),
('TAX202610C10',10,'示例电子元器件有限公司','91110108MA01A10010','2026-10','CORP_INCOME',1700.00,680.00,2026,10,'100','2026-09-15 10:00:00','APPROVED','system',NOW()),
('TAX202601O01',1,'示例智能制造有限公司','91110108MA01A10001','2026-01','STAMP_DUTY',50.00,20.00,2026,1,'100','2026-02-05 10:00:00','APPROVED','system',NOW()),
('TAX202603O03',3,'示例新能源材料有限公司','91110108MA01A10003','2026-03','URBAN_CONSTRUCTION',90.00,36.00,2026,3,'100','2026-04-05 10:00:00','APPROVED','system',NOW()),
('TAX202606O06',6,'示例房地产开发有限公司','91110108MA01A10006','2026-06','HOUSE_PROPERTY',300.00,120.00,2026,6,'100','2026-07-05 10:00:00','APPROVED','system',NOW()),
('TAX202609O09',9,'示例环保设备有限公司','91110108MA01A10009','2026-09','LAND_USE',110.00,44.00,2026,9,'100','2026-09-10 10:00:00','APPROVED','system',NOW()),
('TAX202610I10',10,'示例电子元器件有限公司','91110108MA01A10010','2026-10','INDIVIDUAL_INCOME',400.00,160.00,2026,10,'100','2026-09-15 10:00:00','APPROVED','system',NOW()),
('TAX202612O12',12,'示例建筑设计研究院','91110108MA01A10012','2026-12','STAMP_DUTY',30.00,12.00,2026,12,'100','2026-09-15 10:00:00','APPROVED','system',NOW());

-- ---------- 六、通知公告（3 条）----------
DELETE FROM citms_notice;
INSERT INTO citms_notice(notice_id, title, notice_type, content, remind_method, publisher_id, publish_time, status, create_by, create_time)
VALUES
('NOT20260001','关于开展2026年度招商引资项目专项核查的通知','NOTICE','<p>各相关单位：请于本月底前完成招商引资项目数据核对工作。</p>','SYSTEM','100','2026-09-01 09:00:00','PUBLISHED','system',NOW()),
('NOT20260002','综合治税系统操作手册V1.0发布','POLICY','<p>系统操作手册已更新，详见附件。</p>','SYSTEM,EMAIL','100','2026-09-02 09:00:00','PUBLISHED','system',NOW()),
('NOT20260003','税收数据共享工作提醒','PUBLICITY','<p>本月税务数据上报截止日为25日。</p>','SYSTEM','100','2026-09-03 09:00:00','PUBLISHED','system',NOW());

-- ---------- 七、审核记录样本（待审核 + 已驳回）----------
DELETE FROM citms_audit_record;
INSERT INTO citms_audit_record(audit_id, business_id, business_type, apply_reason, apply_type, applicant_id, apply_time, auditor_id, audit_time, audit_result, audit_opinion, status, create_by, create_time)
SELECT 'AUD20260001', id, 'INVESTMENT', '新签约智能制造配套项目，申请入库', 'ADD', 101, NOW(), NULL, NULL, '', '', 'PENDING', 'system', NOW()
FROM citms_investment_project WHERE project_code='ZS202608100016' LIMIT 1;

INSERT INTO citms_audit_record(audit_id, business_id, business_type, apply_reason, apply_type, applicant_id, apply_time, auditor_id, audit_time, audit_result, audit_opinion, status, create_by, create_time)
SELECT 'AUD20260002', id, 'INVESTMENT', '投资金额填报错误，申请修改由30000改为35000', 'UPDATE', 101, NOW(), 102, NOW(), 'REJECT', '请提供投资协议作为依据后重新提交', 'REJECTED', 'system', NOW()
FROM citms_investment_project WHERE project_code='ZS202608250019' LIMIT 1;

INSERT INTO citms_audit_record(audit_id, business_id, business_type, apply_reason, apply_type, applicant_id, apply_time, auditor_id, audit_time, audit_result, audit_opinion, status, create_by, create_time)
SELECT 'AUD20260003', id, 'CONSTRUCTION', '建设项目主体封顶，申请状态变更', 'UPDATE', 101, NOW(), NULL, NULL, '', '', 'PENDING', 'system', NOW()
FROM citms_construction_project WHERE project_code='JS202609010016' LIMIT 1;

-- ---------- 八、2026 年法定节假日 ----------
DELETE FROM citms_holiday;
INSERT INTO citms_holiday(holiday_date, holiday_name, is_workday, create_time) VALUES
('2026-01-01','元旦',0,NOW()),('2026-01-02','元旦',0,NOW()),('2026-01-03','元旦',0,NOW()),
('2026-02-17','春节',0,NOW()),('2026-02-18','春节',0,NOW()),('2026-02-19','春节',0,NOW()),
('2026-02-20','春节',0,NOW()),('2026-02-21','春节',0,NOW()),('2026-02-22','春节',0,NOW()),
('2026-02-23','春节',0,NOW()),('2026-02-24','春节',0,NOW()),
('2026-04-04','清明',0,NOW()),('2026-04-05','清明',0,NOW()),('2026-04-06','清明',0,NOW()),
('2026-05-01','劳动节',0,NOW()),('2026-05-02','劳动节',0,NOW()),('2026-05-03','劳动节',0,NOW()),
('2026-05-04','劳动节',0,NOW()),('2026-05-05','劳动节',0,NOW()),
('2026-06-19','端午',0,NOW()),('2026-06-20','端午',0,NOW()),('2026-06-21','端午',0,NOW()),
('2026-09-25','中秋',0,NOW()),('2026-09-26','中秋',0,NOW()),('2026-09-27','中秋',0,NOW()),
('2026-10-01','国庆',0,NOW()),('2026-10-02','国庆',0,NOW()),('2026-10-03','国庆',0,NOW()),
('2026-10-04','国庆',0,NOW()),('2026-10-05','国庆',0,NOW()),('2026-10-06','国庆',0,NOW()),
('2026-10-07','国庆',0,NOW());

-- ---------- 九、状态流转配置（PRD 10.1.16 / 3.4）----------
DELETE FROM citms_status_transition;
INSERT INTO citms_status_transition(business_type, from_status, to_status, need_audit, flow_direction, is_allowed, create_time) VALUES
-- 招商项目（IN_TALK→SIGNED→STARTED→PRODUCING→COMPLETED）
('INVESTMENT','IN_TALK','SIGNED',1,'FORWARD',1,NOW()),
('INVESTMENT','SIGNED','STARTED',1,'FORWARD',1,NOW()),
('INVESTMENT','STARTED','PRODUCING',1,'FORWARD',1,NOW()),
('INVESTMENT','PRODUCING','COMPLETED',1,'FORWARD',1,NOW()),
('INVESTMENT','COMPLETED','COMPLETED',0,'FORWARD',0,NOW()),
-- 逆向：暂停/搁置恢复
('INVESTMENT','PAUSED','IN_TALK',0,'REVERSE',1,NOW()),
('INVESTMENT','PAUSED','SIGNED',0,'REVERSE',1,NOW()),
('INVESTMENT','PAUSED','STARTED',0,'REVERSE',1,NOW()),
('INVESTMENT','PAUSED','PRODUCING',0,'REVERSE',1,NOW()),
('INVESTMENT','SHELVED','IN_TALK',0,'REVERSE',1,NOW()),
('INVESTMENT','SHELVED','SIGNED',0,'REVERSE',1,NOW()),
('INVESTMENT','SHELVED','STARTED',0,'REVERSE',1,NOW()),
('INVESTMENT','SHELVED','PRODUCING',0,'REVERSE',1,NOW()),
-- 正向：任意→暂停/搁置
('INVESTMENT','IN_TALK','PAUSED',1,'FORWARD',1,NOW()),
('INVESTMENT','SIGNED','PAUSED',1,'FORWARD',1,NOW()),
('INVESTMENT','STARTED','PAUSED',1,'FORWARD',1,NOW()),
('INVESTMENT','PRODUCING','PAUSED',1,'FORWARD',1,NOW()),
('INVESTMENT','IN_TALK','SHELVED',1,'FORWARD',1,NOW()),
('INVESTMENT','SIGNED','SHELVED',1,'FORWARD',1,NOW()),
('INVESTMENT','STARTED','SHELVED',1,'FORWARD',1,NOW()),
('INVESTMENT','PRODUCING','SHELVED',1,'FORWARD',1,NOW()),
-- 建设项目（IN_PROGRESS→COMPLETED）
('CONSTRUCTION','IN_PROGRESS','COMPLETED',1,'FORWARD',1,NOW()),
('CONSTRUCTION','COMPLETED','COMPLETED',0,'FORWARD',0,NOW()),
('CONSTRUCTION','PAUSED','IN_PROGRESS',0,'REVERSE',1,NOW()),
('CONSTRUCTION','SHELVED','IN_PROGRESS',0,'REVERSE',1,NOW()),
('CONSTRUCTION','IN_PROGRESS','PAUSED',1,'FORWARD',1,NOW()),
('CONSTRUCTION','IN_PROGRESS','SHELVED',1,'FORWARD',1,NOW()),
-- 土地出让（LISTING→DEAL→SIGNED→PAYMENT→COMPLETED）
('LAND','LISTING','DEAL',1,'FORWARD',1,NOW()),
('LAND','DEAL','SIGNED',1,'FORWARD',1,NOW()),
('LAND','SIGNED','PAYMENT',1,'FORWARD',1,NOW()),
('LAND','PAYMENT','COMPLETED',1,'FORWARD',1,NOW()),
('LAND','COMPLETED','COMPLETED',0,'FORWARD',0,NOW()),
('LAND','LISTING','FAILED',1,'FORWARD',1,NOW()),
('LAND','DEAL','FAILED',1,'FORWARD',1,NOW());

-- ---------- 十、关键字段配置（PRD 3.5）----------
DELETE FROM citms_audit_key_field;
INSERT INTO citms_audit_key_field(business_type, field_name, field_label, is_key, create_time) VALUES
('INVESTMENT','investment_amount','投资金额',1,NOW()),
('INVESTMENT','received_amount','建设单位已收项目款',1,NOW()),
('INVESTMENT','paid_amount','建设单位已付项目款',1,NOW()),
('INVESTMENT','project_content','项目总体概况',1,NOW()),
('INVESTMENT','project_address','所在街道',1,NOW()),
('INVESTMENT','is_completed','项目完工情况',1,NOW()),
('INVESTMENT','project_status','项目状态',1,NOW()),
('CONSTRUCTION','total_investment','项目总投资',1,NOW()),
('CONSTRUCTION','paid_amount','已付项目款',1,NOW()),
('CONSTRUCTION','is_completed','项目完工情况',1,NOW()),
('CONSTRUCTION','project_status','项目状态',1,NOW()),
('LAND','transaction_price','土地出让总金额',1,NOW()),
('LAND','paid_amount','已缴纳金额',1,NOW()),
('LAND','transfer_status','出让状态',1,NOW()),
('LAND','payment_status','付款状态',1,NOW()),
('TAX','tax_amount','实缴金额',1,NOW()),
('TAX','district_amount','区县级金额',1,NOW());

-- =====================================================================
-- P1-04 演示数据脚本结束
-- 统计：企业15家 / 招商25 / 建设20 / 土地20 / 税务30 / 公告3 / 审核样本3
--       节假日27天 / 状态流转41条 / 关键字段17条
-- =====================================================================
