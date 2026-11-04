/**
 * 金额格式化工具（R2 批次 3 · P2-5 / 3-E）
 *
 * 口径依据：
 *   - PRD V1.2 §6.1.4：金额最多保留 2 位小数
 *   - PRD V1.2 §10.1.15：金额一律以「万元」存储；单条 ≤1亿元 用万元展示、>1亿元 用亿元展示
 *   - PRD V1.2 §2.2.9 / G-01：与本工具无关
 *
 * 🔴 全局唯一入口：页面**禁止**各自实现一份千分位/小数位逻辑（R4 §3-E 硬要求）。
 *    新增金额展示一律从本文件引入。
 *
 * ⚠️ 3-F（P1-6 动态单位切换）属批次 4：formatAmount 已按 PRD 10.1.15 实现并有单测，
 *    但**页面在本批次不接入**（等 D-07 裁决后再统一替换），避免二次返工。
 */

/** 安全取数：null / undefined / NaN / 非数字串 → 0 */
function toNum(n) {
  const v = typeof n === 'number' ? n : parseFloat(n)
  return Number.isFinite(v) ? v : 0
}

/**
 * 千分位 + 定点小数（通用数字格式化）
 *   formatMoney(299.709989)      → '299.71'
 *   formatMoney(1234.5)           → '1,234.50'
 *   formatMoney(1234.5, {thousand:false}) → '1234.50'
 *   formatMoney(null)             → '0.00'
 */
export function formatMoney(n, { digits = 2, thousand = true } = {}) {
  const v = toNum(n)
  let fixed = v.toFixed(digits)
  // 负数四舍五入到 0 时不保留负号（-0.00 → 0.00）
  if (fixed.startsWith('-') && /^-?0(\.0*)?$/.test(fixed)) fixed = fixed.slice(1)
  if (!thousand) return fixed
  const neg = fixed.startsWith('-')
  const body = neg ? fixed.slice(1) : fixed
  const dot = body.indexOf('.')
  const int = dot === -1 ? body : body.slice(0, dot)
  const dec = dot === -1 ? '' : body.slice(dot)
  const grouped = int.replace(/\B(?=(\d{3})+(?!\d))/g, ',')
  return (neg ? '-' : '') + grouped + dec
}

/**
 * 万元金额格式化（入参数值本身即以「万元」为单位）
 *   formatWan(299.709989)                 → '299.71'
 *   formatWan(1234.5, { withUnit: true }) → '1,234.50万'
 */
export function formatWan(n, opts = {}) {
  const s = formatMoney(n, opts)
  return opts.withUnit ? s + '万' : s
}

/** 亿元阈值：1 亿元 = 10000 万元（PRD 10.1.15） */
export const YI_THRESHOLD_WAN = 10000

/**
 * 动态单位统一入口（单位切换逻辑集中于此，页面不得自行判断阈值）
 *   formatAmount(299.709989) → { value: '299.71',   unit: '万元' }
 *   formatAmount(10000)      → { value: '10,000.00',unit: '万元' }   ← 临界值：等于 1 亿仍用万元
 *   formatAmount(10000.01)   → { value: '1.00',     unit: '亿元' }
 *
 * ⚠️ 本批次仅提供函数 + 单测，页面不接入（3-F 待批次 4 裁决）。
 */
export function formatAmount(n, opts = {}) {
  const v = toNum(n)
  const digits = opts.digits ?? 2
  const thousand = opts.thousand ?? true
  if (v > YI_THRESHOLD_WAN) {
    return {
      value: formatMoney(v / YI_THRESHOLD_WAN, { digits, thousand }),
      unit: '亿元'
    }
  }
  return {
    value: formatMoney(v, { digits, thousand }),
    unit: '万元'
  }
}

/** formatAmount 的文本形态：'1.00亿元' */
export function formatAmountText(n, opts = {}) {
  const { value, unit } = formatAmount(n, opts)
  return value + unit
}
