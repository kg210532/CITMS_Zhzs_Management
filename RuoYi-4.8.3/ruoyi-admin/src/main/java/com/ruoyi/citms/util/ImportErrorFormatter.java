package com.ruoyi.citms.util;

import java.util.UUID;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import com.ruoyi.common.exception.ServiceException;

/**
 * 导入失败原因脱敏器（P11-3，对应评审 P2-8）
 *
 * <p>背景：4 个 {@code importXxx} 的 catch 原先直接把 {@code e.getMessage()} 拼进返回文案，
 * 而该文案经 {@code AjaxResult.success(msg)} 直达前端 —— SQL 异常原文会泄露表名、列名、
 * 约束名甚至 SQL 片段。</p>
 *
 * <p>做法：按异常类型给出受控文案，并追加一个 <b>8 位错误码</b>：
 * 完整堆栈由调用方 {@code log.error} 落到服务端日志，用户报「错误码 XXXXXXXX」即可 grep 定位。
 * 这样既不泄露内部结构，也不丢排障线索。</p>
 *
 * <p><b>例外</b>：{@link ServiceException} 的业务文案原样保留 —— 那是我们自己写给用户看的
 * （如「您没有该数据的权限」），脱敏不能把它一起糊掉。</p>
 *
 * @author CITMS
 */
public final class ImportErrorFormatter
{
    /** 生成 8 位大写错误码（同时用于前端回显与日志检索） */
    public static String newTraceCode()
    {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
    }

    /**
     * 生成给用户看的失败原因。
     *
     * @param e         捕获到的异常
     * @param traceCode {@link #newTraceCode()} 产出的错误码
     * @return 受控文案 + 「（错误码 XXXXXXXX）」，绝不包含 e.getMessage()
     */
    public static String describe(Throwable e, String traceCode)
    {
        return friendlyMessage(e) + "（错误码 " + traceCode + "）";
    }

    private static String friendlyMessage(Throwable e)
    {
        if (e == null)
        {
            return "处理失败";
        }
        if (e instanceof ServiceException)
        {
            // 受控业务文案，直出
            String msg = e.getMessage();
            return (msg == null || msg.isEmpty()) ? "业务校验未通过" : msg;
        }
        if (e instanceof DuplicateKeyException)
        {
            return "编号重复（该编号已存在）";
        }
        if (e instanceof DataIntegrityViolationException)
        {
            return "数据不满足字段约束（请检查必填项、字段长度与数值格式）";
        }
        if (e instanceof DataAccessException)
        {
            return "数据库写入失败";
        }
        if (e instanceof NumberFormatException)
        {
            return "数值格式不正确";
        }
        if (e instanceof java.text.ParseException)
        {
            return "日期格式不正确（建议 yyyy-MM-dd）";
        }
        if (e instanceof IllegalArgumentException)
        {
            return "数据格式不合法";
        }
        return "处理失败";
    }
}
