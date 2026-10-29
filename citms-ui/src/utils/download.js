import { ElMessage } from 'element-plus'

/**
 * 保存后端返回的 blob；若后端以 JSON 返回业务错误（如导出超限），改为提示而不是下载坏文件。
 *
 * 背景（P11-2 / 评审 P1-3）：导出加了 2 万行上限，超限时后端抛 ServiceException，
 * 由全局异常处理器返回 `{code:500, msg:"..."}`。但请求的 responseType 是 blob，
 * axios 会把它包成 Blob（type=application/json），若直接 createObjectURL 下载，
 * 用户会得到一个装着 JSON 的 .xlsx —— 所以必须在这里识别并转成提示。
 *
 * @param {object} resp axios 响应对象（responseType: 'blob'）
 * @param {string} fallbackName 后端未给 Content-Disposition 时的默认文件名
 */
export function saveBlobOrNotify(resp, fallbackName) {
  const blob = resp && resp.data
  if (!blob) {
    ElMessage.error('导出失败：响应为空')
    return
  }
  // 业务异常：后端返回 JSON 而非 xlsx
  if (blob.type && blob.type.indexOf('application/json') !== -1) {
    return blob.text().then((text) => {
      let msg = '导出失败'
      try {
        msg = JSON.parse(text).msg || msg
      } catch (e) {
        // 非 JSON 体（如网关 HTML 错误页），用默认文案
      }
      ElMessage.error(msg)
    })
  }
  const cd = resp.headers && resp.headers['content-disposition']
  let filename = fallbackName
  if (cd) {
    const m = cd.match(/filename\*?=(?:UTF-8'')?([^;]+)/i)
    if (m) filename = decodeURIComponent(m[1].trim())
  }
  const url = window.URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = filename
  document.body.appendChild(a)
  a.click()
  document.body.removeChild(a)
  window.URL.revokeObjectURL(url)
  return undefined
}
