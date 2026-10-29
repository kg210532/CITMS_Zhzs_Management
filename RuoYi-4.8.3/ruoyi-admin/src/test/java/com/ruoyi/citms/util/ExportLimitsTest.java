package com.ruoyi.citms.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 导出容量护栏单测（P11-4，覆盖 P11-2 的 P1-3 修复）
 *
 * <p>边界语义很重要：Service 侧按 {@code MAX_ROWS + 1} 行探测，因此
 * {@code size == MAX_ROWS} 必须判为**未超限**（否则恰好 20000 行会被误拒）。</p>
 */
class ExportLimitsTest
{
    private static List<String> rows(int n)
    {
        List<String> l = new ArrayList<String>(n);
        for (int i = 0; i < n; i++)
        {
            l.add("r" + i);
        }
        return l;
    }

    @Test
    @DisplayName("恰好等于上限 → 未超限")
    void exactlyMaxNotOverLimit()
    {
        assertFalse(ExportLimits.overLimit(rows(ExportLimits.MAX_ROWS)));
    }

    @Test
    @DisplayName("上限 + 1 → 超限（探测行的意义）")
    void maxPlusOneIsOverLimit()
    {
        assertTrue(ExportLimits.overLimit(rows(ExportLimits.MAX_ROWS + 1)));
    }

    @Test
    @DisplayName("空列表与 null 都不算超限")
    void emptyAndNullSafe()
    {
        assertFalse(ExportLimits.overLimit(Collections.<String>emptyList()));
        assertFalse(ExportLimits.overLimit(null));
    }

    @Test
    @DisplayName("提示语必须同时回显上限与已检出数（用户才知道缩多少）")
    void messageShowsBothNumbers()
    {
        String msg = ExportLimits.overLimitMessage(ExportLimits.MAX_ROWS + 1);
        assertTrue(msg.contains(String.valueOf(ExportLimits.MAX_ROWS)), msg);
        assertTrue(msg.contains(String.valueOf(ExportLimits.MAX_ROWS + 1)), msg);
        // 明确提示「拒绝」而非「截断」的语义：文案里要有缩范围的动作指引
        assertTrue(msg.contains("缩小筛选范围"), msg);
    }

    @Test
    @DisplayName("上限值为 20000（与文档口径一致，防止被静默改动）")
    void maxRowsValuePinned()
    {
        assertEquals(20000, ExportLimits.MAX_ROWS);
    }
}
