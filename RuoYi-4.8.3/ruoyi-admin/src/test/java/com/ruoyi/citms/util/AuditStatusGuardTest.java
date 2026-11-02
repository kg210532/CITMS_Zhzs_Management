package com.ruoyi.citms.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.ruoyi.common.exception.ServiceException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 审核态守卫单测（R2 验收 P0-2 / 批次 1-B）
 *
 * <p>覆盖三条语义：</p>
 * <ol>
 *   <li><b>新增恒为 DRAFT</b>：即使前端传 {@code APPROVED} 也必须被强制回落
 *       （R2 验收实测复现过「带 APPROVED 上报 → 落库 APPROVED」的漏洞）。</li>
 *   <li><b>编辑白名单</b>：{@code DRAFT} / {@code REJECTED} 可写回；
 *       {@code APPROVED} 必须回退为<b>库内真值</b>（而不是一律置 DRAFT——
 *       否则上报人每次编辑都会把「已审核通过」的数据打回待审）。</li>
 *   <li><b>非法值</b>：既不白名单也不 APPROVED 的值同样回退为库内真值。</li>
 * </ol>
 */
class AuditStatusGuardTest
{
    // ────────────────────────── 新增入口 ──────────────────────────

    @Test
    @DisplayName("新增：前端传 APPROVED → 强制回落 DRAFT（防伪造审核通过）")
    void insertForcesDraftEvenWhenApproved()
    {
        assertEquals("DRAFT", AuditStatusGuard.applyOnInsert("APPROVED"));
    }

    @Test
    @DisplayName("新增：前端传 DRAFT / REJECTED / 空 → 恒为 DRAFT")
    void insertAlwaysDraft()
    {
        assertEquals("DRAFT", AuditStatusGuard.applyOnInsert("DRAFT"));
        assertEquals("DRAFT", AuditStatusGuard.applyOnInsert("REJECTED"));
        assertEquals("DRAFT", AuditStatusGuard.applyOnInsert(null));
        assertEquals("DRAFT", AuditStatusGuard.applyOnInsert(""));
    }

    @Test
    @DisplayName("新增：小写 approved 同样被拦（大小写不敏感）")
    void insertCaseInsensitive()
    {
        assertEquals("DRAFT", AuditStatusGuard.applyOnInsert("approved"));
        assertEquals("DRAFT", AuditStatusGuard.applyOnInsert("Approved"));
    }

    // ────────────────────────── 编辑入口 ──────────────────────────

    @Test
    @DisplayName("编辑：传 APPROVED → 回退为库内真值（保留审核结论）")
    void editApprovedFallsBackToDbValue()
    {
        // 库内已审核通过 → 编辑后仍应是 APPROVED，不能被上报人改回 DRAFT
        assertEquals("APPROVED", AuditStatusGuard.applyOnEdit("APPROVED", "APPROVED"));
        // 库内待审 → 编辑后仍是待审
        assertEquals("DRAFT", AuditStatusGuard.applyOnEdit("APPROVED", "DRAFT"));
        assertEquals("REJECTED", AuditStatusGuard.applyOnEdit("APPROVED", "REJECTED"));
    }

    @Test
    @DisplayName("编辑：DRAFT / REJECTED 在白名单内，可写回")
    void editAllowsDraftAndRejected()
    {
        assertEquals("DRAFT", AuditStatusGuard.applyOnEdit("DRAFT", "APPROVED"));
        assertEquals("REJECTED", AuditStatusGuard.applyOnEdit("REJECTED", "APPROVED"));
    }

    @Test
    @DisplayName("编辑：非法值 → 回退为库内真值")
    void editIllegalValueFallsBack()
    {
        assertEquals("DRAFT", AuditStatusGuard.applyOnEdit("GARBAGE", "DRAFT"));
        assertEquals("APPROVED", AuditStatusGuard.applyOnEdit("whatever", "APPROVED"));
    }

    @Test
    @DisplayName("编辑：未传审核态 → 保持库内值（部分更新不得置空）")
    void editNullKeepsDbValue()
    {
        assertEquals("APPROVED", AuditStatusGuard.applyOnEdit(null, "APPROVED"));
        assertEquals("DRAFT", AuditStatusGuard.applyOnEdit("", "DRAFT"));
    }

    @Test
    @DisplayName("编辑：小写值归一化为大写后按白名单处理")
    void editNormalizesCase()
    {
        assertEquals("DRAFT", AuditStatusGuard.applyOnEdit("draft", "APPROVED"));
        assertEquals("REJECTED", AuditStatusGuard.applyOnEdit("rejected", "APPROVED"));
    }

    // ────────────────────────── 合法性断言 ──────────────────────────

    @Test
    @DisplayName("assertLegal：三种合法态放行，非法态抛 ServiceException")
    void assertLegal()
    {
        AuditStatusGuard.assertLegal("DRAFT");
        AuditStatusGuard.assertLegal("REJECTED");
        AuditStatusGuard.assertLegal("APPROVED");
        assertThrows(ServiceException.class, () -> AuditStatusGuard.assertLegal("GARBAGE"));
        assertThrows(ServiceException.class, () -> AuditStatusGuard.assertLegal(null));
    }
}
