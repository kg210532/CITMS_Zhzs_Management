package com.ruoyi.citms.service.impl;

import java.util.Date;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.ruoyi.common.annotation.DataScope;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.core.domain.entity.SysDictData;
import com.ruoyi.common.core.text.Convert;
import com.ruoyi.common.utils.DateUtils;
import com.ruoyi.common.utils.ShiroUtils;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.citms.domain.Message;
import com.ruoyi.citms.domain.MessageReceiver;
import com.ruoyi.citms.domain.Notice;
import com.ruoyi.citms.mapper.MessageMapper;
import com.ruoyi.citms.mapper.NoticeMapper;
import com.ruoyi.citms.service.INoticeService;
import com.ruoyi.citms.util.HtmlSanitizer;
import com.ruoyi.common.core.domain.entity.SysUser;
import com.ruoyi.system.mapper.SysDictDataMapper;
import com.ruoyi.system.service.ISysDictDataService;
import com.ruoyi.system.service.ISysUserService;
import com.ruoyi.citms.util.ExportLimits;
import com.github.pagehelper.PageHelper;

/**
 * 通知公告 业务实现（CITMS）
 *
 * @author CITMS
 */
@Service
public class NoticeServiceImpl implements INoticeService
{
    private static final Logger log = LoggerFactory.getLogger(NoticeServiceImpl.class);

    /** 公告类型字典编码（固定，不可改） */
    private static final String NOTICE_TYPE_DICT = "citms_notice_type";

    @Autowired
    private NoticeMapper noticeMapper;

    @Autowired
    private MessageMapper messageMapper;

    @Autowired
    private ISysUserService userService;

    @Autowired
    private ISysDictDataService dictDataService;

    @Autowired
    private SysDictDataMapper dictDataMapper;

    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public List<Notice> selectNoticeList(Notice notice)
    {
        List<Notice> list = noticeMapper.selectNoticeList(notice);
        fillPublisherName(list);
        return list;
    }

    /**
     * R2 P2-3（3-C）：发布人姓名回落。
     *
     * <p>Mapper 已 LEFT JOIN sys_user 取 user_name；当用户被注销/删除（del_flag≠0）或
     * 外键指向不存在的用户时，姓名为空 —— 此处统一回落为「已注销用户(原ID:xxx)」。</p>
     */
    private void fillPublisherName(List<Notice> list)
    {
        if (list == null)
        {
            return;
        }
        for (Notice record : list)
        {
            if (record == null)
            {
                continue;
            }
            if (StringUtils.isEmpty(record.getPublisherName()))
            {
                record.setPublisherName("已注销用户(原ID:" + record.getPublisherId() + ")");
            }
        }
    }

    /**
     * P11-2 / 评审 P1-3：导出专用查询——只取「上限 + 1」行。
     * count=false 免去 count(*) 全表扫；clearPage() 放 finally 防止 ThreadLocal 分页参数污染后续查询。
     */
    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public List<Notice> selectNoticeListForExport(Notice notice)
    {
        PageHelper.startPage(1, ExportLimits.MAX_ROWS + 1, false);
        try
        {
            List<Notice> list = noticeMapper.selectNoticeList(notice);
            fillPublisherName(list);
            return list;
        }
        finally
        {
            PageHelper.clearPage();
        }
    }

    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public Notice selectNoticeById(Notice notice)
    {
        Notice record = noticeMapper.selectNoticeByIdAuth(notice);
        if (record == null)
        {
            throw new ServiceException("您没有该数据的权限，请联系管理员添加权限");
        }
        fillPublisherName(java.util.Collections.singletonList(record));
        return record;
    }

    @Override
    public int insertNotice(Notice notice)
    {
        String loginName = ShiroUtils.getLoginName();
        Date now = new Date();
        notice.setCreateBy(loginName);
        notice.setCreateTime(now);
        notice.setUpdateBy(loginName);
        notice.setUpdateTime(now);
        notice.setIsDeleted(0);
        // 富文本入库前白名单清洗，防存储型 XSS
        if (StringUtils.isNotEmpty(notice.getContent()))
        {
            notice.setContent(HtmlSanitizer.sanitize(notice.getContent()));
        }
        if (StringUtils.isEmpty(notice.getNoticeId()))
        {
            notice.setNoticeId("NOT" + UUID.randomUUID().toString().replace("-", "").substring(0, 14));
        }
        if (StringUtils.isEmpty(notice.getStatus()))
        {
            notice.setStatus("DRAFT");
        }
        // 归属：当前登录人作为发布人，部门/用户列供数据权限过滤
        Long userId = ShiroUtils.getUserId();
        notice.setPublisherId(userId);
        com.ruoyi.common.core.domain.entity.SysUser user = ShiroUtils.getSysUser();
        notice.setDeptId(user != null ? user.getDeptId() : null);
        notice.setUserId(userId);
        return noticeMapper.insertNotice(notice);
    }

    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public int updateNotice(Notice notice)
    {
        // 越权守卫：仅可修改本部门（数据权限范围内）的数据，否则抛异常拦截
        Notice existing = noticeMapper.selectNoticeByIdAuth(notice);
        if (existing == null)
        {
            throw new ServiceException("您没有该数据的权限，请联系管理员添加权限");
        }
        // 仅覆盖非空字段（content 同样清洗），保留归属字段
        if (StringUtils.isNotEmpty(notice.getTitle()))
        {
            existing.setTitle(notice.getTitle());
        }
        if (StringUtils.isNotEmpty(notice.getNoticeType()))
        {
            existing.setNoticeType(notice.getNoticeType());
        }
        if (notice.getContent() != null)
        {
            existing.setContent(HtmlSanitizer.sanitize(notice.getContent()));
        }
        if (notice.getRemindMethod() != null)
        {
            existing.setRemindMethod(notice.getRemindMethod());
        }
        if (StringUtils.isNotEmpty(notice.getStatus()))
        {
            existing.setStatus(notice.getStatus());
        }
        existing.setUpdateBy(ShiroUtils.getLoginName());
        existing.setUpdateTime(new Date());
        int rows = noticeMapper.updateNotice(existing);
        // P5-修复② 乐观锁：version 不匹配说明并发修改，抛异常回滚
        if (rows == 0 && existing.getVersion() != null)
        {
            throw new ServiceException("数据已被其他用户修改，请刷新后重试");
        }
        return rows;
    }

    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public int deleteNoticeByIds(Notice notice)
    {
        // 越权守卫：逐个校验 ID 是否在本部门（数据权限范围）内，任一越权即整批拒绝
        String ids = (String) notice.getParams().get("ids");
        String[] idArray = Convert.toStrArray(ids);
        for (String idStr : idArray)
        {
            notice.setId(Long.valueOf(idStr));
            if (noticeMapper.selectNoticeByIdAuth(notice) == null)
            {
                throw new ServiceException("您没有该数据的权限，请联系管理员添加权限");
            }
        }
        return noticeMapper.deleteNoticeByIds(Convert.toLongArray(ids));
    }

    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public int publish(Notice notice, String loginName)
    {
        // 越权守卫：仅可发布本部门（数据权限范围内的公告
        Notice existing = noticeMapper.selectNoticeByIdAuth(notice);
        if (existing == null)
        {
            throw new ServiceException("您没有该数据的权限，请联系管理员添加权限");
        }
        existing.setStatus("PUBLISHED");
        existing.setPublisherId(ShiroUtils.getUserId());
        existing.setPublishTime(new Date());
        existing.setUpdateBy(loginName);
        existing.setUpdateTime(new Date());
        int rows = noticeMapper.updateNotice(existing);
        // P9-2: 发布时向所有正常状态用户推送 NOTICE 消息
        if (rows > 0)
        {
            sendNoticeMessage(existing);
        }
        return rows;
    }

    /**
     * 公告发布后向所有正常状态用户推送站内消息。
     * 单条失败不影响其余用户，避免一个脏数据中断整批推送。
     */
    private void sendNoticeMessage(Notice notice)
    {
        try
        {
            SysUser query = new SysUser();
            query.setStatus("0");
            List<SysUser> users = userService.selectUserList(query);
            if (users == null || users.isEmpty())
            {
                return;
            }
            String msgId = "MSG" + UUID.randomUUID().toString().replace("-", "").substring(0, 14);
            Date now = new Date();
            Message message = new Message();
            message.setMsgId(msgId);
            message.setMsgType("NOTICE");
            message.setTitle("新公告：" + notice.getTitle());
            message.setContent("「" + notice.getTitle() + "」已发布，请查看。");
            message.setBusinessId(notice.getId());
            message.setBusinessType("NOTICE");
            message.setSenderId(ShiroUtils.getUserId());
            message.setLevel("NORMAL");
            message.setCreateTime(now);
            messageMapper.insertMessage(message);

            for (SysUser user : users)
            {
                try
                {
                    MessageReceiver receiver = new MessageReceiver();
                    receiver.setMsgId(msgId);
                    receiver.setReceiverId(user.getUserId());
                    receiver.setIsRead(0);
                    receiver.setCreateTime(now);
                    messageMapper.insertMessageReceiver(receiver);
                }
                catch (Exception e)
                {
                    // 单个接收人绑定失败（如 uk_msg_receiver 冲突）不阻断 others
                    log.warn("公告消息绑定接收人失败 userId={} msgId={}: {}", user.getUserId(), msgId, e.getMessage());
                }
            }
        }
        catch (Exception e)
        {
            // 消息推送失败不应 block the publish operation itself
            log.error("公告发布消息推送失败 noticeId={}: {}", notice.getNoticeId(), e.getMessage());
        }
    }

    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public int withdraw(Notice notice, String loginName)
    {
        // 越权守卫：仅可撤回本部门（数据权限范围内）的公告
        Notice existing = noticeMapper.selectNoticeByIdAuth(notice);
        if (existing == null)
        {
            throw new ServiceException("您没有该数据的权限，请联系管理员添加权限");
        }
        existing.setStatus("WITHDRAWN");
        existing.setUpdateBy(loginName);
        existing.setUpdateTime(new Date());
        return noticeMapper.updateNotice(existing);
    }

    // ==================== 公告类型管理（字典 citms_notice_type） ====================

    @Override
    public List<SysDictData> selectNoticeTypeList()
    {
        SysDictData query = new SysDictData();
        query.setDictType(NOTICE_TYPE_DICT);
        return dictDataService.selectDictDataList(query);
    }

    @Override
    public int insertNoticeType(SysDictData dictData)
    {
        if (StringUtils.isEmpty(dictData.getDictLabel()))
        {
            throw new ServiceException("类型名称不能为空");
        }
        if (StringUtils.isEmpty(dictData.getDictValue()))
        {
            throw new ServiceException("类型编码不能为空");
        }
        // 编码唯一性校验
        for (SysDictData d : selectNoticeTypeList())
        {
            if (dictData.getDictValue().equals(d.getDictValue()))
            {
                throw new ServiceException("类型编码已存在：" + dictData.getDictValue());
            }
        }
        String loginName = ShiroUtils.getLoginName();
        Date now = DateUtils.getNowDate();
        dictData.setDictType(NOTICE_TYPE_DICT);
        dictData.setStatus("0");
        if (StringUtils.isEmpty(dictData.getIsDefault()))
        {
            dictData.setIsDefault("N");
        }
        if (dictData.getDictSort() == null)
        {
            dictData.setDictSort(99L);
        }
        dictData.setCreateBy(loginName);
        dictData.setCreateTime(now);
        dictData.setUpdateBy(loginName);
        dictData.setUpdateTime(now);
        dictData.setRemark("P9-1 公告类型管理新增");
        return dictDataService.insertDictData(dictData);
    }

    @Override
    public int updateNoticeType(SysDictData dictData)
    {
        if (dictData.getDictCode() == null)
        {
            throw new ServiceException("缺少 dictCode");
        }
        SysDictData existing = dictDataService.selectDictDataById(dictData.getDictCode());
        if (existing == null || !NOTICE_TYPE_DICT.equals(existing.getDictType()))
        {
            throw new ServiceException("公告类型不存在或不属于本字典");
        }
        // 锁定 dictType / dictValue，仅允许改展示属性
        existing.setDictLabel(dictData.getDictLabel());
        if (dictData.getDictSort() != null)
        {
            existing.setDictSort(dictData.getDictSort());
        }
        if (dictData.getListClass() != null)
        {
            existing.setListClass(dictData.getListClass());
        }
        if (dictData.getIsDefault() != null)
        {
            existing.setIsDefault(dictData.getIsDefault());
        }
        existing.setUpdateBy(ShiroUtils.getLoginName());
        existing.setUpdateTime(DateUtils.getNowDate());
        return dictDataService.updateDictData(existing);
    }

    @Override
    public int deleteNoticeType(Long dictCode)
    {
        SysDictData existing = dictDataService.selectDictDataById(dictCode);
        if (existing == null || !NOTICE_TYPE_DICT.equals(existing.getDictType()))
        {
            throw new ServiceException("公告类型不存在或不属于本字典");
        }
        // 引用检查：已有公告使用该类型则拒绝删除（直接查 Mapper 绕过 @DataScope）
        Notice query = new Notice();
        query.setNoticeType(existing.getDictValue());
        List<Notice> used = noticeMapper.selectNoticeList(query);
        if (used != null && !used.isEmpty())
        {
            throw new ServiceException("该类型已被 " + used.size() + " 条公告引用，不能删除");
        }
        return dictDataMapper.deleteDictDataById(dictCode);
    }
}
