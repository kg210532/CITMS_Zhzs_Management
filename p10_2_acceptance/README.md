# p10_2_acceptance · P10-2 验收门禁

> 🔴 **本目录是 P10-2（超时提醒工作日修正）的独立验收门禁。**
> **允许执行 `bash run.sh`；改动本目录应与实现方分离** ——
> 门禁若由被验收的改动自行修改，就失去了把关意义。
> 若认为脚本本身有误，请在 MR / 交接说明里写明，**不要就地改**。

## 为什么要有这套脚本

2026-09-21 的首次 P10-2 交付含**一枚 P0 反向缺陷**，而同批自带的 `e2e_p10_2_workday_test.py`
报 **3/3 全绿**。根因是那个自测脚本：

> **用 Python 重写了一遍被测算法**，重写时恰好漏掉了 Java 里那行致命短路
> （`if (n <= 0) return base`），并在注释里把错误信念写死。

> **结论：测试文件里若出现被测逻辑的第二份实现，它就不构成门禁。**

所以本目录的两条硬规矩是：

1. **断言用独立推导的期望值或宽裕区间**，绝不复刻被测算法；
2. **必须经由真实入口** —— 编译磁盘上的源文件直接调用 / 通过真实 mapper 落库。

## 覆盖的断言

| ID | 层 | 断言 | 为什么必须这样测 |
|---|---|---|---|
| **S0** | 单元 | `addWorkdays` 签名为 4 参 `(Date,int,Set,Set)` | 规格 §139 固定签名，含 `extraWorkdays` |
| **S1** | 单元 | `n = 0` 与 `n = -3` **必须抛异常** | `return base` 那类静默返回是 2026-09-21 事故的放大器 |
| **A1** | 单元 | `addWorkdays('2026-09-21 10:00', 3, ∅, ∅)` 严格早于 base 且 ≥3 自然日 | 捕捉"回退 0 天"这一 P0 特征 |
| **A2** | 单元 | 同上结果 `== 2026-09-16 10:00`（周三） | 精确值，不涉节假日 |
| **A3** | 集成 | 反射调用**真实** `AuditTimeoutTask.remindPendingAudit()`（真实 mapper + 真实库）：<br>`now-2d` 的待审单**不**命中、`now-15d` 的**必须**命中 | 宽裕区间判据，无需复刻算法；走真实生产方法 |
| **A3b** | 集成 | 同上后半句 | — |
| **S2** | 集成 | `HolidayMapper.selectExtraWorkdayDates()` 存在 | 调休上班日必须能进入判据 |
| **A4a/A4b** | 单元 | `addWorkdays('2026-02-16', 1)` `== 2026-02-15`（周日调休上班）<br>`addWorkdays('2026-10-12', 1)` `== 2026-10-10`（周六调休上班） | 只测"跨长假"抓不到调休缺陷 |
| **A5** | 回归 | `e2e_p4_audit_test.py` 16/16 | 不破坏既有审核流 |

## 关键实现细节

- **测源文件，不测陈旧 class**：`run.sh` 先批量编译 `src/main/java/com/ruoyi/citms/**` 并把
  `src/main/resources/mapper/` 复制到临时目录，再把临时目录放在 classpath **最前面**，
  使其遮蔽可能陈旧的 `target/classes`。
- **集成层用最小 MyBatis 装置**（`mb-config.xml` 只注册 3 个 mapper XML）+ 反射注入 mapper 字段
  （按字段**类型**匹配，不依赖字段名），因此可在**没有 Spring 容器**的情况下调用真实定时任务方法。
- **数据自清**：集成层记录调用前 `citms_message` 的最大 id，结束后删除该 id 之后的所有消息与接收关系，
  并删除自己插入的测试行；`A3-clean` 断言"库恢复原状"。

## 运行

```bash
bash p10_2_acceptance/run.sh     # 退出码 0 = 全绿
```

前置：MySQL（3307）在跑；A5 需要后端能起来（本脚本会在 8081 空闲时**按 classpath 直启**并自行收尾）。

### 数据库连接（环境变量可覆盖）

`Acceptance.java` / `TaskProbe.java` 与 `mb-config.xml` 的连接参数均从环境变量读取，
缺省值指向本地开发库（`127.0.0.1:3307/ry`，`root` / `password`）：

| 变量 | 缺省值 |
|---|---|
| `CITMS_DB_URL` | `jdbc:mysql://127.0.0.1:3307/ry?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true&useSSL=false` |
| `CITMS_DB_USER` | `root` |
| `CITMS_DB_PWD` | `password` |

```bash
CITMS_DB_URL='jdbc:mysql://127.0.0.1:3306/ry?useUnicode=true&characterEncoding=utf8' \
CITMS_DB_PWD='your-pwd' bash p10_2_acceptance/run.sh
```

## 2026-09-21 基线（首次运行 · 修复前）

```
单元层结果: 2/7 PASS       集成层结果: 3/5 PASS
S0  FAIL  实际签名 3 params
S1  FAIL  n=0 返回 base（静默）      S1  FAIL  n=-3 返回 base
A1  PASS  （显式传 +3，算法主体是对的）
A2  PASS
A4a FAIL  得到 2026-02-13，应为 2026-02-15
A4b FAIL  得到 2026-10-09，应为 2026-10-10
S2  FAIL  未找到 selectExtraWorkdayDates()
A3  FAIL  now-2d 的待审单也被误报  ← P0 经真实生产方法复现
```

该基线用于**自证门禁有效**：这套脚本在修复前的坏代码上会红，且其 FAIL 项与缺陷根因一一对应。
修复后同脚本为 **单元 7/7 · 集成 5/5 · 回归 16/16**。
