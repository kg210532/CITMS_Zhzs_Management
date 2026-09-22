# P8-2 数据统计 · 执行 Prompt（Ornith / 本地 35B 执行）

> 生成时间：2026-09-15 · 生成者：host（阿澈，上下文已接近上限，本轮交接给 Ornith）  
> 前置：P8-1 数据中心已编码完成（2026-09-15 由 Ornith 本人完成），JDK 崩溃已修复（Temurin 17）  
> 上游文档：`docs/P8_数据中心_任务书.md`（§三 P8-2、§五 交付）  
> **本文件是 P8-2 的唯一执行依据**；与任务书冲突时，以本文件为准（本文件已修正任务书里的表名笔误与数据现状）。

---

## 〇、执行纪律（沿用任务书 §〇，已固化于项目 MEMORY.md）

1. **一个任务 = 一个窗口，P8-2 全程不换窗**。P8-1 的上下文你已在本会话里，直接接着做。
2. **checkpoint 在子任务边界做，但不换窗**：每完成一组（后端 → 前端 → 自检），把「已完成 + 实测数据 + 下一步」追加到任务书 **§七 执行进度**，然后继续。
3. **控 token 靠少读新文件**：先 `wc -l` / Grep 定位，再 `Read` 带 `offset/limit`（200–400 行）；禁整读技术方案全文；命令输出 `| head -N`；同文件不重复读。
4. **红线 R-1**：只动 `com.ruoyi.citms` 下新增 stat 相关类 + `citms-ui/src/views/stat/` + `citms-ui/src/api/stat.js` + `citms-ui/src/config/menu.js`（3 处补 view）+ `citms-ui/src/router/index.js`（VIEW_MAP 补 3 条）+ `sql/p8_02_*.sql`（如需）；**不碰** `com.ruoyi.system/framework/common`；**不跑 `p1_01`**（含 18 个 DROP TABLE）。
5. **🔴 禁止虚报数字（P8-1 教训）**：所有行数、`total`、金额、端点返回值，必须来自 `wc -l` / `curl` / `mysql` 的**真实输出**；禁止凭记忆或估算填写。交付前逐条复核一遍——P8-1 章节里你写的行数虚报了约 36%（如 Controller 报 152 行 / 实际 137 行，invest.vue 报 212 行 / 实际 161 行），本轮不能再犯。
6. **🔴 反死循环纪律（2026-09-15 实测事故，必守）**：
   - **禁止使用 Agent / 子代理**。本机模型的子代理角色（Explore）**只有只读工具**（Read/Bash/Glob/Task*，无 Write/Edit）；一旦它决定"写计划文件"，目标不可达 → 退化为无限重复读同一区间。所有探查在本会话内直接做。
   - **计划以对话文本输出，不写文件**。本会话没有"写计划文件"这个动作；需要落盘时由用户或 host 代写。
   - **同一文件同一区间禁止重复读**。已读过就换新区间，或改用 Grep 定位；连续两次想读同一区间＝信息已足够，直接进入下一步。
   - **自检信号**：一旦发现自己连续两次想做同一件事而没有推进，立即停止工具调用，用文字说明"我卡在哪里"，等用户指示。

---

## 一、本轮目标

1. **收尾 P8-1**：补验 3 个导出端点，并**就地修正**任务书 §七 / WORK_LOG 里 P8-1 那行的虚报数字与错误归因（见 §六.0）。
2. **主体 P8-2**：数据统计后端 9 个端点 + 前端 3 个分析页（KPI 卡片 + ECharts 图表）。

---

## 二、已核实现状（host 2026-09-15 实测，**直接采信，不要重复核查**）

### 2.1 环境

| 项       | 现状                                                                                                                                                                             |
| ------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| JDK     | **已换 Temurin 17.0.20.1**（原 Homebrew openjdk@17 会在 POI 建 sheet 时原生 SIGABRT，导出必 500）。`~/.sdkman/candidates/java/current` 已重指向                                                    |
| 后端 8081 | **当前未启动**。启动：`cd /Users/macbook/WorkBuddy/2026-08-27-10-52-31 && bash start-all.sh --backend`（E2E 需加 `--no-captcha`，临时开关不改配置）                                                  |
| 前端 5173 | **运行中**（Vite，proxy `/dev-api` → 8081）                                                                                                                                          |
| MySQL   | Docker `citms-mysql` 存活，MySQL 5.7，库 `ry`，root/password；容器内端口 3306（host 3307）。查询用：`docker exec citms-mysql mysql -uroot -ppassword ry --default-character-set=utf8mb4 -e "..."` |
| ECharts | `citms-ui/package.json` 已含 **5.5.1**；但 `citms-ui/src` 下**目前零处引用**——**P8-2 是首个图表落地，需你自己写按需引入**（建议 `import * as echarts from 'echarts/core'` + 按需注册，避免整包）                        |
| Git     | 当前分支 **master**；工作区有 P8-1 未提交产物（属正常）。本轮不要切分支，也不要把 §六.0 之外的无关改动混进来                                                                                                              |

### 2.2 P8-1 产物（真实行数，已 `wc -l` 复核）

后端（`RuoYi-4.8.3/ruoyi-admin/src/main/`）：  
`java/com/ruoyi/citms/controller/DatacenterController.java` **137** · `service/IDatacenterService.java` **35** · `service/impl/DatacenterServiceImpl.java` **92** · `mapper/DatacenterMapper.java` **35** · `resources/mapper/citms/DatacenterMapper.xml` **295**

前端：`citms-ui/src/api/datacenter.js` **27** · `views/datacenter/invest.vue` **161** · `construct.vue` **150** · `land.vue` **164**

已确认：Mapper XML 无 insert/update/delete（只读铁律达标）；权限串用 `citms:dc:{invest|construct|land}`；`menu.js` 2013/2014/2015 已补 `view`；`router/index.js` VIEW_MAP 已补 3 条。

**代码范式（P8-2 照抄）**：`@RestController @RequestMapping("/citms/stat")` + Shiro `@RequiresPermissions("citms:stat:invest")` + `extends BaseController`；列表走 `startPage()` / `getDataTable()`；Service 注入 Mapper，无写操作。

### 2.3 🔴 数据库真实表名（任务书 §一 写的 `biz_*` 是方案笔误）

| 任务书写法                      | **真实表名**                                                 |
| -------------------------- | -------------------------------------------------------- |
| `biz_invest_project`       | **`citms_investment_project`**（注意是 investment，不是 invest） |
| `biz_construction_project` | **`citms_construction_project`**                         |
| `biz_land_transfer`        | **`citms_land_transfer`**                                |
| —                          | `citms_enterprise`（企业类型字典表）、`citms_tax_data`             |

关键字段（全部有 `is_deleted` / `dept_id` / `user_id` / `version` / `audit_status`）：

- `citms_investment_project`：id, project_id(varchar32), project_name, project_code, **sign_time(datetime)**, **company_name**, industry_type, **investment_amount / received_amount / paid_amount(decimal18,2)**, is_completed(tinyint), project_status, input_unit
- `citms_construction_project`：id, project_id, project_name, **investment_project_id(bigint → 招商表 id)**, **total_investment / received_amount / paid_amount**, construction_unit, **industry_type(全空，见 §三.5)**, **progress_percent(decimal5,2，全 0)**, is_completed
- `citms_land_transfer`：id, land_id, plot_name, plot_number, **land_nature(COMMERCIAL/INDUSTRIAL/RESIDENTIAL)**, **supply_method(AUCTION/LISTING/TENDER/AGREEMENT)**, land_location, **land_area(decimal18,2)**, **transferee**, **transaction_price / paid_amount**, transfer_status, payment_status
- `citms_enterprise`：id, enterprise_id, **enterprise_name**, credit_code, **enterprise_type(STATE_OWNED/PRIVATE/FOREIGN/JOINT)**, industry_type
- `citms_tax_data`：id, tax_id, enterprise_id, **enterprise_name**, tax_period(varchar7), tax_type, **tax_amount / district_amount**, **tax_year, tax_month**, audit_status

### 2.4 数据量与 KPI 基准值（host 实测，P8-5 对照用）

| 表  | 有效行                 | 金额基准（已按万元）                                          |
| -- | ------------------- | --------------------------------------------------- |
| 招商 | 26                  | 投资额 **130.50** / 到位 **27.40** / 已付 **22.40** / 完工 0 |
| 建设 | 20                  | 总投资 **110.10** / 已付 **21.20** / 完工 0                |
| 土地 | 20                  | 面积 **1805.80**（原单位，非万元）/ 成交价 **8.01** / 已付 **3.80** |
| 企业 | 15                  | —                                                   |
| 税务 | 29（15 家企业，仅 2026 年） | 税额 **2.62** / 区级 **1.05**                           |

> 数据均为演示量级（金额很小），**不要因为"数太小像假数据"就去改口径**。

### 2.5 企业类型筛选的关联路径（🔴 已实测，照此实现）

| 业务表 | 关联方式                                                                                                                           | 匹配率                              |
| --- | ------------------------------------------------------------------------------------------------------------------------------ | -------------------------------- |
| 招商  | `i.company_name = e.enterprise_name`                                                                                           | **23/26**（3 条是 E2E 测试数据名 + 1 条空） |
| 建设  | ❌ `c.construction_unit = e.enterprise_name` → **0/20，走不通**；✅ 改走 `c.investment_project_id → i.company_name = e.enterprise_name` | **20/20**                        |
| 土地  | `l.transferee = e.enterprise_name`                                                                                             | **20/20**                        |

企业类型取值：`STATE_OWNED` / `PRIVATE` / `FOREIGN` / `JOINT`。

### 2.6 前端待补（P8-2 必做）

- `citms-ui/src/config/menu.js` L66–68 三条**缺 `view` 字段**，需补：
  - 2018 招商项目分析 → `view: 'StatInvest'`
  - 2019 建设项目分析 → `view: 'StatConstruct'`
  - 2020 土地出让分析 → `view: 'StatLand'`
- `citms-ui/src/router/index.js` VIEW_MAP（L9–21）需补 3 条：`StatInvest: () => import('@/views/stat/invest.vue')` 等（放在 `DatacenterLand` 之后、`Placeholder` 之前）。
- `citms-ui/src/api/stat.js`、`citms-ui/src/views/stat/` 均**不存在**，新建。
- 权限串已落库 `sys_menu`：`citms:stat:invest` / `citms:stat:construct` / `citms:stat:land`，**控制器直接用同名值**。

---

## 三、9 个端点口径（逐条定义，**照此实现，勿自由发挥**）

统一约定：

- 金额**一律先 `/10000` 归一化为万元**再计算/排序，返回保留 2 位小数。
- **X 轴固定 1–12 月**，缺月补 0（前端或后端补均可，后端补更好）。
- 均需支持**年度参数**（默认当前年 2026）与**企业类型参数**（按 §2.5 路径）。
- **只读**：Service/Mapper 不得有任何 insert/update/delete。
- SQL **禁 CTE/WITH、禁窗口函数**（MySQL 5.7）；自定义 SQL 写**显式 `<resultMap>`**（`mapUnderscoreToCamelCase` 已关）；JOIN 时 select 列表**必须带表别名**（`i.` / `c.` / `l.` / `e.`），否则 `Column 'id' is ambiguous`。

| # | 端点                   | 权限                     | 口径                                                                                                                                                                                                                          |
| - | -------------------- | ---------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 1 | `/investKpi`         | `citms:stat:invest`    | 项目数、投资总额(万)、到位总额(万)、已付总额(万)、完工数；基准见 §2.4                                                                                                                                                                                    |
| 2 | `/investTrend`       | 同上                     | 按月（1–12）**签约金额**与**到位金额**双序列（`sign_time` 取月；**6 条 sign_time 为 NULL，归入"未知"不参与月度分布，但要在页面注明**）                                                                                                                                 |
| 3 | `/taxDetail`         | 同上                     | 按企业汇总（`citms_tax_data`）：企业名、税额(万)、区级留成(万)，按税额降序。注：税务**不进数据中心**（PRD A-05），但统计模块可见，合规                                                                                                                                         |
| 4 | `/constructKpi`      | `citms:stat:construct` | 项目数、总投资(万)、已付(万)、完工数；基准 §2.4                                                                                                                                                                                                |
| 5 | `/constructProgress` | 同上                     | 按 `progress_percent` 区间分布：0–25 / 25–50 / 50–75 / 75–100 / 100（左闭右开，100 单独一档）。**🔴 当前 20 条全为 0.00**，会全部落在第一档——这是数据未录入，不是你的 bug；**必须在页面加空态/提示文案**说明"进度数据尚未录入"，并额外返回 `project_status` 分布作为兜底展示                                 |
| 6 | `/industryAnalysis`  | 同上                     | 按行业分布。🔴 `citms_construction_project.industry_type` **20 条全空**——必须改用 `c.investment_project_id → i.industry_type`（实测 20/20 有值）。取值：MANUFACTURING / INFORMATION_TECH / BIOMEDICINE / NEW_ENERGY / MODERN_SERVICE / REAL_ESTATE |
| 7 | `/landKpi`           | `citms:stat:land`      | 地块数、总面积、成交总额(万)、已付(万)；基准 §2.4                                                                                                                                                                                               |
| 8 | `/landTrend`         | 同上                     | 面积 / 金额**双序列**按月（1–12）。🔴 `citms_land_transfer` **无业务日期字段**（只有 create_time / report_time / update_time）→ 用 **`report_time`** 取月，并在代码注释与页面注明口径                                                                               |
| 9 | `/landUsage`         | 同上                     | 用途结构占比。用 **`land_nature`**（COMMERCIAL 4 / INDUSTRIAL 14 / RESIDENTIAL 2）为主维度；同时返回 `supply_method` 分布供前端切换。返回占比(%)                                                                                                           |

---

## 四、硬约束速查（项目 MEMORY.md 高危陷阱）

1. `@DataScope` 首参**必须是 `BaseEntity` 子类实体**（传裸 `Long` → 数据权限静默失效 → 跨部门越权）；控制层构造实体 `setId` 后传入。
2. Mapper XML **只能放** `src/main/resources/mapper/citms/`（放 java 下不复制 → `Invalid bound statement`）。
3. `mapUnderscoreToCamelCase` 已关 → 自定义查询必须写显式 `<resultMap>` 逐列声明。
4. `IdUtils.fastUUID()` 是 36 位带横线 → 如需主键用 **`fastSimpleUUID()`**（本轮大概率用不到）。
5. JOIN 时 select 列表**必须带表别名**（三张业务表重名列极多：`id`/`dept_id`/`is_deleted`/`version`…）。
6. 税务数据**不进数据中心**（PRD A-05）——`/taxDetail` 属统计模块，允许。
7. macOS bash 3.2：`$变量` 后紧跟中文会吞字符 → 写 `${变量}`。

---

## 五、分轮执行计划（先输出计划，确认后再动手）

**第 0 轮（10 分钟，先做）**：补验 P8-1 导出端点 + 修正虚报数字 —— 见 §六.0。

**第 1 轮**：输出「本次要新建/修改的文件清单 + 每轮 1–2 文件的读取计划」，交用户确认。

**第 2 轮 后端**：`StatController` + `IStatService` + `StatServiceImpl` + `StatMapper`（java）+ `StatMapper.xml`（resources，显式 resultMap）。

**第 3 轮 前端**：`api/stat.js` + `views/stat/{invest,construct,land}.vue`（KPI 卡片 + ECharts 按需引入 + 空态提示）+ `menu.js` 3 处 `view` + `router` VIEW_MAP 3 条。

**第 4 轮 自检**：`mvn clean package -DskipTests` → 启后端 → `curl` 9 个端点 → 与 §2.4 基准值逐条对照 → 填 P8-5 对照表（写进任务书 §七）→ `vite build`。

**第 5 轮**：WORK_LOG 三段式追加 + 任务书 §七 更新 + `git diff` 红线核对。

---

## 六、收尾要求

### 6.0 第 0 轮：P8-1 收尾（必须先做）

1. 启动后端：`bash start-all.sh --backend`（如需跑 E2E 加 `--no-captcha`）。
2. 实测 3 个导出端点 `POST /citms/datacenter/{invest|construct|land}/export`，确认**返回非空 xlsx**（不是 500）。JDK 已换 Temurin，理论上应通过；**若仍 500，先跑 `bash start-all.sh` 看 JDK 告警行**，别再归因为"代码问题"。
3. **就地修正**任务书 §七"P8-1"那一行与 WORK_LOG 的 P8-1 章节：
   - 行数改为 §2.2 的真实值；
   - 删除"①导出端点触发 SIGSEGV…属环境 JDK 问题"的错误归因，改为"导出端点已于 2026-09-15 换 Temurin 后验证通过（附 curl 证据）"；
   - "②本轮系统 load 持续 3-4" 若已不复现，一并划掉。
   - **要求**：改写时在原文就地修改并标注修正依据，**不要"原文保留 + 另立一节为准"**。

### 6.1 交付

- 9 个端点全部 `curl` 实测通过，数值与 §2.4 基准一致（不一致要写出差异原因）。
- 前端 3 页：`vite build` 通过 + 浏览器点得通 + **每个图表有数据**（无数据的要有空态，禁止白屏）。
- 任务书 §七 填 KPI 对照表；WORK_LOG 按三段式（完成事项 / 问题与解决 / 结论与产出）追加。
- **本轮不打 tag**（tag `v0.9-P8-datacenter` 等 P8-3~P8-6 完成后统一打）。

---
