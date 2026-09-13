package com.ruoyi.citms.service.impl;

import java.beans.PropertyDescriptor;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import com.ruoyi.citms.domain.AuditFieldMeta;
import com.ruoyi.citms.domain.ConstructionProject;
import com.ruoyi.citms.domain.InvestProject;
import com.ruoyi.citms.domain.LandTransfer;
import com.ruoyi.citms.domain.Notice;
import com.ruoyi.citms.domain.TaxData;
import com.ruoyi.citms.mapper.ConstructionProjectMapper;
import com.ruoyi.citms.mapper.InvestProjectMapper;
import com.ruoyi.citms.mapper.LandTransferMapper;
import com.ruoyi.citms.mapper.NoticeMapper;
import com.ruoyi.citms.mapper.TaxDataMapper;
import com.ruoyi.citms.service.IConstructionProjectService;
import com.ruoyi.citms.service.IInvestProjectService;
import com.ruoyi.citms.service.ILandTransferService;
import com.ruoyi.citms.service.INoticeService;
import com.ruoyi.citms.service.ITaxDataService;
import com.ruoyi.common.core.domain.BaseEntity;
import com.ruoyi.common.exception.ServiceException;

/**
 * 审核字段注册表（CITMS，P4 审核引擎核心）
 *
 * <p>解决「审核通过后把变更写回哪张业务主表、写哪些字段、怎么读写」的问题。
 * 5 个业务模块表结构异构（招商/建设/土地/税务/公告），若各自写一套 diff + 写回逻辑
 * 会产生 5 份重复代码且易漂移；本类按 businessType 集中登记字段元信息，
 * 用反射（JDK java.beans.PropertyDescriptor）统一读写，业务实体零侵入。</p>
 *
 * <p><b>阶段说明</b>：P4 硬编码维护；P10 引入 citms_audit_key_field 配置表后改为读库，
 * 届时只需替换 getFields() 的实现，上层 diff/写回逻辑不动。</p>
 *
 * <p><b>约束</b>：字段名必须与实体属性名（getter/setter）完全一致，否则反射取不到值，
 * 该字段会被静默跳过（readValue 返回空串）。新增字段时务必核对实体。</p>
 *
 * @author CITMS
 */
@Component
public class AuditFieldRegistry
{
    @Autowired
    private InvestProjectMapper investProjectMapper;

    @Autowired
    private ConstructionProjectMapper constructionProjectMapper;

    @Autowired
    private LandTransferMapper landTransferMapper;

    @Autowired
    private TaxDataMapper taxDataMapper;

    @Autowired
    private NoticeMapper noticeMapper;

    @Autowired
    private IInvestProjectService investProjectService;

    @Autowired
    private IConstructionProjectService constructionProjectService;

    @Autowired
    private ILandTransferService landTransferService;

    @Autowired
    private ITaxDataService taxDataService;

    @Autowired
    private INoticeService noticeService;

    /** 业务类型：招商项目 */
    public static final String TYPE_INVESTMENT = "INVESTMENT";
    /** 业务类型：建设项目 */
    public static final String TYPE_CONSTRUCTION = "CONSTRUCTION";
    /** 业务类型：土地出让 */
    public static final String TYPE_LAND = "LAND";
    /** 业务类型：税务数据 */
    public static final String TYPE_TAX = "TAX";
    /** 业务类型：公告 */
    public static final String TYPE_NOTICE = "NOTICE";

    /** 字段类型：字符串 */
    public static final String T_STRING = "STRING";
    /** 字段类型：金额/面积（BigDecimal） */
    public static final String T_DECIMAL = "DECIMAL";
    /** 字段类型：整数（Integer） */
    public static final String T_INTEGER = "INTEGER";
    /** 字段类型：是否（Integer 0/1，前端以 是/否 展示） */
    public static final String T_BOOLEAN = "BOOLEAN";

    /** businessType -> 该类型可参与审核比对的字段清单（顺序即前端展示顺序） */
    private static final Map<String, List<AuditFieldMeta>> FIELDS = new LinkedHashMap<String, List<AuditFieldMeta>>();

    static
    {
        FIELDS.put(TYPE_INVESTMENT, Arrays.asList(
                new AuditFieldMeta("projectName", "项目名称", null, T_STRING),
                new AuditFieldMeta("companyName", "公司名称", null, T_STRING),
                new AuditFieldMeta("investorName", "投资方名称", null, T_STRING),
                new AuditFieldMeta("industryType", "行业类别", "citms_industry", T_STRING),
                new AuditFieldMeta("investmentAmount", "投资金额(万元)", null, T_DECIMAL),
                new AuditFieldMeta("area", "所在区域", "citms_area", T_STRING),
                new AuditFieldMeta("contactPerson", "联系人", null, T_STRING),
                new AuditFieldMeta("contactPhone", "联系电话", null, T_STRING),
                new AuditFieldMeta("isCompleted", "是否完工", null, T_BOOLEAN),
                new AuditFieldMeta("projectStatus", "项目状态", "citms_inv_status", T_STRING)
        ));

        FIELDS.put(TYPE_CONSTRUCTION, Arrays.asList(
                new AuditFieldMeta("projectName", "项目名称", null, T_STRING),
                new AuditFieldMeta("constructionUnit", "建设单位", null, T_STRING),
                new AuditFieldMeta("totalInvestment", "项目总投资(万元)", null, T_DECIMAL),
                new AuditFieldMeta("paidAmount", "已付项目款(万元)", null, T_DECIMAL),
                new AuditFieldMeta("generalContractor", "总承包单位", null, T_STRING),
                new AuditFieldMeta("isCompleted", "是否完工", null, T_BOOLEAN),
                new AuditFieldMeta("projectStatus", "项目状态", "citms_con_status", T_STRING)
        ));

        FIELDS.put(TYPE_LAND, Arrays.asList(
                new AuditFieldMeta("plotName", "地块名称", null, T_STRING),
                new AuditFieldMeta("landNature", "地块性质", "citms_land_nature", T_STRING),
                new AuditFieldMeta("supplyMethod", "供地方式", "citms_supply_method", T_STRING),
                new AuditFieldMeta("landLocation", "土地位置", null, T_STRING),
                new AuditFieldMeta("landArea", "土地面积(亩)", null, T_DECIMAL),
                new AuditFieldMeta("transferee", "土地受让单位", null, T_STRING),
                new AuditFieldMeta("transactionPrice", "出让总金额(万元)", null, T_DECIMAL),
                new AuditFieldMeta("transferStatus", "出让状态", "citms_land_transfer_status", T_STRING),
                new AuditFieldMeta("paymentStatus", "付款状态", "citms_payment_status", T_STRING)
        ));

        FIELDS.put(TYPE_TAX, Arrays.asList(
                new AuditFieldMeta("enterpriseName", "纳税人名称", null, T_STRING),
                new AuditFieldMeta("taxIdNumber", "纳税人识别号", null, T_STRING),
                new AuditFieldMeta("taxPeriod", "税款所属期", null, T_STRING),
                new AuditFieldMeta("taxType", "税种", "citms_tax_type", T_STRING),
                new AuditFieldMeta("taxAmount", "实缴金额(万元)", null, T_DECIMAL),
                new AuditFieldMeta("districtAmount", "区县级金额(万元)", null, T_DECIMAL),
                new AuditFieldMeta("taxYear", "纳税年度", null, T_INTEGER),
                new AuditFieldMeta("taxMonth", "纳税月份", null, T_INTEGER)
        ));

        FIELDS.put(TYPE_NOTICE, Arrays.asList(
                new AuditFieldMeta("title", "公告标题", null, T_STRING),
                new AuditFieldMeta("noticeType", "公告类型", "citms_notice_type", T_STRING),
                new AuditFieldMeta("content", "公告详情", null, T_STRING),
                new AuditFieldMeta("remindMethod", "提醒方式", null, T_STRING),
                new AuditFieldMeta("status", "状态", "citms_notice_status", T_STRING)
        ));
    }

    /**
     * 取某业务类型下可参与审核比对的字段清单。
     *
     * @param businessType 业务类型（字典 citms_business_type）
     * @return 字段元信息；未登记的类型返回空列表（不会抛异常）
     */
    public List<AuditFieldMeta> getFields(String businessType)
    {
        List<AuditFieldMeta> list = FIELDS.get(businessType);
        return list == null ? Collections.<AuditFieldMeta>emptyList() : list;
    }

    /**
     * 按业务类型 + 主键加载业务主表实体。
     *
     * @return 实体对象；类型未登记或数据不存在时返回 null
     */
    public Object loadEntity(String businessType, Long id)
    {
        if (id == null)
        {
            return null;
        }
        if (TYPE_INVESTMENT.equals(businessType))
        {
            return investProjectMapper.selectInvestmentProjectById(id);
        }
        if (TYPE_CONSTRUCTION.equals(businessType))
        {
            return constructionProjectMapper.selectConstructionProjectById(id);
        }
        if (TYPE_LAND.equals(businessType))
        {
            return landTransferMapper.selectLandTransferById(id);
        }
        if (TYPE_TAX.equals(businessType))
        {
            return taxDataMapper.selectTaxDataById(id);
        }
        if (TYPE_NOTICE.equals(businessType))
        {
            return noticeMapper.selectNoticeById(id);
        }
        return null;
    }

    /**
     * 读取业务主表当前值（作为 diff 的「旧值」）。
     *
     * @return 字段名 -> 当前值字符串；实体不存在时返回空 Map
     */
    public Map<String, String> currentValues(String businessType, Long id)
    {
        Map<String, String> values = new HashMap<String, String>();
        Object entity = loadEntity(businessType, id);
        if (entity == null)
        {
            return values;
        }
        for (AuditFieldMeta meta : getFields(businessType))
        {
            values.put(meta.getName(), readValue(entity, meta));
        }
        return values;
    }

    /**
     * 审核通过后把新值写回业务主表（P4 核心：「通过前不变、通过后才写回」）。
     *
     * @param newValues 字段名 -> 新值字符串（来自 citms_audit_record.proposed_data）
     * @throws ServiceException 业务数据不存在时抛出，避免静默丢数据
     */
    public void applyChanges(String businessType, Long id, Map<String, String> newValues, String updateBy)
    {
        Object entity = loadEntity(businessType, id);
        if (entity == null)
        {
            throw new ServiceException("业务数据不存在，无法写回：" + businessType + "#" + id);
        }
        List<AuditFieldMeta> fields = getFields(businessType);
        if (fields.isEmpty() || newValues == null || newValues.isEmpty())
        {
            return;
        }
        for (AuditFieldMeta meta : fields)
        {
            if (newValues.containsKey(meta.getName()))
            {
                writeValue(entity, meta, newValues.get(meta.getName()));
            }
        }
        if (entity instanceof BaseEntity)
        {
            BaseEntity base = (BaseEntity) entity;
            base.setUpdateBy(updateBy);
            base.setUpdateTime(new Date());
        }
        updateEntity(businessType, entity);
    }

    /** 反射读取单个字段值并标准化为字符串 */
    private String readValue(Object entity, AuditFieldMeta meta)
    {
        try
        {
            Method readMethod = new PropertyDescriptor(meta.getName(), entity.getClass()).getReadMethod();
            Object value = readMethod.invoke(entity);
            return toStringValue(value, meta);
        }
        catch (Exception e)
        {
            // 字段名与实体不一致时静默返回空，避免整条审核流程因单字段失败
            return "";
        }
    }

    /** 反射写入单个字段值（按元信息做类型转换） */
    private void writeValue(Object entity, AuditFieldMeta meta, String raw)
    {
        try
        {
            Method writeMethod = new PropertyDescriptor(meta.getName(), entity.getClass()).getWriteMethod();
            writeMethod.invoke(entity, convertValue(raw, meta));
        }
        catch (Exception e)
        {
            // 跳过无法写入的字段（类型不匹配/字段名不一致），不中断整体写回
        }
    }

    /** 实体值 -> 存储用字符串 */
    private String toStringValue(Object value, AuditFieldMeta meta)
    {
        if (value == null)
        {
            return "";
        }
        if (T_BOOLEAN.equals(meta.getType()))
        {
            return (value instanceof Integer && ((Integer) value).intValue() == 1) ? "1" : "0";
        }
        return value.toString();
    }

    /** 提交的字符串 -> 实体字段实际类型 */
    private Object convertValue(String raw, AuditFieldMeta meta)
    {
        if (raw == null || raw.trim().length() == 0)
        {
            return null;
        }
        String val = raw.trim();
        if (T_DECIMAL.equals(meta.getType()))
        {
            return new BigDecimal(val);
        }
        if (T_INTEGER.equals(meta.getType()))
        {
            return Integer.valueOf(val);
        }
        if (T_BOOLEAN.equals(meta.getType()))
        {
            return ("1".equals(val) || "true".equalsIgnoreCase(val) || "是".equals(val)) ? Integer.valueOf(1) : Integer.valueOf(0);
        }
        return val;
    }

    /** 按业务类型调用对应 Service 的 update（走 Service 层以保留存量合并/审计等逻辑） */
    private void updateEntity(String businessType, Object entity)
    {
        if (TYPE_INVESTMENT.equals(businessType))
        {
            investProjectService.updateInvestmentProject((InvestProject) entity);
        }
        else if (TYPE_CONSTRUCTION.equals(businessType))
        {
            constructionProjectService.updateConstructionProject((ConstructionProject) entity);
        }
        else if (TYPE_LAND.equals(businessType))
        {
            landTransferService.updateLandTransfer((LandTransfer) entity);
        }
        else if (TYPE_TAX.equals(businessType))
        {
            taxDataService.updateTaxData((TaxData) entity);
        }
        else if (TYPE_NOTICE.equals(businessType))
        {
            noticeService.updateNotice((Notice) entity);
        }
    }
}
