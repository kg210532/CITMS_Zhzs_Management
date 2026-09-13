package com.ruoyi.citms.domain;

import java.util.Date;
import com.ruoyi.common.core.domain.BaseEntity;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * 业务附件关联（CITMS 业务实体，PRD 第 10 组）
 *
 * <p>对应表 citms_attachment。复用 RuoYi /common/upload 做文件落盘，
 * 本实体仅存关联元数据：business_type + business_id 关联到任意业务模块，
 * file_path 为相对存储路径（/profile/...），前端拼接 baseURL 后访问。
 * 数据权限列 dept_id / user_id 归属=上传人。</p>
 *
 * @author CITMS
 */
public class Attachment extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 内部主键 */
    private Long id;

    /**
     * 附件唯一标识（兼容 P1 旧列 attachment_id，NOT NULL + UNIQUE uk_attach_id）。
     * 新记录由 Service 生成，保持与 audit_id / notice_id 一致的业务编号语义。
     */
    private String attachmentId;

    /** 业务类型(字典:citms_business_type) */
    private String businessType;

    /** 业务数据内部ID */
    private Long businessId;

    /** 原始文件名 */
    private String fileName;

    /** 文件存储路径(相对, /profile/...) */
    private String filePath;

    /** 文件大小(字节) */
    private Long fileSize;

    /** 文件类型后缀(兼容 P1 旧列 file_type，NOT NULL)，由 Service 从文件名推导 */
    private String fileType;

    /** 上传人（登录名） */
    private String uploadBy;

    /** 上传人用户ID（兼容 P1 旧列 uploader_id，NOT NULL） */
    private Long uploaderId;

    /** 上传时间 */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date uploadTime;

    /** 数据权限：上传人部门ID */
    private Long deptId;

    /** 数据权限：上传人用户ID */
    private Long userId;

    /** 逻辑删除 0否1是 */
    private Integer isDeleted;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getAttachmentId() { return attachmentId; }
    public void setAttachmentId(String attachmentId) { this.attachmentId = attachmentId; }
    public String getBusinessType() { return businessType; }
    public void setBusinessType(String businessType) { this.businessType = businessType; }
    public Long getBusinessId() { return businessId; }
    public void setBusinessId(Long businessId) { this.businessId = businessId; }
    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }
    public String getFilePath() { return filePath; }
    public void setFilePath(String filePath) { this.filePath = filePath; }
    public Long getFileSize() { return fileSize; }
    public void setFileSize(Long fileSize) { this.fileSize = fileSize; }
    public String getFileType() { return fileType; }
    public void setFileType(String fileType) { this.fileType = fileType; }
    public String getUploadBy() { return uploadBy; }
    public void setUploadBy(String uploadBy) { this.uploadBy = uploadBy; }
    public Long getUploaderId() { return uploaderId; }
    public void setUploaderId(Long uploaderId) { this.uploaderId = uploaderId; }
    public Date getUploadTime() { return uploadTime; }
    public void setUploadTime(Date uploadTime) { this.uploadTime = uploadTime; }
    public Long getDeptId() { return deptId; }
    public void setDeptId(Long deptId) { this.deptId = deptId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public Integer getIsDeleted() { return isDeleted; }
    public void setIsDeleted(Integer isDeleted) { this.isDeleted = isDeleted; }

    @Override
    public String toString() {
        return "Attachment{id=" + id + ", attachmentId=" + attachmentId + ", businessType=" + businessType
                + ", businessId=" + businessId + ", fileName=" + fileName
                + ", filePath=" + filePath + ", fileSize=" + fileSize + ", fileType=" + fileType
                + ", uploadBy=" + uploadBy + ", uploaderId=" + uploaderId + ", isDeleted=" + isDeleted + "}";
    }
}
