package com.ruoyi.citms.service.impl;

import java.util.Date;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.ruoyi.common.utils.ShiroUtils;
import com.ruoyi.common.utils.uuid.IdUtils;
import com.ruoyi.citms.domain.RecycleBin;
import com.ruoyi.citms.mapper.ConstructionProjectMapper;
import com.ruoyi.citms.mapper.InvestProjectMapper;
import com.ruoyi.citms.mapper.LandTransferMapper;
import com.ruoyi.citms.mapper.RecycleMapper;
import com.ruoyi.citms.mapper.TaxDataMapper;
import com.ruoyi.citms.service.IAttachmentService;
import com.ruoyi.citms.service.IRecycleService;
import com.ruoyi.common.exception.ServiceException;

/**
 * 回收站 业务实现（CITMS）
 *
 * <p>P9-4：删除快照 / 恢复 / 彻底清除。
 * 恢复时按 business_type 路由到对应 Mapper insert，附件关联一并恢复，
 * 审核记录（citms_audit_record / citms_audit_change_detail）明确不恢复（D-25）。</p>
 *
 * @author CITMS
 */
@Service
public class RecycleServiceImpl implements IRecycleService
{
    @Autowired
    private RecycleMapper recycleMapper;

    @Autowired
    private InvestProjectMapper investProjectMapper;

    @Autowired
    private ConstructionProjectMapper constructionProjectMapper;

    @Autowired
    private LandTransferMapper landTransferMapper;

    @Autowired
    private TaxDataMapper taxDataMapper;

    @Autowired
    private IAttachmentService attachmentService;

    @Override
    public void snapshotAndDelete(String businessType, Long businessId, String entityJson)
    {
        RecycleBin bin = new RecycleBin();
        bin.setRecycleId(IdUtils.fastSimpleUUID());
        bin.setBusinessId(businessId);
        bin.setBusinessType(businessType);
        bin.setOriginalData(entityJson);
        bin.setDeleteBy(ShiroUtils.getUserId());
        bin.setDeleteTime(new Date());
        bin.setRestoreStatus("RESTORABLE");
        bin.setCreateBy(ShiroUtils.getLoginName());
        bin.setCreateTime(new Date());
        recycleMapper.insertRecycleBin(bin);
    }

    @Override
    public List<RecycleBin> selectRecycleList(int pageNum, int pageSize, String businessType, String restoreStatus, String keyword)
    {
        int offset = (pageNum - 1) * pageSize;
        return recycleMapper.selectRecycleList(businessType, restoreStatus, keyword, offset, pageSize);
    }

    @Override
    public int countRecycleList(String businessType, String restoreStatus, String keyword)
    {
        return recycleMapper.countRecycleList(businessType, restoreStatus, keyword);
    }

    @Override
    public RecycleBin selectByRecycleId(String recycleId)
    {
        return recycleMapper.selectByRecycleId(recycleId);
    }

    @Override
    @Transactional
    public void restore(String recycleId)
    {
        RecycleBin bin = recycleMapper.selectByRecycleId(recycleId);
        if (bin == null)
        {
            throw new ServiceException("回收站记录不存在或已清除");
        }
        if (!"RESTORABLE".equals(bin.getRestoreStatus()))
        {
            throw new ServiceException("该记录当前状态不可恢复");
        }

        String type = bin.getBusinessType();
        String json = bin.getOriginalData();

        // Restore by flipping is_deleted back to 0 on the existing row (preserves original ID, avoids unique key conflicts)
        Long bizId = bin.getBusinessId();
        int rows;
        switch (type)
        {
            case "INVESTMENT":
                rows = investProjectMapper.undeleteById(bizId);
                break;
            case "CONSTRUCTION":
                rows = constructionProjectMapper.undeleteById(bizId);
                break;
            case "LAND":
                rows = landTransferMapper.undeleteById(bizId);
                break;
            case "TAX":
                rows = taxDataMapper.undeleteById(bizId);
                break;
            default:
                throw new ServiceException("不支持的业务类型: " + type);
        }
        if (rows == 0)
        {
            throw new ServiceException("恢复失败：业务记录不存在或已被彻底删除");
        }

        // 恢复附件关联（逻辑删除 → 正常）
        attachmentService.restoreByBusiness(type, bin.getBusinessId());

        // 更新回收站状态
        recycleMapper.updateRestoreStatus(recycleId, "RESTORED", ShiroUtils.getLoginName());
    }

    @Override
    public void purge(String recycleId)
    {
        RecycleBin bin = recycleMapper.selectByRecycleId(recycleId);
        if (bin == null)
        {
            throw new ServiceException("回收站记录不存在或已清除");
        }
        recycleMapper.hardDeleteByRecycleId(recycleId);
    }
}
