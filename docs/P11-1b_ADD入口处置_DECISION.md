# P11-1b ADD 入口处置 DECISION（B 方案：禁用 + 文档写明）

> **决策**：ADD（新增）类审核申请**暂不落主表**，改为**禁用 ADD 入口 + 服务端拒绝 + 本文档留痕**。
> **裁决**：陈，2026-10-28（在「实现落表」与「禁用入口」两案中选后者）。
> **依据**：`docs/P11_代码评审报告.md` §2 P1-2。
> **分支**：`feature/p11-1b-add-guard`（基于 `feature/p11-1-audit-cas`，两者都改 `AuditServiceImpl`，须按此顺序合并）。

---

## 一、问题原文（P1-2）

> `writeBackOnPass` 对 `applyType != UPDATE` 直接 return，注释自认「留待 P10」（过期承诺，P10 并未实现）；
> `audit/report.vue:231` 允许选 `ADD`。
> 后果：「新增」类申请通过后主表无数据，只剩审核记录 → 功能空洞。
> 修法二选一：① 实现 ADD 落表（含业务编号生成）；② 暂禁用 ADD 入口并在文档写明。

---

## 二、侦察证据（2026-10-28 实测）

### 2.1 代码触点

| 位置 | 现状 |
|---|---|
| `AuditRecord.java:110-111` | 仅 POJO getter/setter；`setApplyType` 全仓**只有这 1 处定义 + `AuditServiceImpl:162` 1 处调用** |
| `AuditServiceImpl.insertAudit()`（原 `:80`） | **完全不触碰 applyType** → 值由表单绑定直达 INSERT，**后端对取值零校验** |
| `AuditServiceImpl.updateAudit()`（原 `:160-162`） | 允许把单据改成任意 applyType（可绕过新增拦截） |
| `AuditServiceImpl.computeAndStoreDiff()` `:417` | 非 UPDATE 时 diff 旧值取空 Map |
| `AuditServiceImpl.writeBackOnPass()` `:471` | `if (!"UPDATE") return;` ← 空洞根源 |
| `citms-ui/src/views/invest/report.vue:503`、`construct/report.vue:369` | 写死 `'UPDATE'`（业务页产生不了 ADD） |
| `citms-ui/src/views/audit/report.vue:231` | 新增表单默认 `'UPDATE'`，但 `:97-101` 用字典 `citms_apply_type` 渲染下拉 → **唯一可选 ADD 的入口** |
| `citms-ui/src/views/audit/report.vue:12` | 查询筛选用同一字典（保留 ADD 才能查历史） |
| 字典 `citms_apply_type` | 仅 `ADD` / `UPDATE` 两项 |

### 2.2 库中实况（决定性）

| 事实 | 数据 |
|---|---|
| ADD 类记录 | **5 条**（`AUD20260001/2/5/7/8`，P1 种子），全部 `PENDING` |
| 这 5 条的形态 | `proposed_data IS NULL`，`business_id` 却指向**已存在**的项目行（16/17/23）—— 「新增」挂着老 businessId、又没带新值，**自相矛盾** |
| APPROVED 的 ADD | **0 条** → 该路径从未真正跑通，不存在「存量 ADD 业务数据」需迁移 |
| UPDATE 类记录 | 198 条（APPROVED 65 / PENDING 128 / REJECTED 4 / DRAFT 1） |

### 2.3 若选「实现落表」，缺的不是代码而是口径

| 缺口 | 量化 |
|---|---|
| 必填无默认列 | `citms_investment_project` **11** 个、`citms_construction_project` 8、`citms_land_transfer` 11、`citms_tax_data` 9 |
| 审核字段白名单 | 只登记 INVESTMENT 10、CONSTRUCTION 7、LAND 9、TAX 8 个 → INVESTMENT 缺 `project_address`/`finance_person`/`finance_phone`/`general_contractor_person`/`general_contractor_progress`，CONSTRUCTION 缺 `project_address` |
| 编号生成 | 仅 `project_code` 有 `selectMaxProjectCodeByPrefix` 可复用；`land.plot_number`、`tax.tax_id` 无现成规则 |
| 归属/初值 | `reporter_id`、`dept_id`、`user_id`、`audit_status`、`version`、`is_deleted` 初值需定义 |
| `business_id` | ADD 单没有 business_id；通过后必须回填 `audit_record.business_id`，否则溯源断裂 |
| 历史 5 条 | 无 `proposed_data`，落表必失败或落垃圾行 |

→ 也就是说，实现落表需要**先把 4 个产品口径定下来**（编号规则、必填字段清单、归属部门、历史单处置），否则就是开发者替业务方发明规则，必返工。工作量实测判断 ≥1–1.5 天，远超 P11-1 包额定的 0.5–1d。

---

## 三、决策与理由

**选 B（禁用 + 文档）**，5 条理由：

1. **ADD 从未被定义，不是「没实现」而是「没口径」**（见 §2.2、§2.3）。
2. **它对真实业务零影响**：业务页写死 UPDATE，唯一入口在审核管理页的下拉。
3. **保留半成品入口比没有更危险**：一旦有人选 ADD 并通过，会得到「`audit_status` 翻成 APPROVED、主表毫无变化」的**静默错乱**，比报错难查。
4. **优先级冲突**：P11-2（导出容量）、P11-3（口令/脱敏/嗅探）、P11-4（测试基建）都是交付阻塞项；ADD 落表是功能增量，应另立包并绑 PRD 口径。
5. **可逆**：禁用是纯减法，未来实现落表时移除守卫即可，不留技术债。

---

## 四、实施内容

| # | 位置 | 改动 |
|---|---|---|
| 1 | `AuditServiceImpl.insertAudit()` | 新增 `checkApplyTypeOpen()`：`applyType` 非空且非 `UPDATE` → `ServiceException("当前版本仅支持变更（UPDATE）类审核申请，新增（ADD）类申请暂未开放")` |
| 2 | `AuditServiceImpl.updateAudit()` | 同守卫（防「先建 UPDATE 再改成 ADD」绕过） |
| 3 | `AuditServiceImpl.pass()` | 新增 `checkApplyTypePassable()`：`applyType != UPDATE`（**含空值**）→ `ServiceException("该申请为新增（ADD）类，审核通过不会写回业务主表，暂不支持通过；如需处理请驳回")` |
| 4 | `AuditServiceImpl.writeBackOnPass()` | early return 保留为**防御兜底**，并加 `log.warn` + 改写过期注释（原「留待 P10」） |
| 5 | `citms-ui/src/views/audit/report.vue` | 新增/编辑表单的申请类型下拉改用 `formApplyTypes`（只留 UPDATE）；**查询筛选保持完整字典** |
| 6 | `e2e_p11_1b_add_guard.py` | 新增专项验收（7 项断言） |
| 7 | `e2e_audit_test.py`、`e2e_idor_test.py` | 用例适配新契约：`applyType` 由 `ADD`/`SELF` 改为 `UPDATE`（这些用例验证的是权限/归属/职责分离，与申请类型无关） |

### 历史 5 条 ADD 单据如何处置

- **数据不动**（不删、不改状态、不补 proposed_data）——它们是 P1 演示种子，改动会污染留痕。
- **可驳回、不可通过**：通过被守卫拦截并给出明确文案；驳回是合法操作（拒绝一张无法落表的单据）。
- 演示路径中它们不应被点击；如需彻底清理，属**数据治理**范畴，另立任务（建议：逻辑删除或改造成 UPDATE 单）。

### 驳回为什么不受限

`checkApplyTypePassable` 只挂在 `pass()`。驳回不写回主表，天然不会产生空洞，且给审核员留了收口手段。

---

## 五、验收

| # | 断言 | 结果 |
|---|---|---|
| A1 | `addAndSubmit(ADD)` 被拒且文案正确 | PASS |
| A2 | `add(ADD)` 被拒且文案正确 | PASS |
| A3 | `edit` 把 UPDATE 改成 ADD 被拒 | PASS |
| A4 | 历史 ADD 单据 `pass` 被拒（文案含「暂不支持通过」） | PASS |
| A5 | 被拒后单据状态未变（仍 PENDING，`audit_result`/`auditor_id` 为空） | PASS |
| A6 | `list?applyType=ADD` 仍能筛出历史单（查询入口未破坏） | PASS |
| A7 | UPDATE 类「建单+提交+通过」全链路成功 | PASS |

命令：`python3 e2e_p11_1b_add_guard.py`（须先 `stop-all.sh && sleep 3 && start-all.sh --backend --no-captcha`）。
回归：`e2e_p4_audit_test.py`(16/16)、`e2e_p10_selfcheck.py`、`e2e_p11_1_cas.py`(13/13)、`e2e_audit_test.py`、`e2e_idor_test.py`。

---

## 六、未来实现「ADD 落表」需要补的口径（留给后续包）

1. **编号规则**：4 个业务主键与业务编号（`project_id`/`project_code`/`land_id`/`plot_number`/`tax_id`）的生成算法与并发安全（建议 `selectMax...+1` + 唯一键 + 重试）。
2. **必填字段清单**：§2.3 列出的缺失字段中，哪些由申请人在审核单里填、哪些允许空、哪些系统默认（并同步扩充 `AuditFieldRegistry` 白名单）。
3. **归属**：新数据归申请人所在部门，还是固定演示部门；`reporter_id` 取申请人还是审核人。
4. **唯一约束**：ADD 通过时如何防重复（同一申请人同一业务键只能一条）。
5. **`business_id` 回填**：通过后把新行主键写回 `citms_audit_record.business_id`，否则「审核单 ↔ 业务行」溯源断裂。
6. **幂等**：CAS 已保证只通过一次，但需明确「通过后业务行已存在」时的重入行为。

---

## 七、回滚

移除 §四 的 1/2/3 三处守卫调用与前端 `formApplyTypes` 过滤，即恢复原行为（`writeBackOnPass` 的 early return 从未删除）。
数据层零改动，无需回滚 SQL。
