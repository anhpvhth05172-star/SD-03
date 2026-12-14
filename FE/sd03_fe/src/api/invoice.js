import http from './http'

export const listInvoices = (params) =>
  http.get('/hoa-don', { params }).then((r) => r.data)

export const getInvoice = (id) => http.get(`/hoa-don/${id}`).then((r) => r.data)

export const createInvoice = (data) =>
  http.post('/hoa-don', data).then((r) => r.data)

export const updateInvoice = (id, data) =>
  http.put(`/hoa-don/${id}`, data).then((r) => r.data)

export const updateMyOrderAddress = (id, diaChiNhanHang) =>
  http.put(`/hoa-don/cua-toi/${id}/dia-chi`, { diaChiNhanHang }).then((r) => r.data)

export const deleteInvoice = (id) =>
  http.delete(`/hoa-don/${id}`).then((r) => r.data)

export const getInvoiceFormData = () =>
  http.get('/hoa-don/form-data').then((r) => r.data)

export const exportInvoices = (params) =>
  http.get('/hoa-don/export', { params, responseType: 'blob' }).then((r) => r.data)

export const updateInvoiceStatus = (id, trangThai, ghiChu = '', nguoiThaoTac = '') =>
  http.put(`/hoa-don/${id}/trang-thai`, { trangThai, ghiChu, nguoiThaoTac }).then((r) => {
    try {
      if (typeof window !== 'undefined') {
        localStorage.setItem('polyshoes:order-updated', JSON.stringify({ id, trangThai, ts: Date.now() }))
        window.dispatchEvent(new CustomEvent('polyshoes:order-status-changed', { detail: { id, trangThai } }))
      }
    } catch {}
    return r.data
  })

export const getInvoiceHistory = (id) =>
  http.get(`/hoa-don/${id}/lich-su`).then((r) => r.data)

export const resendInvoiceEmail = (id, email) =>
  http.post(`/hoa-don/${id}/gui-email`, null, { params: { email } }).then((r) => r.data)

export const getPosWaitingOrders = () =>
  http.get('/hoa-don/pos-cho').then((r) => r.data)

export const savePosWaitingOrder = (data) =>
  http.post('/hoa-don/pos-cho', data).then((r) => r.data)

export const cancelPosWaitingOrder = (id) =>
  http.delete(`/hoa-don/pos-cho/${id}`).then((r) => r.data)

export const checkoutPosWaitingOrder = (id, data) =>
  http.post(`/hoa-don/pos-cho/${id}/thanh-toan`, data).then((r) => r.data)
