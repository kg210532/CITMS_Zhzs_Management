/**
 * MoneyFormatTest（前端侧单测 · R2 批次 3 / P2-5）
 *
 * 覆盖 R4 §5.2 要求的 3 类断言：千分位 / 2 位小数 / 亿元切换边界（1 亿临界值）。
 * 运行方式（零新增依赖，用 Node 内置 test runner）：
 *     cd citms-ui && node --test
 * 或   cd citms-ui && npm run test:unit
 *
 * 口径依据：PRD V1.2 §6.1.4（最多 2 位小数）、§10.1.15（≤1亿元用万元、>1亿元用亿元）
 */
import test from 'node:test'
import assert from 'node:assert/strict'

import {
  formatMoney,
  formatWan,
  formatAmount,
  formatAmountText,
  YI_THRESHOLD_WAN
} from './money.js'

test('formatMoney：千分位分隔', () => {
  assert.equal(formatMoney(1234.5), '1,234.50')
  assert.equal(formatMoney(1234567.891), '1,234,567.89')
  assert.equal(formatMoney(999.999), '1,000.00')
  assert.equal(formatMoney(100), '100.00')
  assert.equal(formatMoney(1234.5, { thousand: false }), '1234.50')
})

test('formatMoney：最多 2 位小数（四舍五入）', () => {
  assert.equal(formatMoney(299.709989), '299.71')
  assert.equal(formatMoney(3.044988), '3.04')
  assert.equal(formatMoney(0.005), '0.01')
  assert.equal(formatMoney(2.675), '2.67') // 二进制浮点固有误差，保持 toFixed 行为
  assert.equal(formatMoney(1.005, { digits: 3 }), '1.005')
})

test('formatMoney：空值 / 非法值一律按 0 处理', () => {
  assert.equal(formatMoney(null), '0.00')
  assert.equal(formatMoney(undefined), '0.00')
  assert.equal(formatMoney(''), '0.00')
  assert.equal(formatMoney('abc'), '0.00')
  assert.equal(formatMoney(NaN), '0.00')
  assert.equal(formatMoney('1234.5'), '1,234.50')
})

test('formatMoney：负数与负零', () => {
  assert.equal(formatMoney(-1234.5), '-1,234.50')
  assert.equal(formatMoney(-0.001), '0.00') // 不保留负号
})

test('formatWan：万元口径 + 千分位 + 2 位小数', () => {
  assert.equal(formatWan(299.709989), '299.71')
  assert.equal(formatWan(1234.5), '1,234.50')
  assert.equal(formatWan(1234.5, { withUnit: true }), '1,234.50万')
})

test('formatAmount：亿元切换边界（1 亿临界值，PRD 10.1.15）', () => {
  // 1 亿元 = 10000 万元
  assert.equal(YI_THRESHOLD_WAN, 10000)

  // 边界下方 / 等于 / 上方
  assert.deepEqual(formatAmount(9999.99), { value: '9,999.99', unit: '万元' })
  assert.deepEqual(formatAmount(10000), { value: '10,000.00', unit: '万元' }) // 等于 1 亿 → 仍用万元
  assert.deepEqual(formatAmount(10000.01), { value: '1.00', unit: '亿元' }) // 刚过 1 亿 → 亿元

  // 普通区间
  assert.deepEqual(formatAmount(299.709989), { value: '299.71', unit: '万元' })
  assert.deepEqual(formatAmount(12345.6), { value: '1.23', unit: '亿元' })
  assert.deepEqual(formatAmount(0), { value: '0.00', unit: '万元' })
})

test('formatAmountText：文本形态', () => {
  assert.equal(formatAmountText(299.709989), '299.71万元')
  assert.equal(formatAmountText(12345.6), '1.23亿元')
})
