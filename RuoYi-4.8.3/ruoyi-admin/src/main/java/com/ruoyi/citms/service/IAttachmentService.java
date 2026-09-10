package com.ruoyi.citms.service;

import java.util.List;
import com.ruoyi.citms.domain.Attachment;

/**
 * 业务附件关联 业务接口（CITMS）
 *
 * @author CITMS
 */
public interface IAttachmentService
{
    /** 列表（带数据权限，按 businessType + businessId 过滤） */
    List<Attachment> selectAttachmentList(Attachment attachment);

    /** 详情 */
    Attachment selectAttachmentById(Attachment attachment);

    /**
     * 登记附件元数据（文件已由前端经 /common/upload 落盘）。
     *
     * @param attachment 含 businessType / businessId / fileName / filePath / fileSize
     * @return 影响行数
     */
    int insertAttachment(Attachment attachment);

    /** 逻辑删除（按主键数组，带越权守卫） */
    int deleteAttachmentByIds(Attachment attachment);

    /** 业务记录被删时级联清理附件（不带数据权限，供内部调用） */
    void deleteByBusiness(String businessType, Long businessId);
}
