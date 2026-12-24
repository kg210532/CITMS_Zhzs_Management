# CITMS — 综合治税信息管理系统

> CITMS (Comprehensive Information Tax Management System) is an open-source information management system for comprehensive tax governance, covering investment promotion, construction projects, land, taxation, and review workflows. Built with Spring Boot, MyBatis-Plus, Vue 3, and Element Plus on top of RuoYi-Vue, it is designed for the stability, auditability, and domestic-technology compatibility requirements of government information systems.

## 项目简介

CITMS 面向综合治税业务场景，将招商、建设、土地、税务与审核等环节纳入统一的信息管理平台，解决跨部门数据分散、流程留痕不足、统计口径不一致等问题。

设计取向：

- **成熟稳定优先**：政务系统对稳定性要求极高，优先选择社区活跃、文档完善、经过大规模验证的技术。
- **国产化兼容**：MySQL、Vue、ECharts 等均为国内主流选择，便于后续信创适配（如替换为达梦数据库、麒麟系统等）。
- **团队能力匹配**：Spring Boot + MyBatis-Plus + Vue + Element Plus 是国内 Java 开发团队最熟悉的技术组合，人才招聘和协作成本低。
- **适度前瞻**：JDK 17、Vue 3、Vite 等均为当前 LTS 或主流版本，保证 3–5 年技术生命周期。
- **单体优先**：200 并发、百万级数据规模无需微服务拆分，单体架构足够，降低运维复杂度。

## 功能模块

- **招商管理**：招商项目与企业信息维护、跟进记录。
- **建设管理**：建设项目全过程信息管理。
- **土地管理**：土地相关业务数据管理。
- **税务管理**：涉税业务数据维护与查询。
- **审核管理**：业务审核流程、权限控制与操作留痕。
- **系统管理**：用户、角色、菜单、字典、日志等基础能力（基于 RuoYi-Vue）。

## 技术栈

| 层 | 技术 |
|---|---|
| 后端 | Java 17、Spring Boot 4.0.3、MyBatis-Plus、RuoYi-Vue 4.8.3 |
| 前端 | Vue 3、Vite、Element Plus、ECharts |
| 数据库 | MySQL 5.7 |
| 构建 | Maven |

## 目录结构

```text
├── RuoYi-4.8.3/     # 后端（RuoYi-Vue 基础框架 + CITMS 业务模块）
├── citms-ui/        # 前端（Vue 3）
├── docs/            # 产品需求、技术方案与阶段规划文档
├── sql/             # 数据库脚本
├── start-all.sh     # 一键启动（后端 + 前端）
└── stop-all.sh      # 一键停止
```

## 快速开始

环境要求：JDK 17、Maven 3.9+、MySQL 5.7、Node.js（前端）。

1. 创建数据库并导入 `sql/` 下的脚本。
2. 修改后端数据源配置（`RuoYi-4.8.3/ruoyi-admin/src/main/resources/application-druid.yml`）为本地数据库连接。
3. 启动：

```bash
bash start-all.sh            # 后端(8081) + 前端(5173)
bash start-all.sh --backend  # 只启动后端
bash start-all.sh --frontend # 只启动前端
bash stop-all.sh             # 停止
```

启动后访问前端 http://localhost:5173 ，后端接口 http://localhost:8081 。

> 部署细节与环境说明见 [部署环境说明.md](部署环境说明.md)。生产环境部署前请务必修改默认账号口令与数据库连接信息。

## 项目状态

- P0–P10 阶段已全部收口并合并至 `master`，包含联调演示数据自查与验收脚本（根目录 `e2e_*_test.py`）。
- 产品需求与技术方案见 `docs/`（PRD、技术实现方案、阶段规划）。

## 维护者

本项目由 [@kg210532](https://github.com/kg210532) 作为主要维护者（primary maintainer）负责方向规划、代码审查、版本发布与问题处理。开发过程采用 AI 辅助编程（vibe coding）工作流，所有变更经人工验收后合并。

## 参与贡献

欢迎通过 Issue 反馈问题或提出建议。提交 Pull Request 前请先开 Issue 说明变更意图，并确保自测通过。

## 许可证

本项目许可证见 [LICENSE](LICENSE) 文件。基础框架 RuoYi-Vue 遵循其上游许可证。
