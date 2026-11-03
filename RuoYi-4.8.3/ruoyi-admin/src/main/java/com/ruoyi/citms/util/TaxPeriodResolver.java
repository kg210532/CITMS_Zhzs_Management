package com.ruoyi.citms.util;

import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.StringUtils;

/**
 * 税款所属期（tax_period）派生工具（R2 验收 P1-4，批次 2-C）
 *
 * <p><b>背景</b>：税务数据同时存了三个字段——{@code tax_period}（所属期，
 * 形如 {@code 2026-05}）、{@code tax_year}（年度）、{@code tax_month}（月份）。
 * 原实现里，新增/编辑路径<b>不派生</b> {@code tax_period}：前端传什么落什么。
 * 于是出现「所属期与年/月不一致」的脏数据（R2 验收实测：传
 * {@code taxPeriod=1999-01} + {@code taxYear=2026} + {@code taxMonth=5}
 * → 落库 {@code 1999-01}）——按所属期做统计必然错年错月。</p>
 *
 * <p><b>统一语义</b>（与 PRD 口径一致：所属期 = 年 + 月）：</p>
 * <ol>
 *   <li><b>年 + 月都有值</b> → 以年/月为准派生 {@code yyyy-MM}，
 *       <b>忽略前端传入的 {@code tax_period}</b>（防止三者打架时以讹传讹）。</li>
 *   <li><b>只有 {@code tax_period} 有值</b> → 反解出年/月并回填
 *       （保持历史导入/只传所属期的调用方兼容）。</li>
 *   <li><b>三者皆空</b> → 抛 {@link ServiceException}，提示明确
 *       （不做静默默认值，避免落库空所属期导致统计口径再次错乱）。</li>
 * </ol>
 *
 * <p><b>为什么服务端派生而不是前端拼</b>：前端拼的值仍可被绕过（改请求即可），
 * 而「所属期」是统计口径的基准，必须由服务端唯一裁定。</p>
 *
 * @author CITMS
 */
public final class TaxPeriodResolver
{
    /** 税款所属期格式：yyyy-MM */
    public static final String PERIOD_PATTERN = "yyyy-MM";

    private TaxPeriodResolver()
    {
    }

    /**
     * 解析并回填税务数据的「所属期 / 年度 / 月份」三者（就地修改入参）。
     *
     * @param taxPeriod 前端传入的所属期（可为空；仅在年/月缺失时作为反解来源）
     * @param taxYear   前端传入的年度（可为空）
     * @param taxMonth  前端传入的月份（可为空）
     * @return 派生出的所属期（yyyy-MM）
     * @throws ServiceException 年月与所属期三者皆空，或月份越界时抛出
     */
    public static String resolve(String taxPeriod, Integer taxYear, Integer taxMonth)
    {
        // ① 年 + 月齐全 → 以年/月为准派生（忽略前端传入的 tax_period）
        if (taxYear != null && taxMonth != null)
        {
            if (taxMonth < 1 || taxMonth > 12)
            {
                throw new ServiceException("税款所属期非法：月份必须在 1~12 之间，当前为 " + taxMonth);
            }
            return format(taxYear, taxMonth);
        }

        // ② 只有所属期 → 反解年/月（兼容只传所属期的历史导入 / 调用方）
        if (StringUtils.isNotEmpty(taxPeriod))
        {
            String[] parts = taxPeriod.trim().split("-");
            if (parts.length != 2)
            {
                throw new ServiceException("税款所属期格式错误（应为 yyyy-MM）：" + taxPeriod);
            }
            try
            {
                int year = Integer.parseInt(parts[0].trim());
                int month = Integer.parseInt(parts[1].trim());
                if (month < 1 || month > 12)
                {
                    throw new ServiceException("税款所属期非法：月份必须在 1~12 之间，当前为 " + month);
                }
                return format(year, month);
            }
            catch (NumberFormatException e)
            {
                throw new ServiceException("税款所属期格式错误（应为 yyyy-MM）：" + taxPeriod);
            }
        }

        // ③ 年/月不齐全且无所属期 → 明确报错，不落空所属期
        throw new ServiceException("税款所属期必填：纳税年度与月份不能为空");
    }

    /**
     * 反解所属期 → 年度（供调用方回填 tax_year）。
     *
     * @param taxPeriod 所属期（yyyy-MM）
     * @return 年度；解析失败返回 null（由调用方决定是否报错）
     */
    public static Integer yearOf(String taxPeriod)
    {
        if (StringUtils.isEmpty(taxPeriod))
        {
            return null;
        }
        String[] parts = taxPeriod.trim().split("-");
        if (parts.length != 2)
        {
            return null;
        }
        try
        {
            return Integer.valueOf(parts[0].trim());
        }
        catch (NumberFormatException e)
        {
            return null;
        }
    }

    /**
     * 反解所属期 → 月份（供调用方回填 tax_month）。
     *
     * @param taxPeriod 所属期（yyyy-MM）
     * @return 月份；解析失败返回 null
     */
    public static Integer monthOf(String taxPeriod)
    {
        if (StringUtils.isEmpty(taxPeriod))
        {
            return null;
        }
        String[] parts = taxPeriod.trim().split("-");
        if (parts.length != 2)
        {
            return null;
        }
        try
        {
            return Integer.valueOf(parts[1].trim());
        }
        catch (NumberFormatException e)
        {
            return null;
        }
    }

    /**
     * 由年度 + 月份拼出所属期（yyyy-MM）。
     *
     * @param year  年度
     * @param month 月份
     * @return 所属期字符串
     */
    public static String format(int year, int month)
    {
        return String.format("%04d-%02d", year, month);
    }
}
