<script setup>
import { ref, computed } from 'vue'

const props = defineProps({
  isOpen: Boolean,
  type: {
    type: String,
    default: 'color'
  }
})

const emit = defineEmits(['close', 'add'])

const itemName = ref('')
const itemCode = ref('#dc2626')
const itemDescription = ref('')
const modalError = ref('')

const typeConfigs = {
  color: {
    title: 'Thêm nhanh Màu sắc',
    label: 'Tên màu sắc',
    placeholder: 'Ví dụ: Xanh rêu, Đỏ đô...'
  },
  size: {
    title: 'Thêm nhanh Kích cỡ',
    label: 'Kích cỡ (Size)',
    placeholder: 'Ví dụ: 39, 40, 40.5, 41...'
  },
  brand: {
    title: 'Thêm nhanh Thương hiệu',
    label: 'Tên thương hiệu',
    placeholder: 'Ví dụ: Nike, Adidas, Puma, Mizuno...'
  },
  category: {
    title: 'Thêm nhanh Loại giày',
    label: 'Tên loại giày',
    placeholder: 'Ví dụ: Giày chạy bộ, Giày thể thao, Sneaker...'
  },
  material: {
    title: 'Thêm nhanh Chất liệu',
    label: 'Tên chất liệu',
    placeholder: 'Ví dụ: Da thật, Vải lưới Mesh, Cao su...'
  },
  style: {
    title: 'Thêm nhanh Kiểu dáng',
    label: 'Tên kiểu dáng',
    placeholder: 'Ví dụ: Cổ thấp (Low-top), Cổ lửng (Mid), Cổ cao...'
  },
  origin: {
    title: 'Thêm nhanh Xuất xứ',
    label: 'Tên xuất xứ / Quốc gia',
    placeholder: 'Ví dụ: Việt Nam, Nhật Bản, Mỹ...'
  }
}

const currentConfig = computed(() => {
  return typeConfigs[props.type] || {
    title: `Thêm nhanh ${props.type}`,
    label: 'Tên thuộc tính',
    placeholder: 'Nhập tên...'
  }
})

const title = computed(() => currentConfig.value.title)
const labelName = computed(() => currentConfig.value.label)
const placeholderName = computed(() => currentConfig.value.placeholder)

const handleClose = () => {
  itemName.value = ''
  itemCode.value = '#dc2626'
  itemDescription.value = ''
  modalError.value = ''
  emit('close')
}

const handleSave = () => {
  modalError.value = ''
  const trimmed = itemName.value.trim().replace(/\s+/g, ' ')
  if (!trimmed) {
    modalError.value = `Vui lòng nhập ${labelName.value.toLowerCase()}!`
    return
  }
  const maxLen = props.type === 'brand' ? 150 : props.type === 'size' ? 50 : 100
  if (trimmed.length > maxLen) {
    modalError.value = `${labelName.value} tối đa ${maxLen} ký tự.`
    return
  }
  if (/[<>\u0000-\u001F\u007F]/.test(trimmed) || !/[\p{L}\p{N}]/u.test(trimmed)) {
    modalError.value = `${labelName.value} không hợp lệ (không được chỉ chứa ký tự đặc biệt)!`
    return
  }
  if (itemDescription.value.trim().length > 500) {
    modalError.value = 'Mô tả tối đa 500 ký tự.'
    return
  }
  if (props.type === 'color' && !/^#(?:[0-9a-fA-F]{3}|[0-9a-fA-F]{6})$/.test(itemCode.value.trim())) {
    modalError.value = 'Mã màu phải đúng định dạng HEX, ví dụ #dc2626.'
    return
  }

  if (props.type === 'size') {
    const formatted = trimmed.replace(',', '.')
    if (!/^\d+(\.\d+)?$/.test(formatted)) {
      modalError.value = 'Kích cỡ giày phải là số (ví dụ: 38, 39, 40, 40.5, 41), không được nhập chữ!'
      return
    }
    const num = Number(formatted)
    if (isNaN(num) || num < 10 || num > 60) {
      modalError.value = 'Kích cỡ giày phải là số hợp lệ từ 10 đến 60!'
      return
    }
  }

  emit('add', {
    type: props.type,
    name: trimmed,
    code: props.type === 'color' ? itemCode.value : null,
    description: itemDescription.value.trim()
  })
  handleClose()
}
</script>

<template>
  <div v-if="isOpen" class="modal-overlay" @click.self="handleClose">
    <div class="modal-card">
      <div class="modal-header">
        <h3 class="modal-title">{{ title }}</h3>
        <button class="btn-close" @click="handleClose">
          <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
            <line x1="18" y1="6" x2="6" y2="18"></line>
            <line x1="6" y1="6" x2="18" y2="18"></line>
          </svg>
        </button>
      </div>

      <div class="modal-body">
        <div v-if="modalError" style="background: #fee2e2; color: #b91c1c; padding: 8px 12px; border-radius: 6px; font-size: 13px; font-weight: 600; margin-bottom: 12px;">
          ⚠️ {{ modalError }}
        </div>

        <div class="form-group mb-3">
          <label class="form-label">{{ labelName }} <span class="required-star">*</span></label>
          <input
            v-model="itemName"
            type="text"
            class="form-input"
            :placeholder="placeholderName"
            autofocus
            @keyup.enter="handleSave"
          />
        </div>

        <div v-if="type === 'color'" class="form-group mb-3">
          <label class="form-label">Mã màu đại diện</label>
          <div class="color-picker-row">
            <input v-model="itemCode" type="color" class="color-box-picker" />
            <input v-model="itemCode" type="text" class="form-input" placeholder="#HEX" />
          </div>
        </div>

        <div class="form-group">
          <label class="form-label">Mô tả (tùy chọn)</label>
          <input
            v-model="itemDescription"
            type="text"
            class="form-input"
            placeholder="Ghi chú thêm..."
          />
        </div>
      </div>

      <div class="modal-footer">
        <button class="btn btn-secondary" @click="handleClose">Hủy bỏ</button>
        <button class="btn btn-primary" :disabled="!itemName.trim()" @click="handleSave">
          Lưu
        </button>
      </div>
    </div>
  </div>
</template>

<style scoped>
.modal-overlay {
  position: fixed;
  inset: 0;
  background-color: rgba(15, 23, 42, 0.45);
  backdrop-filter: blur(2px);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 100;
  padding: 16px;
  animation: fadeIn 0.15s ease-out;
}

.modal-card {
  background: #ffffff;
  border-radius: var(--radius-lg);
  box-shadow: 0 20px 25px -5px rgba(0, 0, 0, 0.15);
  width: 100%;
  max-width: 440px;
  overflow: hidden;
  border: 1px solid var(--border-color);
  animation: scaleUp 0.15s ease-out;
}

.modal-header {
  padding: 18px 20px;
  border-bottom: 1px solid #f1f5f9;
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.modal-title {
  font-size: 16px;
  font-weight: 700;
  color: #0f172a;
}

.btn-close {
  background: none;
  border: none;
  color: #94a3b8;
  cursor: pointer;
  padding: 4px;
  border-radius: 4px;
  display: flex;
}
.btn-close:hover {
  background: #f1f5f9;
  color: #0f172a;
}

.modal-body {
  padding: 20px;
}

.mb-3 {
  margin-bottom: 16px;
}

.color-picker-row {
  display: flex;
  align-items: center;
  gap: 10px;
}

.color-box-picker {
  width: 42px;
  height: 42px;
  border: 1px solid var(--border-input);
  border-radius: var(--radius-md);
  cursor: pointer;
  padding: 2px;
}

.modal-footer {
  padding: 14px 20px;
  background-color: #f8fafc;
  border-top: 1px solid #f1f5f9;
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 10px;
}

@keyframes fadeIn {
  from { opacity: 0; }
  to { opacity: 1; }
}
@keyframes scaleUp {
  from { transform: scale(0.95); opacity: 0; }
  to { transform: scale(1); opacity: 1; }
}
</style>
