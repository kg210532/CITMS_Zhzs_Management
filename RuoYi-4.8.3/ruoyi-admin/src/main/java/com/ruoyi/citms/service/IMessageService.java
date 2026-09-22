package com.ruoyi.citms.service;

import java.util.List;
import com.ruoyi.citms.domain.Message;

/**
 * 站内消息 业务接口（CITMS）
 *
 * <p>P9-2 消息中心：当前用户的消息列表、未读数、已读标记。</p>
 *
 * @author CITMS
 */
public interface IMessageService
{
    /** 查询当前用户消息列表（分页） */
    List<Message> selectMessageList(int pageNum, int pageSize);

    /** 当前用户消息总数 */
    int countMessages();

    /** 当前用户未读消息数 */
    int countUnread();

    /** 标记单条消息为已读 */
    int markRead(String msgId);

    /** 全部标记已读 */
    int markAllRead();
}
