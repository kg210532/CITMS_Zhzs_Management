package com.ruoyi.citms.domain;

import com.ruoyi.common.core.domain.BaseEntity;

/**
 * 审核变更明细（CITMS）
 *
 * <p>对应表 citms_audit_change_detail。记录单次审核中每个字段的变更前后值，
 * 供前端 ChangeCompare 对比展示；审核通过后 is_effective=1。表名与列名均为
 * citms_ 前缀（见《技术实现方案 V1.0》§0.4.1）。</p>
 *
 * @author CITMS
 */
public class AuditChangeDetail extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 内部主键 */
    private Long id;

    /** 关联审核记录 audit_id */
    private String auditId;

    /** 字段名（实体属性名） */
    private String fieldName;

    /** 字段中文标签 */
    private String fieldLabel;

    /** 旧值 */
    private String oldValue;

    /** 新值 */
    private String newValue;

    /** 旧值展示（字典翻译后，无字典则与 old_value 相同） */
    private String oldDisplay;

    /** 新值展示 */
    private String newDisplay;

    /** 是否已生效 0否1是 */
    private Integer isEffective;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getAuditId() { return auditId; }
    public void setAuditId(String auditId) { this.auditId = auditId; }
    public String getFieldName() { return fieldName; }
    public void setFieldName(String fieldName) { this.fieldName = fieldName; }
    public String getFieldLabel() { return fieldLabel; }
    public void setFieldLabel(String fieldLabel) { this.fieldLabel = fieldLabel; }
    public String getOldValue() { return oldValue; }
    public void setOldValue(String oldValue) { this.oldValue = oldValue; }
    public String getNewValue() { return newValue; }
    public void setNewValue(String newValue) { this.newValue = newValue; }
    public String getOldDisplay() { return oldDisplay; }
    public void setOldDisplay(String oldDisplay) { this.oldDisplay = oldDisplay; }
    public String getNewDisplay() { return newDisplay; }
    public void setNewDisplay(String newDisplay) { this.newDisplay = newDisplay; }
    public Integer getIsEffective() { return isEffective; }
    public void setIsEffective(Integer isEffective) { this.isEffective = isEffective; }
}
