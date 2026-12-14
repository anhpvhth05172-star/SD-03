import assert from 'node:assert/strict'
import {
  MAX_MONEY,
  MAX_SHIPPING_FEE,
  isLiteralDecimalText,
  sanitizeDecimalText,
  parseCurrencyPaste,
  formatCurrencyDisplay,
  computeCursorPosFromDigits
} from '../src/utils/currencyInput.js'

assert.equal(MAX_MONEY, 1_000_000_000)
assert.equal(MAX_SHIPPING_FEE, 100_000_000)

// 1. Không hiểu nhầm chuỗi phân cách nghìn là số thập phân
assert.equal(isLiteralDecimalText('100.000'), false)
assert.equal(isLiteralDecimalText('1.500.000'), false)
assert.equal(isLiteralDecimalText('500,000'), false)
assert.equal(isLiteralDecimalText('.'), false)
assert.equal(isLiteralDecimalText(500000), false)
assert.equal(isLiteralDecimalText('12.5'), true)
assert.equal(isLiteralDecimalText('500000.50'), true)
assert.equal(isLiteralDecimalText(12.5), true)

// 2. Làm sạch chuỗi ở chế độ rejectDecimal: không cho lọt chữ cái / nhiều dấu chấm
assert.equal(sanitizeDecimalText('12..3abc'), '12.3')
assert.equal(sanitizeDecimalText('12,56xyz'), '12.56')
assert.equal(sanitizeDecimalText('abc'), '')

// 3. Parse khi dán từ clipboard
assert.deepEqual(parseCurrencyPaste('500.000'), { isDecimal: false, value: 500000 })
assert.deepEqual(parseCurrencyPaste('1.500.000'), { isDecimal: false, value: 1500000 })
assert.deepEqual(parseCurrencyPaste('500.000 ₫'), { isDecimal: false, value: 500000 })
assert.deepEqual(parseCurrencyPaste('1,250,000 VNĐ'), { isDecimal: false, value: 1250000 })
assert.deepEqual(parseCurrencyPaste('500000.50', { rejectDecimal: false }), {
  isDecimal: false,
  value: 500000
})
assert.deepEqual(parseCurrencyPaste('500000.50', { rejectDecimal: true }), {
  isDecimal: true,
  value: '500000.50'
})
assert.deepEqual(parseCurrencyPaste('1.000.000,5', { rejectDecimal: false }), {
  isDecimal: false,
  value: 1000000
})

// 4. Hiển thị số 0 đúng khi allowZero = true (kể cả khi có placeholder tuỳ chỉnh)
assert.equal(formatCurrencyDisplay(0, { allowZero: true }), '0')
assert.equal(formatCurrencyDisplay(0, { allowZero: false }), '')
assert.equal(formatCurrencyDisplay('', { allowZero: true }), '')
assert.equal(formatCurrencyDisplay(null, { allowZero: true }), '')
assert.equal(formatCurrencyDisplay(1500000, { allowZero: true }), '1.500.000')
assert.equal(formatCurrencyDisplay(12.5, { rejectDecimal: true }), '12.5')

// 5. Ánh xạ vị trí con trỏ theo số chữ số
assert.equal(computeCursorPosFromDigits('1.500.000', 0), 0)
assert.equal(computeCursorPosFromDigits('1.500.000', 1), 1)
assert.equal(computeCursorPosFromDigits('1.500.000', 2), 3)
assert.equal(computeCursorPosFromDigits('1.500.000', 7), 9)

console.log('verify-currency-input: ALL PASS')
