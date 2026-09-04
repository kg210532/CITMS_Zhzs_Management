package com.ruoyi.citms.domain;

/**
 * 审核可比对字段元信息（CITMS）
 *
 * <p>描述某个业务类型下允许参与「前后对比 + 审核通过写回」的字段。
 * P4 阶段由 AuditFieldRegistry 硬编码维护（避免 AI 猜字段名，且当前尚无配置表数据）；
 * P10 引入 citms_audit_key_field 配置表后，改为读库并保留本类作为结构定义。</p>
 *
 * <ul>
 *   <li>name：实体属性名（反射读写用，必须与实体 getter/setter 一致）</li>
 *   <li>label：字段中文标签（前端展示与 change_detail.field_label 落库）</li>
 *   <li>dictType：字典类型，可为空；非空时前端用 dict-tag 翻译展示</li>
 *   <li>type：STRING / DECIMAL / INTEGER / BOOLEAN（写回时的类型转换依据）</li>
 * </ul>
 *
 * @author CITMS
 */
public class AuditFieldMeta
{
    private String name;
    private String label;
    private String dictType;
    private String type;

    public AuditFieldMeta()
    {
    }

    public AuditFieldMeta(String name, String label, String dictType, String type)
    {
        this.name = name;
        this.label = label;
        this.dictType = dictType;
        this.type = type;
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }
    public String getDictType() { return dictType; }
    public void setDictType(String dictType) { this.dictType = dictType; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
}
