# CitmsSystemManager 前端（citms-ui）

综合治税系统（CITMS）前端 SPA。基于 **Vite + Vue 3 + Element Plus + Pinia + Vue Router + Axios** 从零自建，对接现有 RuoYi 4.8.3 非分离版后端（:8080），界面采用现代扁平政务风格。

## 快速开始

```bash
npm install
npm run dev      # 开发服务器 http://localhost:5173
npm run build    # 生产构建到 dist/
```

> 开发模式下浏览器只与 `:5173` 同源通信，由 Vite 代理 `/dev-api` → `:8080` 转发到后端，Shiro 的 JSESSIONID 会话 Cookie 随代理透传，**无需后端任何改造**（无 CORS、无 JWT）。

## 演示账号（密码均为 `admin123`）

| 账号 | 角色 | 说明 |
|------|------|------|
| admin_citms | 系统管理员 | 全量菜单与配置权限 |
| reporter1 | 信息上报员 | 各业务模块数据上报 |
| auditor1 | 信息审核员 | 数据校对与审核 |
| analyst1 | 数据分析员 | 数据中心与统计分析 |
| leader1 | 分管领导 | 查看全局看板与审核结论 |
| viewer1 | 只读访客 | 仅浏览已发布内容 |

## 目录结构

```
src/
├─ config/        # 菜单树 / 字典种子 / 账号角色 / 系统常量（品牌名 CitmsSystemManager）
├─ utils/         # request(Axios) / auth(会话)
├─ api/           # login 等接口封装
├─ store/         # Pinia: user / app / dict
├─ router/        # 路由 + 动态路由生成 + 登录守卫
├─ layout/        # 主框架（侧栏动态菜单 / 顶栏 / 角色切换器）
├─ components/     # DictTag 字典标签
├─ composables/   # useDict 字典钩子
└─ views/         # login / dashboard / placeholder / error
```

## 品牌说明

系统统一命名为 **CitmsSystemManager**（浏览器标签、登录页、顶栏、版权均为该标识，界面内文字仍为中文）。前端不渲染 RuoYi 默认 Thymeleaf 模板，且动态菜单仅加载 CITMS 业务树（menu_id ≥ 2000），彻底去除若依/RuoYi 字样与默认演示菜单。

## 已知边界（P2 阶段）

- 业务功能页（招商/建设/土地/税务/审核/统计）当前为占位页，后续阶段实现。
- 后端 RuoYi 4.8.3 非分离版无 `getRouters` / `getInfo` / `dict/type/{type}` 等 JSON 接口，故：
  - 菜单由前端 `src/config/menu.js` 统一定义（后续可改为后端驱动）；
  - 字典由 P1 SQL 种子 `src/config/dictData.js` 预热；
  - 登录态由 JSESSIONID Cookie 维持，用户名用于界面展示（后续可加 `/citms/user/info` 接口）。
- 不修改后端原生表与框架代码，遵守项目「只增表不改若依原生表」红线。
