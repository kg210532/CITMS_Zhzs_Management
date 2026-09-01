// =====================================================================
// CITMS 业务字典种子数据（源自 P1 p1_02_dict.sql，19 类 / 86 条）
// 后端 RuoYi 4.8.3 非分离版无 dict/type/{type} JSON 接口，故前端直接内置，
// 由 useDict 钩子读取。后续若新增 /citms/dict/type/{type} 后端接口，
// 可改为运行时拉取（store/dict.js 已预留 fetch 方法）。
// 结构：{ [dictType]: [{ label, value, isDefault }] }
// =====================================================================

export const DICT_SEED = {
  citms_industry: [
    { label: '制造业', value: 'MANUFACTURING', isDefault: 'Y' },
    { label: '信息技术', value: 'INFORMATION_TECH', isDefault: 'N' },
    { label: '生物医药', value: 'BIOMEDICINE', isDefault: 'N' },
    { label: '新能源', value: 'NEW_ENERGY', isDefault: 'N' },
    { label: '现代服务业', value: 'MODERN_SERVICE', isDefault: 'N' },
    { label: '房地产业', value: 'REAL_ESTATE', isDefault: 'N' },
    { label: '其他', value: 'OTHER', isDefault: 'N' }
  ],
  citms_area: [
    { label: '高新区', value: 'HITECH', isDefault: 'Y' },
    { label: '凤山区', value: 'FENGSHAN', isDefault: 'N' },
    { label: '泰山区', value: 'TAISHAN', isDefault: 'N' },
    { label: '南部山区', value: 'SOUTH_MOUNTAIN', isDefault: 'N' }
  ],
  citms_input_unit: [
    { label: '住建局', value: 'ZJ', isDefault: 'Y' },
    { label: '社工部', value: 'SG', isDefault: 'N' },
    { label: '发改部', value: 'FG', isDefault: 'N' },
    { label: '大桥街道', value: 'DQ', isDefault: 'N' },
    { label: '城投公司', value: 'CT', isDefault: 'N' }
  ],
  citms_inv_status: [
    { label: '在谈', value: 'IN_TALK', isDefault: 'Y' },
    { label: '签约', value: 'SIGNED', isDefault: 'N' },
    { label: '开工', value: 'STARTED', isDefault: 'N' },
    { label: '投产', value: 'PRODUCING', isDefault: 'N' },
    { label: '完结', value: 'COMPLETED', isDefault: 'N' },
    { label: '搁置', value: 'SHELVED', isDefault: 'N' },
    { label: '暂停', value: 'PAUSED', isDefault: 'N' }
  ],
  citms_con_status: [
    { label: '在建', value: 'IN_PROGRESS', isDefault: 'Y' },
    { label: '完工', value: 'COMPLETED', isDefault: 'N' },
    { label: '暂停', value: 'PAUSED', isDefault: 'N' },
    { label: '搁置', value: 'SHELVED', isDefault: 'N' }
  ],
  citms_land_transfer_status: [
    { label: '挂牌', value: 'LISTING', isDefault: 'Y' },
    { label: '成交', value: 'DEAL', isDefault: 'N' },
    { label: '签约', value: 'SIGNED', isDefault: 'N' },
    { label: '付款', value: 'PAYMENT', isDefault: 'N' },
    { label: '完结', value: 'COMPLETED', isDefault: 'N' },
    { label: '流拍', value: 'FAILED', isDefault: 'N' }
  ],
  citms_payment_status: [
    { label: '未付款', value: 'UNPAID', isDefault: 'Y' },
    { label: '部分付款', value: 'PARTIAL', isDefault: 'N' },
    { label: '已付清', value: 'PAID', isDefault: 'N' }
  ],
  citms_land_nature: [
    { label: '公共设施用地', value: 'PUBLIC', isDefault: 'Y' },
    { label: '商业用地', value: 'COMMERCIAL', isDefault: 'N' },
    { label: '工业用地', value: 'INDUSTRIAL', isDefault: 'N' },
    { label: '住宅用地', value: 'RESIDENTIAL', isDefault: 'N' },
    { label: '其他用地', value: 'OTHER', isDefault: 'N' }
  ],
  citms_supply_method: [
    { label: '招标', value: 'TENDER', isDefault: 'Y' },
    { label: '拍卖', value: 'AUCTION', isDefault: 'N' },
    { label: '挂牌', value: 'LISTING', isDefault: 'N' },
    { label: '协议出让', value: 'AGREEMENT', isDefault: 'N' }
  ],
  citms_tax_type: [
    { label: '增值税', value: 'VAT', isDefault: 'Y' },
    { label: '企业所得税', value: 'CORP_INCOME', isDefault: 'N' },
    { label: '个人所得税', value: 'INDIVIDUAL_INCOME', isDefault: 'N' },
    { label: '城市维护建设税', value: 'URBAN_CONSTRUCTION', isDefault: 'N' },
    { label: '房产税', value: 'HOUSE_PROPERTY', isDefault: 'N' },
    { label: '城镇土地使用税', value: 'LAND_USE', isDefault: 'N' },
    { label: '印花税', value: 'STAMP_DUTY', isDefault: 'N' },
    { label: '其他', value: 'OTHER', isDefault: 'N' }
  ],
  citms_audit_status: [
    { label: '草稿', value: 'DRAFT', isDefault: 'Y' },
    { label: '待审核', value: 'PENDING', isDefault: 'N' },
    { label: '已通过', value: 'APPROVED', isDefault: 'N' },
    { label: '已驳回', value: 'REJECTED', isDefault: 'N' }
  ],
  citms_business_type: [
    { label: '招商项目', value: 'INVESTMENT', isDefault: 'Y' },
    { label: '建设项目', value: 'CONSTRUCTION', isDefault: 'N' },
    { label: '土地出让', value: 'LAND', isDefault: 'N' },
    { label: '税务数据', value: 'TAX', isDefault: 'N' },
    { label: '公告', value: 'NOTICE', isDefault: 'N' },
    { label: '用户', value: 'USER', isDefault: 'N' }
  ],
  citms_apply_type: [
    { label: '新增', value: 'ADD', isDefault: 'Y' },
    { label: '修改', value: 'UPDATE', isDefault: 'N' }
  ],
  citms_audit_result: [
    { label: '通过', value: 'PASS', isDefault: 'Y' },
    { label: '驳回', value: 'REJECT', isDefault: 'N' }
  ],
  citms_notice_type: [
    { label: '通知公告', value: 'NOTICE', isDefault: 'Y' },
    { label: '政策文件', value: 'POLICY', isDefault: 'N' },
    { label: '公示信息', value: 'PUBLICITY', isDefault: 'N' },
    { label: '其他', value: 'OTHER', isDefault: 'N' }
  ],
  citms_notice_status: [
    { label: '草稿', value: 'DRAFT', isDefault: 'Y' },
    { label: '已发布', value: 'PUBLISHED', isDefault: 'N' },
    { label: '已撤回', value: 'WITHDRAWN', isDefault: 'N' }
  ],
  citms_enterprise_type: [
    { label: '国有企业', value: 'STATE_OWNED', isDefault: 'Y' },
    { label: '民营企业', value: 'PRIVATE', isDefault: 'N' },
    { label: '外资企业', value: 'FOREIGN', isDefault: 'N' },
    { label: '合资企业', value: 'JOINT', isDefault: 'N' },
    { label: '其他', value: 'OTHER', isDefault: 'N' }
  ],
  citms_restore_status: [
    { label: '可恢复', value: 'RESTORABLE', isDefault: 'Y' },
    { label: '已恢复', value: 'RESTORED', isDefault: 'N' },
    { label: '已清空', value: 'CLEARED', isDefault: 'N' }
  ],
  citms_msg_type: [
    { label: '系统消息', value: 'SYSTEM', isDefault: 'Y' },
    { label: '审核提醒', value: 'AUDIT', isDefault: 'N' },
    { label: '超时提醒', value: 'REMIND', isDefault: 'N' },
    { label: '其他', value: 'OTHER', isDefault: 'N' }
  ]
}

export default DICT_SEED
