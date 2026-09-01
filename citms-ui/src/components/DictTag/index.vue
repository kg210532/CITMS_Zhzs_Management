<template>
  <span v-if="option" class="dict-tag" :class="`dict-tag--${tagType}`">{{ option.label }}</span>
  <span v-else class="dict-tag dict-tag--info">{{ value }}</span>
</template>

<script setup>
import { computed } from 'vue'
import { useDictStore } from '@/store/dict'

const props = defineProps({
  // 字典类型（对应 P1 字典 dict_type，如 citms_inv_status）
  type: { type: String, required: true },
  // 字典值（枚举编码，如 IN_TALK）
  value: { type: [String, Number], default: '' },
  // 可选：value -> el-tag type 的映射
  tagMap: { type: Object, default: () => ({}) }
})

const dictStore = useDictStore()
const option = computed(() =>
  dictStore.options(props.type).find((d) => String(d.value) === String(props.value))
)
const tagType = computed(() => props.tagMap[props.value] || 'primary')
</script>

<style scoped>
.dict-tag {
  display: inline-block;
  padding: 1px 9px;
  border-radius: 10px;
  font-size: 12px;
  line-height: 18px;
  white-space: nowrap;
}
.dict-tag--primary {
  background: #eff4ff;
  color: #2563eb;
}
.dict-tag--success {
  background: #ecfdf5;
  color: #059669;
}
.dict-tag--warning {
  background: #fffbeb;
  color: #d97706;
}
.dict-tag--danger {
  background: #fef2f2;
  color: #dc2626;
}
.dict-tag--info {
  background: #f1f5f9;
  color: #64748b;
}
</style>
