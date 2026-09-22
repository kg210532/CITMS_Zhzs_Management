package com.ruoyi.citms.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Param;
import com.ruoyi.citms.domain.Message;
import com.ruoyi.citms.domain.MessageReceiver;

/**
 * 站内消息 / 消息接收关系 Mapper（CITMS）
 *
 * <p>对应表 citms_message、citms_message_receiver。P4 提供写入能力；
 * P9-2 补充消息列表/未读数/已读标记查询。</p>
 *
 * @author CITMS
 */
public interface MessageMapper
{
    /** 写入一条站内消息 */
    int insertMessage(Message message);

    /** 绑定消息接收人 */
    int insertMessageReceiver(MessageReceiver receiver);

    /** 查询当前用户收到的消息列表（分页由 Service 层处理） */
    List<Message> selectMessageListByReceiver(@Param("receiverId") Long receiverId, @Param("offset") int offset, @Param("limit") int limit);

    /** 统计当前用户收到的消息总数 */
    int countMessagesByReceiver(@Param("receiverId") Long receiverId);

    /** 统计当前用户未读消息数 */
    int countUnreadByReceiver(@Param("receiverId") Long receiverId);

    /** 标记指定消息为已读（仅当当前用户是接收人且尚未已读） */
    int markRead(@Param("msgId") String msgId, @Param("receiverId") Long receiverId);

    /** 标记当前用户全部消息为已读 */
    int markAllRead(@Param("receiverId") Long receiverId);
}
