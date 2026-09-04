package com.ruoyi.citms.domain;

import java.util.Date;
import com.ruoyi.common.core.domain.BaseEntity;

/**
 * 消息接收关系（CITMS）
 *
 * <p>对应表 citms_message_receiver。msg_id + receiver_id 唯一（uk_msg_receiver），
 * 重复插入会冲突，因此超时提醒每次生成新的 msg_id 避免重复推送。</p>
 *
 * @author CITMS
 */
public class MessageReceiver extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 内部主键 */
    private Long id;

    /** 关联消息 msg_id */
    private String msgId;

    /** 接收人ID */
    private Long receiverId;

    /** 是否已读 0否1是 */
    private Integer isRead;

    /** 阅读时间 */
    private Date readTime;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getMsgId() { return msgId; }
    public void setMsgId(String msgId) { this.msgId = msgId; }
    public Long getReceiverId() { return receiverId; }
    public void setReceiverId(Long receiverId) { this.receiverId = receiverId; }
    public Integer getIsRead() { return isRead; }
    public void setIsRead(Integer isRead) { this.isRead = isRead; }
    public Date getReadTime() { return readTime; }
    public void setReadTime(Date readTime) { this.readTime = readTime; }
}
