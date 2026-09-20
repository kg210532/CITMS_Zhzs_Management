# CITMS 项目指令（OpenCode 自动加载）

> 本文件由 OpenCode 从项目根**自动发现并注入**（`AGENTS.md` 是唯一自动加载入口；
> `opencode.jsonc` 的 `instructions` 在 1.18.x 只被透传、不生效）。
> 项目：RuoYi 4.8.3 + Vue3 税收项目管理（CITMS）。模型：本地 Qwen3.8（阿千，127.0.0.1:8080）。审查者：陈。
> 详细规划见 `docs/P10_联调演示数据自查_实施规划.md`（P9 已收口，见 `docs/P9_公告附件回收站_实施规划.md`）。

## 〇、成本纪律（先读这条，它决定你这一轮要花多少分钟）

本机是 **本地 27B 推理，token 成本为 0，但墙钟极贵**。实测数据（P9-1 会话，127 轮 / 156 分钟）：

| 事实 | 数值 |
|---|---|
| 墙钟构成 | **decode 79.7% ／ prefill 20.3%** |
| 深度惩罚（decode） | 20–40k 时 8.39 t/s → **70–100k 时 5.03 t/s** |
| 深度惩罚（prefill） | 20–40k 时 69.1 t/s → **70–100k 时 28.4 t/s** |
| 单轮吞入 | 1 轮吃进 35,130 token ＝ **耗时 8.7 分钟** |
| 会话深度 | 单会话涨到 100,549 token（52.1% 的墙钟花在 70–100k 区间） |

**因此必须遵守：**
1. **禁止整读大文件**。先 `grep -n` 定位 → 再 `read` 带 `offset`/`limit`。
   单次 `read` 上限 **400 行**；超过 1000 行的文件**必须**定位后分段读，禁止一次读完。
2. **禁止把整份文件内容贴回上下文**。引用用 `路径:行号`，需要细节时再定点读。
3. **一次只追踪一条链路**。跨文件排查先列出候选文件清单，再逐个定点读，不要并行整读多个文件。
4. 🔴 **一个子任务 = 一个会话**（已用两次事故证明这是唯一便宜的收口方式）。
   P9-1 做完就收口 → P9-2 **另开会话**；禁止在同一会话里续做下一个子任务。
   若单会话上下文已超 **80k**，立刻收口并请用户开新会话。

   **「会话」是什么、怎么开（GUI 实测）：**
   - 「会话」＝ OpenCode 的 **session（对话记录链）**，**不是终端窗口、也不是项目**。
     三者别混：窗口不用动、项目不用换，**只需要点右上角的「新建会话」**（或项目右键菜单同项）。
   - 旧 session 会保留在侧栏「昨天/更早」的历史里，**随时可点开回看，不会丢** —— 不用备份。
   - ⚠️ 右键菜单里的「**关闭**」是把 CITMS 项目从侧栏移除，**不是**切换会话，别点。
   - P9-1→P9-2→P9-3 就是因为没有「新建会话」，三条子任务全堆进同一条 session，
     累积成 **125+68+50 ＝ 243 轮**、峰值 100,549 token 的巨型上下文（对照本页上下两张代价表）。
   - 新 session 不继承旧对话记忆 → 第一句话直接给**交接包**（路径，不要口述），
     照抄下方「**新会话开局模板**」即可。
   - 🔑 **用户只发一句「继续 P9-5」这类两三个字的口令时，即视为按「新会话开局模板」执行**，
     不必等他复制整段模板 —— 你自己去 `ls docs/` 找规划文档、跑 git 命令、复述后开工。

   **新会话开局模板（每个子任务一份，P9-5 / P10 / P11 通用）**

   只有 `{任务编号}`、`{一句话范围}`、`{规划文档}` 三处随任务改，其余原样照抄：

   ```
   继续 {任务编号}：{一句话范围}。

   【交接包 —— 自己读，不要问我历史】
   1. 规划与验收：{规划文档路径}（先 ls docs/ 确认文件名）
   2. 最近提交：git log --oneline -15
   3. 累积改动概览：git diff $(git describe --tags --abbrev=0)..HEAD --stat
      （只看概览；需要细节再按单个文件定点看，禁止一次 dump 全量 diff）
   4. 红线与陷阱：项目根 AGENTS.md（已自动加载：§〇 成本纪律 / §一 红线 / §二 高危陷阱）

   【开工前先复述，不超过 10 行】本次要改哪些文件、硬验收是什么、哪些文件不能碰。复述完等确认再动手。

   【纪律】单条消息 read 上限 400 行；本 session 只做 {任务编号}，做完即收口，不要续做下一个子任务。
   ```

   - **基线 tag 不要写死**：`git describe --tags --abbrev=0` 自动取当前最新可达 tag
     （现为 `v0.9-P8-datacenter`；P9 收尾打完 `v0.9-P9-notice-file-recycle` 后自动跟随，模板无需修改）。
   - ⚠️ **`git diff <tag>..HEAD` 必须带 `--stat`**：实测不带 `--stat` 是全量 **31 文件 / 2802 行**，
     直接 dump 会一次吃掉巨量上下文，正撞本条第 1、2 项的禁令。

   **为什么必须"开新会话"而不是"在同会话里继续"——实测成本差 3–4 倍：**

   | 收口方式 | 首轮代价 | 实测 |
   |---|---|---|
   | **开新会话**（推荐） | 只prefill 新会话的必要上下文 | P9-1 首轮 **16,702 tok / 4.6 min** |
   | 同会话被客户端裁剪 | 重发裁剪后**全部**剩余消息 | P9-3 **46,883 tok / 14.7 min** ＋ **31,497 tok / 6.4 min** |
   | 同会话中途重启服务 | 重发**整段**累积历史 | P9-3 首轮 **73,908 tok / 19.3 min**；P9-2 首轮 58,179 / 16.6 min |

   ⚠️ 附注：客户端曾因 `limit.context=98304` 触发「按 (context − output) 预算裁掉最旧消息」
   （22:03 ctx=82,551 越过预算线 81,920 → 22:05 裁到 48,572）。**该上限已恢复为 262144**，
   但若你在同一会话里持续堆上下文，仍会以别的形式重演同样的代价。
5. 🔴 **严禁与其他会话并行**。本机 llama-server 是 **`-np 1`（单槽）**，所有会话共用同一个
   prompt 缓存槽。
   - P9-2 实测：同时开 3 个会话 → 58 对轮次时间重叠、11 次会话切换 →
     4 轮被迫从 0 全量重算（31.6 分钟）＋ 1 轮排队 24.5 分钟 ＝ **56.1 分钟 = 墙钟 49%**。
   - **P9-3 再次复现**：一个 "Explore attachment infra" 探索会话（21:23–21:42，21 轮）与主线并行 →
     ① 主线 #242 仅新增 246 token 却耗时 **20.9 分钟（纯排队）**；
     ② 该会话结束后主线槽位被冲掉，下一轮 **从 0 重算 78,498 token / 21.2 分钟**。
     合计 **42.1 分钟 = P9-3 墙钟的 33%**，而这 21 轮探索本身对本任务没有产出。
   → **想要并行探索，先让主线会话收口停下；一次只跑一个会话。这条比任何参数调优都值钱。**
6. **不要在会话中途重启 llama-server（8080 模型服务，`~/.workbuddy/macbook-local-llm/start-llm.sh`）
   或 OpenCode**。

   ⚠️ **先分清两个「服务器」，行为完全相反，别搞混：**

   | | llama-server（**8080**） | RuoYi 后端（**8081**） |
   |---|---|---|
   | 是什么 | 本地模型推理服务，喂 token 给 OpenCode | 被测的 Java 应用（自测对象） |
   | 启动 | `bash ~/.workbuddy/macbook-local-llm/start-llm.sh` | `stop-all.sh && sleep 3 && start-all.sh --no-captcha` |
   | 重启代价 | 🔴 **极贵**：丢掉 slot 前缀缓存 → 首轮全量重算 | 🟢 **零代价**，而且**必须**每次自测前重启（见 §四） |
   | 本条约束 | ✅ 受约束：启停只放在子任务**开始前**，中途不动 | ❌ 不受约束，想重启几次都行 |

   根因在 `-np 1`（单 KV slot）：只有一个槽，重启即丢。重启会丢掉槽位缓存，且若客户端因
   上下文上限裁掉了旧消息，新 prompt 就不再是旧 prompt 的前缀 → 前缀匹配失效 → 整段重算。
   P9-3 为换用新启动脚本而重启服务，首轮重算 **73,908 token / 19.3 分钟**（占该子任务 15%）。
   → 重启只应发生在一个子任务**开始前**，且重启后要意识到首轮必然是冷的。
7. 汇报保持精简：结论 + 改动文件 + 验证结果，不要复述已读内容。
8. 🔴 **任务进行中禁止修改 `AGENTS.md` 或 `.opencode/*.jsonc`**。这些文件被注入到
   **系统提示词最前面**，改一个字 → 其后全部 token 失配 → 前缀复用归零 → 整段重算，
   与"中途重启服务"同性质且更隐蔽（服务没停、日志无异常）。
   P9-4 实测：08:13:17 改本文件 → 08:13:43 下一轮全量重算 **49,782 tok / 12.5 min**（＝墙钟 9.7%）。
   → 要改规则就等子任务收口，或明知要付一次全量重算的代价。
   （判据：客户端 `cache.read==0` ＋ 服务端该轮 `progress=0.04` 起跑 ＋ 被改文件 mtime 与轮次启动吻合。）

## 一、最高红线（违反即返工，P9 规划 R-1 / R-2）

- 只改：`com.ruoyi.citms` 包下；`citms-ui/src/views/{notice,file,recycle}/`；`citms-ui/src/api/{notice,file,recycle}.js`；`citms-ui/src/config/menu.js`；`citms-ui/src/router/index.js`；`citms-ui/src/config/accounts.js`；`sql/p9_01_*.sql`。
- 不碰：`com.ruoyi.system` / `framework` / `common` 的现有文件。
- 不跑 `p1_01`（18 条 DROP）。
- 禁止引入 Jsoup 之外的新依赖（Jsoup 已在 `ruoyi-admin/pom.xml`）；导入导出复用若依原生 `ExcelUtil`（POI），不引 EasyExcel。
- 每子任务 `git diff` 核对：没改若依原生文件。

## 二、14 条高危陷阱（易踩，动手前先核对）

1. `@DataScope` 首参必须是 `BaseEntity` 子类；传裸 `Long` → 静默失效越权。
2. Mapper XML 只放 `src/main/resources/mapper/citms/`；放 java 下 → `Invalid bound statement`。
3. `mapUnderscoreToCamelCase` 已关 → citms Mapper 须写显式 `<resultMap>` 逐列声明。
4. 乐观锁：`version=version+1` ＋ `<if test="version!=null">and version=#{version}</if>`；查询须返回 `version`；`rows==0` 抛「已被修改」。
5. `IdUtils.fastUUID()` 36 位带横线 → 用 `fastSimpleUUID()`。
6. `citms_attachment` 新增列 NOT NULL 无默认值，INSERT 须一并写。
7. bash 3.2：`$变量` 后紧跟中文会吞首字节 → 写 `${变量}`。
8. 动态路由须在 `app.use(router)` 前注册，否则刷新/深链全 404。
9. Mapper 加 JOIN 须给 select 补表别名（`id`/`dept_id`/`is_deleted`）。
10. 数据权限需非 admin 且 `data_scope≠1`，admin 自测＝没测（用 `leader1`/`viewer1` 验证越权）。
11. MyBatis XML 禁裸 `<`（须 `&lt;`）→ 启动即崩；改完先 `ElementTree.parse` 校验。
12. 统计端点路径无二级斜杠：`/citms/stat/investKpi`（非 `/invest/kpi`）。路径以 Controller 源码为准。
13. 登录：`x-www-form-urlencoded` + `rememberMe=false`；凭证走 `JSESSIONID` cookie。
14. `git tag` 被沙箱拦重试报 `already exists` 会断链 → 打完 `git ls-remote --tags origin` 核验。

## 三、MySQL 5.7 语法约束

- 禁 CTE/WITH、禁窗口函数；自定义 SQL 写显式 `<resultMap>`。
- 金额一律万元；枚举存字典编码。

## 四、自测纪律（「未实测的编码不算完成」）

- `mvn package` 通过 ≠ 完成，必须起服务实跑端点。
- E2E：后端须以 `--no-captcha` 启动才能登录；自测前必 `stop-all.sh && sleep 3 && start-all.sh --no-captcha`（同一命令内完成「启动+等待+测试」，后台 JVM 会被回收）。
- 登录成功码 `code=0`（非 200）；登录名 `sys_user.login_name`，口令 `admin123`。
- 数据权限账号：`admin_citms`(scope=1) / `leader1`(dept203,4) / `viewer1`(dept201,3,无 stat→403)。
- 多表 `@DataScope`：一注解只生成一个别名过滤，跨多表须拆 per-alias 方法 + `AopContext.currentProxy()` + 每次独立 Query 副本。

## 五、Git 纪律

- 远程 `git@github.com:kg210532/CITMS_Zhzs_Management.git`；`master` 主线，`feature/*` 分支，**合 master 需用户显式指示**。
- 自测通过即可自行 commit 并 push 到 `feature/*`；**不通过一律不 commit**。
- 建 PR / 查 issue 用 `gh` CLI（本机已登录 kg210532）。存量库只跑 `p5_01/03/04/05`，禁 `p1_01` 与 `p5_02`。

## 六、P10 当前任务（联调 + 演示数据 + 自查）

- 4 子任务（每个独立会话）：P10-1 演示数据 / P10-2 超时提醒工作日修正（+条件配置表）/ P10-3 自查清单 18 项 e2e / P10-4 交付文档+门禁+tag。
- 硬验收：① 四类业务各 20~30 条覆盖全状态机 + 5~8 待审 + 3~5 驳回；② 超时提醒按工作日计算（排除周末+节假日）；③ §6.7 自查清单 18 项全绿（#12 导出性能以 1000 行代理，1 万条导入暂缓）。
- 收尾打 tag `v1.0-P10-integration-demo-selfcheck`，分支 `feature/p10-integration-demo-selfcheck`，未合 master。
- 规划文档：`docs/P10_联调演示数据自查_实施规划.md`。

### P9 已收口（2026-09-19）

- 6 子任务全部完成：P9-1 公告收口 / P9-2 站内消息 / P9-3 附件收口 / P9-4 回收站 / P9-5 菜单权限 / P9-6 e2e+门禁（86/86 全绿）。
- tag `v0.9-P9-notice-file-recycle`，分支 `feature/p9-notice-file-recycle`，未合 master。

## 七、通用约定

- 输出简体中文，偏好表格与要点；结论区分「实测」与「推算」。
- 路径/字段/参数一律以源码为准；出错先怀疑自己的假设，不要猜。
- 旧结论被证否要就地改写并标注依据，不要保留矛盾表述。
