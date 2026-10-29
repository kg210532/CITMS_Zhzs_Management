package com.ruoyi.citms.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 富文本清洗单测（P11-4，覆盖 P11-3 新增的公告预览清洗链路所依赖的 HtmlSanitizer）
 */
class HtmlSanitizerTest
{
    @Test
    @DisplayName("script 整段剥除（含内容）")
    void stripsScript()
    {
        String out = HtmlSanitizer.sanitize("<p>正文</p><script>alert(1)</script>");
        assertFalse(out.toLowerCase().contains("<script"), out);
        assertFalse(out.contains("alert(1)"), out);
        assertTrue(out.contains("正文"), out);
    }

    @Test
    @DisplayName("img 的 onerror 事件属性被剥除")
    void stripsEventAttributes()
    {
        String out = HtmlSanitizer.sanitize("<img src=\"x\" onerror=\"alert(1)\">");
        assertFalse(out.toLowerCase().contains("onerror"), out);
    }

    @Test
    @DisplayName("a 的 javascript: 协议不被保留")
    void stripsJavascriptHref()
    {
        String out = HtmlSanitizer.sanitize("<a href=\"javascript:alert(1)\">x</a>");
        assertFalse(out.toLowerCase().contains("javascript:"), out);
    }

    @Test
    @DisplayName("img 的 data: 协议按白名单保留（P11-3 显式放行）")
    void keepsDataImage()
    {
        String out = HtmlSanitizer.sanitize("<img src=\"data:image/png;base64,iVBORw0KGgo=\">");
        assertTrue(out.contains("data:image/png"), out);
    }

    @Test
    @DisplayName("table/td 的 colspan 等白名单标签属性保留")
    void keepsTableMarkup()
    {
        String out = HtmlSanitizer.sanitize("<table><tr><td colspan=\"2\">A</td></tr></table>");
        assertTrue(out.contains("<table"), out);
        assertTrue(out.contains("colspan"), out);
    }

    @Test
    @DisplayName("null 透传 null")
    void nullPassThrough()
    {
        assertNull(HtmlSanitizer.sanitize(null));
    }

    @Test
    @DisplayName("纯文本原样保留")
    void plainTextKept()
    {
        assertEquals("hello", HtmlSanitizer.sanitize("hello"));
    }
}
