<template>
  <div class="change-compare">
    <el-table v-if="rows.length" :data="rows" border size="small" style="width: 100%">
      <el-table-column prop="label" label="变更字段" width="180" />
      <el-table-column label="变更前">
        <template #default="{ row }">
          <dict-tag v-if="row.dictType" :type="row.dictType" :value="row.oldValue" />
          <span v-else class="value-old">{{ row.oldText }}</span>
        </template>
      </el-table-column>
      <el-table-column label="变更后">
        <template #default="{ row }">
          <dict-tag v-if="row.dictType" :type="row.dictType" :value="row.newValue" />
          <span v-else class="value-new">{{ row.newText }}</span>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="110" align="center">
        <template #default="{ row }">
          <el-tag :type="row.isEffective === 1 ? 'success' : 'warning'" size="small" effect="light">
            {{ row.isEffective === 1 ? '已生效' : '待生效' }}
          </el-tag>
        </template>
      </el-table-column>
    </el-table>
    <el-empty v-else description="本次申请没有字段级变更明细" :image-size="70" />
  </div>
</template>

<script setup>
import { computed } from 'vue'

/**
 * 审核变更前后对比组件（CITMS P4，方案 6.4 第 5 项）
 *
 * props:
 *   changes   - 后端 citms_audit_change_detail 行：[{ fieldName, fieldLabel, oldValue, newValue, isEffective }]
 *   fieldMeta - 字段名 -> 字段元信息 { label, dictType, type }，来自 /citms/audit/fields；
 *               用于判断该字段是否为字典字段（用 dict-tag 翻译）或是否字段（0/1 转 是/否）
 */
const props = defineProps({
  changes: { type: Array, default: () => [] },
  fieldMeta: { type: Object, default: () => ({}) }
})

const rows = computed(() => {
  return (props.changes || []).map((c) => {
    const meta = props.fieldMeta[c.fieldName] || {}
    return {
      fieldName: c.fieldName,
      label: c.fieldLabel || meta.label || c.fieldName,
      dictType: meta.dictType || '',
      oldValue: c.oldValue,
      newValue: c.newValue,
      oldText: formatText(c, 'old', meta),
      newText: formatText(c, 'new', meta),
      isEffective: c.isEffective
    }
  })
})

function formatText(change, side, meta) {
  const raw = side === 'old' ? change.oldValue : change.newValue
  if (raw === null || raw === undefined || raw === '') return '（空）'
  if (meta.type === 'BOOLEAN') return raw === '1' ? '是' : '否'
  return String(raw)
}
</script>

<style scoped>
.change-compare :deep(.el-table__cell) { vertical-align: top; }
.value-old { color: #909399; }
.value-new { color: #e6a23c; font-weight: 600; }
</style>
