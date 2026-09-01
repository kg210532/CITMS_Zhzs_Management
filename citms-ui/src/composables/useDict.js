import { computed } from 'vue'
import { useDictStore } from '@/store/dict'

// 字典钩子：传入一个或多个 dictType，返回对应的响应式选项列表
// 用法：const { citms_inv_status } = useDict('citms_inv_status')
export function useDict(...types) {
  const dictStore = useDictStore()
  dictStore.init()
  const result = {}
  types.forEach((t) => {
    result[t] = computed(() => dictStore.options(t))
  })
  return result
}
