package com.ruoyi.citms.mapper;

import com.ruoyi.citms.domain.Message;
import com.ruoyi.citms.domain.MessageReceiver;

/**
 * 站内消息 / 消息接收关系 Mapper（CITMS）
 *
 * <p>对应表 citms_message、citms_message_receiver。仅提供 P4 超时提醒所需的写入能力；
 * 消息列表/已读等能力属后续阶段，暂不提供。</p>
 *
 * @author CITMS
 */
public interface MessageMapper
{
    /** 写入一条站内消息 */
    int insertMessage(Message message);

    /** 绑定消息接收人 */
    int insertMessageReceiver(MessageReceiver receiver);
}
