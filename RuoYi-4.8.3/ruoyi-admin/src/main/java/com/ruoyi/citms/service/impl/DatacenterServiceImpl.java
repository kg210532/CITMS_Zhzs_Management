package com.ruoyi.citms.service.impl;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.ruoyi.common.annotation.DataScope;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.citms.domain.ConstructionProject;
import com.ruoyi.citms.domain.InvestProject;
import com.ruoyi.citms.domain.LandTransfer;
import com.ruoyi.citms.mapper.DatacenterMapper;
import com.ruoyi.citms.service.IDatacenterService;
import com.ruoyi.citms.util.ExportLimits;
import com.github.pagehelper.PageHelper;

/**
 * 数据中心 Service 实现（三库只读）
 *
 * <p>@DataScope 首参必须是 BaseEntity 子类实体（InvestProject / ConstructionProject /
 * LandTransfer 均 extends BaseEntity），否则切面取不到 params.dataScope，部门范围过滤静默失效。
 *
 * @author CITMS
 */
@Service
public class DatacenterServiceImpl implements IDatacenterService
{
    @Autowired
    private DatacenterMapper datacenterMapper;

    // ---- 招商 ----

    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public List<InvestProject> selectInvestList(InvestProject query)
    {
        return datacenterMapper.selectInvestList(query);
    }

    /** P11-2 / 评审 P1-3：导出专用查询——只取「上限 + 1」行（count=false + clearPage） */
    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public List<InvestProject> selectInvestListForExport(InvestProject query)
    {
        PageHelper.startPage(1, ExportLimits.MAX_ROWS + 1, false);
        try
        {
            return datacenterMapper.selectInvestList(query);
        }
        finally
        {
            PageHelper.clearPage();
        }
    }

    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public InvestProject selectInvestById(InvestProject query)
    {
        InvestProject record = datacenterMapper.selectInvestById(query);
        if (record == null)
        {
            throw new ServiceException("您没有该数据的读取权限，请联系管理员添加权限");
        }
        return record;
    }

    // ---- 建设 ----

    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public List<ConstructionProject> selectConstructList(ConstructionProject query)
    {
        return datacenterMapper.selectConstructList(query);
    }

    /** P11-2 / 评审 P1-3：导出专用查询——只取「上限 + 1」行（count=false + clearPage） */
    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public List<ConstructionProject> selectConstructListForExport(ConstructionProject query)
    {
        PageHelper.startPage(1, ExportLimits.MAX_ROWS + 1, false);
        try
        {
            return datacenterMapper.selectConstructList(query);
        }
        finally
        {
            PageHelper.clearPage();
        }
    }

    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public ConstructionProject selectConstructById(ConstructionProject query)
    {
        ConstructionProject record = datacenterMapper.selectConstructById(query);
        if (record == null)
        {
            throw new ServiceException("您没有该数据的读取权限，请联系管理员添加权限");
        }
        return record;
    }

    // ---- 土地 ----

    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public List<LandTransfer> selectLandList(LandTransfer query)
    {
        return datacenterMapper.selectLandList(query);
    }

    /** P11-2 / 评审 P1-3：导出专用查询——只取「上限 + 1」行（count=false + clearPage） */
    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public List<LandTransfer> selectLandListForExport(LandTransfer query)
    {
        PageHelper.startPage(1, ExportLimits.MAX_ROWS + 1, false);
        try
        {
            return datacenterMapper.selectLandList(query);
        }
        finally
        {
            PageHelper.clearPage();
        }
    }

    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public LandTransfer selectLandById(LandTransfer query)
    {
        LandTransfer record = datacenterMapper.selectLandById(query);
        if (record == null)
        {
            throw new ServiceException("您没有该数据的读取权限，请联系管理员添加权限");
        }
        return record;
    }
}
