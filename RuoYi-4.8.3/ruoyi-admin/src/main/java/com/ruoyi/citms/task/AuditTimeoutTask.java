package com.ruoyi.citms.task;

import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import com.ruoyi.citms.domain.AuditRecord;
import com.ruoyi.citms.domain.Message;
import com.ruoyi.citms.domain.MessageReceiver;
import com.ruoyi.citms.mapper.AuditMapper;
import com.ruoyi.citms.mapper.HolidayMapper;
import com.ruoyi.citms.mapper.MessageMapper;
import com.ruoyi.citms.util.WorkdayUtil;

/**
 * 审核超时提醒定时任务（CITMS，P4）
 *
 * <p>每日扫描停留在 PENDING、且申请时间早于阈值（默认 3 个工作日）的审核记录，
 * 向 citms_message 写一条 AUDIT 类型消息，并在 citms_message_receiver 绑定接收人。</p>
 *
 * <p><b>接收人口径（P4 约定）</b>：当前系统没有「审核人指派」数据，无法可靠解析出
 * 应审核该单的用户；因此 P4 先提醒申请人（提交人）其申请仍未被处理。
 * 后续若引入审核人指派/角色推送，改为按指派人发送即可，消息载体与接收关系表不变。</p>
 *
 * <p><b>幂等说明</b>：本任务每次生成新的 msg_id，不做去重——即只要单据仍超时，
 * 每天都会提醒一次（符合「持续催办」语义）。uk_msg_receiver 唯一约束不会冲突，因为 msg_id 不同。</p>
 *
 * @author CITMS
 */
@Component
public class AuditTimeoutTask
{
    private static final Logger log = LoggerFactory.getLogger(AuditTimeoutTask.class);

    /** 超过该工作天数仍未审核即触发提醒 */
    private static final int TIMEOUT_DAYS = 3;

    @Autowired
    private AuditMapper auditMapper;

    @Autowired
    private MessageMapper messageMapper;

    @Autowired
    private HolidayMapper holidayMapper;

    /**
     * 每天 09:00 执行一次。cron 由本类自带，未做配置化（P10 可改为读配置）。
     */
    @Scheduled(cron = "0 0 9 * * ?")
    public void remindPendingAudit()
    {
        Set<Date> nonWorkdays = new HashSet<>();
        Set<Date> extraWorkdays = new HashSet<>();
        if (holidayMapper != null)
        {
            List<Date> nonDates = holidayMapper.selectNonWorkdayDates();
            if (nonDates != null)
            {
                nonWorkdays.addAll(nonDates);
            }
            List<Date> extraDates = holidayMapper.selectExtraWorkdayDates();
            if (extraDates != null)
            {
                extraWorkdays.addAll(extraDates);
            }
        }
        Date beforeTime = WorkdayUtil.addWorkdays(new Date(), TIMEOUT_DAYS, nonWorkdays, extraWorkdays);

        List<AuditRecord> pendingList = auditMapper.selectPendingTimeout(beforeTime);
        if (pendingList == null || pendingList.isEmpty())
        {
            return;
        }

        Date now = new Date();
        int success = 0;
        for (AuditRecord record : pendingList)
        {
            if (record.getApplicantId() == null)
            {
                continue;
            }
            String msgId = "MSG" + UUID.randomUUID().toString().replace("-", "").substring(0, 14);
            try
            {
                Message message = new Message();
                message.setMsgId(msgId);
                message.setMsgType("AUDIT");
                message.setTitle("审核超时提醒");
                message.setContent("您提交的审核申请 " + record.getAuditId() + " 已等待超过 "
                        + TIMEOUT_DAYS + " 天仍未审核，请关注处理。");
                message.setBusinessId(record.getId());
                message.setBusinessType(record.getBusinessType());
                message.setSenderId(0L);
                message.setLevel("URGENT");
                message.setCreateTime(now);
                messageMapper.insertMessage(message);

                MessageReceiver receiver = new MessageReceiver();
                receiver.setMsgId(msgId);
                receiver.setReceiverId(record.getApplicantId());
                receiver.setIsRead(0);
                receiver.setCreateTime(now);
                messageMapper.insertMessageReceiver(receiver);
                success++;
            }
            catch (Exception e)
            {
                // 单条失败不影响其余记录，避免一条脏数据中断整个提醒批次
                log.error("审核超时提醒写入失败，auditId={}，原因={}", record.getAuditId(), e.getMessage());
            }
        }
        log.info("审核超时提醒执行完成，超期单 {} 条，成功提醒 {} 条", pendingList.size(), success);
    }
}
