import request from '@/utils/request'

// 按字典类型取字典数据（后端 CitmsDictController：GET /citms/dict/type/{dictType}）
// 用于动态渲染审核字段表单中「字典类字段」的下拉选项，避免在前端抄一份死数据。
export function getDictByType(dictType) {
  return request({ url: '/citms/dict/type/' + dictType, method: 'get' })
}
