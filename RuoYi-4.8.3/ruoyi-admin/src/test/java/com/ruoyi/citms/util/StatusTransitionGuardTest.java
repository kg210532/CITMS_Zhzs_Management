package com.ruoyi.citms.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import com.ruoyi.citms.domain.StatusTransition;
import com.ruoyi.citms.mapper.StatusTransitionMapper;
import com.ruoyi.common.exception.ServiceException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 状态流转守卫单测（R2 验收 P1-9 / 批次 4-E）
 *
 * <p>覆盖裁决 C-01「不允许跨级回退，仅回到上一正向状态」的六条语义：</p>
 * <ol>
 *   <li>正向推进：走配置里的 FORWARD 边，prev_status 不变；</li>
 *   <li>跨级正向推进：拒绝（在谈 → 投产）；</li>
 *   <li>进入挂起态：记下挂起前的状态（prev_status = from）；</li>
 *   <li>离开挂起态：只能回到挂起前状态，回来后 prev_status 清空；</li>
 *   <li>跨级回退：拒绝（暂停 → 投产，即使目标是个合法正向态）；</li>
 *   <li>无 prev_status 记录时回退：拒绝并给出可操作提示。</li>
 * </ol>
 *
 * <p>另覆盖两个「不该被守卫牵连」的情形：状态未变（只改其他字段）不查库；
 * 业务类型在配置表里无规则时放行（避免配置缺失把整块业务锁死）。</p>
 */
class StatusTransitionGuardTest
{
    /** 修一个最小 INVESTMENT 规则集：正向链 + 两个挂起态（与库内现状同构） */
    private static List<StatusTransition> investRules()
    {
        List<StatusTransition> rules = new ArrayList<StatusTransition>();
        rules.add(rule("INVESTMENT", "IN_TALK", "SIGNED", "FORWARD"));
        rules.add(rule("INVESTMENT", "SIGNED", "STARTED", "FORWARD"));
        rules.add(rule("INVESTMENT", "STARTED", "PRODUCING", "FORWARD"));
        rules.add(rule("INVESTMENT", "PRODUCING", "COMPLETED", "FORWARD"));
        rules.add(rule("INVESTMENT", "IN_TALK", "PAUSED", "FORWARD"));
        rules.add(rule("INVESTMENT", "IN_TALK", "SHELVED", "FORWARD"));
        rules.add(rule("INVESTMENT", "SIGNED", "PAUSED", "FORWARD"));
        // 收窄后的逆向规则：每个挂起态只剩一条「回到挂起前状态」
        rules.add(rule("INVESTMENT", "PAUSED", StatusTransitionGuard.TARGET_PREV, "REVERSE"));
        rules.add(rule("INVESTMENT", "SHELVED", StatusTransitionGuard.TARGET_PREV, "REVERSE"));
        return rules;
    }

    private static StatusTransition rule(String type, String from, String to, String direction)
    {
        StatusTransition t = new StatusTransition();
        t.setBusinessType(type);
        t.setFromStatus(from);
        t.setToStatus(to);
        t.setFlowDirection(direction);
        t.setIsAllowed(1);
        return t;
    }

    // ────────────────────────── 正向链路 ──────────────────────────

    @Test
    @DisplayName("正向推进合法：在谈→签约，prev_status 原样保留")
    void forwardAllowed()
    {
        String prev = StatusTransitionGuard.evaluate(investRules(), "招商项目", "IN_TALK", "SIGNED", null);
        assertNull(prev, "正向推进不应写入 prev_status");
    }

    @Test
    @DisplayName("跨级正向推进被拒：在谈→投产")
    void forwardCrossLevelRejected()
    {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> StatusTransitionGuard.evaluate(investRules(), "招商项目", "IN_TALK", "PRODUCING", null));
        assertTrue(ex.getMessage().contains("不允许的状态流转"), ex.getMessage());
        assertTrue(ex.getMessage().contains("签约(SIGNED)"), "报错须列出当前状态可去的目标：" + ex.getMessage());
    }

    // ────────────────────────── 挂起态往返 ──────────────────────────

    @Test
    @DisplayName("进入挂起态：记下挂起前的状态")
    void enterHoldRecordsPrev()
    {
        String prev = StatusTransitionGuard.evaluate(investRules(), "招商项目", "SIGNED", "PAUSED", null);
        assertEquals("SIGNED", prev);
    }

    @Test
    @DisplayName("离开挂起态：只能回到挂起前状态，回来后 prev_status 清空")
    void leaveHoldToPrevAllowed()
    {
        String prev = StatusTransitionGuard.evaluate(investRules(), "招商项目", "PAUSED", "SIGNED", "SIGNED");
        assertNull(prev, "回到挂起前状态后 prev_status 应清空");
    }

    @Test
    @DisplayName("跨级回退被拒：暂停→投产（即使投产是合法正向态）")
    void crossLevelReverseRejected()
    {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> StatusTransitionGuard.evaluate(investRules(), "招商项目", "PAUSED", "PRODUCING", "SIGNED"));
        assertTrue(ex.getMessage().contains("不允许跨级回退"), ex.getMessage());
        assertTrue(ex.getMessage().contains("签约(SIGNED)"), "报错须指出唯一可回的状态：" + ex.getMessage());
    }

    @Test
    @DisplayName("无 prev_status 记录时回退：拒绝并给出可操作提示")
    void reverseWithoutPrevRejected()
    {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> StatusTransitionGuard.evaluate(investRules(), "招商项目", "PAUSED", "IN_TALK", null));
        assertTrue(ex.getMessage().contains("未记录挂起前的状态"), ex.getMessage());
    }

    // ────────────────────────── 不该被牵连的情形 ──────────────────────────

    @Test
    @DisplayName("状态未变（只改其他字段）：不查库、不校验")
    void sameStatusSkippedWithoutDbAccess()
    {
        StatusTransitionMapper boom = new StatusTransitionMapper()
        {
            @Override
            public List<StatusTransition> selectByBusinessType(String businessType)
            {
                throw new IllegalStateException("状态未变时不应查库");
            }
        };
        StatusTransitionGuard guard = new StatusTransitionGuard(boom);
        // to 为空（未提交状态）与 from==to 都应直接返回，不触发 mapper
        assertNull(guard.check("INVESTMENT", "招商项目", "SIGNED", null, null));
        assertNull(guard.check("INVESTMENT", "招商项目", "SIGNED", "SIGNED", null));
        // 新增（from 为空）同理
        assertNull(guard.check("INVESTMENT", "招商项目", null, "IN_TALK", null));
    }

    @Test
    @DisplayName("配置表无该业务类型规则：放行（避免配置缺失锁死业务）")
    void noConfigPassThrough()
    {
        StatusTransitionMapper empty = new StatusTransitionMapper()
        {
            @Override
            public List<StatusTransition> selectByBusinessType(String businessType)
            {
                return new ArrayList<StatusTransition>();
            }
        };
        StatusTransitionGuard guard = new StatusTransitionGuard(empty);
        assertEquals("OLD", guard.check("UNKNOWN_TYPE", "未知业务", "A", "B", "OLD"));
    }

    @Test
    @DisplayName("is_allowed=0 的边不算允许")
    void disabledEdgeRejected()
    {
        List<StatusTransition> rules = investRules();
        StatusTransition dup = rule("INVESTMENT", "IN_TALK", "COMPLETED", "FORWARD");
        dup.setIsAllowed(0);
        rules.add(dup);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> StatusTransitionGuard.evaluate(rules, "招商项目", "IN_TALK", "COMPLETED", null));
        assertTrue(ex.getMessage().contains("不允许的状态流转"), ex.getMessage());
    }

    @Test
    @DisplayName("挂起态集合来自逆向规则：只认 REVERSE 行的 from_status")
    void holdStatusesDerivedFromReverseRules()
    {
        List<String> holds = new ArrayList<String>(
                StatusTransitionGuard.holdStatuses(investRules()));
        assertEquals(Arrays.asList("PAUSED", "SHELVED"), holds);
    }
}
