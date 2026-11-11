package com.ruoyi.citms.service.impl;

import java.io.File;
import java.io.FileOutputStream;
import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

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
import com.alibaba.fastjson.JSON;
import com.ruoyi.citms.domain.LandTransfer;
import com.ruoyi.citms.mapper.LandTransferMapper;
import com.ruoyi.citms.service.ILandTransferService;
import com.ruoyi.citms.service.IRecycleService;
import com.ruoyi.citms.util.AuditStatusGuard;
import com.ruoyi.citms.util.ExportLimits;
import com.ruoyi.citms.util.StatusTransitionGuard;
import com.github.pagehelper.PageHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.ruoyi.citms.util.ImportErrorFormatter;

/**
 * 土地出让 业务实现
 *
 * @author CITMS
 */
@Service
public class LandTransferServiceImpl implements ILandTransferService
{
    private static final Logger log = LoggerFactory.getLogger(LandTransferServiceImpl.class);

    @Autowired
    private LandTransferMapper landTransferMapper;

    // P9-4: 回收站快照
    @Autowired
    private IRecycleService recycleService;

    // R2 P1-9（4-E）：状态流转守卫 —— 土地走 transfer_status 链（挂牌→成交→签约→付款→完结，可流拍）
    @Autowired
    private StatusTransitionGuard statusTransitionGuard;

    /** 最近一次导入的错误报告文件（thread-level, for controller download then clear） */
    private final ThreadLocal<File> importErrorReport = new ThreadLocal<>();

    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public List<LandTransfer> selectLandTransferList(LandTransfer landTransfer)
    {
        return landTransferMapper.selectLandTransferList(landTransfer);
    }

    /**
     * P11-2 / 评审 P1-3：导出专用查询——只取「上限 + 1」行。
     *
     * <p>{@code count=false} 避免为导出多付一次 count(*) 全表扫；{@code clearPage()} 必须放在
     * finally，否则 PageHelper 的 ThreadLocal 分页参数会污染同线程后续查询。</p>
     */
    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public List<LandTransfer> selectLandTransferListForExport(LandTransfer landTransfer)
    {
        PageHelper.startPage(1, ExportLimits.MAX_ROWS + 1, false);
        try
        {
            return landTransferMapper.selectLandTransferList(landTransfer);
        }
        finally
        {
            PageHelper.clearPage();
        }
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
        // R2 P0-2：审核态是流程态，业务表单不得写入 —— 无条件置 DRAFT
        // （原为「仅当为空才置 DRAFT」，前端可传 APPROVED 伪造审核通过）
        landTransfer.setAuditStatus(AuditStatusGuard.applyOnInsert(landTransfer.getAuditStatus()));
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
        // R2 P1-9（4-E）：先取库内流转状态，作为校验起点（copyProperties 之后就被覆盖了）
        String oldStatus = existing.getTransferStatus();
        BeanUtils.copyProperties(landTransfer, existing, getNullPropertyNames(landTransfer));
        // R2 P1-9（4-E）：状态流转校验（土地无挂起态，只校验正向链路：挂牌→成交→签约→付款→完结/流拍）
        existing.setPrevStatus(statusTransitionGuard.check("LAND", "土地项目", oldStatus,
                landTransfer.getTransferStatus() != null ? landTransfer.getTransferStatus() : oldStatus,
                existing.getPrevStatus()));
        // R2 P0-2：审核态是流程态，业务表单不得写入 ——
        // 允许回写 DRAFT/REJECTED；传 APPROVED 则回退为库内真值（并记 warn 留痕）
        existing.setAuditStatus(AuditStatusGuard.applyOnEdit(
                landTransfer.getAuditStatus(), existing.getAuditStatus()));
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
        // P9-4: 删除前写入回收站快照
        for (String idStr : idArray)
        {
            LandTransfer entity = landTransferMapper.selectLandTransferById(Long.valueOf(idStr));
            if (entity != null)
            {
                recycleService.snapshotAndDelete("LAND", Long.valueOf(idStr), JSON.toJSONString(entity));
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
        // P7-3: 收集失败行明细（行号 + 原始值 + 失败原因）
        List<Map<String, String>> failureRows = new ArrayList<>();

        for (int i = 0; i < landTransferList.size(); i++)
        {
            LandTransfer p = landTransferList.get(i);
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
                // R2 P0-2：审核态是流程态，业务表单不得写入 —— 无条件置 DRAFT
                // （原为「仅当为空才置 DRAFT」，前端可传 APPROVED 伪造审核通过）
                p.setAuditStatus(AuditStatusGuard.applyOnInsert(p.getAuditStatus()));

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
                    failureRows.add(buildFailureRow(i + 2, p, "地块编号已存在"));
                }
            }
            catch (Exception e)
            {
                failureNum++;
                // P11-3/P2-8：异常原文只进日志；错误报告 Excel 同样只写受控文案
                String traceCode = ImportErrorFormatter.newTraceCode();
                log.error("[导入] 土地 行={} 地块编号={} 错误码={}", i + 2, p.getPlotNumber(), traceCode, e);
                String friendly = ImportErrorFormatter.describe(e, traceCode);
                failureMsg.append("<br/>").append(failureNum).append("、地块编号 ").append(p.getPlotNumber())
                        .append(" 导入异常：").append(friendly);
                failureRows.add(buildFailureRow(i + 2, p, "导入异常：" + friendly));
            }
        }

        if (failureNum > 0)
        {
            // P7-3: 生成错误报告 Excel 供下载
            saveImportErrorReport(failureRows);
            failureMsg.insert(0, "很抱歉，导入失败！共 " + failureNum + " 条数据格式错误或已存在：");
            return failureMsg.toString();
        }
        else
        {
            successMsg.insert(0, "恭喜您，数据已全部导入成功！共 " + successNum + " 条");
            return successMsg.toString();
        }
    }

    /** 构建失败行明细（行号 = Excel 行号，表头占第 1 行） */
    private Map<String, String> buildFailureRow(int excelRow, LandTransfer p, String reason)
    {
        Map<String, String> row = new LinkedHashMap<>();
        row.put("行号", String.valueOf(excelRow));
        row.put("地块名称", p.getPlotName() != null ? p.getPlotName() : "");
        row.put("地块编号", p.getPlotNumber() != null ? p.getPlotNumber() : "");
        row.put("地块性质", p.getLandNature() != null ? p.getLandNature() : "");
        row.put("供地方式", p.getSupplyMethod() != null ? p.getSupplyMethod() : "");
        row.put("土地位置", p.getLandLocation() != null ? p.getLandLocation() : "");
        row.put("土地面积(亩)", p.getLandArea() != null ? p.getLandArea().toPlainString() : "");
        row.put("土地受让单位", p.getTransferee() != null ? p.getTransferee() : "");
        row.put("出让总金额(万元)", p.getTransactionPrice() != null ? p.getTransactionPrice().toPlainString() : "");
        row.put("失败原因", reason);
        return row;
    }

    /** 将失败行明细写入临时 Excel 文件（POI 直写，不依赖 ExcelUtil 反射） */
    private void saveImportErrorReport(List<Map<String, String>> failureRows)
    {
        try
        {
            File dir = new File(System.getProperty("java.io.tmpdir"), "citms-import-errors");
            if (!dir.exists()) dir.mkdirs();
            File file = File.createTempFile("land-import-error-", ".xlsx", dir);
            String[] headers = {"行号", "地块名称", "地块编号", "地块性质", "供地方式", "土地位置", "土地面积(亩)", "土地受让单位", "出让总金额(万元)", "失败原因"};
            try (Workbook wb = new XSSFWorkbook(); FileOutputStream fos = new FileOutputStream(file))
            {
                Sheet sheet = wb.createSheet("导入错误明细");
                Row headerRow = sheet.createRow(0);
                for (int i = 0; i < headers.length; i++)
                {
                    headerRow.createCell(i).setCellValue(headers[i]);
                }
                for (int r = 0; r < failureRows.size(); r++)
                {
                    Row row = sheet.createRow(r + 1);
                    Map<String, String> data = failureRows.get(r);
                    for (int c = 0; c < headers.length; c++)
                    {
                        row.createCell(c).setCellValue(data.getOrDefault(headers[c], ""));
                    }
                }
                wb.write(fos);
            }
            importErrorReport.set(file);
        }
        catch (Exception e)
        {
            importErrorReport.remove();
        }
    }

    @Override
    public File getImportErrorReport()
    {
        File f = importErrorReport.get();
        importErrorReport.remove();
        return f;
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
