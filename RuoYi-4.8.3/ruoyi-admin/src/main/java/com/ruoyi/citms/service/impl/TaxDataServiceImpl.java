package com.ruoyi.citms.service.impl;

import java.io.File;
import java.io.FileOutputStream;
import java.math.BigDecimal;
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
import com.ruoyi.citms.domain.TaxData;
import com.ruoyi.citms.mapper.TaxDataMapper;
import com.ruoyi.citms.service.ITaxDataService;
import com.ruoyi.citms.service.IRecycleService;
import com.ruoyi.citms.util.AuditStatusGuard;
import com.ruoyi.citms.util.ExportLimits;
import com.ruoyi.citms.util.TaxPeriodResolver;
import com.github.pagehelper.PageHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.ruoyi.citms.util.ImportErrorFormatter;

/**
 * 税务数据 业务实现
 *
 * @author CITMS
 */
@Service
public class TaxDataServiceImpl implements ITaxDataService
{
    private static final Logger log = LoggerFactory.getLogger(TaxDataServiceImpl.class);

    @Autowired
    private TaxDataMapper taxDataMapper;

    // P9-4: 回收站快照
    @Autowired
    private IRecycleService recycleService;

    /** 最近一次导入的错误报告文件（thread-level, for controller download then clear） */
    private final ThreadLocal<File> importErrorReport = new ThreadLocal<>();

    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public List<TaxData> selectTaxDataList(TaxData taxData)
    {
        return taxDataMapper.selectTaxDataList(taxData);
    }

    /**
     * P11-2 / 评审 P1-3：导出专用查询——只取「上限 + 1」行。
     *
     * <p>{@code count=false} 避免为导出多付一次 count(*) 全表扫；{@code clearPage()} 必须放在
     * finally，否则 PageHelper 的 ThreadLocal 分页参数会污染同线程后续查询。</p>
     */
    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public List<TaxData> selectTaxDataListForExport(TaxData taxData)
    {
        PageHelper.startPage(1, ExportLimits.MAX_ROWS + 1, false);
        try
        {
            return taxDataMapper.selectTaxDataList(taxData);
        }
        finally
        {
            PageHelper.clearPage();
        }
    }

    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public TaxData selectTaxDataById(TaxData taxData)
    {
        TaxData record = taxDataMapper.selectTaxDataByIdAuth(taxData);
        if (record == null)
        {
            throw new ServiceException("您没有该数据的权限，请联系管理员添加权限");
        }
        return record;
    }

    @Override
    public int insertTaxData(TaxData taxData)
    {
        String loginName = ShiroUtils.getLoginName();
        Date now = new Date();
        taxData.setCreateBy(loginName);
        taxData.setCreateTime(now);
        taxData.setUpdateBy(loginName);
        taxData.setUpdateTime(now);
        taxData.setIsDeleted(0);
        if (taxData.getIsArchived() == null)
        {
            taxData.setIsArchived(0);
        }
        // 归属信息：以当前登录人为上报人（数据权限过滤专用列）
        Long userId = ShiroUtils.getUserId();
        taxData.setReporterId(userId);
        SysUser user = ShiroUtils.getSysUser();
        taxData.setDeptId(user != null ? user.getDeptId() : null);
        taxData.setUserId(userId);
        taxData.setReportTime(now);
        if (StringUtils.isEmpty(taxData.getTaxId()))
        {
            taxData.setTaxId(UUID.randomUUID().toString().replace("-", ""));
        }
        // R2 P0-2：审核态是流程态，业务表单不得写入 —— 无条件置 DRAFT
        // （原为「仅当为空才置 DRAFT」，前端可传 APPROVED 伪造审核通过）
        taxData.setAuditStatus(AuditStatusGuard.applyOnInsert(taxData.getAuditStatus()));
        // R2 P1-4：税款所属期由「年度 + 月份」在服务端唯一派生，忽略前端传入的 taxPeriod
        // （原为不派生，前端传 1999-01 + 2026/5 就会落库 1999-01 → 按所属期统计必然错年错月）
        applyTaxPeriod(taxData);
        return taxDataMapper.insertTaxData(taxData);
    }

    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public int updateTaxData(TaxData taxData)
    {
        // 越权守卫：仅可修改本部门（数据权限范围内）的数据，否则抛异常拦截
        TaxData existing = taxDataMapper.selectTaxDataByIdAuth(taxData);
        if (existing == null)
        {
            throw new ServiceException("您没有该数据的权限，请联系管理员添加权限");
        }
        // 仅用入参中的非空字段覆盖，避免部分更新把其他列置空
        BeanUtils.copyProperties(taxData, existing, getNullPropertyNames(taxData));
        // R2 P0-2：审核态是流程态，业务表单不得写入 ——
        // 允许回写 DRAFT/REJECTED；传 APPROVED 则回退为库内真值（并记 warn 留痕）
        existing.setAuditStatus(AuditStatusGuard.applyOnEdit(
                taxData.getAuditStatus(), existing.getAuditStatus()));
        // R2 P1-4：编辑同样由服务端派生所属期（须在 copyProperties 之后，
        // 否则前端传入的 taxPeriod 会把派生结果覆盖回去）
        applyTaxPeriod(existing);
        existing.setUpdateBy(ShiroUtils.getLoginName());
        existing.setUpdateTime(new Date());
        // 上报人/部门/编号/创建信息为系统归属字段，编辑时保持不变
        int rows = taxDataMapper.updateTaxData(existing);
        // P5-修复② 乐观锁：version 不匹配说明并发修改，抛异常回滚
        if (rows == 0 && existing.getVersion() != null)
        {
            throw new ServiceException("数据已被其他用户修改，请刷新后重试");
        }
        return rows;
    }

    /**
     * R2 P1-4：派生并回填「税款所属期 / 年度 / 月份」三者（就地修改入参）。
     *
     * <p>语义见 {@link TaxPeriodResolver}：年 + 月齐全 → 以年/月为准派生并忽略传入的
     * {@code taxPeriod}；只有所属期 → 反解年/月回填；皆空 → 抛业务异常。</p>
     *
     * @param taxData 税务数据实体
     */
    private void applyTaxPeriod(TaxData taxData)
    {
        if (taxData == null)
        {
            return;
        }
        String period = TaxPeriodResolver.resolve(
                taxData.getTaxPeriod(), taxData.getTaxYear(), taxData.getTaxMonth());
        taxData.setTaxPeriod(period);
        // 年/月回填：前端只传所属期时，用反解值补齐，保证三者始终自洽
        if (taxData.getTaxYear() == null)
        {
            taxData.setTaxYear(TaxPeriodResolver.yearOf(period));
        }
        if (taxData.getTaxMonth() == null)
        {
            taxData.setTaxMonth(TaxPeriodResolver.monthOf(period));
        }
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
    public int deleteTaxDataByIds(TaxData taxData)
    {
        // 越权守卫：逐个校验 ID 是否在本部门（数据权限范围）内，任一越权即整批拒绝
        String ids = (String) taxData.getParams().get("ids");
        String[] idArray = Convert.toStrArray(ids);
        for (String idStr : idArray)
        {
            taxData.setId(Long.valueOf(idStr));
            if (taxDataMapper.selectTaxDataByIdAuth(taxData) == null)
            {
                throw new ServiceException("您没有该数据的权限，请联系管理员添加权限");
            }
        }
        // P9-4: 删除前写入回收站快照
        for (String idStr : idArray)
        {
            TaxData entity = taxDataMapper.selectTaxDataById(Long.valueOf(idStr));
            if (entity != null)
            {
                recycleService.snapshotAndDelete("TAX", Long.valueOf(idStr), JSON.toJSONString(entity));
            }
        }
        return taxDataMapper.deleteTaxDataByIds(Convert.toStrArray(ids));
    }

    @Override
    public String importTaxData(List<TaxData> taxDataList, boolean updateSupport, String operName)
    {
        int successNum = 0;
        int failureNum = 0;
        StringBuilder successMsg = new StringBuilder();
        StringBuilder failureMsg = new StringBuilder();
        // P7-3: 收集失败行明细（行号 + 原始值 + 失败原因）
        List<Map<String, String>> failureRows = new ArrayList<>();

        for (int i = 0; i < taxDataList.size(); i++)
        {
            TaxData p = taxDataList.get(i);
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
                if (StringUtils.isEmpty(p.getTaxId()))
                {
                    p.setTaxId(UUID.randomUUID().toString().replace("-", ""));
                }
                if (p.getIsDeleted() == null)
                {
                    p.setIsDeleted(0);
                }
                // R2 P0-2：审核态是流程态，业务表单不得写入 —— 无条件置 DRAFT
                // （原为「仅当为空才置 DRAFT」，前端可传 APPROVED 伪造审核通过）
                p.setAuditStatus(AuditStatusGuard.applyOnInsert(p.getAuditStatus()));
                // R2 P1-4：导入同样由服务端派生所属期。
                // ⚠️ 必须在下面的「三元组去重」之前派生 —— 去重查询用的是 taxPeriod，
                // 若用前端原样传入的 period 去查重会漏判重复行。
                applyTaxPeriod(p);

                // 三元组去重：纳税人识别号 + 税款所属期 + 税种（uk_tax_triple，D-05）
                TaxData exist = taxDataMapper.selectTaxDataByTriple(p.getTaxIdNumber(), p.getTaxPeriod(), p.getTaxType());
                if (exist == null)
                {
                    taxDataMapper.insertTaxData(p);
                    successNum++;
                }
                else if (updateSupport)
                {
                    p.setId(exist.getId());
                    taxDataMapper.updateTaxData(p);
                    successNum++;
                }
                else
                {
                    failureNum++;
                    failureMsg.append("<br/>").append(failureNum).append("、纳税人 ").append(p.getEnterpriseName())
                            .append("(").append(p.getTaxIdNumber()).append(") ").append(p.getTaxPeriod())
                            .append(" ").append(p.getTaxType()).append(" 已存在");
                    failureRows.add(buildFailureRow(i + 2, p, "三元组已存在（纳税人识别号+税款所属期+税种）"));
                }
            }
            catch (Exception e)
            {
                failureNum++;
                // P11-3/P2-8：异常原文只进日志；错误报告 Excel 同样只写受控文案
                String traceCode = ImportErrorFormatter.newTraceCode();
                log.error("[导入] 税务 行={} 纳税人={} 错误码={}", i + 2, p.getEnterpriseName(), traceCode, e);
                String friendly = ImportErrorFormatter.describe(e, traceCode);
                failureMsg.append("<br/>").append(failureNum).append("、纳税人 ").append(p.getEnterpriseName())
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
    private Map<String, String> buildFailureRow(int excelRow, TaxData p, String reason)
    {
        Map<String, String> row = new LinkedHashMap<>();
        row.put("行号", String.valueOf(excelRow));
        row.put("纳税人名称", p.getEnterpriseName() != null ? p.getEnterpriseName() : "");
        row.put("纳税人识别号", p.getTaxIdNumber() != null ? p.getTaxIdNumber() : "");
        row.put("税款所属期", p.getTaxPeriod() != null ? p.getTaxPeriod() : "");
        row.put("税种", p.getTaxType() != null ? p.getTaxType() : "");
        row.put("实缴金额(万元)", p.getTaxAmount() != null ? p.getTaxAmount().toPlainString() : "");
        row.put("区县级金额(万元)", p.getDistrictAmount() != null ? p.getDistrictAmount().toPlainString() : "");
        row.put("纳税年度", p.getTaxYear() != null ? p.getTaxYear().toString() : "");
        row.put("纳税月份", p.getTaxMonth() != null ? p.getTaxMonth().toString() : "");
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
            File file = File.createTempFile("tax-import-error-", ".xlsx", dir);
            String[] headers = {"行号", "纳税人名称", "纳税人识别号", "税款所属期", "税种", "实缴金额(万元)", "区县级金额(万元)", "纳税年度", "纳税月份", "失败原因"};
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
}
