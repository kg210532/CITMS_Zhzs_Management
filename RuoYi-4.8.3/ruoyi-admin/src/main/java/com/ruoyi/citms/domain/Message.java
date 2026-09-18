package com.ruoyi.citms.domain;

import java.util.Date;
import com.ruoyi.common.core.domain.BaseEntity;

/**
 * 站内消息（CITMS）
 *
 * <p>对应表 citms_message。P4 超时提醒任务的载体：审核记录停留在 PENDING
 * 超过阈值时，由定时任务写入一条 AUDIT 类型消息，并在 citms_message_receiver
 * 中绑定接收人。sender_id=0 表示系统发出。</p>
 *
 * <p>P9-2 补充 isRead/readTime 字段（来自 JOIN citms_message_receiver），
 * 用于消息中心列表展示已读状态。</p>
 *
 * @author CITMS
 */
public class Message extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 内部主键 */
    private Long id;

    /** 消息唯一标识 */
    private String msgId;

    /** 消息类型(字典:citms_msg_type)，超时提醒用 AUDIT */
    private String msgType;

    /** 消息标题 */
    private String title;

    /** 消息内容 */
    private String content;

    /** 关联业务ID */
    private Long businessId;

    /** 关联业务类型 */
    private String businessType;

    /** 发送人ID（系统为0） */
    private Long senderId;

    /** NORMAL/URGENT */
    private String level;

    /** 是否已读（JOIN receiver 表获取，非 citms_message 本表列） */
    private Integer isRead;

    /** 阅读时间（JOIN receiver 表获取） */
    private Date readTime;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getMsgId() { return msgId; }
    public void setMsgId(String msgId) { this.msgId = msgId; }
    public String getMsgType() { return msgType; }
    public void setMsgType(String msgType) { this.msgType = msgType; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public Long getBusinessId() { return businessId; }
    public void setBusinessId(Long businessId) { this.businessId = businessId; }
    public String getBusinessType() { return businessType; }
    public void setBusinessType(String businessType) { this.businessType = businessType; }
    public Long getSenderId() { return senderId; }
    public void setSenderId(Long senderId) { this.senderId = senderId; }
    public String getLevel() { return level; }
    public void setLevel(String level) { this.level = level; }
    public Integer getIsRead() { return isRead; }
    public void setIsRead(Integer isRead) { this.isRead = isRead; }
    public Date getReadTime() { return readTime; }
    public void setReadTime(Date readTime) { this.readTime = readTime; }
}
