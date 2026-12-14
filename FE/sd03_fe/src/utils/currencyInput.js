export const MAX_MONEY = 1_000_000_000
export const MAX_SHIPPING_FEE = 100_000_000

/**
 * Kiểm tra giá trị có phải số thập phân (hoặc text chứa dấu chấm/phẩy không phải phân cách nghìn) hay không.
 * Lưu ý: "100.000" / "1.500.000" / "500,000" là phân cách hàng nghìn -> trả false.
 */
export function isLiteralDecimalText(val) {
  if (val === null || val === undefined) return false
  if (typeof val === 'number') {
    return Number.isFinite(val) && !Number.isInteger(val)
  }
  const s = String(val).trim()
  if (!/\d/.test(s) || !/[.,]/.test(s)) return false
  return !/^\d{1,3}(\.\d{3})+$/.test(s) && !/^\d{1,3}(,\d{3})+$/.test(s)
}

/**
 * Làm sạch chuỗi đang gõ ở chế độ báo lỗi thập phân (chỉ giữ số và 1 dấu chấm duy nhất).
 */
export function sanitizeDecimalText(rawInput, maxDigits = 12) {
  const cleaned = String(rawInput ?? '')
    .trim()
    .replace(/,/g, '.')
    .replace(/[^\d.]/g, '')
  const dotIdx = cleaned.indexOf('.')
  if (dotIdx === -1) {
    return cleaned.slice(0, maxDigits)
  }
  const intPart = cleaned.slice(0, dotIdx).slice(0, maxDigits)
  const fracPart = cleaned.slice(dotIdx + 1).replace(/\./g, '').slice(0, 4)
  return `${intPart}.${fracPart}`
}

/**
 * Parse chuỗi khi dán (Ctrl+V) hoặc đồng bộ từ clipboard:
 * hỗ trợ "500.000", "1.500.000", "500,000", "500.000 ₫", "500000.50", v.v.
 */
export function parseCurrencyPaste(rawText, { maxDigits = 12, rejectDecimal = false } = {}) {
  const s0 = String(rawText ?? '').trim()
  if (!s0) return { isDecimal: false, value: '' }

  const cleaned = s0.replace(/[₫đĐ\s\u00A0]|VNĐ|VND/gi, '')
  if (!cleaned) return { isDecimal: false, value: '' }

  // Phân cách hàng nghìn chuẩn (500.000, 1.500.000, 500,000)
  if (/^\d{1,3}(\.\d{3})+$/.test(cleaned) || /^\d{1,3}(,\d{3})+$/.test(cleaned)) {
    const digits = cleaned.replace(/[.,]/g, '').slice(0, maxDigits)
    return { isDecimal: false, value: digits ? parseInt(digits, 10) : '' }
  }

  // Số có phần thập phân theo chuẩn VN (1.000.000,50) hoặc US (1,000,000.50) -> lấy phần nguyên ở chế độ nguyên
  const groupedVnDec = /^(\d{1,3}(?:\.\d{3})+),(\d+)$/.exec(cleaned)
  if (groupedVnDec) {
    const intDigits = groupedVnDec[1].replace(/\./g, '').slice(0, maxDigits)
    if (rejectDecimal) {
      return {
        isDecimal: true,
        value: sanitizeDecimalText(`${intDigits}.${groupedVnDec[2]}`, maxDigits)
      }
    }
    return { isDecimal: false, value: intDigits ? parseInt(intDigits, 10) : '' }
  }

  const groupedUsDec = /^(\d{1,3}(?:,\d{3})+)\.(\d+)$/.exec(cleaned)
  if (groupedUsDec) {
    const intDigits = groupedUsDec[1].replace(/,/g, '').slice(0, maxDigits)
    if (rejectDecimal) {
      return {
        isDecimal: true,
        value: sanitizeDecimalText(`${intDigits}.${groupedUsDec[2]}`, maxDigits)
      }
    }
    return { isDecimal: false, value: intDigits ? parseInt(intDigits, 10) : '' }
  }

  if (rejectDecimal && isLiteralDecimalText(cleaned)) {
    const dec = sanitizeDecimalText(cleaned, maxDigits)
    return dec ? { isDecimal: true, value: dec } : { isDecimal: false, value: '' }
  }

  // Số thập phân thuần (vd: 500000.50 hoặc 500000,50) ở chế độ số nguyên -> bỏ phần sau dấu thập phân, không nhân 100x
  const plainDec = /^(\d+)[.,]\d+$/.exec(cleaned)
  if (plainDec) {
    const intDigits = plainDec[1].slice(0, maxDigits)
    return { isDecimal: false, value: intDigits ? parseInt(intDigits, 10) : '' }
  }

  const digits = cleaned.replace(/[^\d]/g, '').slice(0, maxDigits)
  return { isDecimal: false, value: digits ? parseInt(digits, 10) : '' }
}

/**
 * Định dạng giá trị hiển thị bên trong ô nhập tiền tệ.
 */
export function formatCurrencyDisplay(val, { allowZero = true, rejectDecimal = false } = {}) {
  if (val === null || val === undefined || val === '') return ''
  if (rejectDecimal && isLiteralDecimalText(val)) {
    return sanitizeDecimalText(val)
  }
  const num =
    typeof val === 'number'
      ? Math.trunc(val)
      : (() => {
          const digits = String(val).replace(/[^\d]/g, '')
          return digits ? parseInt(digits, 10) : NaN
        })()
  if (!Number.isFinite(num)) return ''
  if (num === 0) {
    return allowZero ? '0' : ''
  }
  return new Intl.NumberFormat('vi-VN').format(num)
}

/**
 * Tính lại vị trí con trỏ tương ứng với số chữ số đứng trước con trỏ.
 */
export function computeCursorPosFromDigits(formatted, targetCursorDigits) {
  if (!formatted || targetCursorDigits <= 0) return 0
  let count = 0
  for (let i = 0; i < formatted.length; i++) {
    if (/\d/.test(formatted[i])) {
      count++
    }
    if (count >= targetCursorDigits) {
      return i + 1
    }
  }
  return formatted.length
}
