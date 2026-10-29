package com.ruoyi.citms.util;

import java.util.List;

/**
 * 导出容量护栏（P11-2，对应评审 P1-3）
 *
 * <p>背景：4 个业务模块（+ 数据中心/审核/公告）的 {@code /export} 原先直接把全表查询结果
 * 交给 {@code ExcelUtil.exportExcel}，1 万行即 OOM 风险。已核实 Excel 写入侧本身是
 * {@code SXSSFWorkbook(500)} 流式（{@code ExcelUtil.java:1692-1698}），**真正的瓶颈是
 * 上游一次性物化的全量 List**，所以护栏必须放在「取数」这一层。</p>
 *
 * <p><b>为什么是「拒绝」而不是「截断」</b>：截断后用户会把不完整文件当全量数据使用，
 * 比明确报错危险得多。</p>
 *
 * <p><b>为什么判定必须在 {@code util.exportExcel(...)} 之前</b>：
 * {@code ExcelUtil.exportExcel(HttpServletResponse)} 在 {@code ExcelUtil.java:648}
 * 执行 {@code wb.write(response.getOutputStream())} 才提交响应，且 {@code :650-653} 的
 * catch 只 log 不抛。一旦走到那里，任何异常都无法再转成前端提示，用户只会拿到
 * 0 字节或半截 xlsx。</p>
 *
 * <p>配套：Service 侧用 {@code PageHelper.startPage(1, MAX_ROWS + 1, false)} 把 SQL 变成
 * {@code LIMIT 20001}，保证「内存有界」且能区分「恰好等于上限」与「超限」。</p>
 *
 * @author CITMS
 */
public final class ExportLimits
{
    /**
     * 单次导出行数上限。
     *
     * <p>取值依据：评审硬验收口径是「1 万行导出 ≤15s 不 OOM」，上限须 ≥1 万才能跑出该基线；
     * 取 2 倍余量吸收日常筛选误差，同时把堆占用控制在约 20MB（业务实体约 40 字段，1KB/行）。</p>
     */
    public static final int MAX_ROWS = 20000;

    private ExportLimits()
    {
    }

    /**
     * 是否超限。
     *
     * <p>注意：调用方必须使用「取 MAX_ROWS + 1 行」的查询，否则 {@code size() == MAX_ROWS}
     * 无法区分「刚好 20000 行」与「20000 行以上被截断」。</p>
     */
    public static boolean overLimit(List<?> rows)
    {
        return rows != null && rows.size() > MAX_ROWS;
    }

    /**
     * 超限提示文案（必须同时回显上限值与实际检出数，否则用户不知道该缩小到什么程度）。
     */
    public static String overLimitMessage(int loaded)
    {
        return "当前筛选结果超过单次导出上限 " + MAX_ROWS + " 条（已检出 " + loaded
                + " 条以上），请缩小筛选范围后重试（如限定上报时间、街道或录入单位）";
    }
}
