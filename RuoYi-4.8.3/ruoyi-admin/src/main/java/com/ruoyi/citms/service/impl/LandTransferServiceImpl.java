package com.ruoyi.citms.service.impl;

import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import java.beans.PropertyDescriptor;
import java.util.HashSet;
import java.util.Set;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.BeanWrapper;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.ruoyi.common.annotation.DataScope;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.core.domain.entity.SysUser;
import com.ruoyi.common.core.text.Convert;
import com.ruoyi.common.utils.ShiroUtils;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.citms.domain.LandTransfer;
import com.ruoyi.citms.mapper.LandTransferMapper;
import com.ruoyi.citms.service.ILandTransferService;

/**
 * 土地出让 业务实现
 *
 * @author CITMS
 */
@Service
public class LandTransferServiceImpl implements ILandTransferService
{
    @Autowired
    private LandTransferMapper landTransferMapper;

    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public List<LandTransfer> selectLandTransferList(LandTransfer landTransfer)
    {
        return landTransferMapper.selectLandTransferList(landTransfer);
    }

    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public LandTransfer selectLandTransferById(LandTransfer landTransfer)
    {
        LandTransfer record = landTransferMapper.selectLandTransferByIdAuth(landTransfer);
        if (record == null)
        {
            throw new ServiceException("您没有该数据的权限，请联系管理员添加权限");
        }
        return record;
    }

    @Override
    public int insertLandTransfer(LandTransfer landTransfer)
    {
        String loginName = ShiroUtils.getLoginName();
        Date now = new Date();
        landTransfer.setCreateBy(loginName);
        landTransfer.setCreateTime(now);
        landTransfer.setUpdateBy(loginName);
        landTransfer.setUpdateTime(now);
        landTransfer.setIsDeleted(0);
        if (landTransfer.getIsArchived() == null)
        {
            landTransfer.setIsArchived(0);
        }
        // 归属信息：以当前登录人为上报人（数据权限过滤专用列）
        Long userId = ShiroUtils.getUserId();
        landTransfer.setReporterId(userId);
        SysUser user = ShiroUtils.getSysUser();
        landTransfer.setDeptId(user != null ? user.getDeptId() : null);
        landTransfer.setUserId(userId);
        landTransfer.setReportTime(now);
        if (StringUtils.isEmpty(landTransfer.getLandId()))
        {
            landTransfer.setLandId(UUID.randomUUID().toString().replace("-", ""));
        }
        if (StringUtils.isEmpty(landTransfer.getPlotNumber()))
        {
            landTransfer.setPlotNumber(genPlotNumber());
        }
        if (StringUtils.isEmpty(landTransfer.getLandNature()))
        {
            landTransfer.setLandNature("INDUSTRIAL");
        }
        if (StringUtils.isEmpty(landTransfer.getSupplyMethod()))
        {
            landTransfer.setSupplyMethod("LISTING");
        }
        if (StringUtils.isEmpty(landTransfer.getTransferStatus()))
        {
            // 土地出让默认「挂牌」
            landTransfer.setTransferStatus("LISTING");
        }
        if (StringUtils.isEmpty(landTransfer.getPaymentStatus()))
        {
            landTransfer.setPaymentStatus("UNPAID");
        }
        if (StringUtils.isEmpty(landTransfer.getAuditStatus()))
        {
            landTransfer.setAuditStatus("DRAFT");
        }
        return landTransferMapper.insertLandTransfer(landTransfer);
    }

    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public int updateLandTransfer(LandTransfer landTransfer)
    {
        // 越权守卫：仅可修改本部门（数据权限范围内）的数据，否则抛异常拦截
        LandTransfer existing = landTransferMapper.selectLandTransferByIdAuth(landTransfer);
        if (existing == null)
        {
            throw new ServiceException("您没有该数据的权限，请联系管理员添加权限");
        }
        BeanUtils.copyProperties(landTransfer, existing, getNullPropertyNames(landTransfer));
        existing.setUpdateBy(ShiroUtils.getLoginName());
        existing.setUpdateTime(new Date());
        // 上报人/部门/编号/创建信息为系统归属字段，编辑时保持不变
        int rows = landTransferMapper.updateLandTransfer(existing);
        // P5-修复② 乐观锁：version 不匹配说明并发修改，抛异常回滚
        if (rows == 0 && existing.getVersion() != null)
        {
            throw new ServiceException("数据已被其他用户修改，请刷新后重试");
        }
        return rows;
    }

    /** 收集源对象中为 null 的属性名，供 BeanUtils 复制时忽略（保留目标已有值） */
    private static String[] getNullPropertyNames(Object source)
    {
        final BeanWrapper src = new BeanWrapperImpl(source);
        PropertyDescriptor[] pds = src.getPropertyDescriptors();
        Set<String> empty = new HashSet<String>();
        for (PropertyDescriptor pd : pds)
        {
            Object value = src.getPropertyValue(pd.getName());
            if (value == null)
            {
                empty.add(pd.getName());
            }
        }
        return empty.toArray(new String[0]);
    }

    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public int deleteLandTransferByIds(LandTransfer landTransfer)
    {
        // 越权守卫：逐个校验 ID 是否在本部门（数据权限范围）内，任一越权即整批拒绝
        String ids = (String) landTransfer.getParams().get("ids");
        String[] idArray = Convert.toStrArray(ids);
        for (String idStr : idArray)
        {
            landTransfer.setId(Long.valueOf(idStr));
            if (landTransferMapper.selectLandTransferByIdAuth(landTransfer) == null)
            {
                throw new ServiceException("您没有该数据的权限，请联系管理员添加权限");
            }
        }
        return landTransferMapper.deleteLandTransferByIds(Convert.toStrArray(ids));
    }

    @Override
    public String importLandTransfer(List<LandTransfer> landTransferList, boolean updateSupport, String operName)
    {
        int successNum = 0;
        int failureNum = 0;
        StringBuilder successMsg = new StringBuilder();
        StringBuilder failureMsg = new StringBuilder();

        for (LandTransfer p : landTransferList)
        {
            try
            {
                // 导入数据归属当前操作人
                Long userId = ShiroUtils.getUserId();
                p.setReporterId(userId);
                SysUser user = ShiroUtils.getSysUser();
                p.setDeptId(user != null ? user.getDeptId() : null);
                p.setUserId(userId);
                p.setCreateBy(operName);
                p.setUpdateBy(operName);
                p.setReportTime(new Date());
                if (StringUtils.isEmpty(p.getLandId()))
                {
                    p.setLandId(UUID.randomUUID().toString().replace("-", ""));
                }
                if (p.getIsDeleted() == null)
                {
                    p.setIsDeleted(0);
                }
                if (StringUtils.isEmpty(p.getTransferStatus()))
                {
                    p.setTransferStatus("LISTING");
                }
                if (StringUtils.isEmpty(p.getPaymentStatus()))
                {
                    p.setPaymentStatus("UNPAID");
                }
                if (StringUtils.isEmpty(p.getAuditStatus()))
                {
                    p.setAuditStatus("DRAFT");
                }

                LandTransfer exist = landTransferMapper.selectLandTransferByPlotNumber(p.getPlotNumber());
                if (exist == null)
                {
                    if (StringUtils.isEmpty(p.getPlotNumber()))
                    {
                        p.setPlotNumber(genPlotNumber());
                    }
                    landTransferMapper.insertLandTransfer(p);
                    successNum++;
                }
                else if (updateSupport)
                {
                    p.setId(exist.getId());
                    landTransferMapper.updateLandTransfer(p);
                    successNum++;
                }
                else
                {
                    failureNum++;
                    failureMsg.append("<br/>").append(failureNum).append("、地块编号 ").append(p.getPlotNumber()).append(" 已存在");
                }
            }
            catch (Exception e)
            {
                failureNum++;
                failureMsg.append("<br/>").append(failureNum).append("、地块编号 ").append(p.getPlotNumber()).append(" 导入异常：").append(e.getMessage());
            }
        }

        if (failureNum > 0)
        {
            failureMsg.insert(0, "很抱歉，导入失败！共 " + failureNum + " 条数据格式错误或已存在：");
            return failureMsg.toString();
        }
        else
        {
            successMsg.insert(0, "恭喜您，数据已全部导入成功！共 " + successNum + " 条");
            return successMsg.toString();
        }
    }

    /** 生成地块编号 TD+YYYYMMDD+4位当日序号 */
    private String genPlotNumber()
    {
        String datePart = new SimpleDateFormat("yyyyMMdd").format(new Date());
        String prefix = "TD" + datePart;
        String maxCode = landTransferMapper.selectMaxPlotNumberByPrefix(prefix);
        int seq = 1;
        if (StringUtils.isNotBlank(maxCode) && maxCode.length() >= prefix.length())
        {
            try
            {
                seq = Integer.parseInt(maxCode.substring(prefix.length())) + 1;
            }
            catch (NumberFormatException e)
            {
                seq = 1;
            }
        }
        return prefix + String.format("%04d", seq);
    }
}
