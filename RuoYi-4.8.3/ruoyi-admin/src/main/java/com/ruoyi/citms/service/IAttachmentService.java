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

    /**
     * 下载前取数（R-11 / D-5=B）。
     *
     * <p>与 {@link #selectAttachmentById} 的区别仅在语义：本方法专供下载端点调用，
     * 除数据权限越权守卫外，额外校验 filePath 非空，使下载失败原因可区分
     * （越权 vs 元数据缺失）。</p>
     *
     * <p><b>注意：入参必须是实体而非裸 id</b>。{@code @DataScope} 切面只对首个
     * {@code BaseEntity} 入参注入 {@code params.dataScope}，传裸 Long 会导致
     * 数据权限条件静默丢失（守卫失效）。</p>
     *
     * @param attachment 仅需 setId 的附件实体
     * @return 校验通过的附件记录（含 filePath / fileName）
     * @throws com.ruoyi.common.exception.ServiceException 越权或路径缺失时抛出
     */
    Attachment selectAttachmentForDownload(Attachment attachment);

    /** 逻辑删除（按主键数组，带越权守卫） */
    int deleteAttachmentByIds(Attachment attachment);

    /** 业务记录被删时级联清理附件（不带数据权限，供内部调用） */
    void deleteByBusiness(String businessType, Long businessId);

    /** 回收站 restore：恢复被级联删除的附件关联 */
    int restoreByBusiness(String businessType, Long businessId);
}
