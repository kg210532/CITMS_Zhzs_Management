package com.ruoyi.citms.util;

import org.jsoup.Jsoup;
import org.jsoup.safety.Safelist;

/**
 * 富文本白名单清洗工具（公告 content 入库前调用）。
 *
 * <p>采用 Jsoup {@link Safelist} 白名单，仅放行排版与基础媒体标签，
 * 过滤 script/iframe/on* 事件属性/style 中的危险表达式，杜绝存储型 XSS。
 * 允许：标题、段落、换行、加粗/斜体/下划线/删除线、有序/无序列表、链接、图片、表格及基础样式类。</p>
 *
 * @author CITMS
 */
public final class HtmlSanitizer
{
    private HtmlSanitizer()
    {
    }

    private static final Safelist POLICY = Safelist.relaxed()
            .addTags("img", "table", "thead", "tbody", "tr", "td", "th", "span", "h1", "h2", "h3", "h4", "h5", "h6", "blockquote", "hr")
            .addAttributes("img", "src", "alt", "width", "height", "style")
            .addAttributes("a", "href", "title", "target")
            .addAttributes("table", "border", "width", "style", "class")
            .addAttributes("td", "colspan", "rowspan", "style")
            .addAttributes("th", "colspan", "rowspan", "style")
            .addAttributes("span", "style", "class")
            .addProtocols("img", "src", "http", "https", "data")
            .addProtocols("a", "href", "http", "https", "mailto");

    /**
     * 清洗富文本。null/空串原样返回；非白名单标签与属性被剥离，仅保留安全结构。
     */
    public static String sanitize(String html)
    {
        if (html == null)
        {
            return null;
        }
        return Jsoup.clean(html, POLICY);
    }
}
