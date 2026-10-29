# AGENTS.md 待补队列（**不由被评测的模型并入**）

> **这个文件为什么存在**
>
> `AGENTS.md` 被 OpenCode 注入到**系统提示词最前面**。会话进行中改它一个字 →
> 其后全部 token 失配 → 前缀缓存归零 → **整段全量重算**。
> 实测代价：P9-4 一次 12.5 min（墙钟 9.7%）；P10 一小时两次 **41 min（占该段 44.6%）**。
>
> 所以从 2026-09-20 起改为：**模型只往本文件追加待补条目，绝不亲自编辑 `AGENTS.md`**；
> 由会话之外的一方（陈 / 外层窗口）在**两条会话之间**把条目并入 `AGENTS.md`。
> 此时没有会话在运行，代价为 **0**；下一个新会话自然吃到新规则。

---

## 并入流程（外层窗口执行，约 30 秒）

1. 读本文件「待补条目」段，逐条把内容贴进 `AGENTS.md` 的对应章节。
2. 合并重复项、压缩行数（`AGENTS.md` 每多一行，**之后每个新会话首轮都要多付一次**）。
3. 把已并入的条目从本文件删除，并在下方「并入记录」追加一行。
4. 若当时 8080 有会话在跑 → **等下一条会话开始前再做**（不要中途改）。

---

## 待补条目

### [2026-10-28] 待补 · 目标章节：§二 高危陷阱（新增 2 条，接 P11-1a 的 15–17 号）

> 来源：P11-1b（`feature/p11-1b-add-guard`）

18. **禁用某个入口时，必须扫全体 `e2e_*.py` 里该取值/该路径的用例**：ADD 入口一禁用，
    `e2e_audit_test.py` 的 `applyType:"ADD"`、`e2e_idor_test.py` 的 `"SELF"` 立刻连锁失效
    （前者会让数据权限 delta 断言归零）。→ 改契约前先 `grep` 用例里的取值，
    并把用例改成等价但在新契约下合法的取值（此处 `ADD`/`SELF` → `UPDATE`），
    而不是把用例删掉或让它 SKIP —— 否则静默丢覆盖。
19. **`e2e_idor_test.py` 有 2 个「既有 FAIL」，别每次都当新回归查**：`GET /citms/land/{id}`
    对 reporter1 **未拦截**、`GET /citms/notice/{id}` 对 admin_citms **误拦**（`RESULT: FAIL`）。
    2026-10-28 基线对照（stash 掉改动重编译）得到完全相同的 2 FAIL + 1 SKIP。
    → 判定「是否新回归」的标准动作：**stash → 重编译 → 跑同一脚本 → 比对**，
    别靠推理。这两项属数据权限缺陷，待单独立项。

### [2026-10-28] 待补 · 目标章节：§二 高危陷阱（新增 3 条）

> 来源：P11-1a（`feature/p11-1-audit-cas`）

15. **`mysql -B` 把 SQL NULL 打印成字符串 `NULL`** → e2e 里写 `not row["result"]` 会觉得「非空」，
    导致「回滚验证」这类断言**假 FAIL**（实测 B3 一轮误判）。判空必须显式覆盖 `None / "" / "NULL"`。
16. **多表 DELETE 必须带默认库**：`mysql -e "DELETE d FROM ry.t1 d JOIN ry.t2 r ..."` 即使表名都带库前缀
    仍报 `ERROR 1046 No database selected` → 所有 `docker exec ... mysql` 调用统一加 `-D ry`。
17. **e2e 用例会共用同一条业务行**（如 `citms_investment_project.id=1` 是 dept 2031 唯一的 COMPLETED 行，
    P4 与 P10 及临时脚本都在用它）：前一个脚本崩溃留下 PENDING 审核记录 → 后续 P4 报
    「该业务数据已有待审核记录」、P10 [10] 状态机断言链式 FAIL，**看起来像回归、其实是脏数据**。
    → ① 新 e2e 脚本必须在结束时**还原业务行**（名称 + audit_status，用开场快照而非硬编码）；
    ② 跑回归前先清 `citms_audit_record` 里本用例前缀的残留行。

### [2026-10-29] 待补 · 目标章节：§二 高危陷阱（新增 4 条，接 P11-1 的 15–19 号）

> 来源：P11-2 / P11-3 / P11-4

20. **导出类需求只能卡在 `util.exportExcel(...)` 之前**：`ExcelUtil.java:648` 的
    `wb.write(response.getOutputStream())` 才提交响应，且 `:650-653` 的 catch **只 log 不抛**。
    在它之后抛异常 → 前端拿到 0 字节/半截 xlsx（且日志全绿）。判定语句必须写在调用之前。
21. **MySQL 5.7 幂等建索引没有 `IF NOT EXISTS`**：用 `information_schema.STATISTICS` 判断 +
    `PREPARE/EXECUTE/DEALLOCATE`；跳过分支给 `SELECT '...'`（空串会语法错）；必须 `DEALLOCATE`（否则
    `stmt already exists`）；**不要用 `DELIMITER`/存储过程** —— `mysql <` 能用但 JDBC 解析失败。
22. **Spring Boot 4.0.3 下引 JUnit5 单测的三个连环坑**：① 用 `spring-boot-starter-test` 会被 BOM
    拉到 junit 6.x（本机无缓存，离线 `mvn -o test` 直接失败）；② 只写 `junit-jupiter:5.12.2` 也不够，
    聚合包的**子构件**仍被 BOM 抬到 6.0.3 → 必须在模块内 `import junit-bom:5.12.2`；
    ③ surefire 3.2.5 缺 `surefire-junit-platform` 提供者 → 用 3.5.4。判据不是 `BUILD SUCCESS`，
    而是 **`Tests run: N` 且 N>0**。
23. **跨用例共享硬编码业务键的 e2e，失败退出会污染下一轮**：`e2e_p9_test.py` 的税号+期间+税种
    被上一轮中途退出留下的行占住 → 下一轮报 `Duplicate entry ... for key 'uk_tax_triple'`，
    看起来像回归。→ 判断「是否新回归」先查该行的 `create_time` 与本轮时间的先后，
    并优先做「stash 改动 + 重编译 + 重跑」对照，别靠推理。

---

## 并入记录

| 日期 | 并入人 | 条目数 | 目标章节 | 备注 |
|---|---|---|---|---|
| 2026-09-20 | 外层窗口 | 1 | §〇 第 8 条 | 「AGENTS.md 由会话之外修改 + 待补队列」机制本身；由外层窗口直接改写，未走本队列 |
| 2026-09-20 | 外层窗口 | 2 | §〇 第 9 条（新增）＋ 第 6 条（修正） | ① 新增「单文件产出 > 8 KB 必须分块写」（源自 P10-1 那 52 min 废轮）；② 修正 §〇 第 6 条与对比表的启动路径：`~/.workbuddy/macbook-local-llm/` → `~/macbook-local-llm/`（旧路径实测已不存在）。**在 8080 空闲窗口执行，零重算代价。** |
| 2026-10-27 | 外层窗口（WorkBuddy Agent 模式） | 1 | §七 通用约定（新增「本地模型看图」小节） | 并入 2026-10-07 视觉能力条目（原样压缩为 3 条要点）。同日一并修正 4 处状态漂移：头部状态行、§〇 第 4 条基线 tag、§六 标题与 P10 收口事实、P9/P5/P8「未合 master」旧叙述（已用 `git merge-base --is-ancestor` 核实为 master 祖先）。 |
