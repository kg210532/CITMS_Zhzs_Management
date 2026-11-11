# R2 批次 4（4-C/4-D/4-E/4-F）· Review 结论

| 项 | 内容 |
|---|---|
| Review 对象 | `feature/r2-fix` 上批次 4 的两次提交：`496ca49`（4-C）、`0bb38e9`（4-D/4-E/4-F） |
| Review 依据 | `R4_19项问题编码修复实施计划.md` §4-C/4-D/4-E/4-F、`R4_裁决纪要.md`（六条裁决）、`R2_一期需求验收报告.md`、`R3_对齐复核…结论.md` |
| Review 方式 | 逐文件 diff 走查 + 红线核对 + 全量回归复跑 + **对结论做反向探针**（不只看「测试绿」） |
| 结论 | **Pass（可交付），附 6 条发现，其中 1 条已修（F-7），2 条建议下期处理（F-1/F-2），3 条为已声明边界（F-3/F-4/F-5）** |

## 一、红线与范围核对

| 红线 | 结果 |
|---|---|
| 只改 `com.ruoyi.citms` 与 `citms-ui/src/**` | ✅ 后端改动全在 `com.ruoyi.citms`（controller/service/util/domain/mapper）；前端仅 `views/{invest,land,tax}/report.vue` |
| 不碰 `com.ruoyi.system` / `framework` / `common` 现有文件 | ✅ `git diff --stat` 零命中（只新增 `com.ruoyi.citms.domain.StatusTransition` 等新文件） |
| 禁新依赖 | ✅ 后端零 pom 改动；测试侧 `openpyxl` 为本机既有 `~/.local` 包（非工程依赖，未进 `pom.xml`/`package.json`） |
| 不跑 `p1_01`（18 DROP）/`p5_02` | ✅ 本批只新增并执行 `sql/r4_03_transition_narrow.sql`（幂等，见下） |
| 不自合 master | ✅ 仅 push `feature/r2-fix` |
| 「未实测的编码不算完成」 | ✅ 每项都有实测证据（见 §三）；`mvn test` 53/53、23 个 e2e 全绿、UI 走查 10/10、`vite build` ✓、`--rebuild` 实测可启动 |

## 二、逐项自评

| 项 | 落地是否与裁决一致 | 说明 |
|---|---|---|
| 4-C（P1-5） | ✅ | 纯前端 8 字段；走查 8/8；DB 直查 8 列落盘 |
| 4-D（P1-6） | ✅（可做部分） | 补 2 列；动态单位按 D-07 不做；「项目土地出让情况」无承载列 → 待定 |
| 4-E（P1-9） | ✅ **但扩展了范围** | 裁决只要求「收窄矩阵」，实测发现**该表零引用**，只改表＝零效果 → 追加 `StatusTransitionGuard` 真正拦截（**偏离计划的「只改配置表」字面**，理由见计划 §4-E 结论，属必要修正） |
| 4-F（P1-3） | ✅ | 手填新增前后端双双关闭、导入保留；6 个用例造数改造，无「跳过用例」 |

## 三、实测证据汇总

| 验证 | 结果 |
|---|---|
| `mvn -o -pl ruoyi-admin -am test` | **53/53 BUILD SUCCESS**（含新增 `StatusTransitionGuardTest` 10 例） |
| `sql/r4_03_transition_narrow.sql` 幂等 | 连跑 2 次：第 1 次 DELETE 10 / INSERT 4；第 2 次 DELETE 0 / INSERT 0；每个挂起态 REVERSE 行数恒为 1 |
| `e2e_r4_5_transition.py` | **32/32**（配置表形状 3 + 招商全链 15 + 建设 7 + 收尾 4 + 不牵连 3） |
| §5.3 全量 e2e（23 个） | **全绿**：r4_5 32/32、r4_2 38/38、r4_3 44/44、p11_1_cas 13/13、p11_1b 8/8、p11_2 8/8、p11_3 10/10、p9_1/2/3/4 18/18·18/18·20/20·21/21、p9 87/87、p4_audit 16/16、p5fix 23/23、p7 17/17、p10_selfcheck 18+1SKIP、idor PASS、invest/construct/land/tax/audit/notice 全 PASS |
| UI 走查 `ui_walk_r4_5.js` | **10/10**：4-D 两列存在；土地/税务「新增」「编辑」置灰、导入可用、提示文案存在 |
| `vite build`（输出到临时目录） | ✓ 15.29s |
| `start-all.sh --rebuild` | ✓ target/lib 128 jar 重建 → 后端 6s 就绪（修复前必崩，见 F-7） |

## 四、Review 发现（6 条）

### F-1（P2 · 建议下期处理）新增/导入可直接指定任意状态，绕过流转矩阵
- **证据（实测）**：`POST /citms/invest/add` 带 `projectStatus=COMPLETED` → `code=0`，库内 `project_status=COMPLETED`、`prev_status=NULL`。守卫只挂在 `update`，新增/导入不校验。
- **性质**：裁决 C-01 只约束「**回退**」，未规定「初始态」；R2 验收也未就此提问题。故本批**不改**，避免自行扩大口径。
- **建议**：在 `StatusTransitionGuard` 增 `checkOnInsert(businessType, toStatus)` —— 初始态＝「从不作为任何 FORWARD 行的 to_status 出现的状态」（INVESTMENT→在谈、CONSTRUCTION→建设中、LAND→挂牌），并同步 PRD。**需业务确认**后再动，否则会撞历史导入数据（如 p9 用例导入 `transferStatus=COMPLETED`）。

### F-2（P2 · UX）前端状态下拉未按矩阵收窄
- **现状**：编辑弹窗仍列出全部 7 个状态，用户选到非法值后由服务端拒绝并给出「当前只允许流转到：…」。**规则正确、体验欠佳**。
- **建议**：下期加 `GET /citms/status/transitions?businessType=&from=` 返回可选项，前端按结果置灰（单一规则源在配置表，避免前后端各抄一份矩阵）。

### F-3（P3 · 已声明边界）LAND 的 `paymentStatus` 不受矩阵约束
- 配置表 LAND 规则是 `transfer_status` 链（挂牌→成交→签约→付款→完结）；`payment_status`（PAID/UNPAID）另属付款维度，未纳入守卫。与 PRD 现状一致，无回归风险。

### F-4（P3 · 已声明边界）土地/税务「编辑」接口保留
- 前端按钮已置灰（正常路径走不到），但 API 仍可用（修正导入数据 / 审核回流需要）。若下期要求彻底禁写，`Controller.edit` 加一行守卫即可（已在该方法上写注释）。

### F-5（P3 · 已声明边界）守卫每次 update 多一次配置表查询（无缓存）
- 规则表仅数十行、`idx_transition(business_type,from_status,to_status)` 命中主键前缀；P11-2 性能用例与全部回归无退化。若后续批量导入场景出现损耗，再加本地缓存（需带失效机制）。

### F-7（已修 · 工具链缺陷，与业务代码无关）
- **现象**：`start-all.sh --rebuild` 后后端必定起不来 —— `NoClassDefFoundError: org/springframework/boot/SpringApplication`，然后干等 90s 超时（表象极像代码改坏）。
- **根因**：启动用 `-cp target/classes:target/lib/*`，而 `mvn clean` 会删掉 `target/lib`；**pom 里没有任何插件在 package 阶段重建它**（历史上是人工跑 `dependency:copy-dependencies`）。
- **修法**：rebuild 后从刚打好的 fat jar 解出 `BOOT-INF/lib`（**排除** `ruoyi-common/framework/system/quartz` 模块 jar，否则 MyBatis 会把同一份 Mapper XML 扫两遍 → `Result Maps collection already contains key …SysConfigResult` 启动即崩）；并在启动前对 `target/lib` 做 **fail-fast 预检**，避免再出现「静默假死 90s」。

## 五、Review 结论与后续建议

1. **本批可交付**：四项（4-C/4-D/4-E/4-F）均有实测证据，回归零红。
2. **必须向业务回述的两点**（已写入 PRD V1.3 §10.3）：
   - 4-E 的「只改配置表不够」——原矩阵表从未被代码读取，本期补了读取方；
   - 首页 6 卡 / 统计 2 指标 / 动态单位 / 土地出让情况列**四项未定稿**，本期不交付，**不属缺陷**。
3. **建议下期排期**（按优先级）：F-1 初始态限制（需业务确认）＞ F-2 下拉按矩阵置灰 ＞ 4-D 剩余「项目土地出让情况」列（需新列 + A-03 定稿）。
