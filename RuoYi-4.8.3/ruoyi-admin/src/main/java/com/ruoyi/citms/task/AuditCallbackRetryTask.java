package com.ruoyi.citms.task;

import java.util.Date;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import com.ruoyi.citms.domain.AuditCallbackRetry;
import com.ruoyi.citms.mapper.AuditCallbackRetryMapper;
import com.ruoyi.citms.service.impl.AuditCallbackService;

/**
 * 审核状态回流补偿定时任务（CITMS，P11-1）
 *
 * <p>扫描 citms_audit_callback_retry 中的待重试行（每行代表一次未送达的
 * 「业务表 audit_status 更新」），每分钟重试一次：</p>
 * <ul>
 *   <li>回流成功 → 删除该行；</li>
 *   <li>回流失败 → retry_count + 1、记录 last_error；</li>
 *   <li>连续失败达 {@link #MAX_RETRY} 次 → 置 status='DEAD' 并 log.error，等人工介入。</li>
 * </ul>
 *
 * <p><b>为什么要补偿</b>：P11 评审 P1-4——回流失败原先只 log.error，业务表
 * audit_status 会永久停在旧值（静默不一致），没有告警也没有自动纠正。</p>
 *
 * <p><b>无登录上下文</b>：本任务不经过 Shiro，因此只能调用不带数据权限的
 * updateAuditStatusById（与 AuditTimeoutTask 同样的约束）。</p>
 *
 * @author CITMS
 */
@Component
public class AuditCallbackRetryTask
{
    private static final Logger log = LoggerFactory.getLogger(AuditCallbackRetryTask.class);

    /** 连续失败达该次数即置 DEAD，不再自动重试（避免无限重试掩盖真故障） */
    private static final int MAX_RETRY = 5;

    /** last_error 列长度上限，超长截断防止 SQL 报错 */
    private static final int MAX_ERROR_LEN = 500;

    @Autowired
    private AuditCallbackRetryMapper auditCallbackRetryMapper;

    @Autowired
    private AuditCallbackService auditCallbackService;

    /**
     * 每分钟第 0 秒执行一次（cron 由本类自带，与 AuditTimeoutTask 同风格，未配置化）。
     */
    @Scheduled(cron = "0 * * * * ?")
    public void retryCallback()
    {
        List<AuditCallbackRetry> list = auditCallbackRetryMapper.selectWaitingList(MAX_RETRY);
        if (list == null || list.isEmpty())
        {
            return;
        }
        int fixed = 0;
        int waiting = 0;
        int dead = 0;
        for (AuditCallbackRetry retry : list)
        {
            boolean ok = false;
            String error = null;
            try
            {
                ok = auditCallbackService.callback(retry.getBusinessType(), retry.getBusinessId(),
                        retry.getTargetStatus());
                if (!ok)
                {
                    error = "业务行未命中（rows=0），目标状态 " + retry.getTargetStatus() + " 未送达";
                }
            }
            catch (Exception e)
            {
                error = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            }
            if (ok)
            {
                auditCallbackRetryMapper.deleteById(retry.getId());
                fixed++;
                continue;
            }
            int nextCount = (retry.getRetryCount() == null ? 0 : retry.getRetryCount()) + 1;
            boolean isDead = nextCount >= MAX_RETRY;
            auditCallbackRetryMapper.increaseRetry(retry.getId(), truncate(error),
                    isDead ? AuditCallbackRetry.STATUS_DEAD : AuditCallbackRetry.STATUS_WAITING, new Date());
            if (isDead)
            {
                dead++;
                log.error("[P11-1] 审核状态回流连续失败 {} 次，已置 DEAD 待人工处理: type={}, id={}, targetStatus={}, err={}",
                        nextCount, retry.getBusinessType(), retry.getBusinessId(), retry.getTargetStatus(), error);
            }
            else
            {
                waiting++;
                log.warn("[P11-1] 审核状态回流重试失败（第 {} 次）: type={}, id={}, targetStatus={}, err={}",
                        nextCount, retry.getBusinessType(), retry.getBusinessId(), retry.getTargetStatus(), error);
            }
        }
        log.info("[P11-1] 回流补偿任务执行完成：待处理 {} 条，纠正 {} 条，待重试 {} 条，置 DEAD {} 条",
                list.size(), fixed, waiting, dead);
    }

    private String truncate(String error)
    {
        if (error == null)
        {
            return null;
        }
        return error.length() > MAX_ERROR_LEN ? error.substring(0, MAX_ERROR_LEN) : error;
    }
}
