package com.ruoyi.citms.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Param;
import com.ruoyi.citms.domain.Attachment;

/**
 * 业务附件关联 Mapper（CITMS 业务）
 *
 * @author CITMS
 */
public interface AttachmentMapper
{
    /** 列表（带数据权限，别名 a + ${params.dataScope}） */
    List<Attachment> selectAttachmentList(Attachment attachment);

    /** 详情 */
    Attachment selectAttachmentById(Long id);

    /** 详情（带部门级数据权限，供越权守卫使用） */
    Attachment selectAttachmentByIdAuth(Attachment attachment);

    /** 插入 */
    int insertAttachment(Attachment attachment);

    /** 逻辑删除（按主键数组） */
    int deleteAttachmentByIds(Long[] ids);

    /** 按业务关联逻辑删除（业务记录被删时级联清理附件） */
    int deleteByBusiness(@Param("businessType") String businessType, @Param("businessId") Long businessId);

    /** 按业务关联恢复附件（回收站 restore 时调用） */
    int restoreByBusiness(@Param("businessType") String businessType, @Param("businessId") Long businessId);
}
