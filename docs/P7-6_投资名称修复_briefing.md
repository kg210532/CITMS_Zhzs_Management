# P7-6 修复 Briefing · 建设列表「所属招商项目」显示"—"

> 用途：把下方代码块整体复制到**新开的** WorkBuddy 窗口（本地 Qwen3.8 / 阿千）。
> 前提：`bash ~/.workbuddy/citms-local-llm/start-llm.sh` 已启动（llama-server 监听 8080），否则本地模型不可用。
> （2026-09-15：本地 LLM 启动脚本已隔离出项目目录，三个脚本现同位于 `~/.workbuddy/citms-local-llm/`。）
> 根因与改动位置均由宿主侧实测定位，阿千**不需要探索**。

---

## 一、根因（已实测确认，勿重复排查）

| 层 | 状态 |
|---|---|
| 前端 `construct/report.vue` L56–58 | ✅ 已有「所属招商项目」列，取 `row.investProjectName \|\| '—'` |
| 后端 `com.ruoyi.citms` 搜索 `investProjectName` | ❌ **0 命中** |
| `ConstructionProject.java` | ❌ 只有 `investmentProjectId`（L40），**无名称字段** |
| `ConstructionProjectMapper.xml` | ❌ resultMap 无映射、`selectConstructionProjectVo` 无 JOIN |

→ 结论：**不是前端 bug**，是后端从未把父项名称查出来，前端一直走兜底 `'—'`。

## 二、⚠️ 最容易踩的坑（务必照做）

招商表 `citms_investment_project` 与建设表 `citms_construction_project` **重名列极多**
（`id`／`project_name`／`project_code`／`dept_id`／`user_id`／`create_by`／`create_time`／`is_deleted` …），
而现有 `selectConstructionProjectVo` 的 select 列表**全无表别名**。

若只加 JOIN 不改 select 列表 → **立刻报错** `Column 'id' in field list is ambiguous`。
**必须给 select 列表的每一列补 `i.` 前缀。**

已确认安全项：
- `@DataScope(deptAlias = "i", userAlias = "i")`（ServiceImpl L46/53/110/150）→ dataScope 生成的 `i.dept_id` / `i.user_id` 自带别名，加 JOIN 不产生歧义；
- 4 个使用该 Vo 的查询（byId / byIdAuth / byCode / list）的 where 子句**不用改**——LEFT JOIN 是一对一（`investment_project_id` 单值），不会产生重复行。

---

## 三、可复制 Prompt

```text
【任务】CITMS P7-6：修复建设列表「所属招商项目」永远显示"—"

【窗口纪律】这是一个全新窗口，本任务全程只用这一个窗口，中途不要另开窗口。

【根因已由 host 查清，不要重复探索，直接采信】
- 前端 construct/report.vue L56-58 已有该列，取 row.investProjectName || '—'
- 后端 com.ruoyi.citms 全量搜索 investProjectName = 0 命中：
  · ConstructionProject.java 只有 investmentProjectId（L40），无名称字段
  · ConstructionProjectMapper.xml resultMap 无映射、selectConstructionProjectVo 无 JOIN
→ 因此永远显示兜底"—"，不是前端 bug。

【改动清单：只改这 2 个文件，不要动其它】

1) RuoYi-4.8.3/ruoyi-admin/src/main/java/com/ruoyi/citms/domain/ConstructionProject.java
   a. 在 `private Long investmentProjectId;`（约 L40）之后新增：
        /** 所属招商父项名称（列表展示用，非持久化列） */
        private String investProjectName;
   b. 在 getInvestmentProjectId/setInvestmentProjectId（约 L138-139）之后补 getter/setter
   c. 在 toString() 里 investmentProjectId 那一行（约 L194）之后补：
        .append("investProjectName", getInvestProjectName())
   ⚠️ 不要给它加 @Excel 注解——会改变导出列，可能影响既有导出断言。

2) RuoYi-4.8.3/ruoyi-admin/src/main/resources/mapper/citms/ConstructionProjectMapper.xml
   a. resultMap（约 L7-40）内新增一行：
        <result column="invest_project_name" property="investProjectName"/>
   b. selectConstructionProjectVo（约 L42-50）改为 LEFT JOIN，最终形态：

        <sql id="selectConstructionProjectVo">
            select i.id, i.project_id, i.project_name, i.project_code, i.investment_project_id,
                   i.received_amount, i.construction_unit, i.project_address, i.total_investment, i.paid_amount,
                   i.general_contractor, i.general_contractor_contract, i.general_contractor_received,
                   i.general_contractor_paid, i.input_unit, i.industry_type, i.progress_percent, i.is_completed,
                   i.project_status, i.prev_status, i.reporter_id, i.dept_id, i.user_id, i.report_time,
                   i.audit_status, i.is_archived, i.is_deleted, i.version,
                   i.create_by, i.create_time, i.update_by, i.update_time,
                   p.project_name as invest_project_name
            from citms_construction_project i
            left join citms_investment_project p
                   on p.id = i.investment_project_id and p.is_deleted = 0
        </sql>

【⚠️ 必须照做的一点】
select 列表每一列都要补 `i.` 前缀（上表已补全）。
原因：citms_investment_project 与 citms_construction_project 重名列极多
（id / project_name / project_code / dept_id / user_id / create_by / create_time / is_deleted …），
selectVo 原样不改就加 JOIN，会立刻报 Column 'id' in field list is ambiguous。

【不要做的事】
- 不改 WHERE 里的 ${params.dataScope}（@DataScope(deptAlias="i", userAlias="i") 已带别名，安全）
- 不改 4 个使用该 Vo 的查询（byId / byIdAuth / byCode / list）的 where 子句
- 前端 construct/report.vue 不用改
- 无 DDL 变更 → 不要跑任何 sql/p*_*.sql（尤其禁止 p1_01）

【验收】
1. cd RuoYi-4.8.3 && ~/.sdkman/candidates/maven/current/bin/mvn clean package -DskipTests -o
2. 重启后端：bash start-all.sh --backend
3. 用 admin_citms / admin123 登录 http://localhost:5173
4. 打开 /citms/construct/report，确认「所属招商项目」列显示**真实项目名**；
   未关联父项的记录仍应显示"—"（验证 LEFT JOIN 语义正确，不是误显示）
5. 单独 commit，信息示例：
   fix(construct): 建设列表补齐「所属招商项目」名称（LEFT JOIN citms_investment_project）

【红线】
- 只允许改上面 2 个文件；不碰 system / framework / common
- 工具纪律：先 wc -l / Grep 定位，再 Read 带 offset/limit 只读必要 200 行内；同文件不重复读
- 完成后输出：改动 diff 摘要 + mvn 结果 + 浏览器验收结果
```

---

## 四、验收后的收尾

- 若本次由阿千完成，需同步删除 `docs/P8_数据中心_任务书.md` 里被标为「P8 顺手项」的 P7-6 条目，避免重复施工。
- 本条属 P7 阶段补丁，**不需要新打 tag**（tag `v0.8-P7-land-tax` 已含 P7 主体），单独 commit 即可。
