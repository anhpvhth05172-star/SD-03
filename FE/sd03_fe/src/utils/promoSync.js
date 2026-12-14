export const PROMO_SYNC_CHANNEL_NAME = 'polyshoes_promo_sync_channel'

/**
 * Phát tín hiệu đồng bộ thời gian thực tới màn hình Bán hàng tại quầy (POS)
 * khi Phiếu giảm giá hoặc Đợt giảm giá được thêm, sửa hoặc đổi trạng thái.
 */
export function notifyPromoChanged(detail = {}) {
  const payload = {
    type: 'PROMO_CHANGED',
    ts: Date.now(),
    ...detail,
  }

  try {
    localStorage.setItem('polyshoes_pos_sync_signal', String(payload.ts))
    localStorage.setItem('polyshoes_discount_updated', String(payload.ts))
    localStorage.setItem('polyshoes_voucher_updated', String(payload.ts))
    localStorage.removeItem('voucher_initial_list_cache')
  } catch {
    // Bỏ qua nếu trình duyệt chặn storage
  }

  try {
    window.dispatchEvent(new CustomEvent('polyshoes:discount-changed', { detail: payload }))
  } catch {
    // Bỏ qua nếu môi trường không hỗ trợ CustomEvent
  }

  try {
    if (typeof BroadcastChannel !== 'undefined') {
      const ch = new BroadcastChannel(PROMO_SYNC_CHANNEL_NAME)
      ch.postMessage(payload)
      ch.close()
    }
  } catch {
    // Bỏ qua nếu trình duyệt không hỗ trợ BroadcastChannel
  }
}
