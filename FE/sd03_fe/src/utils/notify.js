import Swal from 'sweetalert2'
import '@/assets/styles/custom-swal.css'

/**
 * Dọn dẹp triệt để các lớp phủ hoặc thuộc tính khóa giao diện của SweetAlert2
 */
export const cleanupSwalResidualDom = () => {
  if (typeof document === 'undefined') return
  try {
    if (!Swal.isVisible()) {
      document.querySelectorAll('.swal2-container').forEach((el) => el.remove())
      document.body.classList.remove('swal2-shown', 'swal2-height-auto', 'swal2-no-backdrop', 'swal2-toast-shown', 'modal-open')
      document.documentElement.classList.remove('swal2-shown', 'swal2-height-auto', 'swal2-no-backdrop', 'swal2-toast-shown')
      document.body.style.removeProperty('padding-right')
      document.body.style.removeProperty('overflow')
      const appEl = document.getElementById('app')
      if (appEl && appEl.getAttribute('aria-hidden') === 'true') {
        appEl.removeAttribute('aria-hidden')
      }
      document.querySelectorAll('[aria-hidden="true"]').forEach((el) => {
        if (el.id === 'app' || el.classList.contains('app-layout') || el.classList.contains('main-content-wrapper')) {
          el.removeAttribute('aria-hidden')
        }
      })
    }
  } catch {
    // Dọn DOM thông báo là best-effort để không che mất lỗi nghiệp vụ chính.
  }
}

/**
 * Đồng bộ trạng thái popup từ POS sang màn hình khách (Customer Display App)
 */
export const broadcastPopupToDisplay = (popupData) => {
  if (typeof window === 'undefined') return
  try {
    const payload = popupData ? {
      title: popupData.title || '',
      text: popupData.text || '',
      iconType: popupData.iconType || 'info',
      timestamp: Date.now()
    } : null
    if (payload) {
      localStorage.setItem('polyshoes_pos_popup_state', JSON.stringify(payload))
    } else {
      localStorage.removeItem('polyshoes_pos_popup_state')
    }
    const ch = new BroadcastChannel('polyshoes_pos_display_channel')
    ch.postMessage({ type: 'POS_POPUP_STATE', popup: payload })
    ch.close()
  } catch {}
}

/**
 * Escape HTML để hiển thị an toàn trong thông báo
 */
const escapeHtml = (str) =>
  String(str ?? '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')

/**
 * Format string quotes into clean strong tags
 */
const formatHighlight = (text) => {
  if (!text) return ''
  return escapeHtml(text)
    .replace(/["“]([^"”]+)["”]/g, '<strong>"$1"</strong>')
    .replace(/\n/g, '<br/>')
}

/**
 * Format nội dung Toast: tô nổi mã voucher/tên sản phẩm dạng badge & số tiền
 */
const formatToastLine = (line) => {
  if (!line) return ''
  return escapeHtml(line)
    .replace(/["“]([^"”]+)["”]/g, '<span class="poly-toast-chip">$1</span>')
    .replace(/(\d{1,3}(?:[.,]\d{3})+\s?(?:đ|₫|VND))/gi, '<strong class="poly-toast-amount">$1</strong>')
    .replace(/\n/g, '<br/>')
}

const formatToastContent = (text) => {
  if (!text) return ''
  const parts = String(text)
    .split(/\s+•\s+/)
    .map((s) => s.trim())
    .filter(Boolean)

  if (parts.length <= 1) {
    return `<div class="poly-toast-desc">${formatToastLine(parts[0] || text)}</div>`
  }

  return `<div class="poly-toast-list">${parts
    .map(
      (item) =>
        `<div class="poly-toast-item"><span class="poly-toast-dot"></span><span>${formatToastLine(item)}</span></div>`
    )
    .join('')}</div>`
}

/**
 * SVG Minimal Icons (Xanh lá nhạt thanh lịch)
 */
const MINIMAL_ICONS = {
  success: `
    <div class="minimal-icon-box is-success">
      <svg viewBox="0 0 24 24">
        <polyline points="20 6 9 17 4 12"></polyline>
      </svg>
    </div>
  `,
  error: `
    <div class="minimal-icon-box is-error">
      <svg viewBox="0 0 24 24">
        <line x1="18" y1="6" x2="6" y2="18"></line>
        <line x1="6" y1="6" x2="18" y2="18"></line>
      </svg>
    </div>
  `,
  warning: `
    <div class="minimal-icon-box is-warning">
      <svg viewBox="0 0 24 24">
        <path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"></path>
        <line x1="12" y1="9" x2="12" y2="13"></line>
        <line x1="12" y1="17" x2="12.01" y2="17"></line>
      </svg>
    </div>
  `,
  info: `
    <div class="minimal-icon-box is-info">
      <svg viewBox="0 0 24 24">
        <circle cx="12" cy="12" r="10"></circle>
        <line x1="12" y1="16" x2="12" y2="12"></line>
        <line x1="12" y1="8" x2="12.01" y2="8"></line>
      </svg>
    </div>
  `
}

const NO_HIDE_ANIMATION = {
  showClass: {
    popup: 'swal2-show',
    backdrop: 'swal2-backdrop-show',
    icon: ''
  },
  hideClass: {
    popup: '',
    backdrop: '',
    icon: ''
  },
  returnFocus: false
}

/**
 * Hiển thị thông báo thành công (Không chặn click nền để thu ngân thao tác liên tục)
 * @param {string} title Nội dung thông báo
 * @param {string} [text] Nội dung phụ
 * @param {number} [timer=1400] Thời gian tự tắt (ms)
 */
export const notifySuccess = (title, text = '', timer = 1400) => {
  broadcastPopupToDisplay({ title, text, iconType: 'success' })
  const contentHtml = `
    ${MINIMAL_ICONS.success}
    <div class="minimal-title">${formatHighlight(title || 'Thành công')}</div>
    ${text ? `<div class="minimal-desc">${formatHighlight(text)}</div>` : ''}
  `

  return Swal.fire({
    ...NO_HIDE_ANIMATION,
    html: contentHtml,
    showConfirmButton: false,
    timer: timer,
    timerProgressBar: false,
    backdrop: false,
    allowEscapeKey: true,
    customClass: {
      popup: 'custom-swal-popup is-non-blocking-popup',
      container: 'custom-swal-container is-non-blocking-container'
    },
    didOpen: (popup) => {
      if (popup) {
        popup.style.cursor = 'pointer'
        popup.addEventListener('click', () => {
          Swal.close()
        })
      }
    },
    didClose: () => {
      broadcastPopupToDisplay(null)
      setTimeout(cleanupSwalResidualDom, 10)
    }
  })
}

/**
 * Hiển thị thông báo lỗi
 */
export const notifyError = (title, text = '') => {
  broadcastPopupToDisplay({ title, text, iconType: 'error' })
  const contentHtml = `
    ${MINIMAL_ICONS.error}
    <div class="minimal-title">${title || 'Đã có lỗi xảy ra'}</div>
    ${text ? `<div class="minimal-desc">${formatHighlight(text)}</div>` : ''}
  `

  return Swal.fire({
    ...NO_HIDE_ANIMATION,
    html: contentHtml,
    showConfirmButton: true,
    confirmButtonText: 'Đóng',
    allowOutsideClick: true,
    allowEscapeKey: true,
    customClass: {
      popup: 'custom-swal-popup',
      container: 'custom-swal-container',
      actions: 'custom-swal-actions',
      confirmButton: 'custom-swal-confirm-btn'
    },
    buttonsStyling: false,
    didClose: () => {
      broadcastPopupToDisplay(null)
      setTimeout(cleanupSwalResidualDom, 10)
    }
  })
}

/**
 * Hiển thị thông báo Toast cảnh báo góc trên bên phải (không chặn màn hình, không mờ nền)
 */
export const notifyToastWarning = (title, text = '', timer = 3500) => {
  return notifyToast(title || 'Cảnh báo tồn kho', text, 'warning', timer)
}

/**
 * Hiển thị thông báo cảnh báo
 */
export const notifyWarning = (title, text = '', timer = undefined) => {
  broadcastPopupToDisplay({ title, text, iconType: 'warning' })
  const contentHtml = `
    ${MINIMAL_ICONS.warning}
    <div class="minimal-title">${title || 'Cảnh báo'}</div>
    ${text ? `<div class="minimal-desc">${formatHighlight(text)}</div>` : ''}
  `

  return Swal.fire({
    ...NO_HIDE_ANIMATION,
    html: contentHtml,
    showConfirmButton: true,
    confirmButtonText: 'Đã hiểu',
    timer: timer,
    allowOutsideClick: true,
    allowEscapeKey: true,
    customClass: {
      popup: 'custom-swal-popup',
      container: 'custom-swal-container',
      actions: 'custom-swal-actions',
      confirmButton: 'custom-swal-confirm-btn'
    },
    buttonsStyling: false,
    didClose: () => {
      broadcastPopupToDisplay(null)
      setTimeout(cleanupSwalResidualDom, 10)
    }
  })
}

const TOAST_ICONS = {
  success: `
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round">
      <path d="M20 6 9 17l-5-5"></path>
    </svg>
  `,
  error: `
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round">
      <circle cx="12" cy="12" r="10"></circle>
      <path d="m15 9-6 6"></path>
      <path d="m9 9 6 6"></path>
    </svg>
  `,
  warning: `
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
      <path d="M10.29 3.86 1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0Z"></path>
      <line x1="12" y1="9" x2="12" y2="13"></line>
      <line x1="12" y1="17" x2="12.01" y2="17"></line>
    </svg>
  `,
  info: `
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
      <circle cx="12" cy="12" r="10"></circle>
      <line x1="12" y1="16" x2="12" y2="12"></line>
      <line x1="12" y1="8" x2="12.01" y2="8"></line>
    </svg>
  `
}

/**
 * Hiển thị thông báo dạng Toast ở góc trên bên phải (không modal popup, không nút xác nhận)
 */
export const notifyToast = (title, text = '', type = 'warning', timer = 3200) => {
  const safeType = TOAST_ICONS[type] ? type : 'warning'
  const iconSvg = TOAST_ICONS[safeType]
  const contentHtml = `
    <div class="poly-toast-body">
      <div class="poly-toast-icon is-${safeType}">${iconSvg}</div>
      <div class="poly-toast-content">
        <div class="poly-toast-title">${escapeHtml(title || 'Thông báo')}</div>
        ${text ? formatToastContent(text) : ''}
      </div>
      <button type="button" class="poly-toast-close" aria-label="Đóng thông báo">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
          <line x1="18" y1="6" x2="6" y2="18"></line>
          <line x1="6" y1="6" x2="18" y2="18"></line>
        </svg>
      </button>
    </div>
  `

  return Swal.fire({
    toast: true,
    position: 'top-end',
    html: contentHtml,
    showConfirmButton: false,
    timer: timer,
    timerProgressBar: true,
    backdrop: false,
    showClass: {
      popup: 'poly-toast-enter',
      backdrop: '',
      icon: ''
    },
    hideClass: {
      popup: '',
      backdrop: '',
      icon: ''
    },
    returnFocus: false,
    customClass: {
      popup: `custom-swal-toast-top-end is-toast-${safeType}`,
      container: 'custom-swal-toast-container'
    },
    didOpen: (toast) => {
      toast.addEventListener('mouseenter', Swal.stopTimer)
      toast.addEventListener('mouseleave', Swal.resumeTimer)
      const closeBtn = toast.querySelector('.poly-toast-close')
      if (closeBtn) {
        closeBtn.addEventListener('click', (e) => {
          e.stopPropagation()
          Swal.close()
        })
      }
    },
    didClose: () => {
      setTimeout(cleanupSwalResidualDom, 10)
    }
  })
}

/**
 * Hiển thị thông báo Toast thông tin góc trên bên phải
 */
export const notifyToastInfo = (title, text = '', timer = 3500) => notifyToast(title, text, 'info', timer)

/**
 * Thông báo tồn kho không đủ / hết hàng ở góc trên bên phải
 */
export const notifyStockWarning = (title = 'Hết hàng', text = '') => {
  return notifyToast(title, text, 'warning', 3000)
}

/**
 * Hộp thoại xác nhận (Confirm modal)
 */
export const notifyConfirm = async (
  title = 'Bạn có chắc chắn?',
  text = 'Thao tác này sẽ không thể hoàn tác!',
  confirmButtonText = 'Đồng ý',
  cancelButtonText = 'Hủy bỏ',
  iconType = 'warning'
) => {
  broadcastPopupToDisplay({ title, text, iconType: iconType || 'warning' })
  const iconHtml = MINIMAL_ICONS[iconType] || MINIMAL_ICONS.warning
  const contentHtml = `
    ${iconHtml}
    <div class="minimal-title">${title}</div>
    ${text ? `<div class="minimal-desc">${formatHighlight(text)}</div>` : ''}
  `

  try {
    const result = await Swal.fire({
      ...NO_HIDE_ANIMATION,
      html: contentHtml,
      showCancelButton: true,
      confirmButtonText,
      cancelButtonText,
      reverseButtons: true,
      allowOutsideClick: true,
      allowEscapeKey: true,
      customClass: {
        popup: 'custom-swal-popup',
        container: 'custom-swal-container',
        actions: 'custom-swal-actions',
        confirmButton: 'custom-swal-confirm-btn',
        cancelButton: 'custom-swal-cancel-btn'
      },
      buttonsStyling: false,
      didClose: () => {
        broadcastPopupToDisplay(null)
        setTimeout(cleanupSwalResidualDom, 10)
      }
    })
    return Boolean(result && result.isConfirmed)
  } finally {
    broadcastPopupToDisplay(null)
    setTimeout(cleanupSwalResidualDom, 20)
  }
}

/**
 * Xác nhận xóa bản ghi
 */
export const notifyDeleteConfirm = async (itemName = '') => {
  const text = itemName ? `Bạn có chắc muốn xóa "${itemName}" không?` : 'Dữ liệu bị xóa sẽ không thể phục hồi.'
  return notifyConfirm('Xác nhận xóa dữ liệu', text, 'Xóa ngay', 'Hủy bỏ')
}

export default {
  success: notifySuccess,
  error: notifyError,
  warning: notifyWarning,
  toastWarning: notifyToastWarning,
  toast: notifyToast,
  toastInfo: notifyToastInfo,
  stockWarning: notifyStockWarning,
  confirm: notifyConfirm,
  deleteConfirm: notifyDeleteConfirm,
  cleanup: cleanupSwalResidualDom
}
