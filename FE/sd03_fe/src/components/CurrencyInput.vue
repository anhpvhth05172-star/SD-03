<script setup>
import { ref, computed, watch, nextTick } from 'vue'
import {
  MAX_MONEY,
  isLiteralDecimalText,
  sanitizeDecimalText,
  parseCurrencyPaste,
  formatCurrencyDisplay,
  computeCursorPosFromDigits
} from '@/utils/currencyInput'

const props = defineProps({
  modelValue: {
    type: [Number, String],
    default: ''
  },
  placeholder: {
    type: String,
    default: '0'
  },
  min: {
    type: Number,
    default: 0
  },
  max: {
    type: Number,
    default: MAX_MONEY
  },
  maxDigits: {
    type: Number,
    default: 12
  },
  clampOnInput: {
    type: Boolean,
    default: false
  },
  allowZero: {
    type: Boolean,
    default: true
  },
  emptyValue: {
    type: [Number, String, Object],
    default: ''
  },
  suffix: {
    type: String,
    default: '₫'
  },
  clearable: {
    type: Boolean,
    default: true
  },
  inputId: {
    type: String,
    default: ''
  },
  align: {
    type: String,
    default: 'right' // 'left' hoặc 'right'
  },
  disabled: {
    type: Boolean,
    default: false
  },
  hasError: {
    type: Boolean,
    default: false
  },
  customClass: {
    type: String,
    default: ''
  },
  rejectDecimal: {
    type: Boolean,
    default: false
  }
})

const emit = defineEmits(['update:modelValue', 'change', 'blur', 'focus'])

const inputRef = ref(null)
const isFocused = ref(false)
const isDecimalMode = ref(props.rejectDecimal && isLiteralDecimalText(props.modelValue))
let isComposing = false

const formatVal = (val) =>
  formatCurrencyDisplay(val, {
    allowZero: props.allowZero,
    rejectDecimal: props.rejectDecimal
  })

const displayValue = ref(formatVal(props.modelValue))

const wrapModifierClasses = computed(() => ({
  'is-disabled': props.disabled,
  'has-error': props.hasError,
  'has-clear': props.clearable && !props.disabled && Boolean(displayValue.value),
  'no-suffix': !props.suffix,
  'wide-suffix': Boolean(props.suffix) && props.suffix.length > 1
}))

// Đồng bộ khi modelValue thay đổi từ bên ngoài (cha truyền vào)
watch(
  () => props.modelValue,
  (newVal) => {
    if (props.rejectDecimal && isLiteralDecimalText(newVal)) {
      isDecimalMode.value = true
      const rawDec = sanitizeDecimalText(newVal, props.maxDigits)
      if (String(displayValue.value) === rawDec) {
        return
      }
      displayValue.value = rawDec
      if (inputRef.value && inputRef.value.value !== rawDec) {
        inputRef.value.value = rawDec
      }
      return
    }
    isDecimalMode.value = false
    if (isFocused.value && displayValue.value === '' && newVal === props.emptyValue) {
      return
    }
    const formatted = formatVal(newVal)
    if (isFocused.value && displayValue.value === formatted) {
      return
    }
    displayValue.value = formatted
    if (inputRef.value && inputRef.value.value !== formatted) {
      inputRef.value.value = formatted
    }
  }
)

const handleFocus = (e) => {
  isFocused.value = true
  if (inputRef.value && displayValue.value) {
    nextTick(() => {
      if (inputRef.value) {
        inputRef.value.select()
      }
    })
  }
  emit('focus', e)
}

const syncDomValueAndCursor = (formatted, cursorPos) => {
  if (inputRef.value && inputRef.value.value !== formatted) {
    inputRef.value.value = formatted
    if (typeof cursorPos === 'number') {
      inputRef.value.setSelectionRange(cursorPos, cursorPos)
    }
  }
}

const emitEmpty = () => {
  isDecimalMode.value = false
  displayValue.value = ''
  syncDomValueAndCursor('')
  emit('update:modelValue', props.emptyValue)
  emit('change', props.emptyValue)
}

const updateValue = (rawInput, targetCursorDigits) => {
  if (isDecimalMode.value) {
    const cleanDec = sanitizeDecimalText(rawInput, props.maxDigits)
    if (!cleanDec) {
      emitEmpty()
      return
    }
    if (!cleanDec.includes('.')) {
      isDecimalMode.value = false
    } else {
      displayValue.value = cleanDec
      if (inputRef.value && inputRef.value.value !== cleanDec) {
        const pos = Math.min(cleanDec.length, inputRef.value.selectionStart || cleanDec.length)
        inputRef.value.value = cleanDec
        inputRef.value.setSelectionRange(pos, pos)
      }
      emit('update:modelValue', cleanDec)
      emit('change', cleanDec)
      return
    }
  }

  let digits = String(rawInput || '').replace(/[^\d]/g, '')
  if (!digits) {
    emitEmpty()
    return
  }

  if (digits.length > props.maxDigits) {
    digits = digits.slice(0, props.maxDigits)
  }

  let num = parseInt(digits, 10)
  if (isNaN(num)) num = 0

  if (props.clampOnInput && props.max !== undefined && props.max !== null && num > props.max) {
    num = props.max
  }

  const formatted = new Intl.NumberFormat('vi-VN').format(num)
  displayValue.value = formatted

  // Chỉ gán lại DOM khi chuỗi thực sự thay đổi để tránh xung đột với bộ gõ tiếng Việt (IME)
  if (inputRef.value && inputRef.value.value !== formatted) {
    const newCursorPos = computeCursorPosFromDigits(formatted, targetCursorDigits)
    syncDomValueAndCursor(formatted, newCursorPos)
  }

  emit('update:modelValue', num)
  emit('change', num)
}

const handleClear = () => {
  emitEmpty()
  if (inputRef.value) {
    inputRef.value.focus()
  }
}

const handleCompositionStart = () => {
  isComposing = true
}

const handleCompositionEnd = (e) => {
  isComposing = false
  handleInput(e)
}

const ALLOWED_CONTROL_KEYS = new Set([
  'Tab',
  'Enter',
  'Escape',
  'Backspace',
  'Delete',
  'ArrowLeft',
  'ArrowRight',
  'ArrowUp',
  'ArrowDown',
  'Home',
  'End',
  'Process',
  'Unidentified',
  'Dead'
])

const handleKeyDown = (e) => {
  const el = inputRef.value
  if (!el) return

  if (e.ctrlKey || e.metaKey || e.altKey) {
    return
  }

  const start = el.selectionStart
  const end = el.selectionEnd

  // Phím Backspace khi con trỏ đứng ngay sau dấu chấm phân cách nghìn (ví dụ "100.|000")
  if (!isDecimalMode.value && e.key === 'Backspace' && start === end && start > 0) {
    if (el.value[start - 1] === '.') {
      e.preventDefault()
      const current = el.value
      const nextVal = current.slice(0, Math.max(0, start - 2)) + current.slice(start)
      const digitsBefore = nextVal.slice(0, Math.max(0, start - 2)).replace(/[^\d]/g, '').length
      updateValue(nextVal, digitsBefore)
      return
    }
  }

  // Phím Delete khi con trỏ đứng ngay trước dấu chấm phân cách nghìn (ví dụ "100|.000")
  if (!isDecimalMode.value && e.key === 'Delete' && start === end && start < el.value.length) {
    if (el.value[start] === '.') {
      e.preventDefault()
      const current = el.value
      const nextVal = current.slice(0, start) + current.slice(start + 2)
      const digitsBefore = nextVal.slice(0, start).replace(/[^\d]/g, '').length
      updateValue(nextVal, digitsBefore)
      return
    }
  }

  if (ALLOWED_CONTROL_KEYS.has(e.key)) {
    return
  }

  if (e.key && e.key.length === 1) {
    if (/^\d$/.test(e.key)) {
      return
    }
    if ((e.key === '.' || e.key === ',') && props.rejectDecimal && !isDecimalMode.value) {
      return
    }
    e.preventDefault()
  }
}

const handleInput = (e) => {
  if (isComposing) return
  const inputEl = e.target
  const rawInput = inputEl.value || ''
  const cursorPos = inputEl.selectionStart || 0
  const inputType = e?.inputType || ''
  const insertedData = typeof e?.data === 'string' ? e.data : ''

  if (inputType === 'insertFromPaste') {
    const parsed = parseCurrencyPaste(rawInput, {
      maxDigits: props.maxDigits,
      rejectDecimal: props.rejectDecimal
    })
    if (parsed.isDecimal) {
      isDecimalMode.value = true
      displayValue.value = parsed.value
      syncDomValueAndCursor(parsed.value, parsed.value.length)
      emit('update:modelValue', parsed.value)
      emit('change', parsed.value)
    } else {
      isDecimalMode.value = false
      const digits = parsed.value === '' ? '' : String(parsed.value)
      updateValue(digits, digits.length)
    }
    return
  }

  if (props.rejectDecimal) {
    if (isDecimalMode.value) {
      if (!/[.,]/.test(rawInput)) {
        isDecimalMode.value = false
      }
    } else if (inputType === 'insertText' && /[.,]/.test(insertedData)) {
      isDecimalMode.value = true
      const before = rawInput.slice(0, Math.max(0, cursorPos - insertedData.length)).replace(/[^\d]/g, '').slice(0, props.maxDigits)
      const after = rawInput.slice(cursorPos).replace(/[^\d]/g, '').slice(0, 4)
      const cleanDec = `${before}.${after}`
      displayValue.value = cleanDec
      syncDomValueAndCursor(cleanDec, before.length + 1)
      emit('update:modelValue', cleanDec)
      emit('change', cleanDec)
      return
    } else if (
      !inputType &&
      e?.type !== 'compositionend' &&
      rawInput.length > String(displayValue.value).length &&
      isLiteralDecimalText(rawInput)
    ) {
      isDecimalMode.value = true
    }
  } else {
    isDecimalMode.value = false
  }

  const digitsBeforeCursor = rawInput.slice(0, cursorPos).replace(/[^\d]/g, '').length
  updateValue(rawInput, digitsBeforeCursor)
}

const handleBlur = (e) => {
  isFocused.value = false
  if (isDecimalMode.value) {
    const rawDec = sanitizeDecimalText(displayValue.value, props.maxDigits)
    const hasTrailingDotOnly = /^\d+\.$/.test(rawDec)
    if (!hasTrailingDotOnly && rawDec !== '') {
      displayValue.value = rawDec
      syncDomValueAndCursor(rawDec)
      emit('update:modelValue', rawDec)
      emit('blur', e)
      return
    }
    isDecimalMode.value = false
  }

  const raw = String(displayValue.value).replace(/[^\d]/g, '').slice(0, props.maxDigits)
  if (!raw) {
    if (props.emptyValue === 0 && props.allowZero) {
      displayValue.value = '0'
      syncDomValueAndCursor('0')
      emit('update:modelValue', 0)
    } else {
      displayValue.value = ''
      syncDomValueAndCursor('')
      emit('update:modelValue', props.emptyValue)
    }
  } else {
    let num = parseInt(raw, 10)
    if (isNaN(num)) num = 0
    if (props.clampOnInput) {
      if (props.min !== undefined && props.min !== null && num < props.min) {
        num = props.min
      }
      if (props.max !== undefined && props.max !== null && num > props.max) {
        num = props.max
      }
    }

    const formatted = formatVal(num)
    displayValue.value = formatted
    syncDomValueAndCursor(formatted)
    emit('update:modelValue', num)
  }
  emit('blur', e)
}
</script>

<template>
  <div
    class="currency-input-wrap"
    :class="[customClass, wrapModifierClasses]"
  >
    <input
      :id="inputId || undefined"
      ref="inputRef"
      type="text"
      inputmode="numeric"
      class="currency-input"
      :style="{ textAlign: align }"
      :value="displayValue"
      :placeholder="placeholder"
      :disabled="disabled"
      autocomplete="off"
      spellcheck="false"
      @focus="handleFocus"
      @keydown="handleKeyDown"
      @input="handleInput"
      @compositionstart="handleCompositionStart"
      @compositionend="handleCompositionEnd"
      @blur="handleBlur"
    />
    <div v-if="(clearable && !disabled && displayValue) || suffix" class="currency-end-adornments">
      <button
        v-if="clearable && !disabled && displayValue"
        type="button"
        class="btn-clear-currency"
        @click.stop="handleClear"
        title="Xóa số tiền"
        tabindex="-1"
      >
        ×
      </button>
      <span v-if="suffix" class="currency-suffix">{{ suffix }}</span>
    </div>
  </div>
</template>

<style scoped>
.currency-input-wrap {
  position: relative;
  display: flex;
  align-items: center;
  width: 100%;
}

.currency-input {
  width: 100%;
  padding: 8px 34px 8px 12px;
  font-size: 14px;
  border: 1.5px solid #cbd5e1;
  border-radius: 8px;
  background-color: #ffffff;
  color: #0f172a;
  outline: none;
  transition: all 0.2s ease;
  font-family: inherit;
}

.currency-input-wrap.has-clear .currency-input {
  padding-right: 54px;
}

.currency-input-wrap.wide-suffix .currency-input {
  padding-right: 48px;
}

.currency-input-wrap.wide-suffix.has-clear .currency-input {
  padding-right: 72px;
}

.currency-input-wrap.no-suffix .currency-input {
  padding-right: 12px;
}

.currency-input-wrap.no-suffix.has-clear .currency-input {
  padding-right: 34px;
}

.currency-input:hover:not(:disabled) {
  border-color: #94a3b8;
}

.currency-input:focus {
  border-color: #2563eb;
  box-shadow: 0 0 0 3px rgba(37, 99, 235, 0.12);
}

.currency-input-wrap.has-error .currency-input {
  border-color: #ef4444;
  background-color: #fef2f2;
}

.currency-input-wrap.has-error .currency-input:focus {
  box-shadow: 0 0 0 3px rgba(239, 68, 68, 0.15);
}

.currency-input-wrap.is-disabled .currency-input {
  background-color: #f1f5f9;
  color: #94a3b8;
  cursor: not-allowed;
  border-color: #e2e8f0;
}

.currency-end-adornments {
  position: absolute;
  right: 10px;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  pointer-events: none;
}

.currency-suffix {
  font-size: 13px;
  font-weight: 600;
  color: #64748b;
  pointer-events: none;
  user-select: none;
}

.btn-clear-currency {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 18px;
  height: 18px;
  padding: 0;
  border: none;
  border-radius: 50%;
  background: #cbd5e1;
  color: #475569;
  font-size: 13px;
  line-height: 1;
  cursor: pointer;
  pointer-events: auto;
  transition: all 0.15s ease;
}

.btn-clear-currency:hover {
  background: #94a3b8;
  color: #ffffff;
}
</style>
