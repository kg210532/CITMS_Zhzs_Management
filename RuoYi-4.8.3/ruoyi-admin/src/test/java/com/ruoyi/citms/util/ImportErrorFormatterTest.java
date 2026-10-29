package com.ruoyi.citms.util;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import com.ruoyi.common.exception.ServiceException;

/**
 * 导入异常脱敏单测（P11-4，覆盖 P11-3 的 P2-8 修复）
 *
 * <p>核心断言：**敏感信息不外泄**，同时**错误码可定位**。</p>
 */
class ImportErrorFormatterTest
{
    @Test
    @DisplayName("ServiceException 的业务文案原样保留（不被脱敏糊掉）")
    void serviceExceptionMessageKept()
    {
        String out = ImportErrorFormatter.describe(new ServiceException("您没有该数据的权限，请联系管理员添加权限"), "AAAA1111");
        assertTrue(out.contains("您没有该数据的权限"), out);
        assertTrue(out.contains("AAAA1111"), out);
    }

    @Test
    @DisplayName("DataIntegrityViolationException 不泄露列名/长度/表名")
    void dataIntegrityMasked()
    {
        Throwable e = new DataIntegrityViolationException(
                "### Error updating database. Cause: java.sql.SQLException: Column 'project_name' too long for "
                        + "column at row 1; SQL [insert into citms_investment_project ...]");
        String out = ImportErrorFormatter.describe(e, "BBBB2222");
        assertFalse(out.contains("project_name"), out);
        assertFalse(out.toLowerCase().contains("column"), out);
        assertFalse(out.contains("citms_"), out);
        assertFalse(out.toLowerCase().contains("sql"), out);
        assertTrue(out.contains("字段约束"), out);
    }

    @Test
    @DisplayName("DuplicateKeyException 归一为「编号重复」")
    void duplicateKeyMapped()
    {
        String out = ImportErrorFormatter.describe(
                new DuplicateKeyException("Duplicate entry 'X' for key 'uk_inv_code'"), "CCCC3333");
        assertTrue(out.contains("编号重复"), out);
        assertFalse(out.contains("uk_inv_code"), out);
    }

    @Test
    @DisplayName("任意异常都带 8 位错误码，且每次不同（可定位单次失败）")
    void traceCodePresentAndUnique()
    {
        String c1 = ImportErrorFormatter.newTraceCode();
        String c2 = ImportErrorFormatter.newTraceCode();
        assertTrue(c1.matches("[0-9A-F]{8}"), c1);
        assertNotEquals(c1, c2);
        String out = ImportErrorFormatter.describe(new RuntimeException("boom"), c1);
        assertTrue(out.contains(c1), out);
        assertFalse(out.contains("boom"), out);
    }

    @Test
    @DisplayName("null 异常也给出可用文案（不抛 NPE）")
    void nullThrowableSafe()
    {
        String out = ImportErrorFormatter.describe(null, "DDDD4444");
        assertTrue(out.contains("处理失败"), out);
        assertTrue(out.contains("DDDD4444"), out);
    }
}
