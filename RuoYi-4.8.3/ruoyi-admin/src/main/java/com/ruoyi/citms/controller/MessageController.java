package com.ruoyi.citms.controller;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.apache.shiro.authz.annotation.RequiresPermissions;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.citms.domain.Message;
import com.ruoyi.citms.service.IMessageService;

/**
 * 站内消息中心（CITMS）
 *
 * <p>P9-2：当前用户的消息列表、未读数、已读标记。</p>
 *
 * @author CITMS
 */
@RestController
@RequestMapping("/citms/message")
public class MessageController extends BaseController
{
    @Autowired
    private IMessageService messageService;

    /** 消息列表（分页） */
    @RequiresPermissions("citms:message:list")
    @GetMapping("/list")
    public TableDataInfo list(@RequestParam(defaultValue = "1") int pageNum,
                              @RequestParam(defaultValue = "10") int pageSize)
    {
        List<Message> rows = messageService.selectMessageList(pageNum, pageSize);
        int total = messageService.countMessages();
        TableDataInfo rsp = new TableDataInfo();
        rsp.setCode(0);
        rsp.setMsg("查询成功");
        rsp.setRows(rows);
        rsp.setTotal(total);
        return rsp;
    }

    /** 未读消息数（铃铛角标用） */
    @RequiresPermissions("citms:message:list")
    @GetMapping("/unreadCount")
    public AjaxResult unreadCount()
    {
        Map<String, Object> data = new HashMap<>();
        data.put("count", messageService.countUnread());
        return AjaxResult.success(data);
    }

    /** 标记单条已读（幂等：重复标记返回成功） */
    @RequiresPermissions("citms:message:read")
    @PostMapping("/read")
    public AjaxResult markRead(@RequestParam String msgId)
    {
        messageService.markRead(msgId);
        return AjaxResult.success();
    }

    /** 全部标记已读（幂等：无未读消息仍返回成功） */
    @RequiresPermissions("citms:message:read")
    @PostMapping("/readAll")
    public AjaxResult markAllRead()
    {
        messageService.markAllRead();
        return AjaxResult.success();
    }
}
