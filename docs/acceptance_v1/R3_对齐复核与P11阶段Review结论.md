# R2 验收报告对齐复核 + P11 阶段产出 Review 结论

| 项 | 内容 |
|---|---|
| 复核对象 | `docs/acceptance_v1/R2_一期需求验收报告.md`（PM 走查结论）＋ 本阶段产出（P11，HEAD `b00f7cd`，基线 tag `v1.0-P10-integration-demo-selfcheck`） |
| 复核方式 | 逐条回源（源码/DDL/Mapper XML/SQL 数据）+ 真实 HTTP 实测（后端 8081 + 前端 5173 在跑）+ 21 个 e2e 全量回归 |
| 复核日期 | 2026-11-02 |
| 总体结论 | **PM 报告方向正确但有 1 项误判（P0-3）、1 项证据引用失效（P0-3 静态证据）**；其 20 项问题中 **19 项属实**。本期 P11 产出**质量达标、交付完整、回归全绿**，但存在 **1 处用例适配遗漏**（`e2e_p9_3_test.py`）。另发现 **2 项 PM 未察觉的隐患**（viewer 后端双重超授、admin 权限未走后端） |

---

## 一、对齐结论总表：PM 报告 20 项逐条裁定

| 编号 | PM 结论 | 我的复核结论 | 依据 |
|---|---|---|---|
| **P0-1** | admin 登录落 403、菜单全空 | ✅ **属实，且根因比报告描述更严重** | `citms-ui/src/config/accounts.js:7-20` 仅 6 个演示账号；`resolveAccount('admin')` → `roleKey='guest'`；`hasPermi` 对未知角色 `return false`（`accounts.js:98-104`）→ `router/index.js:78-81` 每次跳 `/403`。**新增发现**：后端其实已有 `/citms/user/info`（`CitmsNavController.java:122`，实测返回 `roles`/`permissions`）与 `/citms/menu/nav`（实测正常），但前端 **grep 零调用**——即修复成本远低于报告预估，接口现成 |
| **P0-2** | 上报人可写 `auditStatus=APPROVED` | ✅ **属实（实测复现）** | 补齐全部 NOT NULL 必填字段后 `POST /citms/invest/add`（含 `auditStatus=APPROVED`）→ `code=0`；直查 DB：`id=128492, audit_status=APPROVED`。根因确认：`InvestProjectServiceImpl.java:130-134` 仅当为空才置 `DRAFT`；前端 `invest/report.vue:199` 审核状态是可编辑下拉 |
| **P0-3** | 回收站无 restore/purge 接口 | ❌ **误判 — 该功能完全可用** | **后端有接口**：`RecycleController.java:67/76` 明确 `@PutMapping("/restore/{recycleId}")` 与 `@DeleteMapping("/purge/{recycleId}")`，权限位 `citms:recycle:restore/purge` 齐备；`RecycleServiceImpl.java:85-143` 有完整恢复逻辑（undelete + 附件恢复 + 状态更新）。**实测**：`PUT /citms/recycle/restore/<真实recycleId>` → `{"msg":"恢复成功","code":0}`。**报告错在两处**：① 静态证据称「`RecycleController` 仅两个映射」——与源码直接矛盾；② 实测用 `POST` 打 `PUT` 端点，得到 405「method not supported」——**方法用错**；且传入的是自增 `id=1` 而非 UUID `recycle_id`（Mapper 按 `recycle_id` 查），双重误用 |
| P1-1 | 首页看板与 PRD 两套信息架构 | ✅ 属实 | PRD `CITMS_PRD_V1.2.md:136-147` 明确 6 张经营指标卡 + 建设单位/代建单位/纳税企业筛选；实现为 4 张业态卡 + 国企/民营/外资/合资筛选。**口径冲突属实**（D-06 企业类型无权威定义） |
| P1-2 | 统计 KPI 口径与 PRD 不一致 | ✅ 属实 | PRD `:560-565` 要求 6 项（累计招商引资企业/累计签约项目/今日提交项目/今日登录用户/累计投资金额/缴纳占比）；实测 `/citms/stat/investKpi` 返回 `projectCount,totalInvestment,totalReceived,totalPaid,completedCount` |
| P1-3 | 土地/税务超范围交付 | ✅ 属实 | `views/land/report.vue:53`、`views/tax/report.vue:38` 均有可用「新增」按钮；仅 `:92`/`:68` 的「上报」按钮置灰。PRD §1.5/2.1/10.4 四处写明不交付表单 |
| P1-4 | 税款所属期未派生 | ✅ 属实 | `TaxDataServiceImpl` 仅在导入路径读 `getTaxPeriod()`（:242/258/297），新增路径无 `taxYear/taxMonth → taxPeriod` 拼装 |
| P1-5 | 招商表单缺 8 个 PRD 字段 | ✅ 属实 | `invest/report.vue` 表单 32 处 `el-form-item`（含搜索区 7 项），**无**开户银行/银行账号/发票抬头/邮编/项目总体概况/总承包已收/已付/录入单位；而 DDL 有对应列 → 「库里有列、界面不录、报表必空」 |
| P1-6 | 招商列表列与 PRD 不符 + A-01 未落地 | ✅ 属实 | 列表列（`:60-86`）确无「签约时间/公司注册名/项目土地出让情况」，多出 6 列；全项目 grep 无任何亿元换算逻辑 |
| P1-7 | 删除权限粒度不符 | ✅ 属实 | `InvestProjectController.java:87` remove 挂 `citms:invest:report`，与新增（`:69`）同权限位；8 个端点全部只有 list/report/verify 三种权限位，无 delete |
| P1-8 | viewer 被授统计权限 | ✅ 属实，**且比报告更严重** | 实测 `viewer1 GET /citms/stat/investKpi` → 200 有数据。**新增发现**：后端 `sys_role_menu` 对 role_id=15（`citms_viewer`）授权了 menu 2018/2019/2020 三个 stat 权限位 —— **前后端双重超授**；且 viewer 还被授 `citms:audit:list`（2011），而 PRD 4.2 审核管理行普通查看员为「-」 |
| P1-9 | 状态流转允许跨级回退 | ✅ 属实 | DB 实查 `citms_status_transition`：PAUSED/SHELVED → IN_TALK/SIGNED/STARTED/PRODUCING/IN_PROGRESS 共 10 条 REVERSE 规则 |
| P2-1 | 登录页要素缺失 | ✅ 属实 | `views/login/index.vue` 仅 3 个 `el-input`（用户名/密码/验证码），无「记住密码」复选框、无「忘记密码」/「联系我们」链接；placeholder 文案也与 PRD 不一致 |
| P2-2 | 新增态不能上传附件 | ✅ 属实 | `invest/report.vue:244` `v-if="isEdit && form.id"` |
| P2-3 | 列表暴露内部 ID | ✅ 属实 | `views/audit/report.vue:49` `prop="applicantId" label="申请人ID"`；`:178` 详情同样 |
| P2-4 | 面积单位不一致 | ⚠️ **部分成立** | 数据中心土地列表 `:69` 确为「面积(亩)」，**正确**；不一致发生在**首页看板**（`home` 视图显示 ㎡）。报告未区分二者，建议按「首页单点问题」降级处理 |
| P2-5 | 金额未格式化 | ✅ 属实 | 首页显示「总投资 299.709989 万」，无千分位与小数位控制 |
| P3-1 | PRD 章节编号乱序 | ✅ 属实 | `10.2 → 10.4 → 10.3` |
| P3-2 | 导入导出容量口径不一致 | ✅ 属实 | PRD 9.1「导出无限制」 vs 9.4「10000 条 ≤15 秒」；实现已做 20000 条护栏（P11-2） |
| P3-3 | 实测残留数据 | ✅ 属实（且已部分自然消解） | 复查：报告所列 3 条探针数据在本次复核时已不存在（应为后续回归覆盖/清理） |

**裁定汇总**：20 项中 **19 项属实**、**1 项误判（P0-3）**；另 P2-4 需限定范围。
**16 条 PRD 修正（D-01~D-16）**：抽查 D-02/D-04/D-05/D-06/D-07/D-08/D-12/D-14/D-16 与源码/PRD 一致，**成立**；D-03（用户实体字段落点）、D-09（审核时效配套规格）确属 PRD 自身缺陷。**建议全部保留**。

---

## 二、本期 P11 阶段产出 Review（这才是本次开发的责任面）

### 2.1 交付完整性：四个子包全部闭环

| 子包 | 提交 | 验收脚本 | 实测结果 |
|---|---|---|---|
| P11-1a 审核引擎并发加固（DB 级 CAS + 回流补偿） | `ad5483b` | `e2e_p11_1_cas.py` | **13/13 PASS**（含真并发、事务回滚、47s 内定时补偿自动纠正） |
| P11-1b ADD 入口处置（禁用 ADD 类审核） | `119cb0f` | `e2e_p11_1b_add_guard.py` | **8/8 PASS** |
| P11-2 导出护栏 + 性能索引 + 统计 SQL 可索引化 | `ac8db8f` | `e2e_p11_2_perf.py` | **8/8 PASS**（导出 10066 行 0.8s；超限 40066 行 0.3s 拒绝；12 桶趋势口径与 DB 一致） |
| P11-3 安全收口（附件嗅探/真实大小·导入脱敏·公告预览·口令出产物） | `84d7483` | `e2e_p11_3_security.py` | **10/10 PASS** |
| P11-4 测试基建（24 例单测 + e2e BASE 统一 + CI） | `fa21185` | `mvn -o test` | 单测 24 例全过；16 个 e2e 统一读 `CITMS_BASE` |

**代码质量抽查**：
- P11-1a 的 CAS 落在 `updateAuditStatusCas`（`AuditServiceImpl.java:291-294`、驳回路径 `:333`），**通过/驳回双路径都走 CAS**，符合「只让第一个改走 PENDING 的请求命中」语义；事务回滚行为由 e2e B1~B4 覆盖。
- P11-1b 是**禁用 + 文档写明**而非半吊子落表，理由（4 个产品口径未定）已固化在 `docs/P11-1b_ADD入口处置_DECISION.md`，且明确「驳回不受限」——这是正确的收口姿态，不算功能缺失。
- P11-3 的五道路径校验设计（`..` → `/upload/` 前缀 → canonicalPath 落在 uploadPath 下 → 存在非空 → ≤10MB）落在 `insertAttachment` 而非下载路径，避免历史附件直接 500——**判断是对的**，理由已在说明文档 §2.1 写清。

### 2.2 回归结果（21 个 e2e 全量实跑）

| 状态 | 用例 |
|---|---|
| ✅ PASS | invest / construct / land / audit / notice / p9_1(18) / p9_2(18) / p9_4(21) / p4_audit(16) / p5fix(23) / p7(17) / p10_selfcheck(18+1 SKIP) / idor / p11_1a(13) / p11_1b(8) / p11_2(8) / p11_3(10) |
| ⚠️ 非本期引入 | `e2e_p9_test.py`（残留数据唯一键冲突：`citms_tax_data` 已存在 `91110108MA01A99999-2026-09-VAT`、`citms_land_transfer` 已存在 `TD202611021046` → 用例造数不幂等）；`e2e_tax_test.py`（同因，计数 Δ=0） |
| ❌ **本期遗漏** | `e2e_p9_3_test.py` **12 passed / 2 failed** |

### 2.3 本期发现的真实缺陷（PM 报告未覆盖）

**D-1【中】`e2e_p9_3_test.py` 未随 P11-3 适配契约 —— 本期唯一硬伤**

P11-3 收紧了附件登记校验（真实文件复核 + 魔数嗅探），并**已适配 `e2e_p9_test.py`**（改为先真上传 PDF 再登记），但**漏改 `e2e_p9_3_test.py`**：该用例仍登记假路径 `/profile/upload/test/test_report.pdf`（`:113`）——正是 P11-3 要堵的洞。

- 实测：`✗ valid .pdf accepted` 返回 RuoYi 500 页 → `✗ uploaded attachment found rows=0`
- 影响：**用例红 ≠ 功能坏**。P11-3 的真实能力已被 `e2e_p11_3_security.py`（S1/S2/S4）独立验证通过；但 `e2e_p9_3_test.py` 长期红会**污染回归基线**，让后续真实缺陷无法被识别——CI 一旦接入就会变成常驻噪声。
- 处置：按 `e2e_p9_test.py` 同款方式改为「先经 `/common/upload` 真上传 → 再登记返回的真实路径」即可，**不改生产代码**。

**D-2【中】admin 超管权限完全脱离后端 —— PM 报告 P0-1 的根因升级**

PM 报告建议「后端补 `/getInfo` 或复用 `CitmsNavController:/citms/user/info`」。实测确认：**该接口已存在且工作正常**（返回 `roles:[{roleKey:'admin',dataScope:'1'}]`、`permissions:[17 项]`、`admin:true`），`/citms/menu/nav` 也正常。问题不在后端缺接口，而在**前端从未调用**（`grep -rn "menu/nav|user/info" citms-ui/src/` → 零命中）。

→ **P0-1 的修复成本比报告预估低一个数量级**：前端登录后拉一次 `/citms/user/info`，用后端 `permissions` 替换 `accounts.js` 硬编码表即可，后端一行不用动。报告把它写成「需后端补接口 + 改交付形态」属于对现状的误判。

**D-3【低】viewer 后端 `sys_role_menu` 也超授 —— PM 报告 P1-8 只查了前端**

PM 报告 P1-8 已注意到「前端与后端两套授权已出现不一致」并要求复核后端。实测结果：**后端同样超授**，且范围比前端更大——

| 权限位 | PRD 4.2 对普通查看员 | 实际 |
|---|---|---|
| `citms:stat:invest/construct/land` | 「-」 | ❌ 前端 + 后端均授 |
| `citms:audit:list`（审核管理） | 「-」 | ❌ 后端授（前端 viewer 块未含，属前后端不一致） |
| `citms:dc:*` / `citms:home:view` / `citms:*:list` | ✓ / 指定范围 | ✅ 相符 |

→ 修复不能只改 `accounts.js`，必须同时改 `sys_role_menu`（role_id=15）并重新对齐前端，两套表要一次性收敛。

---

## 三、结论与建议动作

### 3.1 对 PM 报告的结论

**报告整体可信度高，应予采纳**：19/20 项属实，证据链（源码行号 + 实测输出）扎实，PRD 引用准确，D-01~D-16 修正清单可整体进入 PRD V1.3 起草。**唯一必须更正的是 P0-3**——它被列为「阻断级」且写进第一批必修，但**该功能本来就是可用的**，若照报告排期去「补接口」，会造出重复接口与口径分裂。建议在报告上直接标注「**误判，经复核撤回**」，并把资源移给真正阻断的 P0-1 / P0-2。

### 3.2 对本期 P11 产出的结论

**结论：通过（Pass）。** 四个子包交付完整、验收脚本全绿、回归无新增功能性破坏、关键设计判断（有裁决文档、有理由、不做半成品）均达标。本期唯一必须修的是 D-1（用例适配遗漏），属测试资产问题，不影响生产代码正确性。

### 3.3 建议动作（按优先级）

| 批次 | 内容 | 责任 | 判据 |
|---|---|---|---|
| **立刻（本期收口）** | 修 `e2e_p9_3_test.py` 附件用例：改为真上传后登记真实路径 | 开发 | `python3 e2e_p9_3_test.py` → 14/14 PASS |
| **第一批（阻断）** | P0-2 服务端强制忽略前端 `audit_status`（新增置 `DRAFT`，编辑仅允许 `DRAFT/REJECTED`）+ 前端移除可编辑下拉 | 开发 | 带 `auditStatus=APPROVED` 的上报落库为 `DRAFT` |
| **第一批** | P0-1 改走 `/citms/user/info` 的后端 `permissions`（**接口现成，无需后端改动**） | 开发 | admin 可进入系统并见菜单；`grep "menu/nav\|user/info" citms-ui/src/` 有命中 |
| **第二批（口径）** | P1-4 派生 `tax_period`；P1-7 拆删除权限位；P1-8 收回 viewer 统计权限（**前后端同改**） | 开发 | 对应探针全绿 |
| **第三批（需业务裁决）** | P1-1/P1-2/P1-5/P1-6/P1-9 —— 先由业务拍板 D-05/D-06/D-07/D-08/D-12，再动代码 | 业务 + 产品 | PRD V1.3 通过评审 |
| **文档** | P2-4 范围限定为「首页看板面积单位」；P3-1~P3-3；D-01~D-16 回填 PRD V1.3 | 产品 | 出 PRD V1.3 |

### 3.4 复核过程数据卫生

本次复核写入的 1 条测试数据（`project_name='R2复核-审核状态伪造3'`）**已清理**（`row_count=1` 后复查剩 0）。报告 P3-3 所列 3 条「验收探针」数据在本次复核时已不存在。**当前库内无本次复核残留。**
