# 综合治税信息管理系统 技术实现方案

**文档版本：** V1.0
**编制日期：** 2026-08-31
**需求基线：** `CITMS_PRD_V1.2.md`（1987 行，13 实体 / 15 类枚举 / 27 原型页面 / 6 种角色）
**技术底座：** RuoYi 4.8.3（已在本机部署并跑通）
**开发模式：** Vibe Coding（AI 辅助独立开发，无专职开发人员、无需求方参与）
**文档用途：** 可直接用于指导后续开发落地的执行手册
**方案对齐：** 2026-09 已与落地工程逐项核对，偏差与更正见 **§0.4 实施偏差记录**（要点：业务表前缀实际为 `citms_` 非 `biz_`；业务代码落在 `ruoyi-admin` 模块；接口成功码为 `0`；新增依赖仅 Jsoup）

---

## 目录

- [0. 文档说明](#0-文档说明)
- [1. 项目概述与建设目标](#1-项目概述与建设目标)
- [2. 整体技术架构设计](#2-整体技术架构设计)
- [3. 功能模块划分与职责说明](#3-功能模块划分与职责说明)
- [4. 数据库设计](#4-数据库设计)
- [5. 关键接口设计](#5-关键接口设计)
- [6. 实施步骤与开发顺序规划](#6-实施步骤与开发顺序规划)
- [7. 风险点识别与应对措施](#7-风险点识别与应对措施)
- [8. 版本管理与协作规范](#8-版本管理与协作规范)
- [附录 A 需求歧义决策速查表](#附录-a-需求歧义决策速查表)
- [附录 B 常用命令与配置速查](#附录-b-常用命令与配置速查)

---

## 0. 文档说明

### 0.1 本文档的三重身份

| 身份 | 说明 |
|---|---|
| **给 AI 的执行约束** | 第 2.7 节「框架边界红线」、第 4 章「数据库设计」、第 5 章「接口规范」是硬约束，AI 生成代码时不得违反 |
| **给开发的落地手册** | 第 6 章给出了分阶段任务、每阶段验收标准、AI 提示词策略 |
| **给项目方的决策记录** | 第 3.4 节与附录 A 记录了 PRD 中所有模糊/矛盾点的技术裁决及依据，可追溯、可推翻 |

### 0.2 环境基线（已实测确认，非推断）

以下内容均来自本机实际检查，方案设计已与之完全对齐：

| 项目 | 实际值 | 获取方式 |
|---|---|---|
| RuoYi 版本 | **4.8.3 非分离版**（Thymeleaf + jQuery + bootstrap-table + ztree + layer） | `RuoYi-4.8.3/pom.xml` |
| 工程路径 | `/Users/chen_mac/WorkBuddy/2026-08-27-10-52-31/RuoYi-4.8.3` | — |
| JDK | 17（`/usr/local/opt/jdk17/Contents/Home`） | `start-all.sh` |
| Maven | 3.9.16（`/usr/local/opt/apache-maven-3.9.16`） | `mvn -v` |
| Spring Boot | **4.0.3** | 根 `pom.xml` |
| ORM | **MyBatis（非 MyBatis-Plus）** + PageHelper 分页 | 根 `pom.xml` |
| 安全框架 | **Apache Shiro**（非 Spring Security） | 根 `pom.xml` |
| 缓存 | **EhCache**（`ehcache-shiro.xml`）——**本机无 Redis** | 进程与配置检查 |
| 连接池 | Druid | `application-druid.yml` |
| 数据库 | **MySQL 5.7.31，端口 3307**，库名 `ry`，账号 `root/password` | `application-druid.yml` |
| 应用端口 | 8080（admin / admin123） | `config/application.properties` |
| 附件根目录 | `${user.home}/ruoyi/uploadPath` | `application.yml` |
| 数据权限 | 内置 `DataScopeAspect`，5 档（1全部/2自定义/3部门/4部门及下级/5仅本人） | `Constants.java` |
| 代码生成器 | `ruoyi-generator` 模块存在 | 目录检查 |
| 定时任务 | `ruoyi-quartz` 模块存在 | 目录检查 |
| Node.js | 22.22.2 + npm 10.9.7（可用） | `node -v` |
| 启动脚本 | `start-all.sh` / `stop-all.sh`（拉起 MySQL 3307 + 应用 8080） | — |

> ⚠️ **两个非常规点，务必记住：**
> 1. **MySQL 端口是 3307 不是 3306**（旧 MySQL 8 占用了 3306，已规避）。任何连接配置、AI 提示词里都要写 3307。
> 2. **Spring Boot 4.0.3 下 jar 内 `server.port` 绑定异常**，端口配置已外置到 `ruoyi-admin/src/main/resources/config/application.properties`，启动时必须显式带 `--server.port=8080`。
> 3. **与本方案 V1.0 的差异速记**：业务代码实际位于 `ruoyi-admin` 模块（非 `ruoyi-system`）；MyBatis 下划线转驼峰已关闭（自定义 SQL 必须显式 resultMap）；接口成功响应码为 `0`（非 200）；业务表前缀实际为 `citms_`（非 `biz_`）；新增依赖仅 Jsoup（未引 EasyExcel）。完整清单见 **§0.4 实施偏差记录**。

### 0.3 与上一轮方案的差异说明

上一轮《技术架构方案》曾建议 MyBatis-Plus + Spring Security + Redis，那是面向"未来招标选型"的通用建议。**本文档已根据实际环境全面修正**：改为 MyBatis + Shiro + EhCache，并去掉 Redis 依赖。本文档优先级更高。

---

## 0.4 实施偏差记录（2026-09 与落地工程逐项核对）

> 本章记录《技术实现方案 V1.0》在 2026-08～2026-09 实际落地过程中，与正文描述**不一致、且已确认的偏差**。所有 AI 编码与评审以「本章 + 正文红线」为准；本章优先级高于第 2～5 章中与之冲突的描述。已验证遵循的条目见 §0.4.10。

### 0.4.1 业务表前缀：`biz_`（设计稿）→ `citms_`（实际部署）

方案第 2.5 / 4.1 / 4.3 节按 `biz_xxx` 命名；实际建表脚本 `sql/p1_01_schema.sql` 全部使用 `citms_` 前缀。完整映射如下（★ 为前缀直换，☆ 为更名项）：

| 方案设计名（文档第 4 章） | 实际部署表名 | 说明 |
|---|---|---|
| `biz_investment_project` | `citms_investment_project` | ★ |
| `biz_construction_project` | `citms_construction_project` | ★ |
| `biz_land_transfer` | `citms_land_transfer` | ★ |
| `biz_tax_data` | `citms_tax_data` | ★（唯一约束 `(tax_id_number, tax_period, tax_type)` 三元组 `uk_tax_triple`） |
| `biz_notice` | `citms_notice` | ★（替代若依 `sys_notice`） |
| `biz_audit_record` | `citms_audit_record` | ★（已含 `dept_id`/`user_id`/`change_detail` 三列，见 §0.4.4） |
| `biz_change_detail` | `citms_audit_change_detail` | ☆ 更名（加 `audit_` 前缀） |
| `biz_key_field_config` | `citms_audit_key_field` | ☆ 更名 |
| `biz_notice_receiver` | `citms_message_receiver` | ☆ 随公告改站内消息更名 |
| `biz_notice_type` | （非独立表） | ☆ 实际为 `citms_notice.notice_type` 列 |
| `biz_attachment` | `citms_attachment` | ★ |
| `biz_recycle_bin` | `citms_recycle_bin` | ★ |
| `biz_status_transition` | `citms_status_transition` | ★ |
| `biz_import_task` | `citms_import_task` | ★ |
| `biz_import_error` | `citms_import_error` | ★ |
| `biz_message` | `citms_message` | ★ |
| `biz_enterprise` | `citms_enterprise` | ★ |
| `biz_holiday` | `citms_holiday` | ★ |
| （文档未列） | `citms_biz_serial` | 实际新增的编号序列表，文档未规划 |

> ⚠️ 因存在更名项，**不可**对文档做简单的 `biz_`→`citms_` 全局替换；凡第 4 章出现的 `biz_*` 名称，均按下表映射为实际 `citms_*` 名后再使用。

### 0.4.2 业务代码落点：`ruoyi-system` → `ruoyi-admin`

方案 2.4.1、附录 B.3 原写"在 `ruoyi-system` 模块下新建 `com.ruoyi.citms` 包"。实际全部新增业务代码（domain / service / mapper / controller）落在 **`ruoyi-admin` 模块**的 `com.ruoyi.citms.*` 包；Mapper XML 位于 `ruoyi-admin/src/main/resources/mapper/citms/`。

原因：`ruoyi-admin` 是最终打包与启动模块，Controller 与 Shiro 配置需处于其 Spring 上下文中；这同样符合"不新建 Maven 模块"的红线。正文 2.4.1 与附录 B.3 已同步更正为 `ruoyi-admin`。

### 0.4.3 MyBatis 下划线转驼峰已关闭（致命约束）

实际 `ruoyi-admin/src/main/resources/mybatis/mybatis-config.xml` 中 `<setting name="mapUnderscoreToCamelCase" value="true"/>` **被注释关闭**，未开启。

后果：MyBatis 不会自动把 `dept_id` 映射到 `deptId`。**所有自定义 SQL 必须写显式 `<resultMap>` 逐字段映射**，否则查出的字段全为 `null`。这是与原方案最大的隐性差异，凡新增 Mapper 缺 `resultMap` 一律视为缺陷。

### 0.4.4 审核表实际结构（`citms_audit_record`）

方案曾担忧该表"缺 `dept_id`/`user_id`/`change_detail` 三列"；经核对实际已含这三列（`dept_id`、`user_id`、`change_detail`），并含 `audit_status`、`submit_status` 等；不存在 `reject_count`/`is_timeout_notified`/`submit_time` 等冗余字段。结论：审核模块工作流所需字段已齐备，无需补列。

### 0.4.5 新增依赖：仅 Jsoup，未引入 EasyExcel

方案 2.3、R-2、A-3 原写"新增依赖只有 EasyExcel 和 Jsoup"。实际 `ruoyi-admin/pom.xml` 仅**新增 Jsoup**（富文本 XSS 白名单清洗）；导入导出复用若依原生 `ExcelUtil`（POI），**未引入 EasyExcel**。正文 2.3 依赖表、R-2、A-3 已同步更正为"仅 Jsoup"；红线 R-2 改为"禁止引入除 Jsoup 之外的新依赖"。

### 0.4.6 接口成功响应码：`0`（非 200）

若依 `AjaxResult` 成功码为 `AjaxResult.Type.SUCCESS(0)`；失败 `ERROR(500)`、未认证 `UNAUTHORIZED(401)`、无权限 `FORBIDDEN(403)`。方案 5.1.2、5.4 原写"200 成功"。正文 5.1.2 返回结构表、5.4 错误码表已更正成功码为 `0`。

### 0.4.7 数据权限注解别名：业务表用 `i`（非 `d`/`u`）

若依 `DataScopeAspect` 通过 `deptAlias`/`userAlias` 在 SQL 中拼接表别名；`sys_*` 表框架默认用 `d`/`u`。实际 `com.ruoyi.citms` 各 Service 统一 `@DataScope(deptAlias = "i", userAlias = "i")`，对应 XML 中主表别名须为 `i`（即 `FROM citms_xxx i`）。正文 5.1.4 已更正别名为 `i`。

### 0.4.8 密码哈希公式（框架事实，务必知晓）

RuoYi 4.8.3 非分离版的密码哈希 = `MD5(loginName + password + salt)`（含 loginName，单轮 MD5），位于 `SysPasswordService`。这与 RuoYi-Vue 的 Shiro `SimpleHash` 算法不同；**给多个用户"复用同一份密码哈希"会全部登录失败**，每个用户必须各自 `MD5(CONCAT(login_name, plain, salt))`。演示账号统一 `admin123`，由脚本按此公式逐用户生成。

### 0.4.9 实施进度与 Git 标签

- 已完成：P0 环境基线 / P1 数据库（18 表 + 19 字典 + 12 部门 + 6 角色 + 6 演示账号）/ P2 前端脚手架 / P3 五个业务切片（招商·建设·土地·税务·公告）/ IDOR 跨部门越权修复（含 Audit edit 收尾）。
- 已推送 GitHub 私有库 `master`；标签 `v0.4-idor-fix` 指向 IDOR 修复提交。
- 待办：Audit 审核模块完整工作流切片（建表已含所需字段，缺后端 / 前端 / 测试数据）。

### 0.4.10 已验证遵循（无需改正文）

- 前端 Vue3 全套选型（vue / element-plus / pinia / vue-router / axios / dayjs / vite）已落地，全部 `@RestController` 返回 JSON，无 Thymeleaf 业务页——与方案 2.2 一致。
- Spring Boot 实际 `4.0.3`（根 `pom.xml`），与方案 0.2 一致。
- 框架红线 R-1 / R-3～R-7 均未违反。

---

## 1. 项目概述与建设目标

### 1.1 项目背景

综合治税信息管理系统是面向政府税务部门、园区管委会、招商引资部门的业务管理平台，用于统一管理招商引资项目、建设项目、土地出让、税务数据四类核心经济信息，实现"上报—审核—更新—归档"的全生命周期闭环。

需求已由 `CITMS_PRD_V1.2.md` 完整冻结（含字段级定义、校验规则、状态矩阵、权限矩阵、异常边界）。本阶段的目标不是再讨论需求，而是**把它变成一台本地电脑上跑得起来、点得通的功能应用**。

### 1.2 建设目标

| 目标 | 具体含义 | 验收方式 |
|---|---|---|
| **功能完整** | 覆盖 PRD V1.2 全部功能模块（10.4 节标注的本期预留项按预留方式实现） | 按第 6.7 节自查清单逐条点通 |
| **本地可运行** | 在现有本机环境一键启动，无需额外部署 | `start-all.sh` 后浏览器可用 |
| **数据可信** | 权限隔离正确、状态机不越界、金额单位统一、变更可追溯 | 第 6.7 节第 13/10/18 项专项检查 |
| **可交接** | 代码规范统一、表结构文档化、启动说明完整 | 交付物清单（6.8 节）齐备 |

### 1.3 本期范围界定

#### 1.3.1 本期**做**（按 PRD 全量交付）

| 模块 | 内容 |
|---|---|
| 招商引资项目 | 上报（10 组约 30 字段）、列表、详情、编辑、状态机、导入、导出 |
| 建设项目 | 上报（14 字段）、列表、详情、编辑、状态机、导入、导出 |
| 土地出让 | 列表、批量导入、导出、详情（**上报表单按 PRD 预留，按钮置灰**） |
| 税务数据 | 列表、批量导入、导出、详情（**上报表单按 PRD 预留，按钮置灰**） |
| 信息校对（更新） | 招商/建设/土地的信息更新 + 变更历史；税务本期不做（见决策 D-13） |
| 统一审核引擎 | 新增/修改两类审核、变更前后对比、驳回、超时三级提醒 |
| 数据中心 | 招商/建设/土地三库（只读）、详情、高级筛选、导出 |
| 数据统计 | 三个分析页 + KPI 卡片 + ECharts 图表 |
| 系统首页 | KPI 卡片、企业类型筛选、待办、图表、日历 |
| 通知公告 | 发布、富文本（XSS 清洗）、类型管理、站内消息 |
| 后台管理 | 用户、部门、角色、菜单、数据范围配置、操作日志、登录日志 |
| 附件 / 回收站 | 上传下载（接口鉴权）、逻辑删除、恢复 |

#### 1.3.2 本期**不做**（沿用上一轮范围界定）

| 排除项 | 处理方式 |
|---|---|
| **登录认证的定制开发** | **沿用若依原生登录页与 Shiro 会话**，不实现 PRD 4.4 的密码策略（90 天过期、最近 5 次不可重复）、多终端踢出、会话 30 分钟弹窗续期等定制规则。理由：若依已提供可用的账号密码 + 验证码登录 + 5 次失败锁定 10 分钟，满足"能用"；定制项属安全加固范畴，列为 V1.3 |
| **短信 / 邮件提醒** | 公告"提醒方式"三项保留，短信/邮件置灰标注"暂未启用"；仅实现站内消息。通知渠道做成接口，将来加实现类即可 |
| **服务器部署 / HTTPS / 等保 / 信创** | 本地运行。但配置全部外置、SQL 只用标准语法，为将来迁移留口 |
| **病毒扫描** | 本期不做，接口预留 |
| **打印功能** | 本期降级为浏览器打印（CSS 打印样式） |

> ⚠️ **一个必须明确的点**：本期不做"登录认证的定制开发"，**不等于没有用户体系**。用户/部门/角色/权限/数据范围全部要实现——因为数据权限依赖"当前用户"。本期直接复用若依原生的登录与会话，一行认证代码都不用改。

### 1.4 开发模式与应对策略

本项目采用 **Vibe Coding**：由 AI 辅助、无专职开发人员完成编码。这个模式有三个特点，方案必须针对性设计：

| 特点 | 带来的风险 | 本方案的应对 |
|---|---|---|
| AI 不记得上一步 | 前后两次生成的字段名、返回结构可能不一致 | **数据库先行冻结**（阶段 1 完成并锁定），此后所有生成都以表结构为准绳；每模块结束做"代码字段 ↔ 表字段"核对 |
| AI 容易"自由发挥" | 擅自改框架代码、引入新依赖、换技术选型 | 第 2.7 节「框架边界红线」7 条，明确禁止事项 |
| 无人做代码评审 | 错误会累积到后期才暴露 | 每个阶段设置**可执行的验收点**（不是"看起来对"，而是"点得通、查得到"） |

### 1.5 需求歧义的决策原则

无需求方参与的前提下，遇到 PRD 模糊/矛盾处，按以下优先级裁决：

1. **优先采纳 PRD 中更"具体、可落地"的表述**（实体字段定义 > 列表列名 > 散文描述）；
2. **优先选择实现成本最低、行为最确定的方案**（不引入需要业务判断的动态规则）；
3. **优先复用若依原生能力**（能不改框架就不改框架）；
4. **凡涉及"数据准确性"的，宁可保守**（宁可少显示一个指标，不可显示一个算错的数）；
5. **所有裁决必须记录在案**（3.4 节与附录 A），并在代码注释中标注 `// DECISION-D-xx`，便于将来需求方到位后追溯与推翻。

---

## 2. 整体技术架构设计

### 2.1 架构总览

```
┌──────────────────────────────────────────────────────────────┐
│  浏览器                                                        │
│  Vue 3 + Element Plus + ECharts + Pinia + Vue Router          │
│  （新建独立前端工程 citms-ui，端口 5173）                        │
└───────────────────────────┬──────────────────────────────────┘
                            │  Vite dev proxy: /dev-api → localhost:8080
                            │  （转发 Cookie，复用 Shiro Session，后端零改造）
┌───────────────────────────▼──────────────────────────────────┐
│  RuoYi 4.8.3 后端（Spring Boot 4.0.3 / Shiro / MyBatis）       │
│  ┌──────────────────────────────────────────────────────┐   │
│  │ com.ruoyi.citms.*    ← 本期新增业务代码（全部在这里）      │   │
│  │   invest / construct / land / tax / audit / notice /   │   │
│  │   stat / datacenter / home / file / recycle            │   │
│  └──────────────────────────────────────────────────────┘   │
│  ┌──────────────────────────────────────────────────────┐   │
│  │ com.ruoyi.*  若依原生能力（只读不改）                     │   │
│  │   system(用户/部门/角色/菜单/字典/日志)                   │   │
│  │   framework(Shiro/DataScope/AOP日志/异常处理)            │   │
│  │   quartz(定时任务) / generator(代码生成)                  │   │
│  └──────────────────────────────────────────────────────┘   │
└───────────────────────────┬──────────────────────────────────┘
                            │
┌───────────────────────────▼──────────────────────────────────┐
│  MySQL 5.7.31 @ 3307 / 库 ry                                  │
│  若依原生 32 张表 + 本期新增 citms 业务表                        │
└──────────────────────────────────────────────────────────────┘
```

### 2.2 关键决策：前端技术选型

这是本方案最重要的一次抉择，说明如下。

#### 2.2.1 两个选项

| 选项 | 做法 |
|---|---|
| **A. 沿用若依非分离版** | 继续用 Thymeleaf + jQuery + bootstrap-table + layer 写业务页面 |
| **B. 后端沿用 + 前端新建 Vue 3** | 后端 100% 复用若依，新建独立 Vue 3 + Element Plus 前端工程，通过 Vite 代理对接 |

#### 2.2.2 为什么推荐 B

| 维度 | A. Thymeleaf + jQuery | B. Vue 3 + Element Plus |
|---|---|---|
| **AI 编码产出质量** | 低。bootstrap-table 配置项繁琐、jQuery DOM 操作易出错、模板碎片化，AI 生成的代码往往需要大量手工修正 | **高**。Element Plus 的表格/表单/弹窗/树/上传几乎开箱即用，AI 在该技术栈上的训练语料量高出一个数量级 |
| **PRD 适配度** | 差。招商表单 10 组约 30 字段 + 富文本 + ECharts + 树形权限 + 变更对比表，用 jQuery 逐项手写工作量极大 | **好**。上述全部有成熟组件 |
| **视觉还原** | 与 PRD 原型（现代后台风格）差距大 | **接近原型** |
| **后期交接** | 难。Thymeleaf + jQuery 已在边缘化，招人困难 | **易**。国内主流 |
| **增量风险** | 零（环境已跑通） | 需新建前端工程 + 配置代理（约半天） |

**对"AI 独立完成开发"这个前提而言，AI 能否高质量地产出，是压倒一切的因素。** 选项 B 多出的半天搭建成本，会在第一个复杂表单上就赚回来。

#### 2.2.3 选项 B 是否会破坏现有后端？

**不会。** 关键点在于**完全复用若依原生的 Shiro Session 认证**：

- Vite 开发服务器配置代理，把 `/dev-api/**` 转发到 `http://localhost:8080`；
- 浏览器先在若依原生登录页（`http://localhost:8080/login`）登录一次，拿到 Shiro 的 `JSESSIONID` Cookie；
- 前端请求带 Cookie 转发，Shiro 照常识别会话，**后端认证代码零改动**；
- 业务接口用 `@RestController` + 若依原生的 `AjaxResult` / `TableDataInfo` 返回 JSON，与 Thymeleaf 页面互不干扰。

> 📌 **结论：采用选项 B。** 后端零改造，前端独立演进，风险可控。

### 2.3 技术栈清单与版本

| 层次 | 选型 | 版本 | 说明 |
|---|---|---|---|
| **前端** | Vue | 3.4+ | — |
| | Vite | 5.x | 构建与开发服务器 |
| | Element Plus | 2.6+ | UI 组件库 |
| | Pinia / Vue Router | 2.x / 4.x | 状态与路由 |
| | Axios | 1.x | HTTP |
| | ECharts | 5.x | 图表 |
| | wangEditor | 5.x | 富文本（公告） |
| | dayjs | 1.x | 日期处理 |
| **后端** | Spring Boot | **4.0.3** | 沿用若依，禁止升级/降级 |
| | JDK | **17** | 沿用 |
| | MyBatis | 沿用 | **不用 MyBatis-Plus**（避免与若依共存冲突） |
| | PageHelper | 沿用 | 分页 |
| | Apache Shiro | 沿用 | 认证与授权 |
| | Druid | 沿用 | 连接池 |
| | EhCache | 沿用 | 缓存（**不用 Redis**） |
| | EasyExcel | 3.3.x（未引入） | 规划用于导入导出，实际复用若依原生 `ExcelUtil`（POI），见 §0.4.5 |
| | Jsoup | 1.17.x | **新增依赖**，用于富文本 XSS 白名单清洗 |
| **数据库** | MySQL | **5.7.31 @ 3307** | 沿用 |
| **构建** | Maven | 3.9.16 | 沿用 |

> **新增依赖只有一个：Jsoup**（富文本 XSS 白名单清洗）。导入导出复用若依原生 `ExcelUtil`（POI），**未引入 EasyExcel**。除此之外不得引入任何新依赖——这是红线之一（见 2.7）。

#### 2.3.1 开源协议确认（已核对）

本机 `RuoYi-4.8.3/LICENSE` 文件首行为 `The MIT License (MIT)`，Copyright (c) 2018 RuoYi。

**MIT 是最宽松的开源协议**：允许商用、允许闭源二次开发、允许修改与分发，**只需保留版权声明**。本项目（政务系统）可放心使用，无 GPL 传染性风险。

> ⚠️ **需警惕的衍生版**：社区上的 `RuoYi-Vue-Plus` 等衍生项目采用 **GPL-3.0**，具有传染性，一旦使用会迫使项目源码开源。本项目**不得引入任何 GPL/AGPL 协议的组件**。
>
> 📌 **纠正上一轮沟通中的一处说法**：此前曾按通用经验表述为"若依官方是 Apache-2.0"。经核对本机实际 LICENSE 文件，**本机这份是 MIT**。两者都允许商用闭源，结论不变，但以 MIT 为准。

### 2.4 目录结构与代码组织

#### 2.4.1 后端：在 `ruoyi-admin` 模块下新建 `com.ruoyi.citms` 包

**不新建 Maven 模块。** 理由：新建模块需要改根 `pom.xml` 和 `ruoyi-admin/pom.xml`，在 AI 编码无人评审的情况下，多一处构建改动就多一个故障点。包路径隔离（`com.ruoyi.citms.*`）已足够，将来要拆模块是 IDE 一键移动的事。

```
RuoYi-4.8.3/
└─ ruoyi-admin/src/main/java/com/ruoyi/
   ├─ system/                 若依原生（只读，不改）
   └─ citms/                  ★ 本期全部新增代码
      ├─ common/              业务公共（常量、枚举、工具类）
      │   ├─ constant/        CitmsConstants（业务类型、审核状态、状态枚举）
      │   ├─ enums/           BizTypeEnum / AuditStatusEnum / ProjectStatusEnum
      │   └─ util/            AmountUtil（金额单位）/ CodeGenerator（编号）/ WorkdayUtil
      ├─ audit/               统一审核引擎
      │   ├─ domain/          AuditRecord / BizChangeDetail / KeyFieldConfig
      │   ├─ mapper/          （含 .xml）
      │   ├─ service/
      │   └─ controller/      AuditController
      ├─ invest/              招商引资项目
      ├─ construct/           建设项目
      ├─ land/                土地出让
      ├─ tax/                 税务数据
      ├─ enterprise/          企业主数据
      ├─ notice/              通知公告
      ├─ stat/                数据统计
      ├─ home/                首页看板
      ├─ file/                附件（复用若依文件上传，做业务关联）
      └─ recycle/             回收站
```

#### 2.4.2 前端：新建独立工程

```
/Users/chen_mac/WorkBuddy/2026-08-27-10-52-31/citms-ui/
├─ src/
│  ├─ api/                    接口定义（按模块分文件）
│  ├─ views/
│  │  ├─ home/                系统首页
│  │  ├─ report/              信息上报（invest/construct/land/tax）
│  │  ├─ verify/              信息校对
│  │  ├─ audit/               审核管理
│  │  ├─ datacenter/          数据中心
│  │  ├─ stat/                数据统计
│  │  ├─ notice/              通知公告
│  │  └─ admin/               后台管理（用户/权限/日志）
│  ├─ components/             可复用组件
│  │  ├─ AmountText.vue       金额单位动态展示（★ 关键组件）
│  │  ├─ StatusTag.vue        状态标签（颜色+文案统一）
│  │  ├─ DictSelect.vue       字典下拉（自动读字典缓存）
│  │  ├─ FileUpload.vue       附件上传
│  │  ├─ ChangeCompare.vue    审核变更前后对比（★ 关键组件）
│  │  └─ DataScopePicker.vue  数据范围配置
│  ├─ utils/                  request.js / amount.js / dict.js / auth.js
│  ├─ layouts/
│  └─ router/
├─ vite.config.js             ★ 代理配置
└─ package.json
```

### 2.5 分层与命名规范

| 层次 | 命名 | 规范 |
|---|---|---|
| Controller | `XxxController` | 业务接口一律 `@RestController` + `@RequestMapping("/citms/xxx")`；权限注解 `@RequiresPermissions("citms:xxx:list")` |
| Service | `IXxxService` / `XxxServiceImpl` | 事务注解 `@Transactional` 只加在写操作上 |
| Mapper | `XxxMapper` + `XxxMapper.xml` | XML 放 `resources/mapper/citms/` 下 |
| Domain | `Xxx` | 继承若依 `BaseEntity`（自带 createBy/createTime/updateBy/updateTime/params） |
| 前端 API | `src/api/xxx.js` | 函数名 = 接口名 |
| 数据库表 | `citms_xxx` / `sys_xxx` | 业务表统一 `citms_` 前缀（方案设计稿曾用 `biz_*`，实际部署名与更名项见 §0.4.1）；与若依 `sys_` 区分 |
| 数据库字段 | 下划线命名 | 统一小写 + 下划线 |

> ⚠️ **MyBatis 下划线转驼峰已关闭（致命约束）**：`mybatis-config.xml` 中 `mapUnderscoreToCamelCase` 被注释关闭。自定义 SQL **必须写显式 `<resultMap>` 逐字段映射**，否则查出的字段全为 `null`。这是与原方案最大的隐性差异之一，凡新增 Mapper 缺 `resultMap` 一律视为缺陷（详见 §0.4.3）。

### 2.6 与若依框架的边界约定（★ 红线，AI 不得违反）

| # | 红线 | 原因 |
|---|---|---|
| R-1 | **禁止修改 `com.ruoyi.system`、`com.ruoyi.framework`、`com.ruoyi.common`、`com.ruoyi.quartz` 下的任何现有文件** | 一旦改动，若依升级与排障都会失控 |
| R-2 | **禁止引入除 Jsoup 之外的新依赖** | 依赖冲突是无人评审场景下最难排查的故障（EasyExcel 实际未引入，导入导出复用若依 ExcelUtil） |
| R-3 | **禁止改动 `application.yml`、`application-druid.yml`、`config/application.properties` 中的数据库与端口配置** | 环境已调通，改了就要重踩坑 |
| R-4 | 需要扩展若依能力时，**用新增类 + 继承/组合的方式**，不修改原类 | 例：数据范围扩展新增切面，不改 `DataScopeAspect` |
| R-5 | **数据库只增不改**：可新增表、新增字段，**不得修改或删除若依原生表（32 张）的既有字段** | 保护若依基线 |
| R-6 | 业务 Controller 一律返回 `AjaxResult` 或 `TableDataInfo`，**不返回视图名** | 保持前后端分离 |
| R-7 | 所有列表查询必须走 **PageHelper `startPage()`**，不得手写 LIMIT | 与若依分页机制保持一致 |

### 2.7 MySQL 5.7 兼容性约束（★ 必须遵守，否则 SQL 会报错）

MySQL 5.7 **不支持** MySQL 8.0 的以下特性，写 SQL 时必须规避：

| 不可用特性 | 5.7 替代写法 |
|---|---|
| **CTE（`WITH ... AS (...)`）** | 改用派生表子查询 `FROM (SELECT ...) t` |
| **窗口函数（`ROW_NUMBER() OVER`、`SUM() OVER`）** | 改用自连接 + `GROUP BY`，或相关子查询 |
| **`REGEXP_REPLACE()`** | 改用 `REPLACE()` 或应用层处理 |
| **JSON 表函数（`JSON_TABLE`）** | 不用 JSON 存储结构化数据（这也是变更明细表用普通字段的原因） |
| **降序索引** | 索引默认升序，无影响 |
| **`CHECK` 约束** | 5.7 解析但不生效，约束一律放在应用层 |

**典型场景：统计"本年度 vs 去年同期"对比**（PRD 2.2.7 纳税详情表），MySQL 5.7 下的写法：

```sql
-- 用条件聚合代替窗口函数（5.7 兼容）
SELECT
    e.enterprise_id,
    e.enterprise_name,
    SUM(CASE WHEN t.tax_year = 2026 THEN t.tax_amount     ELSE 0 END) AS cur_year_amount,
    SUM(CASE WHEN t.tax_year = 2025 THEN t.tax_amount     ELSE 0 END) AS last_year_amount,
    SUM(CASE WHEN t.tax_year = 2026 THEN t.district_amount ELSE 0 END) AS cur_district,
    SUM(CASE WHEN t.tax_year = 2025 THEN t.district_amount ELSE 0 END) AS last_district
FROM biz_enterprise e
LEFT JOIN biz_tax_data t ON t.enterprise_id = e.enterprise_id AND t.is_deleted = 0
WHERE e.is_deleted = 0
GROUP BY e.enterprise_id, e.enterprise_name;
```

> 📌 **给 AI 的提示词模板**：写任何统计 SQL 前先加一句——"目标数据库是 MySQL 5.7，禁止使用 CTE（WITH）和窗口函数（OVER），请用派生表子查询或条件聚合实现。"

---

## 3. 功能模块划分与职责说明

### 3.1 模块清单

| # | 模块（包） | 对应 PRD | 主要职责 | 依赖审核引擎 |
|---|---|---|---|---|
| 1 | `common` | 全局 | 常量、枚举、金额工具、编号生成、工作日计算 | — |
| 2 | `enterprise` | 4.6 / 2.2.7 | 企业主数据（统一社会信用代码为主键）与企业类型 | — |
| 3 | `invest` | 2.2.3(1) 2.2.4(1) 2.2.6(1) | 招商项目上报/列表/详情/编辑/状态机/导入导出 | ✅ |
| 4 | `construct` | 2.2.3(2) 2.2.4(2) 2.2.6(2) | 建设项目同上，含父子关联 | ✅ |
| 5 | `land` | 2.2.3(3) 2.2.4(3) 2.2.6(3) | 本期仅列表 + 导入 + 详情（表单预留） | ✅ |
| 6 | `tax` | 2.2.3(4) 3.5 | 本期仅列表 + 导入 + 详情（表单预留） | ✅ |
| 7 | `audit` | 2.2.8 3.1 3.3.1 3.5 | **统一审核引擎**：审核单、变更明细、前后对比、驳回、超时提醒 | —（引擎本身） |
| 8 | `datacenter` | 2.2.6 | 三库只读查询 + 详情 + 高级筛选 + 导出 | — |
| 9 | `stat` | 2.2.7 | 三类分析页 + KPI + ECharts | — |
| 10 | `home` | 2.2.2 | KPI 卡片、企业类型筛选、待办、图表、日历 | — |
| 11 | `notice` | 2.2.5 | 公告发布（富文本 XSS 清洗）、类型管理、站内消息 | — |
| 12 | `file` | 6.1.10 | 附件上传下载（接口鉴权） | — |
| 13 | `recycle` | 6.1.13 8.2 | 逻辑删除、JSON 快照、恢复 | — |

### 3.2 各模块职责与核心逻辑

#### 3.2.1 审核引擎（`audit`）—— 全系统技术核心

**职责**：统一处理四类业务的"新增"与"修改"审核。

**核心设计：变更明细表（影子数据）**

这是整个系统唯一有技术难度的地方。问题是：PRD 要求修改已通过的数据时，审核员要看到"变更前 vs 变更后"，且审核通过前**原数据不能被改动**。若直接改主表，会出现"数据已改脏但审核未过"的状态——政务系统不可接受。

**实现机制：**

1. 用户编辑一条已通过的数据并提交；
2. 系统对提交内容与主表现值做**逐字段 diff**；
3. 与「关键字段配置表」比对，判断是否命中关键字段：
   - **命中** → 把差异逐字段写入 `biz_change_detail`（字段名 / 旧值 / 新值 / 申请单号），**主表不动**，生成待审核单；
   - **未命中** → 直接更新主表，同时写一条变更历史（不审核）；
4. 审核通过 → 把 `biz_change_detail` 中的新值合并回主表，明细标记"已生效"；
5. 审核驳回 → 明细标记"已作废"，主表自始至终未动过。

**这个设计带来四个好处**：主表永远只有一份干净数据；并发多次修改申请互不干扰；变更历史天然完整（PRD 2.2.4 的"变更记录"直接查此表）；审核对比界面直接渲染明细行。

**审核专员的特殊数据权限**（PRD 5.2）：规则是"待审核全局可见 + 已审核仅本部门"，翻译成 SQL 是一个 OR 条件：

```sql
WHERE (a.audit_status = 'AS_PENDING')                              -- 全局可见
   OR (a.audit_status = 'AS_PASS' AND u.dept_id IN (本部门及下级))  -- 仅本部门
```

**超时提醒**：定时任务每日扫描待审核单，按 1 / 3 / 5 个工作日发三级提醒。**"工作日"必须排除周末和法定节假日**——需一张 `sys_holiday` 表（至少录入当年法定节假日），否则节假日会持续误报。

#### 3.2.2 招商引资项目（`invest`）

- PRD 上报表单分 10 组约 30 个字段，是**全系统最复杂的表单**，作为开发样板先做，后续模块复用其成果；
- 前端实现建议：**用"字段配置数组"驱动渲染**，避免写 30 遍 `<el-form-item>`，既省代码又保证校验规则统一；
- 300 字文本域实时显示"已输入 X/300"；
- 金额输入统一限制正数、最多 2 位小数；
- 状态流转：在谈→签约→开工→投产→完结（正向，需审核）；任一正向态可转 搁置/暂停；**仅 搁置/暂停 可逆向恢复**；完结为终态。

#### 3.2.3 建设项目（`construct`）

- 与招商项目为父子关系（`investment_project_id` 外键，可为空）；
- 提供"从招商项目带入"按钮，一键复制父项目的同名字段（**一次性动作，非持续同步**，见决策 D-03）；
- 状态流转：在建→完工；可转 暂停/搁置；仅 暂停/搁置 可恢复。

#### 3.2.4 土地出让 / 税务数据（`land` / `tax`）

- 本期**上报表单不交付**，"上报"按钮按 PRD 要求置灰；
- 仅交付：列表、批量导入、导出、详情；
- 后端接口与前端页面骨架**照常建立**，V1.3 补表单时只需加一个表单组件；
- 税务数据**不进数据中心**（PRD A-05），仅在统计模块可见。

#### 3.2.5 数据中心（`datacenter`）

- 三个只读库：招商项目库、建设项目库、土地出让库；
- 高级筛选支持多条件组合；
- **只做查询，不写任何业务表**——保证"统计出来的数"和"业务库里的数"永远一致。

#### 3.2.6 数据统计（`stat`）

- 三个分析页 + KPI 卡片 + ECharts 图表，X 轴固定 1–12 月；
- 金额一律按万元归一化后再计算与排序；
- 首页 KPI 结果做 5 分钟缓存（用 EhCache 或简单的 Map + 过期时间），保证 5 秒内打开；
- **所有 SQL 必须遵守 MySQL 5.7 约束**（2.7 节）。

#### 3.2.7 通知公告（`notice`）

- 富文本用 wangEditor，**保存前后端用 Jsoup 白名单清洗**（保留 p/br/strong/em/img/ul/ol/li/a，剔除 script/on* 事件/style）——这是存储型 XSS 的唯一防线；
- 提醒方式本期仅"系统消息"可用，短信/邮件置灰；
- 公告类型管理为独立小模块（增删改查）。

#### 3.2.8 附件（`file`）

- 存储目录沿用若依的 `${user.home}/ruoyi/uploadPath`；
- **下载必须走接口鉴权**，禁止把文件放在可被直接输入网址访问的位置——这是政务系统最常见的泄密点；
- 单文件 ≤ 20MB，格式白名单 `.rar/.zip/.doc/.docx/.pdf/.xls/.xlsx`，单次 ≤ 5 个。

#### 3.2.9 回收站（`recycle`）

- 删除时把整行数据序列化成 JSON 存快照；
- 恢复时按快照还原业务数据 + 附件关联（**不恢复审核记录**，见决策 D-25）；
- PRD 未给回收站原型，本期需补一个简单界面（列表 + 恢复 + 详情）。

### 3.3 模块依赖规则

1. **四个业务模块互不调用**。父子关系、地块关联一律通过数据库外键 + 查询时关联实现，代码层零耦合。
2. **审核引擎是唯一审核入口**。业务模块只负责"提交待审数据 + 变更明细"，审核列表只查 `biz_audit_record` 一张表。
3. **数据中心与统计模块只读**，不写任何业务表。
4. **`common` 包只放无状态工具，不依赖任何其他业务包**（避免循环依赖）。

### 3.4 需求歧义的自决策清单

> 以下为无需求方参与情况下的技术裁决。**每条裁决在代码中以 `// DECISION-D-xx` 注释标注**，便于追溯与推翻。完整版见附录 A。

| 编号 | 冲突点 | 裁决 | 决策依据 |
|---|---|---|---|
| **D-01** | 统计口径："累计" vs "本年度累计" | 全部 KPI 采用**历史累计**为默认口径，页面顶部提供时间筛选（全部 / 本年度 / 指定年份）。"今日提交项目""今日登录用户"固定按当日 | PRD 2.2.7 注"默认本年度累计"与卡片名"累计"矛盾；卡片名称是业务方直接看到的语义，优先级更高；提供时间筛选可同时满足两种需求 |
| **D-02** | 状态机"恢复到上一正向态"无来源字段 | 业务表增加 `prev_status` + `status_change_time`。进入暂停/搁置时写入当前正向态；恢复时读 `prev_status` 作为目标并清空。暂停↔搁置互转**不覆盖** `prev_status`。若为空，按状态矩阵推导上一档 | 这是实现该规则的唯一可行方案；只保留一层状态栈，避免复杂度和状态漂移 |
| **D-03** | 招商/建设父子字段联动规则未定 | **不做自动联动**，各自独立存储。建设项目提供"从招商项目带入"按钮一次性复制同名字段。统计总投资时**以招商项目为准**（有父则只计父，避免重复），孤儿建设项目单独计入 | 双向自动联动会引发循环触发与数据漂移；无业务方裁决时，"不联动"是唯一确定的行为；一键带入保留便利性 |
| **D-04** | 关键字段清单与实体/表单三方对不上 | 以**实体字段**为准重定义（见 4.4.1）。`project_status` 变更走详情页的**独立状态流转按钮**，与表单编辑分离。`is_completed` 变更时自动同步 `project_status` | 字段名以实体为准可消除歧义；状态变更独立入口可避免"改一个字段同时触发两条规则"的叠加冲突 |
| **D-05** | 税务数据唯一性矛盾 | 唯一约束 = **(纳税人识别代码 + 税款所属期 + 税种)** 三元组。导入时按此判重：已存在则更新金额（upsert），不存在则新增 | 税务数据按月周期上报，识别代码全局唯一必然与业务冲突；三元组是唯一自洽解 |
| **D-06** | 企业与税务数据无法关联 | **新增 `biz_enterprise` 企业主数据表**（统一社会信用代码为主键）。招商项目加 `enterprise_id`（选填）；税务数据导入时按识别代码自动匹配，匹配不到则自动建档 | 靠企业名称字符串匹配准确率极低；主数据表成本可接受，且一并解决 D-07 |
| **D-07** | "企业类型"无数据支撑 | `enterprise_type` 存于 `biz_enterprise`，取值 `ET_CONSTRUCT`/`ET_AGENT`/`ET_TAXPAYER`，**允许多值**（逗号分隔存储，查询用 `FIND_IN_SET`） | 企业可同时承担多重角色（既是建设单位又是纳税企业），单值枚举会丢信息；数据量小，逗号分隔可接受 |
| **D-08** | 数据权限维度与 `input_unit` 对不上 | 数据权限统一按**上报人所属部门**（`sys_user.dept_id`）过滤，与若依原生 `DataScopeAspect` 一致。`input_unit` 仅作业务属性保留，不参与权限过滤。"普通查看员"的"指定范围"改造为**按所在区域（`area`）过滤** | 若依原生能力只支持部门维度，改造成本最低；`input_unit` 与部门是两套枚举，强行对齐要引入映射表与长期维护成本 |
| **D-09** | 导入数据是否需审核 | **导入即置为"已通过"**，并在导入任务中记录来源标记 `source='IMPORT'` | 导入多用于补录历史数据，逐条审核不现实；用 `source` 字段保留可追溯性 |
| **D-10** | 导入"部分成功"的交互 | **两段式**：先解析校验并展示"成功 N 条 / 失败 M 条"预览，用户确认后才写库 | 体验更可控，避免误导入大量脏数据；同时满足 PRD 3.2.2 的"可选择性导入" |
| **D-11** | 归档触发与可见性 | 状态变更为"完结/完工"时**同步置** `is_archived=1`；归档数据只读，在数据中心**仍可见**；本期不提供独立的归档查看/恢复界面 | PRD F-02 明确"归档后只读且在数据中心可见"，同步置位是最简单的实现 |
| **D-12** | 驳回后是否自动转草稿 | **驳回后保持"已驳回"状态**，不自动转草稿，用户点击"重新编辑"时才转 | PRD 6.3.1（自动转草稿）与 7.5.2（已驳回是独立状态，且列表要按此筛选）矛盾；保持"已驳回"能让用户看到被驳回的事实 |
| **D-13** | 税务"信息校对"是否本期做 | **本期不做**。PRD 3.5 注"税务更新入口纳入范围"与 2.2.4（无税务更新页面）+ 税务表单本期不做，三者无法同时成立，取交集为空 | 表单不做则无编辑界面可做 |
| **D-14** | 土地模块本期交付边界 | 交付：列表 + 批量导入 + 导出 + 详情（只读）。**不含编辑、不含新增** | 表单未定稿，编辑界面无从设计；导入已能满足"数据进入系统并可查看统计" |
| **D-15** | 编号生成时机 | **提交时生成**，序号按**当日全局递增**，`sys_sequence` 表用数据库行锁保证并发安全；草稿不生成编号 | 草稿可能长期不提交，预生成会浪费编号；提交时生成语义最清晰 |
| **D-16** | 草稿上限 100 条的维度 | **每用户每业务类型** 100 条；超限时**禁止新建**并提示清理（不自动删除，避免误删用户数据） | 自动清理容易误删；禁止新建更安全 |
| **D-17** | 公告接收人范围 | **全员**接收；数据结构预留 `receiver_scope` 字段（ALL/DEPT/ROLE） | PRD 未定义，全员是最简单且不会漏人的默认 |
| **D-18** | "缴纳占比"分子分母 | = **区级入库额 / 全口径纳税额 × 100%**（均取自税务数据表 SUM），分母为 0 时显示"—" | 这是唯一在 PRD 数据范围内可计算的解释 |
| **D-19** | 建设项目缺行业/进度字段 | 建设项目**新增** `industry_type`、`progress_percent` 两个字段；有父项目时可从父带入，无父时手工填 | PRD 2.2.7 的"行业建设分析""进度区间分布"必须有数据支撑 |
| **D-20** | 土地"溢价率"无起始价字段 | **本期不实现溢价率指标**，土地价格分析只做"平均地价"（总金额/总面积） | 缺少起始价字段，硬做会显示错误数字（原则：宁可少显示，不可显示错数） |
| **D-21** | 招商列表"公司注册名"字段 | 与实体的 `company_name` 为**同一字段**，前端列名统一改为"公司名称"，**改为必填**（D-06 需要它做企业关联） | 消除命名歧义；必填才能保证企业关联率 |
| **D-22** | 招商列表"投资金额（亿元）" | 列头改为**动态显示单位**（≤1亿显示"投资金额(万元)"，>1亿显示"投资金额(亿元)"） | PRD 10.1.15 已规定动态单位规则，固定列头与之冲突 |
| **D-23** | 招商列表"项目土地出让情况" | 通过 招商→建设→土地 关联**派生**：显示"已出让 X 宗 / 未出让"，无关联时显示"未出让" | 实体无此字段，派生是唯一实现路径 |
| **D-24** | 导出"无限制" vs 性能 | 设定**单次导出上限 5 万条**，超过提示缩小筛选范围 | 9.1"无限制"与 9.4"1万条≤15秒"矛盾；无限制导出会拖垮系统 |
| **D-25** | 回收站恢复范围 | 恢复**业务数据 + 附件关联**，不恢复审核记录与变更明细 | 审核记录属审计留痕，恢复会破坏审计链 |
| **D-26** | 部门禁用/启用的级联 | 部门禁用级联禁用其下用户；**重新启用时不自动恢复**用户，需管理员批量手动启用（提供批量操作按钮） | 自动恢复可能误启用已因其他原因停用的账号 |
| **D-27** | 首页"日程日历"的待办 | 本期只展示**审核待办的日期分布**（按申请日期聚合），不做用户自建日程 | 系统无日程实体；自建日程需新增实体，超出本期范围 |
| **D-28** | 首页"待办提醒"的"待更新" | = **我的草稿数 + 我被驳回的数据数** | 这是"待更新"在系统内唯一可计算的定义 |
| **D-29** | 纳税人识别代码校验 | 按**标准 18 位统一社会信用代码**校验，**不允许**分支机构后缀 | PRD E-06 未闭环；标准校验是确定性最强的选择，且已在代码中留好常量便于调整 |
| **D-30** | 打印功能 | 浏览器打印（CSS `@media print` 样式），不生成 PDF | 成本最低，满足 PRD 9.2"支持打印预览和打印输出" |
| **D-31** | 两套授权模型冲突 | 统一为**角色授权**；"选择部门继承权限"实现为"新增用户时自动分配该部门默认角色" | 避免权限计算逻辑分叉；若依原生即为角色授权模型 |
| **D-32** | "异常登录检测"与"多终端踢出"矛盾 | 本期**不实现**异常登录检测（沿用若依原生的在线用户管理即可） | 本期不做登录定制开发，该条属登录范畴 |

---

## 4. 数据库设计

### 4.1 设计约定

1. **命名**：业务表统一 `citms_` 前缀（方案设计稿曾写 `biz_*`，实际部署名见 §0.4.1），与若依 `sys_`/`gen_`/`qrtz_` 区分，一眼可辨。
2. **公共字段**：每张业务表除主键外，必须包含：

| 字段 | 类型 | 说明 |
|---|---|---|
| `is_deleted` | char(1) | 逻辑删除，默认 `'0'` |
| `is_archived` | char(1) | 是否归档，默认 `'0'` |
| `create_by` | varchar(64) | 创建人 |
| `create_time` | datetime | 创建时间 |
| `update_by` | varchar(64) | 更新人 |
| `update_time` | datetime | 更新时间 |
| `remark` | varchar(500) | 备注 |

3. **金额字段**：统一 `decimal(18,2)`，**存储单位恒定为万元**，字段名以 `_amount` 或 `_investment` 结尾。
4. **枚举字段**：`varchar(32)`，存字典编码（如 `PS_SIGN`、`AS_PENDING`），**不存中文**。
5. **状态字段**：审核状态 `audit_status`，业务状态 `project_status`/`transfer_status`，两者**分开存储、分开展示**（PRD C-03）。
6. **字符集**：`utf8mb4` / `utf8mb4_general_ci`，与若依原生 `ry` 库保持一致。
7. **时间字段**：统一 `datetime`，不使用 `timestamp`（MySQL 5.7 下 `timestamp` 有 2038 问题与默认约束限制）。

### 4.2 表清单总览

#### 4.2.1 直接沿用若依原生表（**不新建、不修改**）

| 表名 | 用途 |
|---|---|
| `sys_user` | 用户 |
| `sys_dept` | 部门（树） |
| `sys_role` / `sys_user_role` | 角色与用户-角色关系 |
| `sys_menu` / `sys_role_menu` | 菜单与角色-菜单关系 |
| `sys_role_dept` | 角色-部门（数据范围自定义时的部门集合） |
| `sys_dict_type` / `sys_dict_data` | 数据字典 |
| `sys_config` | 系统参数 |
| `sys_oper_log` | 操作日志 |
| `sys_logininfor` | 登录日志 |
| `sys_notice` | （若依自带公告，本期**不用**，改用 `biz_notice` 以支持富文本与业务字段） |
| `qrtz_*` / `sys_job` / `sys_job_log` | 定时任务 |
| `gen_table` / `gen_table_column` | 代码生成配置（生成完可不管） |

#### 4.2.2 按 PRD 6.1 落地的业务表（13 张，字段以 PRD 为准）

| 表名 | 对应 PRD 实体 | 说明 |
|---|---|---|
| `sys_user` | 6.1.1 User | 沿用若依，本期不扩展 |
| `sys_dept` | 6.1.2 Dept | 沿用若依 |
| `sys_role` | 6.1.3 Role | 沿用若依 |
| `biz_investment_project` | 6.1.4 InvestmentProject | 招商引资项目 |
| `biz_construction_project` | 6.1.5 ConstructionProject | 建设项目 |
| `biz_land_transfer` | 6.1.6 LandTransfer | 土地出让 |
| `biz_tax_data` | 6.1.7 TaxData | 税务数据 |
| `biz_notice` | 6.1.8 Notice | 通知公告（替代若依 `sys_notice`） |
| `biz_audit_record` | 6.1.9 AuditRecord | 审核记录 |
| `biz_attachment` | 6.1.10 Attachment | 附件 |
| `sys_oper_log` | 6.1.11 OperationLog | 沿用若依 |
| `sys_logininfor` | 6.1.12 LoginLog | 沿用若依 |
| `biz_recycle_bin` | 6.1.13 RecycleBin | 回收站 |

> 📌 **PRD 6.1 中已给出的全部字段定义直接落地，本文档不重复列出**（避免双份维护导致漂移）。以下只列**新增表、新增字段、变更字段**。

#### 4.2.3 本期**新增**的表（PRD 未定义但功能必需）

| # | 表名 | 用途 | 缺失后果 |
|---|---|---|---|
| 1 | `biz_change_detail` | 变更明细（字段名/旧值/新值/申请单号/生效状态） | **审核前后对比、变更历史无法做**（PRD 6.1.9 只有 `apply_reason`） |
| 2 | `biz_enterprise` | 企业主数据（统一社会信用代码为主键） | 企业与税务数据无法关联，企业类型无落点（决策 D-06/D-07） |
| 3 | `biz_key_field_config` | 关键字段配置（业务类型 + 字段名） | 关键清单写死在代码里，改一次发一次版 |
| 4 | `biz_status_transition` | 状态流转矩阵配置 | 同上 |
| 5 | `sys_sequence` | 编号序列（ZS/JS/TD/SW + 日期 + 4 位序号） | **并发时产生重号** |
| 6 | `biz_import_task` | 导入任务（文件、总数、成功数、失败数、状态） | 做不出"标明行号和错误原因"的错误报告 |
| 7 | `biz_import_error` | 导入错误明细（任务号、行号、错误原因） | 同上 |
| 8 | `biz_message` | 站内消息 | 审核超时提醒无处落地 |
| 9 | `sys_holiday` | 法定节假日表 | 工作日计算错误，节假日持续误报 |
| 10 | `biz_notice_type` | 公告类型 | 无独立类型管理 |
| 11 | `biz_notice_receiver` | 公告已读记录 | 无法统计已读/未读 |

### 4.3 核心表结构定义

#### 4.3.1 `biz_investment_project`（招商引资项目）

PRD 6.1.4 字段全部落地，**另增**以下字段：

| 新增字段 | 类型 | 说明 | 决策 |
|---|---|---|---|
| `enterprise_id` | varchar(32) | 关联企业主数据（选填，导入时按名称匹配） | D-06 |
| `prev_status` | varchar(32) | 进入暂停/搁置前的正向状态 | D-02 |
| `status_change_time` | datetime | 最近一次状态变更时间 | D-02 |
| `is_archived` | char(1) | 归档标记 | D-11 |
| `source` | varchar(16) | 数据来源：`FORM`（表单上报）/ `IMPORT`（批量导入） | D-09 |
| `is_deleted` | char(1) | 逻辑删除 | — |

**唯一索引**：`uk_project_code` (`project_code`)
**普通索引**：`idx_reporter` (`reporter_id`)、`idx_status` (`audit_status`,`project_status`)、`idx_area` (`area`)、`idx_deleted` (`is_deleted`)、`idx_enterprise` (`enterprise_id`)、`idx_create_time` (`create_time`)

#### 4.3.2 `biz_construction_project`（建设项目）

PRD 6.1.5 字段全部落地，**另增**：

| 新增字段 | 类型 | 说明 | 决策 |
|---|---|---|---|
| `enterprise_id` | varchar(32) | 关联企业主数据 | D-06 |
| `industry_type` | varchar(32) | 行业类别（无父项目时手工填） | D-19 |
| `progress_percent` | decimal(5,2) | 建设进度百分比（0-100） | D-19 |
| `prev_status` / `status_change_time` | — | 同招商项目 | D-02 |
| `is_archived` / `source` / `is_deleted` | — | 同招商项目 | — |

**唯一索引**：`uk_project_code` (`project_code`)
**普通索引**：`idx_invest_parent` (`investment_project_id`)、`idx_reporter`、`idx_status`、`idx_deleted`、`idx_enterprise`

#### 4.3.3 `biz_tax_data`（税务数据）

PRD 6.1.7 字段全部落地，**另增** `enterprise_id`、`source`、`is_deleted`。

> 🔴 **唯一约束（关键，务必按此建）**：
> ```sql
> ALTER TABLE biz_tax_data
>   ADD UNIQUE KEY uk_tax_unique (tax_id_number, tax_period, tax_type);
> ```
> 依据决策 D-05：`tax_id_number` **不唯一**，三元组才唯一。

**普通索引**：`idx_enterprise`、`idx_period` (`tax_period`)、`idx_year_month` (`tax_year`,`tax_month`)、`idx_deleted`

#### 4.3.4 `biz_enterprise`（企业主数据，新增）

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| `enterprise_id` | varchar(32) PK | 是 | 主键 |
| `credit_code` | varchar(32) | 是 | 统一社会信用代码（18 位），**唯一** |
| `enterprise_name` | varchar(200) | 是 | 企业全称 |
| `enterprise_type` | varchar(100) | 否 | 企业类型，逗号分隔多值：`ET_CONSTRUCT,ET_TAXPAYER` |
| `area` | varchar(32) | 否 | 所在区域（字典 AREA_*） |
| `street` | varchar(100) | 否 | 所在街道 |
| `contact_person` | varchar(50) | 否 | 联系人 |
| `contact_phone` | varchar(20) | 否 | 联系电话 |
| `source` | varchar(16) | 否 | 建档来源：`FORM`/`IMPORT_AUTO` |
| 公共字段 | — | — | 7 个公共字段 |

**唯一索引**：`uk_credit_code` (`credit_code`)

#### 4.3.5 `biz_audit_record`（审核记录）

PRD 6.1.9 字段全部落地，**另增**：

| 新增字段 | 类型 | 说明 |
|---|---|---|
| `reject_count` | int | 该业务数据累计被驳回次数（用于"连续驳回 3 次提醒"） |
| `is_timeout_notified` | varchar(16) | 超时提醒进度：`NONE`/`L1`/`L3`/`L5` |
| `submit_time` | datetime | 进入待审核的时间（用于工作日计算） |

**普通索引**：`idx_status` (`status`)、`idx_biz` (`business_type`,`business_id`)、`idx_apply_time` (`apply_time`)

#### 4.3.6 `biz_change_detail`（变更明细，★ 新增，审核引擎核心）

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| `detail_id` | varchar(32) PK | 是 | 主键 |
| `audit_id` | varchar(32) | 是 | 所属审核单 ID |
| `business_type` | varchar(32) | 是 | 业务类型 |
| `business_id` | varchar(32) | 是 | 业务数据 ID |
| `field_code` | varchar(64) | 是 | 字段编码（如 `investment_amount`） |
| `field_name` | varchar(100) | 是 | 字段中文名（如 `项目总投资`） |
| `old_value` | varchar(1000) | 否 | 变更前值（存原始值，枚举存编码） |
| `old_value_text` | varchar(1000) | 否 | 变更前展示文本（枚举翻译成中文） |
| `new_value` | varchar(1000) | 否 | 变更后值 |
| `new_value_text` | varchar(1000) | 否 | 变更后展示文本 |
| `is_key_field` | char(1) | 是 | 是否关键字段 `0/1` |
| `apply_status` | varchar(16) | 是 | `PENDING`（待审）/ `EFFECTED`（已生效）/ `VOID`（已作废）/ `DIRECT`（未审核直接生效） |
| 公共字段 | — | — | 7 个公共字段 |

**普通索引**：`idx_audit` (`audit_id`)、`idx_biz` (`business_type`,`business_id`)

#### 4.3.7 `biz_key_field_config`（关键字段配置，新增）

按决策 D-04 重定义后的初始值：

| business_type | field_code | field_name |
|---|---|---|
| INVEST | `project_name` | 项目名称 |
| INVEST | `investment_amount` | 项目总投资 |
| INVEST | `company_name` | 投资方名称（= 公司名称） |
| INVEST | `project_status` | 项目状态 |
| INVEST | `area` | 所在区域 |
| CONSTRUCT | `project_name` | 项目名称 |
| CONSTRUCT | `total_investment` | 项目总投资 |
| CONSTRUCT | `construction_unit` | 建设单位 |
| CONSTRUCT | `project_status` | 项目状态 |
| CONSTRUCT | `is_completed` | 项目完工情况 |
| LAND | `plot_name` | 地块名称 |
| LAND | `land_nature` | 地块性质 |
| LAND | `supply_method` | 供地方式 |
| LAND | `transaction_price` | 成交价格（= 土地出让总金额） |
| LAND | `transferee` | 受让方 |
| LAND | `transfer_status` | 出让状态 |
| TAX | `enterprise_name` | 纳税人名称 |
| TAX | `tax_id_number` | 纳税人识别代码 |
| TAX | `tax_amount` | 纳税金额（实缴金额） |
| TAX | `district_amount` | 区县级金额 |

#### 4.3.8 `biz_status_transition`（状态流转矩阵，新增）

| 字段 | 说明 |
|---|---|
| `business_type` | 业务类型 |
| `from_status` | 起始状态（`<ANY>` 表示任意正向态） |
| `to_status` | 目标状态 |
| `direction` | `FORWARD`（正向）/ `BACKWARD`（逆向）/ `SUSPEND`（转暂停搁置） |
| `need_audit` | 是否需审核 `0/1` |

**初始数据（按 PRD 10.1.16 + 决策 D-02）：**

招商项目（正向，need_audit=1）：`PS_NEG→PS_SIGN`、`PS_SIGN→PS_START`、`PS_START→PS_PROD`、`PS_PROD→PS_DONE`
招商项目（转暂停搁置，need_audit=1）：`<ANY_POSITIVE>→PS_SHELF`、`<ANY_POSITIVE>→PS_PAUSE`
招商项目（逆向，need_audit=1）：`PS_SHELF→<PREV>`、`PS_PAUSE→<PREV>`（`to_status` 填 `<PREV>` 表示取 `prev_status`）
建设项目：`CS_BUILDING→CS_DONE`（正向）、`<ANY>→CS_PAUSE`、`<ANY>→CS_SHELF`、`CS_PAUSE→<PREV>`、`CS_SHELF→<PREV>`
土地出让：`TS_LISTING→TS_DEAL→TS_CONTRACT→TS_PAYMENT→TS_DONE`（正向）、`<ANY>→TS_FAIL`（流拍）

#### 4.3.9 `sys_sequence`（编号序列，新增）

| 字段 | 类型 | 说明 |
|---|---|---|
| `seq_key` | varchar(64) PK | 序列键，格式：`{PREFIX}_{YYYYMMDD}`，如 `ZS_20260831` |
| `seq_value` | int | 当前值 |
| `update_time` | datetime | 更新时间 |

**并发安全实现**：用 `SELECT ... FOR UPDATE` 行锁，或用 `UPDATE sys_sequence SET seq_value = seq_value + 1 WHERE seq_key = ?` 的原子自增后取值。两者取其一，不要用"先查最大值再 +1"（并发必重号）。

#### 4.3.10 其他新增表（字段简表）

| 表名 | 主要字段 |
|---|---|
| `biz_import_task` | `task_id`, `business_type`, `file_name`, `file_path`, `total_count`, `success_count`, `fail_count`, `status`（PARSING/PENDING_IMPORT/IMPORTED/CANCELLED）, `operator_id`, `import_time` |
| `biz_import_error` | `error_id`, `task_id`, `row_num`, `field_name`, `error_reason` |
| `biz_message` | `message_id`, `title`, `content`, `message_type`, `receiver_id`, `biz_id`, `biz_type`, `is_read`, `create_time` |
| `sys_holiday` | `holiday_date`(date PK), `holiday_name`, `is_workday`（调休上班日标记） |
| `biz_notice_type` | `type_id`, `type_name`, `sort_order`, `status` |
| `biz_notice_receiver` | `notice_id`, `user_id`, `is_read`, `read_time` |

### 4.4 关联关系

```
sys_dept ──< sys_user >── sys_user_role ──< sys_role
                                │
                                └── sys_role_menu ──< sys_menu
                                └── sys_role_dept（数据范围自定义）

biz_enterprise ──< biz_investment_project      （企业 1:N 招商项目）
biz_enterprise ──< biz_construction_project    （企业 1:N 建设项目）
biz_enterprise ──< biz_tax_data                （企业 1:N 税务数据）

biz_investment_project ──< biz_construction_project   （招商 1:N 建设，父子）
biz_construction_project ──< biz_land_transfer        （建设 1:N 土地）

sys_user ──< biz_investment_project / biz_construction_project
             / biz_land_transfer / biz_tax_data        （上报人 1:N）

biz_investment_project 等四张业务表 ──< biz_audit_record      （业务 1:N 审核单）
biz_audit_record ──< biz_change_detail                       （审核单 1:N 变更明细）
四张业务表 + biz_notice ──< biz_attachment                   （业务 1:N 附件）
四张业务表 ──< biz_recycle_bin                               （删除进回收站）
```

**关键说明：**
- 招商与建设是**逻辑父子**，外键 `investment_project_id` 可为空（存在孤儿建设项目）；
- 企业与三类业务表都是**选填关联**（`enterprise_id` 可为空），导入时按名称/信用代码自动匹配，匹配不到则自动建档；
- `biz_audit_record` 用 `business_type` + `business_id` 做**软关联**（不加物理外键），这样四类业务共用一张审核表，也不会因外键约束影响业务表的删除/归档。

### 4.5 索引与唯一约束总表

| 表 | 约束 | 字段 |
|---|---|---|
| `biz_investment_project` | UNIQUE | `project_code` |
| `biz_construction_project` | UNIQUE | `project_code` |
| `biz_land_transfer` | UNIQUE | `plot_number` |
| `biz_tax_data` | **UNIQUE（三元组）** | `tax_id_number, tax_period, tax_type` |
| `biz_enterprise` | UNIQUE | `credit_code` |
| `sys_sequence` | PRIMARY | `seq_key` |
| `biz_key_field_config` | UNIQUE | `business_type, field_code` |
| `biz_status_transition` | UNIQUE | `business_type, from_status, to_status` |
| 全部业务表 | INDEX | `is_deleted`、`create_time`、`reporter_id`、`audit_status` |

### 4.6 初始化数据

建库后必须灌入以下数据，否则很多功能"看得见但点不通"：

| 类别 | 内容 |
|---|---|
| **数据字典**（15 类） | PRD 10.1.1 ~ 10.1.14 全部录入 `sys_dict_type` / `sys_dict_data`：**不要写死在代码里** |
| **部门树** | 按 PRD 4.5 原型：税务局、住建局、投促部（下辖 边缘镇、泰山街道）、城投集团（下辖 一公司、二公司、三公司） |
| **角色**（6 种） | 按 PRD 4.1：系统管理员、审核专员、信息上报员、数据分析师、领导决策层、普通查看员 |
| **菜单** | 按 PRD 5.3 的菜单树录入 `sys_menu`，权限标识见 5.2 节 |
| **角色-菜单** | 按 PRD 4.2 权限矩阵配置 |
| **演示用户** | 6 种角色各 1~2 个账号（如 `reporter1`/`auditor1`/`analyst1`/`leader1`/`viewer1`） |
| **演示业务数据** | 四类业务各 20~30 条，覆盖**全部状态**（在谈/签约/开工/投产/完结/搁置/暂停 各若干条），含 5~8 条待审核、3~5 条被驳回 |
| **企业主数据** | 15~20 家企业，覆盖三种企业类型的各种组合 |
| **节假日** | 当前年度 + 下一年度的法定节假日与调休上班日 |
| **公告类型** | 4~5 个初始类型（通知、公告、政策文件、系统维护） |

> 📌 **演示数据是刚需，不是可选项。** 没有覆盖全状态的数据，统计图表、状态机、数据权限、审核流程全部无法验证。

---

## 5. 关键接口设计

### 5.1 接口规范

#### 5.1.1 统一路径

所有业务接口统一前缀：`/citms/{module}/{action}`

#### 5.1.2 统一返回结构

复用若依原生 `AjaxResult`：

| 字段 | 类型 | 说明 |
|---|---|---|
| `code` | int | 0 成功 / 500 失败 / 401 未认证 / 403 无权限 |
| `msg` | string | 提示信息 |
| `data` | object | 业务数据 |

列表接口复用若依原生 `TableDataInfo`：

| 字段 | 类型 | 说明 |
|---|---|---|
| `code` | int | 同上 |
| `msg` | string | — |
| `rows` | array | 当前页数据 |
| `total` | long | 总记录数 |

#### 5.1.3 分页参数

沿用若依 `BaseController.startPage()`：请求参数 `pageNum`（默认 1）、`pageSize`（默认 10），可选 `orderByColumn`（排序字段）、`isAsc`（asc/desc）。

#### 5.1.4 权限注解

- 功能权限：`@RequiresPermissions("citms:invest:list")`
- 数据权限：`@DataScope(deptAlias = "i", userAlias = "i")`，XML 中拼接 `${params.dataScope}`（主表别名须为 `i`，如 `FROM citms_xxx i`；若依 `sys_*` 框架表沿用 `d`/`u`）

#### 5.1.5 日志注解

`@Log(title = "招商引资项目", businessType = BusinessType.INSERT)`

### 5.2 接口清单

> 仅列出关键接口（约 60 个），CRUD 类的标准接口按同模式扩展即可。

#### 5.2.1 招商引资项目 `/citms/invest`

| 方法 | 路径 | 权限标识 | 说明 |
|---|---|---|---|
| GET | `/list` | `citms:invest:list` | 分页列表（含搜索/筛选/排序） |
| GET | `/{projectId}` | `citms:invest:query` | 详情 |
| POST | `/add` | `citms:invest:add` | 新增（提交或存草稿，由 `submitFlag` 区分） |
| PUT | `/edit` | `citms:invest:edit` | 编辑（内部做关键字段 diff） |
| DELETE | `/{projectIds}` | `citms:invest:remove` | 逻辑删除（仅管理员） |
| PUT | `/changeStatus` | `citms:invest:edit` | **状态流转**（独立入口，D-04） |
| POST | `/import` | `citms:invest:import` | 导入（两段式：先解析预览） |
| POST | `/import/confirm` | `citms:invest:import` | 导入确认写库 |
| POST | `/export` | `citms:invest:export` | 导出 |
| GET | `/import/template` | `citms:invest:import` | 下载导入模板 |
| GET | `/changeHistory/{projectId}` | `citms:invest:query` | 变更历史 |

> `construct`（`/citms/construct`）、`land`（`/citms/land`）、`tax`（`/citms/tax`）同构，权限标识相应替换。土地与税务本期**不提供 add/edit 接口**（D-14），仅 list / detail / import / export。

#### 5.2.2 审核引擎 `/citms/audit`

| 方法 | 路径 | 权限标识 | 说明 |
|---|---|---|---|
| GET | `/pendingList` | `citms:audit:list` | 待审核列表（含新增与修改两类） |
| GET | `/list` | `citms:audit:list` | 全部审核单（含已通过/已驳回） |
| GET | `/{auditId}` | `citms:audit:query` | 审核单详情 |
| GET | `/changeDetail/{auditId}` | `citms:audit:query` | ★ 变更前后对比明细 |
| PUT | `/approve` | `citms:audit:approve` | 通过（合并变更值到主表） |
| PUT | `/reject` | `citms:audit:approve` | 驳回（校验原因 ≥10 字） |
| GET | `/pendingCount` | `citms:audit:list` | 待审核数量（首页待办） |
| GET | `/todoList` | `citms:audit:list` | 我的待办（首页日历用） |

#### 5.2.3 数据中心 `/citms/datacenter`

| 方法 | 路径 | 权限标识 | 说明 |
|---|---|---|---|
| GET | `/invest/list` | `citms:datacenter:list` | 招商项目库（只读） |
| GET | `/construct/list` | `citms:datacenter:list` | 建设项目库（只读） |
| GET | `/land/list` | `citms:datacenter:list` | 土地出让库（只读） |
| GET | `/{bizType}/{id}` | `citms:datacenter:query` | 详情 |
| POST | `/{bizType}/export` | `citms:datacenter:export` | 导出当前筛选结果 |

#### 5.2.4 数据统计 `/citms/stat`

| 方法 | 路径 | 权限标识 | 说明 |
|---|---|---|---|
| GET | `/investKpi` | `citms:stat:list` | 招商分析 KPI 卡片 |
| GET | `/investTrend` | `citms:stat:list` | 招商趋势（月度，1-12 月） |
| GET | `/taxDetail` | `citms:stat:list` | 纳税详情表（按企业汇总） |
| GET | `/constructKpi` | `citms:stat:list` | 建设分析 KPI |
| GET | `/constructProgress` | `citms:stat:list` | 进度区间分布 |
| GET | `/industryAnalysis` | `citms:stat:list` | 行业建设分析 |
| GET | `/landKpi` | `citms:stat:list` | 土地分析 KPI |
| GET | `/landTrend` | `citms:stat:list` | 出让趋势（面积/金额） |
| GET | `/landUsage` | `citms:stat:list` | 用途结构占比 |

#### 5.2.5 首页 `/citms/home`

| 方法 | 路径 | 权限标识 | 说明 |
|---|---|---|---|
| GET | `/kpiCards` | 全部角色 | 首页 KPI 卡片（按企业类型筛选） |
| GET | `/todoCount` | 全部角色 | 待办计数（待审核 + 待更新，D-28） |
| GET | `/todoCalendar` | 全部角色 | 待办日历数据（D-27） |
| GET | `/charts` | 全部角色 | 首页图表数据 |

#### 5.2.6 通知公告 `/citms/notice`

| 方法 | 路径 | 权限标识 | 说明 |
|---|---|---|---|
| GET | `/list` | `citms:notice:list` | 公告列表 |
| GET | `/{noticeId}` | `citms:notice:query` | 详情 |
| POST | `/publish` | `citms:notice:publish` | 发布（富文本经 Jsoup 清洗） |
| PUT | `/withdraw/{noticeId}` | `citms:notice:publish` | 撤回 |
| GET/POST/PUT/DELETE | `/type/**` | `citms:notice:type` | 公告类型管理 |
| GET | `/unreadCount` | 全部角色 | 未读消息数 |

#### 5.2.7 附件 `/citms/file`

| 方法 | 路径 | 权限标识 | 说明 |
|---|---|---|---|
| POST | `/upload` | `citms:file:upload` | 上传（校验大小/格式/数量） |
| **GET** | `/download/{attachmentId}` | `citms:file:download` | ★ **走接口鉴权下载**，禁止直链 |
| DELETE | `/{attachmentId}` | `citms:file:remove` | 删除 |
| GET | `/list/{bizType}/{bizId}` | `citms:file:query` | 业务附件列表 |

#### 5.2.8 后台管理扩展 `/citms/admin`

| 方法 | 路径 | 权限标识 | 说明 |
|---|---|---|---|
| GET/PUT | `/dataScope/**` | `citms:admin:datascope` | ★ 数据范围配置（PRD 缺此页面，D-08） |

用户、部门、角色、菜单、字典、日志**全部沿用若依原生接口**（`/system/**`），不重复开发。

#### 5.2.9 回收站 `/citms/recycle`

| 方法 | 路径 | 权限标识 | 说明 |
|---|---|---|---|
| GET | `/list` | `citms:recycle:list` | 回收站列表（仅管理员） |
| GET | `/{recycleId}` | `citms:recycle:query` | 删除快照详情 |
| PUT | `/restore/{recycleId}` | `citms:recycle:restore` | 恢复 |
| DELETE | `/purge/{recycleId}` | `citms:recycle:purge` | 彻底清空 |

### 5.3 关键流程时序：修改审核

```
[前端] 用户编辑已通过的项目，点击"提交更新"
   │
   ├─ POST /citms/invest/edit  {projectId, ...changedFields, applyReason}
   │
[后端] InvestServiceImpl.edit()
   ├─ 1. 校验数据权限：当前用户是否有权编辑该数据（reporter_id / dept）
   ├─ 2. 校验审核状态：已通过才可发起变更（草稿可直改，待审核不可改）
   ├─ 3. 逐字段 diff：比对提交值与主表现值 → 得到变更集
   ├─ 4. 查 biz_key_field_config：标记每个变更字段是否 is_key_field
   ├─ 5. 分支：
   │     ├─ 变更集为空        → 返回"未检测到变更"
   │     ├─ 无关键字段        → 直接 UPDATE 主表 + 写 biz_change_detail(apply_status=DIRECT) → 返回成功
   │     └─ 含关键字段        → 写 biz_change_detail(apply_status=PENDING)
   │                            + 写 biz_audit_record(status=PENDING, apply_type=MODIFY)
   │                            → 返回"已提交审核"
   │
[前端] 审核员打开待审核列表 → 点击详情
   │
   ├─ GET /citms/audit/changeDetail/{auditId}
   │
[后端] 返回 [{fieldName:"项目总投资", oldValueText:"5,000万元", newValueText:"8,000万元", isKeyField:"1"}, ...]
   │
[前端] ChangeCompare.vue 渲染成"原值 → 新值"两列对比表
   │
   ├─ 点击"通过" → PUT /citms/audit/approve {auditId, auditOpinion}
   │     [后端] ① 校验非本人上报 ② 读 biz_change_detail 全部明细
   │            ③ 逐字段 UPDATE 主表 ④ 明细置 EFFECTED ⑤ 审核单置 PASS ⑥ 记操作日志
   │
   └─ 点击"驳回" → PUT /citms/audit/reject {auditId, auditOpinion}
         [后端] ① 校验意见 ≥10 字符 ② 明细置 VOID ③ 审核单置 REJECT
                ④ reject_count +1 ⑤ 主表**不动** ⑥ 给申请人发站内消息
```

### 5.4 错误码约定

| code | 含义 | 前端处理 |
|---|---|---|
| 0 | 成功 | 提示后刷新 |
| 401 | 未登录或会话过期 | 跳转若依登录页 |
| 403 | 无权限 | 提示"您没有权限执行此操作" |
| 500 | 业务异常 | 展示 `msg` |
| 601 | 数据已被他人修改（并发冲突） | 提示刷新后重试 |
| 602 | 状态流转不允许 | 展示 `msg`（含允许的目标状态） |
| 603 | 已提交数据不可直接修改 | 提示走信息校对模块 |
| 604 | 不能审核自己上报的数据 | 提示并禁用按钮 |
| 605 | 导入校验失败 | 展示错误明细并可下载报告 |
| 606 | 草稿数量达上限 | 提示清理草稿 |

---

## 6. 实施步骤与开发顺序规划

### 6.1 总体原则

1. **数据库先行，且定稿后冻结**——这是 AI 编码模式下最重要的门禁；
2. **招商项目作为样板模块先做**，后续三个业务模块复用其成果；
3. **每个阶段结束必须"点得通"，不接受"看起来对"**；
4. **一次只做一个模块**，做完验收完再做下一个，避免 AI 上下文混乱。

### 6.2 阶段划分

| 阶段 | 名称 | 任务 | 产出 / 验收标准 | 工期 |
|---|---|---|---|---|
| **P0** | 环境校验 | 确认 MySQL 3307 可连、`ry` 库 32 张表完好、`start-all.sh` 能拉起 8080、Node 可用 | 浏览器打开 `localhost:8080`，用 admin/admin123 登录成功 | 0.5 天 |
| **P1** | ★ 数据库设计定稿 | 编写完整建表 SQL；灌入字典/部门/角色/菜单/演示用户；**冻结表结构** | 执行 SQL 无报错；字典 15 类可查；6 种角色可登录；**输出《表结构清单》文档** | 1 天 |
| **P2** | 前端脚手架 | 建 `citms-ui` 工程；配置 Vite 代理；对接若依登录；实现布局/路由/请求封装/字典工具 | 前端 5173 可访问；代理转发后能拿到若依用户信息；**Cookie 会话可用** | 1 天 |
| **P3** | 系统基础 | 菜单树渲染、按钮权限、数据范围配置页、金额/状态/字典三个公共组件 | 用不同角色登录，看到不同菜单；无权限按钮自动隐藏 | 1 天 |
| **P4** | ★ 审核引擎 | 审核单、变更明细、diff 引擎、关键字段配置、状态流转配置、超时提醒任务 | 能提交变更、能看到前后对比、能通过/驳回、主表在通过前不变 | 2 天 |
| **P5** | 招商项目 | 上报表单（10 组）、列表、详情、编辑、状态机、导入、导出 | 完整走通"填报→提交→审核→入库→数据中心可见" | 2 天 |
| **P6** | 建设项目 | 同 P5，含父子关联与"从招商带入" | 同上；父子关联正常 | 1.5 天 |
| **P7** | 土地 + 税务 | 列表、导入、导出、详情（上报按钮置灰） | 导入 500 条成功；错误行可下载报告；税务三元组唯一生效 | 1.5 天 |
| **P8** | 数据中心 + 统计 + 首页 | 三库只读、高级筛选、三个分析页、KPI、图表、日历、待办 | 每个图表有数据；KPI 与业务数据对得上；切换企业类型筛选生效 | 2.5 天 |
| **P9** | 公告 + 附件 + 回收站 | 富文本（XSS 清洗）、类型管理、站内消息、附件鉴权下载、回收站恢复 | 粘贴脚本到公告不执行；附件需登录才能下载；删除可恢复 | 1.5 天 |
| **P10** | 联调 + 演示数据 + 自查 | 造覆盖全状态的演示数据；跑完 6.7 自查清单；补文档 | 自查清单 18 项全通过 | 2 天 |
| | **合计** | | | **约 16.5 天** |

> 说明：以上为 AI 辅助单人开发的**有效工作日**估算（已按 AI 提效 30%~40% 折算）。若中途 AI 频繁返工，实际可能到 20~25 天。

### 6.3 AI 编码的提示词策略与质量门禁

#### 6.3.1 每个模块开工前的固定提示词模板

```
背景：我在 RuoYi 4.8.3（非分离版，Spring Boot 4.0.3 + MyBatis + Shiro + EhCache）
     上开发"综合治税系统"。数据库是 MySQL 5.7，端口 3307，库名 ry。

硬约束（不得违反）：
1. 只新增文件到 com.ruoyi.citms 包，不得修改 com.ruoyi.system / framework / common 下任何现有文件
2. 除 Jsoup 外不得引入新依赖（未引入 EasyExcel，导入导出复用若依 ExcelUtil，见 §0.4.5）
3. SQL 必须是 MySQL 5.7 语法：禁止 CTE（WITH）和窗口函数（OVER）
4. 业务表用 citms_ 前缀，字段下划线命名（方案设计稿曾用 biz_*，实际部署名与更名项见 §0.4.1）
5. 列表查询必须用 PageHelper startPage()，不得手写 LIMIT；自定义 SQL 必须写显式 <resultMap> 逐字段映射（MyBatis 下划线转驼峰已关闭，否则字段全为 null，见 §0.4.3）
6. 金额字段一律 decimal(18,2)，单位恒为万元，展示层再换算
7. 枚举存字典编码，不存中文

本次任务：[模块名]
相关表结构：[粘贴该表的字段定义]
接口清单：[粘贴 5.2 节对应接口]
请生成：Domain / Mapper + XML / Service / Controller
```

#### 6.3.2 质量门禁（每个阶段结束时执行）

| 门禁 | 检查方式 |
|---|---|
| **编译通过** | `mvn clean package -DskipTests` 无 ERROR |
| **前端能起** | `npm run dev` 无编译错误 |
| **接口通** | 用浏览器或接口文档页逐个调通 |
| **字段核对** | 随机抽 3 个接口，核对返回字段与表字段是否一致（防 AI 字段名漂移） |
| **红线核对** | `git status` / `git diff` 确认没有修改若依原生文件 |
| **点得通** | 按该阶段的验收标准在浏览器里实际操作一遍 |

### 6.4 前端开发顺序建议

```
1. 脚手架 + 代理 + 布局（P2）
2. 公共组件：AmountText / StatusTag / DictSelect / FileUpload（P3）
   ↓ 这三个组件做完，后面每个页面都省一半代码
3. 一个标准列表页模板（查询 + 表格 + 分页 + 导出 + 导入）
   ↓ 后续所有列表页复制此模板改字段
4. 招商上报表单（P5，最复杂，样板）
5. 审核对比组件 ChangeCompare（P4）
6. 其余页面按模板批量产出
```

### 6.5 本地启动方式

沿用现有脚本，扩展前端启动：

| 服务 | 端口 | 启动 |
|---|---|---|
| MySQL 5.7 | 3307 | `start-all.sh`（已包含） |
| RuoYi 后端 | 8080 | `start-all.sh`（已包含，带 `--server.port=8080`） |
| citms-ui 前端 | 5173 | `cd citms-ui && npm run dev` |

**使用顺序**：先跑 `start-all.sh` → 浏览器访问 `localhost:8080` 用 admin 登录一次（拿到 Session Cookie）→ 再访问 `localhost:5173` 即可免登录进入业务系统。

> ⚠️ 若浏览器配了 HTTP 代理，必须把 `localhost` / `127.0.0.1` 加入"不代理"列表，否则会 502。

### 6.6 Vite 代理配置要点

`citms-ui/vite.config.js` 中需要配置：

- 开发服务器端口 `5173`；
- 代理前缀 `/dev-api` → 目标 `http://localhost:8080`，开启 `changeOrigin`；
- Axios 基础路径设为 `/dev-api`，并开启 `withCredentials`（携带 Cookie，这是复用 Shiro Session 的关键）。

### 6.7 本地可运行自查清单（18 项）

| # | 检查项 | 预期结果 |
|---|---|---|
| 1 | 后端启动无报错，接口文档页可打开 | 看到接口清单 |
| 2 | 前端 5173 可访问，左侧菜单按角色显示 | 上报员看不到审核管理/后台管理 |
| 3 | 用 6 种角色分别登录，菜单与按钮各不相同 | 权限矩阵（PRD 4.2）生效 |
| 4 | 上报一条招商项目，点"保存"→ 列表显示"未提交"；再提交 → 变"待审核" | 草稿/提交流程通 |
| 5 | 切换到审核专员（**跨部门**），待审核列表能看到该条 | 审核专员特殊数据权限（D-08） |
| 6 | 审核通过 → 数据中心能查到 | 入库成功 |
| 7 | 审核驳回 → 驳回原因少于 10 字时提交被拦 | 校验生效 |
| 8 | 编辑已通过项目：改"项目总投资"→ 产生待审核；只改非关键字段 → 直接生效 | 关键字段 diff（D-04） |
| 9 | 审核详情能看到"原值 → 新值"逐字段对比 | 变更明细表生效 |
| 10 | 把项目从"完结"改为"在谈" → 被拒绝；从"暂停"恢复 → 成功恢复到原状态 | 状态机 + prev_status（D-02） |
| 11 | 导入含 3 行错误的 Excel → 显示"成功 X / 失败 3"，能下载错误报告 | 两段式导入（D-10） |
| 12 | 导出 1 万条 → 15 秒内出文件 | 性能达标 |
| 13 | **上报员 A 手动改浏览器地址里的数据 ID，尝试看上报员 B 的数据 → 被拦截** | ★ 越权防护（最重要） |
| 14 | 发布公告时粘贴一段脚本 → 保存后查看，脚本不执行 | XSS 清洗生效 |
| 15 | 操作日志能查到所有操作，且**没有删除按钮** | 审计留痕 |
| 16 | 删除一条数据 → 回收站可见 → 能恢复 | 逻辑删除 + 回收站 |
| 17 | 首页 KPI 与统计页数字对得上 | 口径一致（D-01） |
| 18 | 金额显示：5000 万 → "5,000万元"，1.5 亿 → "1.50亿元"；**按金额排序时 1.5 亿排在 5000 万之后** | 单位与排序（易错点） |

### 6.8 交付物清单

| # | 交付物 | 说明 |
|---|---|---|
| 1 | 完整建表 SQL | 含新增表、字典初始化、演示数据 |
| 2 | 《表结构清单》文档 | 每张表的字段说明，与代码同步 |
| 3 | 后端源码 | `com.ruoyi.citms` 全部代码 |
| 4 | 前端源码 | `citms-ui` 工程 |
| 5 | 接口清单 | 建议用接口文档自动生成 |
| 6 | 启动说明 | 三步启动法 + 常见问题（代理、端口、重启） |
| 7 | 决策记录 | 附录 A 的 32 条裁决，代码中 `// DECISION-D-xx` 可检索 |
| 8 | 自查清单执行结果 | 6.7 节 18 项的实测记录 |

---

## 7. 风险点识别与应对措施

### 7.1 技术风险

| # | 风险 | 概率 | 影响 | 应对措施 |
|---|---|---|---|---|
| T-1 | **MySQL 5.7 不支持 CTE/窗口函数**，统计 SQL 写错 | 高 | 高 | 2.7 节给出禁用清单 + 5.7 兼容写法模板；**所有统计 SQL 生成后立即在数据库里跑一遍验证** |
| T-2 | 若依非分离版 Controller 返回视图，REST 化需要做改造 | 中 | 中 | **只新增 `@RestController`，不改任何现有 Controller**（红线 R-6） |
| T-3 | Shiro 会话与前端跨域 Cookie 不通 | 中 | 高 | Vite 代理 + `withCredentials`；**先在 P2 阶段验证通过再往下做**，不带着疑问前进 |
| T-4 | MyBatis（非 Plus）需手写大量 XML | 高 | 中 | 用若依 `ruoyi-generator` 代码生成器生成骨架，再手工补充业务 SQL |
| T-5 | 数据权限 `DataScopeAspect` 拼接 SQL 遗漏 | 中 | **极高**（数据泄露） | 每个列表接口必须回归测试第 13 项越权检查；数据权限用统一注解，不手写 WHERE |
| T-6 | 金额单位混乱导致统计/排序错误 | 中 | 高 | 存储恒为万元；**排序与汇总一律在后端按万元做**，前端只负责展示；`AmountText` 单一组件统一渲染 |
| T-7 | 编号并发重号 | 中 | 中 | `sys_sequence` 用原子 UPDATE 自增（4.3.9），禁止"查最大值 +1" |
| T-8 | 状态机与关键字段审核叠加冲突 | 中 | 中 | 状态变更走独立入口（D-04），与表单编辑完全分离 |
| T-9 | Spring Boot 4.0.3 端口绑定异常（已知历史问题） | 低 | 中 | 端口配置已外置到 `config/application.properties`，启动必须带 `--server.port=8080` |
| T-10 | EhCache 缓存导致改了数据不生效 | 中 | 低 | 改菜单/字典后重启应用；业务数据不走缓存 |
| T-11 | 附件直链可下载（越权） | 中 | **高** | 下载强制走 `/citms/file/download/{id}` 接口鉴权，上传目录不对外暴露 |
| T-12 | 富文本存储型 XSS | 中 | **高** | 后端 Jsoup 白名单清洗后再入库（双保险：前端展示时也做转义） |

### 7.2 AI 编码模式特有风险

| # | 风险 | 概率 | 影响 | 应对措施 |
|---|---|---|---|---|
| A-1 | **AI 前后两次生成的字段名/结构不一致** | 高 | 高 | **数据库先行冻结**（P1 阶段）；每次生成前把表结构贴给 AI；每模块结束做字段核对 |
| A-2 | AI 擅自修改若依框架文件 | 高 | 高 | 红线 R-1 写进每个提示词；每阶段用 `git diff` 核对 |
| A-3 | AI 引入新依赖引发冲突 | 中 | 高 | 红线 R-2：只允许引入 Jsoup 一个新依赖（EasyExcel 未引入） |
| A-4 | AI 生成的 SQL 用了 MySQL 8 语法 | 高 | 高 | 提示词模板固定加一句"MySQL 5.7，禁止 CTE 和窗口函数"；生成后立即执行验证 |
| A-5 | 错误累积到后期才暴露 | 高 | 高 | 每阶段设置可执行验收点；**发现问题立即回退到上一个通过点**，不在错误之上继续叠加 |
| A-6 | 代码量膨胀后 AI 上下文丢失 | 高 | 中 | 一次只做一个模块；每个模块独立给完整上下文（表结构 + 接口清单 + 红线） |
| A-7 | AI 生成的代码没有注释、难以维护 | 中 | 中 | 提示词要求：关键决策处加 `// DECISION-D-xx` 注释；类与方法必须有 Javadoc |

### 7.3 需求与范围风险

| # | 风险 | 概率 | 影响 | 应对措施 |
|---|---|---|---|---|
| B-1 | **无需求方确认，决策可能与真实业务不符** | 高 | 中 | 全部 32 条裁决记录在附录 A，**每条标注决策依据**；代码中 `// DECISION-D-xx` 可检索；将来需求方到位后可按编号逐条推翻 |
| B-2 | PRD 中"示例数值"被误当成真实基准 | 高 | 中 | D-01 明确口径；**所有 KPI 以实际业务数据计算为准**，UI 上不出现任何 PRD 示例数字 |
| B-3 | 演示数据不足导致功能看起来"没做完" | 中 | 中 | P10 阶段专门造数，覆盖全部状态；这是验收的前置条件 |
| B-4 | 范围蔓延（V1.3 的两个表单被临时要求加进来） | 中 | 中 | 坚持 P1 冻结的表结构；V1.3 加表单时**只加前端表单组件**，表结构已预留 |
| B-5 | 若依自带功能（在线用户、系统监控等）干扰业务演示 | 中 | 低 | 在 `sys_menu` 里隐藏无关菜单（`visible='1'`），改完重启 |

### 7.4 环境与运维风险

| # | 风险 | 概率 | 影响 | 应对措施 |
|---|---|---|---|---|
| E-1 | MySQL 端口 3307 非常规，容易配错 | 中 | 中 | 本文档 0.2 节固定记录；提示词模板里写明 3307 |
| E-2 | 重启机器后服务需手动拉起 | 高 | 低 | `start-all.sh` 已就绪；本文档附录 B 记录命令 |
| E-3 | 旧 MySQL 8 开机自启占用 3306 | 中 | 低 | 当前用 3307 规避，功能不受影响 |
| E-4 | 浏览器 HTTP 代理导致 localhost 502 | 中 | 中 | 将 `localhost`/`127.0.0.1` 加入不代理列表（历史已踩过此坑） |
| E-5 | 上传目录 `~/ruoyi/uploadPath` 未创建 | 中 | 低 | 首次启动前 `mkdir -p ~/ruoyi/uploadPath` |

---

## 8. 版本管理与协作规范

### 8.1 为什么在 Vibe Coding 模式下版本管理是刚需

AI 编码最大的风险是**错误悄悄累积**：AI 改错了框架文件、删掉了能用的代码、把字段改名了——这些在无人评审的情况下，往往要到几个模块之后才被发现，那时已经无法定位是哪一步引入的。

版本管理提供的三样东西，恰好是这个模式的解药：

| 能力 | 解决什么问题 |
|---|---|
| **随时可回滚** | AI 改坏了，一条命令退回上一个能跑的状态 |
| **看得见改了什么** | 每阶段结束后 `git diff` 核对，防止 AI 违反红线 R-1（改框架文件） |
| **阶段里程碑** | 每个阶段打一个 tag，形成明确的"已知可用"基线 |

> 📌 **没有版本管理就开做，相当于在悬崖边开车不系安全带。** 这是本项目投入产出比最高的一件事，成本几乎为零。

### 8.2 仓库结构决策：单仓库

| 方案 | 说明 | 取舍 |
|---|---|---|
| **A. 单仓库**（推荐） | 仓库根 = `/Users/chen_mac/WorkBuddy/2026-08-27-10-52-31`，包含 `RuoYi-4.8.3` + `citms-ui` + 启停脚本 + 文档 | ✅ **采用** |
| B. 前后端双仓库 | 各自独立仓库 | ✗ 单人开发下，两个仓库意味着两次提交、两次回滚，徒增出错概率 |

**采用单仓库的三条理由**：
1. 本项目是单人 + AI 开发，不存在多人协作冲突，拆分仓库没有收益；
2. 后端、前端、数据库脚本、部署说明**本就需要同步演进**，放在一个仓库里能保证"任何一个历史时刻的快照都能完整跑起来"；
3. 对不熟悉命令行的使用者，**一个仓库 = 一个 `git status` 看全部状态**，心智负担最低。

### 8.3 敏感信息管控（★ 最重要的一节）

本项目是**政务系统**，且配置文件里含有数据库密码。推送到 GitHub 前必须确保以下文件**不入库**：

| 文件 / 目录 | 是否入库 | 原因 |
|---|---|---|
| `application-druid.yml` | ❌ **不入库** | 含数据库 root 密码 |
| `application-druid.yml.example` | ✅ 入库 | 脱敏模板，供他人还原配置 |
| `citms-ui/.env*` | ❌ 不入库 | 前端环境变量可能含密钥 |
| `~/ruoyi/uploadPath` | ❌ 不入库 | 用户上传的附件（可能含敏感材料） |
| `logs/`、`target/`、`node_modules/` | ❌ 不入库 | 构建与运行时产物 |
| 建表 SQL、演示数据 | ✅ 入库 | **演示数据须为虚构数据，不得使用真实企业与纳税人信息** |

**已内置的防护**：
- 仓库根 `.gitignore` 已排除上述敏感文件；
- 已生成 `application-druid.yml.example` 脱敏模板。

> 🔴 **两条必须遵守的纪律：**
> 1. **GitHub 仓库必须设为 Private（私有）**。政务项目代码与业务数据不得公开。
> 2. **演示数据一律虚构**。若要导入真实企业进行验证，导入后不要提交数据库备份文件。

**另需留意的一处弱口令**：`application-druid.yml` 中 Druid 监控台账号为 `ruoyi/123456`，这是若依默认口令。本地开发无妨，但**将来若部署到服务器，必须先修改**（否则任何人可访问 `/druid` 监控台）。

### 8.4 分支与提交策略

**采用"单主干 + 阶段标签"，不用复杂分支模型。**

理由：单人 + AI 开发，GitFlow 那套 develop/release/hotfix 分支只会增加操作负担，而对防错毫无帮助。

```
master ─●─────●─────●─────●─────●──────▶   （线上默认分支为 master）
        │     │     │     │     │
       v0.0  v0.1  v0.2  v0.3  v0.4
      基线   P1    P2    P3    P4
      提交   数据库 前端   系统   审核
                   脚手架 基础   引擎
```

**标签命名**：`v0.0-baseline`、`v0.1-P1-db`、`v0.2-P2-frontend`、`v0.3-P3-system`……与第 6 章的阶段一一对应。

**提交时机（三条规则）**：

| 时机 | 动作 | 说明 |
|---|---|---|
| 开始新阶段前 | `git add -A && git commit` | 确保动手前有一个可回滚的干净点 |
| 阶段通过验收 | `git tag v0.x-Px-xxx` | 冻结一个"已知可用"的版本 |
| AI 生成一大段代码后 | `git diff` 检查一遍 | 核对是否违反红线 R-1（动了框架文件） |

**提交信息模板**：

```
[阶段] 简述做了什么

例：
[P1] 新增 biz_ 业务表与字典初始化数据
[P5] 招商项目上报表单与列表
[fix] 修复金额排序未按万元归一化的问题
```

### 8.5 常用命令速查（尤其是回滚）

```bash
# ── 日常 ──────────────────────────────────
git status                    # 看当前改了哪些文件
git diff                      # 看具体改了什么内容（AI 生成后必看）
git add -A                    # 暂存全部改动
git commit -m "[P1] 说明"      # 提交
git log --oneline -10         # 看最近 10 次提交
git tag                       # 看所有阶段标签

# ── 回滚（最重要）──────────────────────────
git checkout -- <文件名>       # 撤销某个文件未提交的改动
git reset --hard HEAD          # 撤销全部未提交的改动（回到上次提交）
git reset --hard v0.1-P1-db    # 强行回到某个阶段标签的状态
git revert <commit-id>         # 撤销某次已提交的改动（保留历史）

# ── 与 GitHub 同步 ─────────────────────────
git push origin master         # 推送到 GitHub
git push origin --tags         # 推送标签
git pull origin master         # 拉取远程更新
```

> ⚠️ `git reset --hard` 会**丢弃所有未提交的改动**，执行前先确认没有需要保留的内容。这正是"每个阶段先提交"的意义——它给你一条后悔的路。

### 8.6 与 GitHub 对接（✅ 已完成）

| 步骤 | 状态 |
|---|---|
| 1. 本机安装 git | ✅ 已完成（用户安装 Xcode 命令行工具后，系统 git 2.37.1 恢复可用；曾尝试的 brew 安装因无 macOS 12 bottle + 编译器同为损坏 shim 而失败，未采用） |
| 2. GitHub 仓库 | ✅ 已完成：`github.com/kg210532/CITMS_Zhzs_Management`，**已设为私有**，默认分支 `master` |
| 3. 本地初始化并首次推送 | ✅ 已完成（2026-08-31）：基线提交 `bdf14d6`，标签 `v0.0-baseline`，远程 master 已被强制覆盖（旧的自研版项目废弃） |
| 4. 认证方式 | ✅ **SSH 密钥**（`~/.ssh/id_ed25519`，已注册到 GitHub 账号 kg210532；推送走 SSH，无需输密码）。注意：本机 Clash 代理对 github.com 的 HTTPS POST 超时，**推送必须走 SSH**，勿改回 HTTPS 远程地址 |

**仓库实际信息（2026-08-31 建成）**：

```bash
# 远程地址（SSH 方式，勿改 HTTPS）
git@github.com:kg210532/CITMS_Zhzs_Management.git

# 远程引用
refs/heads/master      → bdf14d6  （与本地一致）
refs/tags/v0.0-baseline → bdf14d6

# 日常推送
git push origin master
git push origin --tags
```

> 📌 **第一次提交务必在写任何业务代码之前完成。** 这一步提交的"纯净基线"，是整个项目最重要的回滚点。

### 8.7 AI 编码场景下的三条铁律

| # | 铁律 | 理由 |
|---|---|---|
| 1 | **每个阶段开工前先提交一次** | AI 出错时可精确退回到阶段起点，而不是退回到几天前 |
| 2 | **AI 生成后先 `git diff` 再测试** | 一眼看出 AI 是否偷偷改了若依框架文件（红线 R-1） |
| 3 | **编译通过、点得通才打 tag** | tag 代表"已知可用"，不能是"看起来完成了" |

### 8.8 版本管理现状（✅ 全部完成，2026-08-31）

| 项目 | 状态 |
|---|---|
| Git | ✅ 系统自带 git 2.37.1 可用（Xcode 命令行工具已修复） |
| 仓库根 `.gitignore` | ✅ 已创建并验证（密码配置/构建产物/会话数据均不入库） |
| 脱敏配置模板 | ✅ 已创建（`application-druid.yml.example`） |
| 若依自带 `.gitignore` | ✅ 存在（管 target/ 与 IDE 文件） |
| 本地仓库 | ✅ 已初始化，分支 `master`，基线提交 `bdf14d6` |
| GitHub 私有仓库 | ✅ 已转为私有（匿名 API 已返回 404） |
| SSH 推送认证 | ✅ `~/.ssh/id_ed25519` 已注册到 kg210532，免密推送可用 |
| 基线标签 | ✅ `v0.0-baseline` 已推送至远程 |
| 旧项目清理 | ✅ 远程 master 已强制覆盖（旧的自研版提交残留在底层，不影响使用） |

---

## 附录 A 需求歧义决策速查表

| 编号 | PRD 位置 | 冲突/模糊点 | 裁决 | 推翻方式 |
|---|---|---|---|---|
| D-01 | 2.2.7 | "累计" vs "本年度累计" | 默认历史累计 + 页面时间筛选 | 改 KPI 接口的默认时间窗参数 |
| D-02 | 3.4 / 6.3.1 | 逆向恢复无来源状态 | 增 `prev_status` 字段 | 改为读变更明细表推导 |
| D-03 | 6.2 / B-02 | 父子字段联动未定义 | 不联动，一键带入；统计以父为准 | 加联动触发器 |
| D-04 | 3.5 | 关键字段清单三方不一致 | 以实体字段重定义；状态变更独立入口 | 改 `biz_key_field_config` 表数据即可 |
| D-05 | 8.2 | 税务唯一性矛盾 | 三元组唯一 | 改唯一索引 |
| D-06 | 2.2.7 | 企业与税务无法关联 | 新增 `biz_enterprise` 主数据 | — |
| D-07 | 4.6 / C-04 | 企业类型无落点 | 存 `biz_enterprise`，逗号分隔多值 | 改单值枚举 |
| D-08 | 5.2 / 5.5 | 权限维度与 `input_unit` 不匹配 | 按上报人部门过滤；普通查看员按区域 | 加映射表改造 |
| D-09 | 3.2.2 | 导入是否需审核 | 导入即已通过，标记 `source` | 改为生成待审核单 |
| D-10 | 3.2.2 | 部分导入交互未定义 | 两段式 | 改一段式 |
| D-11 | 3.4 / F-02 | 归档触发与可见性 | 状态变更时同步置位；数据中心仍可见 | — |
| D-12 | 6.3.1 / 7.5.2 | 驳回是否自动转草稿 | 保持"已驳回" | 改为自动转草稿 |
| D-13 | 3.5 / F-03 | 税务信息校对是否本期做 | 本期不做 | — |
| D-14 | 2.2.3(3) | 土地模块本期边界 | 列表 + 导入 + 导出 + 详情 | 补表单即可扩展 |
| D-15 | 3.4 | 编号生成时机 | 提交时生成，当日全局递增 | — |
| D-16 | 3.2.1 | 草稿上限维度 | 每用户每类型 100 条，超限禁止新建 | 改自动清理 |
| D-17 | 2.2.5 | 公告接收人范围 | 全员 | 加范围配置 |
| D-18 | 2.2.7 | "缴纳占比"无定义 | 区级入库额 / 全口径纳税额 | 改分子分母 |
| D-19 | 2.2.7(2) | 建设项目缺行业/进度字段 | 新增两字段 | — |
| D-20 | 2.2.7(3) | 溢价率无起始价 | 本期不实现该指标 | 补起始价字段 |
| D-21 | 2.2.3(1) | "公司注册名" vs `company_name` | 同一字段，改必填 | — |
| D-22 | 2.2.3(1) | 列头"亿元"违反动态单位 | 列头动态显示单位 | — |
| D-23 | 2.2.6(1) | "项目土地出让情况"无字段 | 关联派生"已出让 X 宗" | — |
| D-24 | 9.1 / 9.4 | 导出"无限制" vs 性能 | 上限 5 万条 | — |
| D-25 | 6.1.13 | 回收站恢复范围 | 恢复数据 + 附件，不恢复审核记录 | — |
| D-26 | 4.5 | 部门启用是否级联恢复用户 | 不自动恢复，提供批量手动启用 | — |
| D-27 | 2.2.2 | 日历"待办"未定义 | 只展示审核待办日期分布 | 新增日程实体 |
| D-28 | 2.2.2 | "待更新"未定义 | 我的草稿 + 我被驳回的数据 | — |
| D-29 | 6.1.7 / E-06 | 识别代码是否允许分支后缀 | 标准 18 位，不允许后缀 | 改校验正则常量 |
| D-30 | 9.2 | 打印方式 | 浏览器打印 | 改生成 PDF |
| D-31 | 5.1 / 2.2.9 | 两套授权模型冲突 | 统一角色授权，部门继承 = 自动分配默认角色 | — |
| D-32 | 8.5 / 4.4 | 异常登录检测 vs 多终端踢出 | 本期不实现异常登录检测 | — |

---

## 附录 B 常用命令与配置速查

### B.1 服务启停

```bash
# 启动 MySQL 5.7(3307) + 若依(8080)
cd /Users/chen_mac/WorkBuddy/2026-08-27-10-52-31 && ./start-all.sh

# 停止
cd /Users/chen_mac/WorkBuddy/2026-08-27-10-52-31 && ./stop-all.sh

# 单独启动后端（必须带端口参数）
cd RuoYi-4.8.3/ruoyi-admin/target
java -jar ruoyi-admin.jar --server.port=8080

# 启动前端
cd /Users/chen_mac/WorkBuddy/2026-08-27-10-52-31/citms-ui && npm run dev
```

### B.2 数据库

```bash
# 连接数据库（注意端口 3307）
/usr/local/opt/mysql@5.7/bin/mysql -u root -ppassword -P 3307 -h 127.0.0.1 ry

# 备份
/usr/local/opt/mysql@5.7/bin/mysqldump -u root -ppassword -P 3307 -h 127.0.0.1 ry > ~/ry_backup_$(date +%Y%m%d).sql
```

### B.3 关键路径

| 用途 | 路径 |
|---|---|
| 后端工程 | `/Users/chen_mac/WorkBuddy/2026-08-27-10-52-31/RuoYi-4.8.3` |
| 业务代码 | `ruoyi-admin/src/main/java/com/ruoyi/citms`（实际在 ruoyi-admin 模块，见 §0.4.2） |
| Mapper XML | `ruoyi-admin/src/main/resources/mapper/citms` |
| 前端工程 | `/Users/chen_mac/WorkBuddy/2026-08-27-10-52-31/citms-ui` |
| 端口配置 | `ruoyi-admin/src/main/resources/config/application.properties` |
| 数据源配置 | `ruoyi-admin/src/main/resources/application-druid.yml` |
| 附件目录 | `~/ruoyi/uploadPath` |
| 日志目录 | `~/ruoyi/logs` |
| 数据库脚本 | 建议放 `/Users/chen_mac/Documents/ideaPorjiects/CITMS_Zhzs_Management/sql/` |

### B.4 环境参数速记

| 项 | 值 |
|---|---|
| MySQL | `localhost:3307` / `ry` / `root` / `password` |
| 后端 | `http://localhost:8080` / `admin` / `admin123` |
| 前端 | `http://localhost:5173` |
| JDK | `/usr/local/opt/jdk17/Contents/Home` |
| Maven | `/usr/local/opt/apache-maven-3.9.16` |
| Node | 22.22.2 |

### B.5 已知坑（历史踩过，勿重犯）

1. **端口 3307 不是 3306**
2. **启动 jar 必须带 `--server.port=8080`**
3. **浏览器代理会把 localhost 也代理掉 → 502**，需把 `localhost`/`127.0.0.1` 加入不代理列表
4. **改了 `sys_menu` 的 `visible` 后必须重启**（EhCache 菜单缓存不会自动失效）

---

**文档结束**
