import { defineStore } from 'pinia'
import { DICT_SEED } from '@/config/dictData'

// 字典缓存：启动时由 P1 种子数据预热；后续可改为运行时拉取后端 /citms/dict/type/{type}
export const useDictStore = defineStore('dict', {
  state: () => ({
    loaded: false,
    cache: {}
  }),
  getters: {
    getOptions: (s) => (type) => s.cache[type] || []
  },
  actions: {
    init() {
      if (this.loaded) return
      this.cache = JSON.parse(JSON.stringify(DICT_SEED))
      this.loaded = true
    },
    // 同步获取某字典类型的选项列表
    options(type) {
      return this.cache[type] || []
    },
    // 将 value 翻译为 label（用于表格列渲染）
    label(type, value) {
      const list = this.cache[type] || []
      const hit = list.find((d) => String(d.value) === String(value))
      return hit ? hit.label : value
    }
  }
})
