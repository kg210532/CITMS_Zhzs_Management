package com.ruoyi.citms.service.impl;

import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.ruoyi.common.utils.ShiroUtils;
import com.ruoyi.citms.domain.Message;
import com.ruoyi.citms.mapper.MessageMapper;
import com.ruoyi.citms.service.IMessageService;

/**
 * 站内消息 业务实现（CITMS）
 *
 * <p>P9-2 消息中心。所有查询以当前登录用户 userId 为接收人维度，
 * 不涉及数据权限（消息是点对点推送，非部门共享数据）。</p>
 *
 * @author CITMS
 */
@Service
public class MessageServiceImpl implements IMessageService
{
    @Autowired
    private MessageMapper messageMapper;

    @Override
    public List<Message> selectMessageList(int pageNum, int pageSize)
    {
        Long receiverId = ShiroUtils.getUserId();
        int offset = (pageNum - 1) * pageSize;
        return messageMapper.selectMessageListByReceiver(receiverId, offset, pageSize);
    }

    @Override
    public int countMessages()
    {
        return messageMapper.countMessagesByReceiver(ShiroUtils.getUserId());
    }

    @Override
    public int countUnread()
    {
        return messageMapper.countUnreadByReceiver(ShiroUtils.getUserId());
    }

    @Override
    public int markRead(String msgId)
    {
        return messageMapper.markRead(msgId, ShiroUtils.getUserId());
    }

    @Override
    public int markAllRead()
    {
        return messageMapper.markAllRead(ShiroUtils.getUserId());
    }
}
