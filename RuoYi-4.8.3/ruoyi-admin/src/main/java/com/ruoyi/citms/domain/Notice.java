package com.ruoyi.citms.domain;

import java.util.Date;
import com.ruoyi.common.annotation.Excel;
import com.ruoyi.common.core.domain.BaseEntity;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * 通知公告（CITMS 业务实体，PRD 6.1.8）
 *
 * <p>对应表 citms_notice。content 为富文本，入库前经 Jsoup 白名单清洗（见 NoticeServiceImpl）。
 * 继承 BaseEntity 复用公共审计字段与数据权限 params；dept_id / user_id 为数据权限过滤专用列（归属口径=发布人）。</p>
 *
 * @author CITMS
 */
public class Notice extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 内部主键 */
    private Long id;

    /** 公告唯一标识 */
    @Excel(name = "公告编号")
    private String noticeId;

    /** 公告标题 */
    @Excel(name = "标题")
    private String title;

    /** 公告类型(字典:citms_notice_type) */
    @Excel(name = "公告类型")
    private String noticeType;

    /** 公告详情(富文本,后端Jsoup白名单清洗) */
    private String content;

    /** 提醒方式(系统消息/邮件/短信,逗号分隔) */
    @Excel(name = "提醒方式")
    private String remindMethod;

    /** 发布人ID */
    private Long publisherId;

    /**
     * 发布人姓名（R2 P2-3 / 3-C）
     *
     * <p>由 LEFT JOIN sys_user 取 sys_user.user_name（系统内的中文姓名，如「系统管理员」）；
     * 用户已删除/查不到时，Service 层回落为「已注销用户(原ID:xxx)」。</p>
     */
    @Excel(name = "发布人")
    private String publisherName;

    /** 发布时间 */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Excel(name = "发布时间", width = 20, dateFormat = "yyyy-MM-dd HH:mm:ss")
    private Date publishTime;

    /** 状态(字典:citms_notice_status) */
    @Excel(name = "状态")
    private String status;

    /** 逻辑删除 0否1是 */
    private Integer isDeleted;

    /** 数据权限：发布人部门ID */
    private Long deptId;

    /** 数据权限：发布人用户ID */
    private Long userId;

    /** 乐观锁版本号（P5-修复②：并发更新检测，update 时 version = version + 1） */
    private Integer version;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getNoticeId() { return noticeId; }
    public void setNoticeId(String noticeId) { this.noticeId = noticeId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getNoticeType() { return noticeType; }
    public void setNoticeType(String noticeType) { this.noticeType = noticeType; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public String getRemindMethod() { return remindMethod; }
    public void setRemindMethod(String remindMethod) { this.remindMethod = remindMethod; }
    public Long getPublisherId() { return publisherId; }
    public void setPublisherId(Long publisherId) { this.publisherId = publisherId; }
    public String getPublisherName() { return publisherName; }
    public void setPublisherName(String publisherName) { this.publisherName = publisherName; }
    public Date getPublishTime() { return publishTime; }
    public void setPublishTime(Date publishTime) { this.publishTime = publishTime; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Integer getIsDeleted() { return isDeleted; }
    public void setIsDeleted(Integer isDeleted) { this.isDeleted = isDeleted; }
    public Long getDeptId() { return deptId; }
    public void setDeptId(Long deptId) { this.deptId = deptId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }

    @Override
    public String toString() {
        return "Notice{id=" + id + ", noticeId=" + noticeId + ", title=" + title
                + ", noticeType=" + noticeType + ", status=" + status
                + ", publisherId=" + publisherId + ", deptId=" + deptId + ", userId=" + userId + "}";
    }
}
