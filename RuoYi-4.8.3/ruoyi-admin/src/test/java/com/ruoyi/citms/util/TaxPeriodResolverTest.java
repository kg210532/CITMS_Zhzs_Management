package com.ruoyi.citms.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.ruoyi.common.exception.ServiceException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 税款所属期派生单测（R2 验收 P1-4 / 批次 2-C）
 *
 * <p>核心语义：<b>年度 + 月份是权威来源</b>，传入的所属期只在年/月缺失时用于反解。
 * 这条规则防的是「三者打架时以讹传讹」——R2 验收实测曾出现
 * {@code taxPeriod=1999-01} + {@code taxYear=2026} + {@code taxMonth=5} 落库 1999-01。</p>
 */
class TaxPeriodResolverTest
{
    // ────────────────────────── 派生（年 + 月为准） ──────────────────────────

    @Test
    @DisplayName("年 + 月齐全 → 以年/月派生，忽略传入的 taxPeriod")
    void yearMonthWins()
    {
        assertEquals("2026-05", TaxPeriodResolver.resolve("1999-01", 2026, 5));
        assertEquals("2026-05", TaxPeriodResolver.resolve(null, 2026, 5));
        assertEquals("2026-05", TaxPeriodResolver.resolve("", 2026, 5));
    }

    @Test
    @DisplayName("月份补零：5 → 05（yyyy-MM 格式）")
    void monthZeroPadded()
    {
        assertEquals("2026-01", TaxPeriodResolver.resolve(null, 2026, 1));
        assertEquals("2026-09", TaxPeriodResolver.resolve(null, 2026, 9));
        assertEquals("2026-12", TaxPeriodResolver.resolve(null, 2026, 12));
    }

    @Test
    @DisplayName("月份越界 → 抛 ServiceException")
    void monthOutOfRange()
    {
        assertThrows(ServiceException.class, () -> TaxPeriodResolver.resolve(null, 2026, 0));
        assertThrows(ServiceException.class, () -> TaxPeriodResolver.resolve(null, 2026, 13));
        assertThrows(ServiceException.class, () -> TaxPeriodResolver.resolve("2026-13", null, null));
    }

    // ────────────────────────── 反解（只有所属期） ──────────────────────────

    @Test
    @DisplayName("只有 taxPeriod → 解析出所属期（年/月由调用方回填）")
    void resolveFromPeriodOnly()
    {
        assertEquals("2026-05", TaxPeriodResolver.resolve("2026-05", null, null));
        assertEquals("2026-05", TaxPeriodResolver.resolve("2026-05", null, null));
        assertEquals("1999-01", TaxPeriodResolver.resolve("1999-01", null, null));
    }

    @Test
    @DisplayName("只有 taxPeriod 且格式错误 → 抛 ServiceException")
    void badPeriodFormat()
    {
        assertThrows(ServiceException.class, () -> TaxPeriodResolver.resolve("2026", null, null));
        assertThrows(ServiceException.class, () -> TaxPeriodResolver.resolve("abc-de", null, null));
        assertThrows(ServiceException.class, () -> TaxPeriodResolver.resolve("2026-xx", null, null));
    }

    @Test
    @DisplayName("年或月只有其一 + 无所属期 → 视为必填缺失，抛异常")
    void partialYearMonthRejected()
    {
        assertThrows(ServiceException.class, () -> TaxPeriodResolver.resolve(null, 2026, null));
        assertThrows(ServiceException.class, () -> TaxPeriodResolver.resolve(null, null, 5));
    }

    @Test
    @DisplayName("三者皆空 → 抛 ServiceException（不落空所属期）")
    void allEmptyRejected()
    {
        assertThrows(ServiceException.class, () -> TaxPeriodResolver.resolve(null, null, null));
        assertThrows(ServiceException.class, () -> TaxPeriodResolver.resolve("", null, null));
    }

    // ────────────────────────── 年月反解辅助 ──────────────────────────

    @Test
    @DisplayName("yearOf / monthOf：从所属期反解年与月")
    void yearMonthOf()
    {
        assertEquals(Integer.valueOf(2026), TaxPeriodResolver.yearOf("2026-05"));
        assertEquals(Integer.valueOf(5), TaxPeriodResolver.monthOf("2026-05"));
        assertEquals(Integer.valueOf(1), TaxPeriodResolver.monthOf("2026-01"));
        assertEquals(Integer.valueOf(12), TaxPeriodResolver.monthOf("2026-12"));
    }

    @Test
    @DisplayName("yearOf / monthOf：非法输入返回 null（由调用方决定是否报错）")
    void yearMonthOfInvalid()
    {
        assertNull(TaxPeriodResolver.yearOf(null));
        assertNull(TaxPeriodResolver.yearOf(""));
        assertNull(TaxPeriodResolver.yearOf("2026"));
        assertNull(TaxPeriodResolver.monthOf("2026"));
        assertNull(TaxPeriodResolver.monthOf("abc-de"));
    }

    @Test
    @DisplayName("format：年 + 月 → yyyy-MM")
    void format()
    {
        assertEquals("2026-05", TaxPeriodResolver.format(2026, 5));
        assertEquals("2026-01", TaxPeriodResolver.format(2026, 1));
    }
}
