<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import QRCode from 'qrcode'
import { getInvoice, getInvoiceHistory } from '@/api/invoice'
import { getCustomer } from '@/api/customer'
import { formatDateTime, formatVnd, payStatusOf } from '@/utils/format'
import {
  TRANG_THAI_ONLINE,
  TRANG_THAI_ONLINE_PREPAID,
  TRANG_THAI_POS_GIAO_HANG,
  TRANG_THAI_POS,
  TRANG_THAI_GIAO_THAT_BAI,
  TRANG_THAI_KET_THUC,
  isTerminal as isTerminalOf,
  laPos,
  nhanBuoc,
  pillClass,
  trangThaiTiepTheoOf,
  coGiaoHang,
  loaiDonMeta,
} from '@/constants/invoiceStatus'
import { updateInvoiceStatus, resendInvoiceEmail } from '@/api/invoice'
import { getUser } from '@/utils/auth'
import { notifyError, notifyConfirm, notifySuccess, notifyWarning } from '@/utils/notify'
import { taoVaTaiPdf } from '@/utils/pdf'
import SearchableSelect from '@/components/SearchableSelect.vue'
import { getDangMo } from '@/api/giaoCa'
import { laAdmin } from '@/utils/session'

const activeShift = ref(null)
const isCheDoXem = computed(() => !laAdmin() && !activeShift.value?.id)

const route = useRoute()
const router = useRouter()

const loading = ref(true)
const error = ref('')
const data = ref(null)
const khInfo = ref(null)
const qrDataUrl = ref('')
const qrReady = ref(false)
const updatingStatus = ref(false)
const showStatusMenu = ref(false)
const statusMenuRef = ref(null)
const printSheetRef = ref(null)
const showHistory = ref(false)
const historyLoading = ref(false)
const historyError = ref('')
const historyList = ref([])
const lichSuKetThuc = ref([])

const TRANG_THAI_CODE = {
  'Chờ thanh toán': 'CHO_THANH_TOAN',
  'Đã thanh toán': 'DA_THANH_TOAN',
  'Chờ xác nhận': 'CHO_XAC_NHAN',
  'Đã xác nhận': 'DA_XAC_NHAN',
  'Chờ giao hàng': 'CHO_GIAO_HANG',
  'Đang giao hàng': 'DANG_GIAO_HANG',
  'Đã giao hàng': 'DA_GIAO_HANG',
  'Đã hoàn thành': 'DA_HOAN_THANH',
  'Đã hủy': 'DA_HUY',
  'Chờ hoàn tiền': 'CHO_HOAN_TIEN',
  'Đã hoàn tiền': 'DA_HOAN_TIEN',
  'Giao hàng thất bại': 'GIAO_HANG_THAT_BAI',
}

const qrPayload = computed(() => {
  const ma = data.value?.maHoaDon
  return ma ? `POLYSHOES|${ma}` : ''
})

const genQr = async () => {
  qrReady.value = false
  if (!qrPayload.value) {
    qrDataUrl.value = ''
    return false
  }
  const payload = qrPayload.value
  try {
    qrDataUrl.value = await QRCode.toDataURL(payload, {
      width: 110,
      margin: 1,
      errorCorrectionLevel: 'M',
      color: { dark: '#202124', light: '#ffffff' },
    })
    if (payload !== qrPayload.value) return false
    await nextTick()
    qrReady.value = true
    return true
  } catch {
    qrDataUrl.value = ''
    qrReady.value = false
    notifyError('Không tạo được mã QR', 'Mã QR sẽ không xuất hiện trên bản in.')
    return false
  }
}

const hasPrepaidHistory = computed(() => {
  const curCode = data.value?.maTrangThai || TRANG_THAI_CODE[data.value?.trangThai]
  if (curCode === 'CHO_THANH_TOAN' || curCode === 'DA_THANH_TOAN') return true
  const ls = data.value?.lichSu || lichSuKetThuc.value || []
  return ls.some((h) => {
    const c = h.maTrangThaiSau || h.trangThaiSau || h.trangThai
    return c === 'CHO_THANH_TOAN' || c === 'Chờ thanh toán' || c === 'DA_THANH_TOAN' || c === 'Đã thanh toán'
  })
})

const stepsList = computed(() => {
  if (!data.value) return TRANG_THAI_ONLINE
  if (data.value.trangThai === 'Giao hàng thất bại') return TRANG_THAI_GIAO_THAT_BAI
  const meta = loaiDonInfo.value
  if (meta.code === 'TAI_QUAY_GIAO_HANG') {
    if (data.value.trangThai === 'Chờ xác nhận') {
      return TRANG_THAI_ONLINE
    }
    return TRANG_THAI_POS_GIAO_HANG
  }
  if (coGiaoHang(data.value)) {
    return hasPrepaidHistory.value ? TRANG_THAI_ONLINE_PREPAID : TRANG_THAI_ONLINE
  }
  return TRANG_THAI_POS
})

const loaiDonInfo = computed(() => loaiDonMeta(data.value))

const trangThaiTruocKetThuc = computed(() => {
  const ls = lichSuKetThuc.value
  if (!Array.isArray(ls) || !ls.length || !data.value) return null
  const cur = data.value
  const last = [...ls]
    .reverse()
    .find(
      (e) => e.trangThaiSau === cur.trangThai || e.maTrangThaiSau === cur.maTrangThai,
    )
  return (last && last.trangThaiTruoc) || null
})

const visibleSteps = computed(() => {
  const list = stepsList.value
  if (!data.value) return list
  const curStatus = data.value.trangThai
  if ((curStatus === 'Đã thanh toán' || curStatus === 'Đã giao hàng') && !list.includes(curStatus)) {
    const idx = curStatus === 'Đã thanh toán'
      ? Math.max(0, list.indexOf('Chờ xác nhận'))
      : Math.max(0, list.indexOf('Đã hoàn thành'))
    const merged = [...list]
    merged.splice(idx, 0, curStatus)
    const mergedCur = merged.indexOf(curStatus)
    return merged.slice(0, Math.min(mergedCur + 2, merged.length))
  }
  const cur = list.indexOf(curStatus)
  if (cur >= 0) return list.slice(0, Math.min(cur + 2, list.length))
  if (TRANG_THAI_KET_THUC.includes(curStatus)) {
    const truoc = trangThaiTruocKetThuc.value
    let base
    if (truoc === 'Giao hàng thất bại') base = TRANG_THAI_GIAO_THAT_BAI
    else if (truoc && list.includes(truoc)) base = list.slice(0, list.indexOf(truoc) + 1)
    else base = list.slice(0, 1)
    return [...base, curStatus]
  }
  return list.slice(0, 1)
})

const isTerminal = computed(() => !!data.value && isTerminalOf(data.value))
const isDaHoanThanh = computed(() => data.value?.trangThai === 'Đã hoàn thành' || data.value?.maTrangThai === 'DA_HOAN_THANH')

const tiepTheoList = computed(() => trangThaiTiepTheoOf(data.value))

const tiepTheoMenuList = computed(() => tiepTheoList.value.filter((tt) => tt !== 'Đã hủy'))

const laChoThanhToan = computed(
  () => data.value?.maTrangThai === 'CHO_THANH_TOAN' || data.value?.trangThai === 'Chờ thanh toán',
)

const laChoXacNhan = computed(() => data.value?.maTrangThai === 'CHO_XAC_NHAN')

const coTheHuy = computed(() => {
  const code = data.value?.maTrangThai || TRANG_THAI_CODE[data.value?.trangThai]
  return ['CHO_THANH_TOAN', 'CHO_XAC_NHAN', 'DA_THANH_TOAN'].includes(code) && tiepTheoList.value.includes('Đã hủy')
})

const laTrangThaiHienTai = (ten) => data.value?.trangThai === ten

const laTrangThaiTiepTheo = (ten) => tiepTheoList.value.includes(ten)

const laDaQua = (ten) => {
  const list = visibleSteps.value
  const cur = list.indexOf(data.value?.trangThai)
  const i = list.indexOf(ten)
  return cur > -1 && i > -1 && i < cur
}

const thoiGianBuoc = (s) => {
  const code = TRANG_THAI_CODE[s] || s
  const list = data.value?.lichSu || lichSuKetThuc.value || []
  const rec = list.find((h) => {
    const c = h.maTrangThaiSau || h.trangThaiSau || h.trangThai
    return c === code || c === s
  })
  return rec?.thoiGian ? formatDateTime(rec.thoiGian) : null
}

const buocTiepTheoChinh = computed(() => {
  if (!data.value || isTerminal.value) return null
  const steps = visibleSteps.value
  const curIdx = steps.indexOf(data.value.trangThai)
  if (curIdx !== -1) {
    const nextStep = steps[curIdx + 1]
    if (nextStep && tiepTheoList.value.includes(nextStep)) {
      return nextStep
    }
  }
  return tiepTheoList.value.find((tt) => tt !== 'Đã hủy' && tt !== 'Chờ hoàn tiền' && tt !== 'Giao hàng thất bại')
    || null
})

const cacBuocPhu = computed(() => {
  if (!data.value || isTerminal.value) return []
  const main = buocTiepTheoChinh.value
  return tiepTheoList.value.filter((tt) => {
    if (tt === main) return false
    if (tt === 'Chờ hoàn tiền' || tt === 'Đã hoàn tiền') return false
    if (tt === 'Đã hủy' && !coTheHuy.value) return false
    return true
  })
})

const nhanHanhDongChinh = (tenTrangThai) => {
  switch (tenTrangThai) {
    case 'Đã xác nhận': return 'Xác nhận đơn hàng'
    case 'Chờ giao hàng': return 'Bàn giao cho GHN'
    case 'Đang giao hàng': return 'Bắt đầu vận chuyển'
    case 'Đã giao hàng': return 'Xác nhận đã giao hàng'
    case 'Đã hoàn thành': return 'Hoàn tất đơn hàng'
    case 'Chờ hoàn tiền': return 'Chuyển Chờ hoàn tiền'
    case 'Đã hoàn tiền': return 'Xác nhận hoàn tiền'
    default: return `Chuyển sang: ${tenTrangThai}`
  }
}

const nhanNutPhu = (tenTrangThai) => {
  switch (tenTrangThai) {
    case 'Chờ hoàn tiền': return 'Chờ hoàn tiền'
    case 'Đã hoàn tiền': return 'Hoàn tiền'
    case 'Giao hàng thất bại': return 'Giao thất bại'
    case 'Đã hủy': return 'Hủy đơn'
    default: return tenTrangThai
  }
}

const classNutPhu = (tenTrangThai) => {
  if (tenTrangThai === 'Chờ hoàn tiền' || tenTrangThai === 'Đã hoàn tiền') return 'btn-status-refund'
  if (tenTrangThai === 'Giao hàng thất bại') return 'btn-status-fail'
  if (tenTrangThai === 'Đã hủy') return 'btn-status-cancel'
  return 'btn-status-outline'
}

const handleStepClick = (s) => {
  if (updatingStatus.value) return
  if (laTrangThaiTiepTheo(s)) {
    chuyenTrangThai(s)
  } else if (laTrangThaiHienTai(s)) {
    notifyWarning('Thông báo', `Đơn hàng đang ở trạng thái "${s}".`)
  } else if (laDaQua(s)) {
    notifyWarning('Thông báo', `Trạng thái "${s}" đã hoàn tất trong tiến trình đơn hàng.`)
  } else {
    const nextList = tiepTheoMenuList.value
    if (nextList.length) {
      notifyWarning('Chưa thể chuyển bước này', `Không thể nhảy cóc trạng thái. Vui lòng chuyển sang bước tiếp theo: "${nextList[0]}".`)
    } else {
      notifyWarning('Không thể chuyển', 'Đơn hàng không thể chuyển sang trạng thái này.')
    }
  }
}

const layTenNguoiThaoTac = () => {
  const u = getUser()
  if (!u) return ''
  const ten = u.tenTaiKhoan || u.tenKhachHang || ''
  const role = u.vaiTro || (u.loaiTaiKhoan === 'NHAN_VIEN' ? 'Nhân viên' : '')
  return role ? `${ten} (${role})` : ten
}

const chuyenTrangThai = async (ten) => {
  if (!data.value || updatingStatus.value) return
  if (ten === 'Đã hủy' && isCheDoXem.value) {
    notifyWarning('Đang ở chế độ xem', 'Bạn chưa mở ca làm việc. Không thể xóa hoặc hủy hóa đơn!')
    return
  }
  if (!laTrangThaiTiepTheo(ten)) {
    notifyWarning('Chưa thể chuyển', `Không thể chuyển sang trạng thái "${ten}" từ "${data.value.trangThai}".`)
    return
  }
  const code = TRANG_THAI_CODE[ten]
  if (!code) return
  showStatusMenu.value = false
  const trangThaiTruoc =
    data.value.maTrangThai || TRANG_THAI_CODE[data.value.trangThai] || ''
  const hienTai = data.value.trangThai || '—'
  const ma = data.value.maHoaDon || `#${data.value.id}`
  const ok = await notifyConfirm(
    'Xác nhận chuyển trạng thái',
    `Bạn có chắc chắn muốn chuyển trạng thái hóa đơn "${ma}"?\n\n• Trạng thái hiện tại: "${hienTai}"\n• Trạng thái chuyển sang: "${ten}"\n\nThao tác này sẽ cập nhật tiến trình đơn hàng trên hệ thống.`,
    'Xác nhận chuyển',
    'Hủy bỏ',
  )
  if (!ok) return
  updatingStatus.value = true
  try {
    const ketQua = await updateInvoiceStatus(data.value.id, code, '', layTenNguoiThaoTac())
    if (code === 'GIAO_HANG_THAT_BAI' && ketQua?.maTrangThai === 'DA_HUY') {
      notifySuccess('Giao hàng thất bại lần 3 — đơn hàng đã tự động hủy', `${hienTai} → Đã hủy`)
    } else {
      notifySuccess('Đã cập nhật trạng thái', `${hienTai} → ${ten}`)
    }
    await load(true)
    if (code === 'DA_XAC_NHAN' || ten === 'Đã xác nhận') {
      setTimeout(() => {
        inHoaDon()
      }, 400)
    }
  } catch (e) {
    notifyError('Cập nhật thất bại', e.message || 'Không thể chuyển trạng thái')
  } finally {
    updatingStatus.value = false
  }
}

const toggleStatusMenu = () => {
  if (updatingStatus.value) return
  showStatusMenu.value = !showStatusMenu.value
}

const isCodInvoice = (inv) => {
  if (!inv) return false
  const pttt = String(inv.tenPhuongThucThanhToan || inv.phuongThucThanhToan?.ten || '').toUpperCase()
  const maPttt = String(inv.maPhuongThucThanhToan || inv.phuongThucThanhToan?.ma || '').toUpperCase()
  const idPttt = Number(inv.idPhuongThucThanhToan || inv.phuongThucThanhToan?.id || 0)
  return pttt.includes('COD') || pttt.includes('KHI NHẬN HÀNG') || maPttt.includes('COD') || idPttt === 11 || idPttt === 1
}

const huyDon = async () => {
  if (!data.value || updatingStatus.value || !coTheHuy.value) return
  if (isCheDoXem.value) {
    notifyWarning('Đang ở chế độ xem', 'Bạn chưa mở ca làm việc. Không thể xóa hoặc hủy hóa đơn!')
    return
  }
  const ma = data.value.maHoaDon || `#${data.value.id}`
  const isChuaThanhToan =
    data.value.maTrangThai === 'CHO_THANH_TOAN' || data.value.trangThai === 'Chờ thanh toán'
  const isCod = isCodInvoice(data.value) || isChuaThanhToan
  const confirmMsg = isCod
    ? `Hóa đơn ${ma}\nHệ thống sẽ hủy hóa đơn, hoàn trả số lượng sản phẩm vào kho và không tính doanh thu hóa đơn này.`
    : `Hóa đơn ${ma}\nSau khi hoàn tiền, hệ thống sẽ hủy hóa đơn, hoàn trả số lượng sản phẩm vào kho và không tính doanh thu hóa đơn này.`
  const ok = await notifyConfirm(
    'Xác nhận hủy đơn',
    confirmMsg,
    isCod ? 'Hủy đơn' : 'Hoàn tiền',
    'Hủy',
  )
  if (!ok) return
  updatingStatus.value = true
  try {
    await updateInvoiceStatus(data.value.id, 'DA_HUY', isCod ? 'Hủy đơn từ trang chi tiết' : 'Hủy đơn và hoàn tiền từ trang chi tiết', layTenNguoiThaoTac())
    notifySuccess(isCod ? 'Đã hủy đơn hàng' : 'Đã hủy đơn & hoàn tiền', `Hóa đơn ${ma} → Đã hủy`)
    await load(true)
  } catch (e) {
    notifyError('Hủy đơn thất bại', e.message || 'Không thể hủy đơn')
  } finally {
    updatingStatus.value = false
  }
}

const chonMenu = (ten) => {
  showStatusMenu.value = false
  chuyenTrangThai(ten)
}

const onDocClick = (e) => {
  if (!showStatusMenu.value) return
  const el = statusMenuRef.value
  if (el && !el.contains(e.target)) showStatusMenu.value = false
}

const onEscape = (e) => {
  if (e.key !== 'Escape') return
  if (showStatusMenu.value) {
    showStatusMenu.value = false
    return
  }
  if (showHistory.value) showHistory.value = false
}

const moLichSu = async () => {
  if (!data.value) return
  showHistory.value = true
  historyLoading.value = true
  historyError.value = ''
  historyList.value = []
  try {
    historyList.value = await getInvoiceHistory(data.value.id)
  } catch (e) {
    historyError.value = e.message || 'Không tải được lịch sử thao tác'
  } finally {
    historyLoading.value = false
  }
}

const dongLichSu = () => {
  showHistory.value = false
}

const tienHang = computed(() =>
  (data.value?.chiTiet || []).reduce(
    (sum, l) => sum + (Number(l.thanhTien) || 0),
    0,
  ),
)

const printZoom = computed(() => {
  const lines = data.value?.chiTiet || []
  const estimatedHeight = 500 + lines.reduce((height, line) => {
    const descriptionLength = `${line.tenSanPham || ''} ${line.maSanPhamChiTiet || ''}`.length
    return height + 38 + (descriptionLength > 48 ? 15 : 0)
  }, 0)
  return Math.min(1, Math.max(0.5, 1050 / estimatedHeight))
})

const coGiamGia = computed(() => {
  const d = data.value
  if (!d) return false
  return (Number(d.tienGiam) || 0) > 0 || !!d.tenGiamGiaUngDung || !!d.tenPhieuGiamGia
})

const tenGiamGia = computed(() => {
  const d = data.value
  if (!d) return ''
  return d.tenGiamGiaUngDung || d.tenPhieuGiamGia || 'Không áp dụng'
})

const chot = (v) => v !== null && v !== undefined && v !== ''

const thongTinPhieu = computed(() => {
  const d = data.value
  if (!d) return ''
  const parts = []
  if (chot(d.maPhieuGiamGia)) parts.push(d.maPhieuGiamGia)
  const ten = d.tenGiamGiaUngDung || d.tenPhieuGiamGia
  if (chot(ten)) parts.push(ten)
  if (chot(d.loaiGiamGia) && d.giaTriGiam !== null && d.giaTriGiam !== undefined) {
    parts.push(d.loaiGiamGia === 'PERCENT' ? `${d.giaTriGiam}%` : formatVnd(d.giaTriGiam))
  }
  return parts.join(' · ') || 'Không áp dụng'
})

const timKiemSp = ref('')
const locMau = ref('')
const locKichCo = ref('')

const mauOptions = computed(() => {
  const set = new Set()
  for (const l of data.value?.chiTiet || []) if (l.tenMau) set.add(l.tenMau)
  return [...set]
})

const kichCoOptions = computed(() => {
  const set = new Set()
  for (const l of data.value?.chiTiet || []) if (l.tenKichCo) set.add(l.tenKichCo)
  return [...set]
})

const mauLocOptions = computed(() => [
  { value: '', label: 'Tất cả màu sắc' },
  ...mauOptions.value.map((m) => ({ value: m, label: m })),
])

const kichCoLocOptions = computed(() => [
  { value: '', label: 'Tất cả kích cỡ' },
  ...kichCoOptions.value.map((k) => ({ value: k, label: k })),
])

const chiTietLoc = computed(() => {
  let list = data.value?.chiTiet || []
  const q = timKiemSp.value.trim().toLowerCase()
  if (q) {
    list = list.filter(
      (l) =>
        (l.tenSanPham || '').toLowerCase().includes(q) ||
        (l.maSanPhamChiTiet || '').toLowerCase().includes(q),
    )
  }
  if (locMau.value) list = list.filter((l) => l.tenMau === locMau.value)
  if (locKichCo.value) list = list.filter((l) => l.tenKichCo === locKichCo.value)
  return list
})

const API_V1 = '/api/v1'
const DEFAULT_SHOE_IMG = 'https://images.unsplash.com/photo-1542291026-7eec264c27ff?w=160&auto=format&fit=crop&q=80'
const variantInfoMap = ref({})

const COLOR_HEX_FALLBACK = {
  'đen': '#111827',
  'trắng': '#f8fafc',
  'đỏ': '#ef4444',
  'xanh': '#2563eb',
  'xanh dương': '#2563eb',
  'xanh navy': '#1e3a8a',
  'xanh lá': '#16a34a',
  'vàng': '#eab308',
  'xám': '#64748b',
  'ghi': '#64748b',
  'nâu': '#78350f',
  'hồng': '#ec4899',
  'tím': '#9333ea',
  'cam': '#f97316',
  'kem': '#fef3c7',
  'be': '#e7e5e4',
}

const getLineVariant = (line) => {
  if (!line) return null
  if (line.idSanPhamChiTiet && variantInfoMap.value[line.idSanPhamChiTiet]) {
    return variantInfoMap.value[line.idSanPhamChiTiet]
  }
  if (line.maSanPhamChiTiet && variantInfoMap.value[line.maSanPhamChiTiet]) {
    return variantInfoMap.value[line.maSanPhamChiTiet]
  }
  return null
}

const getLineImage = (line) => {
  if (!line) return DEFAULT_SHOE_IMG
  if (line._imgBroken) return DEFAULT_SHOE_IMG
  const v = getLineVariant(line)
  const rawImg = line.hinhAnh || line.img || v?.img || ''
  if (rawImg && String(rawImg).trim()) {
    return String(rawImg).trim()
  }
  return DEFAULT_SHOE_IMG
}

const onLineImgError = (line, event) => {
  if (line) line._imgBroken = true
  if (event?.target && event.target.src !== DEFAULT_SHOE_IMG) {
    event.target.src = DEFAULT_SHOE_IMG
  }
}

const getLineColorHex = (line) => {
  const v = getLineVariant(line)
  if (v?.colorHex && String(v.colorHex).startsWith('#')) return v.colorHex
  if (line?.maMau && String(line.maMau).startsWith('#')) return line.maMau
  const name = String(line?.tenMau || '').trim().toLowerCase()
  return COLOR_HEX_FALLBACK[name] || '#64748b'
}

const getLineOriginalUnit = (line) => {
  if (!line) return 0
  const v = getLineVariant(line)
  return Number(line.giaGoc || v?.price || v?.giaBan || 0)
}

const getLineUnitPrice = (line) => {
  if (!line) return 0
  if (line.donGia !== undefined && line.donGia !== null) {
    return Number(line.donGia)
  }
  const qty = Number(line.soLuong || 1)
  return qty > 0 ? Number(line.thanhTien || 0) / qty : 0
}

const getLineOriginalTotal = (line) => {
  if (!line) return 0
  const origUnit = getLineOriginalUnit(line)
  const qty = Number(line.soLuong || 1)
  return origUnit * qty
}

const sendingEmail = ref(false)

const customerEmail = computed(() => {
  return khInfo.value?.email || data.value?.emailKhachHang || ''
})

const handleResendEmail = async () => {
  const email = customerEmail.value?.trim()
  if (!email) {
    notifyWarning('Thiếu email', 'Khách hàng chưa có địa chỉ email để gửi thông tin đơn hàng.')
    return
  }
  const ma = data.value?.maHoaDon || `#${data.value?.id}`
  const ok = await notifyConfirm(
    'Xác nhận gửi lại email',
    `Gửi lại thông tin chi tiết đơn hàng "${ma}" tới địa chỉ email "${email}"?`,
    'Gửi email',
    'Hủy bỏ'
  )
  if (!ok) return
  sendingEmail.value = true
  try {
    await resendInvoiceEmail(data.value.id, email)
    notifySuccess('Gửi email thành công!', `Đã gửi lại thông tin đơn hàng tới ${email}`)
  } catch (err) {
    console.error('Error resending email:', err)
    notifyError('Gửi email thất bại', err.message || 'Không thể gửi email đến khách hàng.')
  } finally {
    sendingEmail.value = false
  }
}

const toTenLoaiDon = (loai) => {
  if (!loai) return 'Tại quầy'
  if (loai === 'TAI_QUAY' || loai === 'Tại quầy') return 'Tại quầy'
  if (loai === 'ONLINE' || loai === 'Online') return 'Online'
  return loai
}

const hinhThucNhanText = computed(() => {
  if (
    data.value?.diaChiNhanHang?.trim() ||
    Number(data.value?.phiVanChuyen) > 0 ||
    data.value?.loaiDon === 'Online' ||
    data.value?.loaiDon === 'ONLINE'
  ) {
    return 'Giao hàng tận nơi'
  }
  return 'Nhận tại quầy'
})

const getLineDiscountBadge = (line) => {
  if (!line) return null
  const v = getLineVariant(line)
  const origUnit = Number(line.giaGoc || v?.price || v?.giaBan || 0)
  const soldUnit = Number(line.donGia || 0)

  // 1. Ưu tiên % giảm giữa giá gốc biến thể và đơn giá bán trong hóa đơn
  if (origUnit > soldUnit && soldUnit > 0) {
    const pct = Math.round(((origUnit - soldUnit) / origUnit) * 100)
    if (pct > 0) return `-${pct}%`
  }

  // 2. Nếu biến thể có % giảm từ đợt khuyến mãi
  if (line.phanTramGiam && Number(line.phanTramGiam) > 0) {
    return `-${Math.round(Number(line.phanTramGiam))}%`
  }
  if (v?.phanTramGiam && Number(v.phanTramGiam) > 0) {
    return `-${Math.round(Number(v.phanTramGiam))}%`
  }
  if (v?.discount && v.discount !== '-') {
    const dStr = String(v.discount).trim()
    return dStr.startsWith('-') ? dStr : `-${dStr}`
  }

  return null
}

const enrichInvoiceLinesWithVariantData = async (lines) => {
  if (!Array.isArray(lines) || lines.length === 0) return
  const map = { ...variantInfoMap.value }

  await Promise.allSettled(
    lines.map(async (line) => {
      try {
        let variant = null
        if (line.idSanPhamChiTiet) {
          const res = await fetch(`${API_V1}/san-pham-chi-tiet/${line.idSanPhamChiTiet}`)
          if (res.ok) {
            variant = await res.json()
          }
        }
        if (!variant && line.maSanPhamChiTiet) {
          const res = await fetch(`${API_V1}/san-pham-chi-tiet?search=${encodeURIComponent(line.maSanPhamChiTiet)}&size=5`)
          if (res.ok) {
            const pageData = await res.json()
            if (Array.isArray(pageData?.content) && pageData.content.length > 0) {
              variant = pageData.content.find(p => p.maCtsp === line.maSanPhamChiTiet) || pageData.content[0]
            }
          }
        }

        if (variant && !variant.img && variant.idSanPham) {
          try {
            const sibRes = await fetch(`${API_V1}/san-pham-chi-tiet/by-san-pham/${variant.idSanPham}`)
            if (sibRes.ok) {
              const siblings = await sibRes.json()
              if (Array.isArray(siblings)) {
                const withImg = siblings.find(s => s.img && String(s.img).trim())
                if (withImg) variant.img = withImg.img
              }
            }
          } catch {
            // Ảnh biến thể là dữ liệu bổ sung; vẫn hiển thị dòng hóa đơn hiện có.
          }
        }

        if (variant) {
          if (line.idSanPhamChiTiet) map[line.idSanPhamChiTiet] = variant
          if (line.maSanPhamChiTiet) map[line.maSanPhamChiTiet] = variant
        }
      } catch {
        // Tiếp tục dựng hóa đơn nếu một biến thể không tải được dữ liệu bổ sung.
      }
    })
  )

  variantInfoMap.value = map
}

const load = async (silent = false) => {
  const id = route.params.id
  if (!/^\d+$/.test(String(id))) {
    error.value = `ID hóa đơn không hợp lệ: ${id}`
    loading.value = false
    return
  }
  if (!silent) {
    loading.value = true
    error.value = ''
    data.value = null
    khInfo.value = null
    qrDataUrl.value = ''
    qrReady.value = false
  }
  try {
    const freshInvoice = await getInvoice(id)
    data.value = freshInvoice
    loading.value = false

    // Tải các thông tin làm giàu dữ liệu bất đồng bộ (không chặn hiển thị ban đầu)
    enrichInvoiceLinesWithVariantData(freshInvoice?.chiTiet || [])
    if (freshInvoice?.idKhachHang && (!silent || !khInfo.value)) {
      getCustomer(freshInvoice.idKhachHang)
        .then((res) => { khInfo.value = res })
        .catch(() => { khInfo.value = null })
    }
    lichSuKetThuc.value = freshInvoice?.lichSu || []
    if (!lichSuKetThuc.value.length) {
      getInvoiceHistory(freshInvoice.id)
        .then((res) => { lichSuKetThuc.value = res || [] })
        .catch(() => { lichSuKetThuc.value = [] })
    }
    if (!silent) {
      genQr()
    }
  } catch (e) {
    if (!silent) {
      error.value = e.message || 'Không tải được chi tiết hóa đơn'
    } else {
      notifyError('Lỗi cập nhật', e.message || 'Không thể đồng bộ dữ liệu mới')
    }
    loading.value = false
    return
  }
}

const inHoaDon = async () => {
  if (!qrReady.value) {
    const ok = await genQr()
    if (!ok) {
      const tietKiem = await notifyConfirm(
        'Không tạo được mã QR',
        'Bạn vẫn muốn in hóa đơn mà không có mã QR?',
        'In không có QR',
        'Hủy in',
      )
      if (!tietKiem) return
    }
  }
  await nextTick()
  window.print()
}

const taiPdfHienTai = async () => {
  if (!data.value) return
  const ma = data.value.maHoaDon || `HD${data.value.id}`
  try {
    await nextTick()
    await taoVaTaiPdf(printSheetRef.value, `${ma}.pdf`)
  } catch (e) {
    notifyError(
      'Tải PDF thất bại',
      `${e?.message || 'Không tạo được file PDF'}. Trạng thái hóa đơn không bị ảnh hưởng; có thể dùng nút "In hóa đơn".`,
    )
  }
}

watch(() => route.params.id, load)
onMounted(async () => {
  getDangMo().then((res) => { activeShift.value = res }).catch(() => {})
  await load()
  document.addEventListener('click', onDocClick, true)
  document.addEventListener('keydown', onEscape)
  if (route.query.autoPrint === 'true') {
    setTimeout(() => {
      inHoaDon()
    }, 400)
  }
})
onBeforeUnmount(() => {
  document.removeEventListener('click', onDocClick, true)
  document.removeEventListener('keydown', onEscape)
})
</script>

<template>
  <div class="inv-detail">
    <div class="inv-top-bar">
      <nav class="inv-crumb" aria-label="Breadcrumb">
        <router-link class="crumb-link" to="/hoa-don">Hóa đơn</router-link>
        <span class="crumb-sep">/</span>
        <span class="crumb-current">Chi tiết hóa đơn</span>
      </nav>
      <div class="inv-top-actions">
        <button class="btn-top-nav" type="button" @click="router.push('/ban-hang')">
          ← Quay lại bán hàng tại quầy
        </button>
        <button class="btn-top-nav" type="button" @click="router.push('/hoa-don')">
          ← Danh sách hóa đơn
        </button>
      </div>
    </div>

    <!-- Header Thông tin tổng quan đơn hàng -->
    <div v-if="data" class="inv-header-banner-card">
      <div class="banner-grid">
        <!-- Cột 1 -->
        <div class="banner-col">
          <div class="banner-row">
            <span class="banner-lbl">Mã Đơn Hàng:</span>
            <span class="banner-val val-code">{{ data.maHoaDon }}</span>
          </div>
          <div class="banner-row">
            <span class="banner-lbl">Cập Nhật Gần Nhất:</span>
            <span class="banner-val">{{ formatDateTime(data.ngayCapNhat || data.ngayTao) }}</span>
          </div>
        </div>

        <!-- Cột 2 -->
        <div class="banner-col has-divider">
          <div class="banner-row">
            <span class="banner-lbl">Ngày Tạo:</span>
            <span class="banner-val">{{ formatDateTime(data.ngayTao) }}</span>
          </div>
          <div class="banner-row">
            <span class="banner-lbl">Loại đơn:</span>
            <span class="banner-pill-type" :class="loaiDonInfo.badgeClass">
              <svg v-if="loaiDonInfo.icon === 'store'" width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                <path d="M3 9l9-7 9 7v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"></path>
                <polyline points="9 22 9 12 15 12 15 22"></polyline>
              </svg>
              <svg v-else-if="loaiDonInfo.icon === 'truck'" width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                <rect x="1" y="3" width="15" height="13"></rect>
                <polygon points="16 8 20 8 23 11 23 16 16 16 16 8"></polygon>
                <circle cx="5.5" cy="18.5" r="2.5"></circle>
                <circle cx="18.5" cy="18.5" r="2.5"></circle>
              </svg>
              <svg v-else width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                <circle cx="12" cy="12" r="10"></circle>
                <line x1="2" y1="12" x2="22" y2="12"></line>
                <path d="M12 2a15.3 15.3 0 0 1 4 10 15.3 15.3 0 0 1-4 10 15.3 15.3 0 0 1-4-10 15.3 15.3 0 0 1 4-10z"></path>
              </svg>
              <span>{{ loaiDonInfo.label }}</span>
            </span>
          </div>
        </div>

        <!-- Cột 3 -->
        <div class="banner-col">
          <div class="banner-row">
            <span class="banner-lbl">Tạo bởi:</span>
            <span class="banner-val val-creator">{{ data.maNhanVien || data.tenNhanVien || (data.maLoaiDon === 'ONLINE' ? 'Chưa tiếp nhận' : '—') }}</span>
          </div>
          <div class="banner-row">
            <span class="banner-lbl">Hình thức nhận:</span>
            <span class="banner-val">{{ hinhThucNhanText }}</span>
          </div>
        </div>
      </div>
    </div>

    <section v-if="loading" class="state-card">
      <div class="state-box">Đang tải dữ liệu...</div>
    </section>

    <section v-else-if="error" class="state-card">
      <div class="state-box is-error">
        <p class="state-msg">{{ error }}</p>
        <button class="btn btn-ghost" type="button" @click="router.push('/hoa-don')">
          ← Quay lại danh sách
        </button>
      </div>
    </section>

    <div v-else-if="data" class="inv-layout">
      <div class="inv-print-area">
        <article ref="printSheetRef" class="invoice-print-sheet print-only" :style="{ '--receipt-zoom': printZoom }">
          <header class="receipt-header">
            <div class="receipt-header-top">
              <div class="receipt-brand-block">
                <div class="receipt-brand">POLY<span>SHOES</span></div>
                <p class="receipt-tagline">Thời trang &amp; phong cách</p>
              </div>
              <div v-if="qrDataUrl" class="receipt-qr-block">
                <img class="qr-img" :src="qrDataUrl" alt="Mã QR hóa đơn" />
                <p class="qr-code">{{ data.maHoaDon }}</p>
              </div>
            </div>
            <h1>HÓA ĐƠN BÁN HÀNG</h1>
            <p class="receipt-code">Mã hóa đơn <strong>{{ data.maHoaDon }}</strong></p>
          </header>

          <section class="receipt-meta">
            <div><span>Ngày tạo</span><strong>{{ formatDateTime(data.ngayTao) }}</strong></div>
            <div><span>Loại đơn</span><strong>{{ data.loaiDon || '—' }}</strong></div>
            <div><span>Trạng thái</span><strong>{{ data.trangThai || '—' }}</strong></div>
            <div><span>Nhân viên</span><strong>{{ data.tenNhanVien || '—' }}</strong></div>
          </section>

          <section class="receipt-customer">
            <h2>Thông tin khách hàng</h2>
            <p><span>Khách hàng</span><strong>{{ data.tenKhachHang || 'Khách lẻ' }}</strong></p>
            <p><span>Điện thoại</span><strong>{{ data.soDienThoaiKhachHang || '—' }}</strong></p>
            <p><span>Địa chỉ</span><strong>{{ data.diaChiNhanHang || '—' }}</strong></p>
            <p v-if="data.ghiChu"><span>Ghi chú</span><strong>{{ data.ghiChu }}</strong></p>
          </section>

          <table class="receipt-table">
            <thead>
              <tr>
                <th class="receipt-index">#</th>
                <th>Sản phẩm</th>
                <th class="receipt-number">Đơn giá</th>
                <th class="receipt-number">SL</th>
                <th class="receipt-number">Thành tiền</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="(line, i) in data.chiTiet || []" :key="line.id || i">
                <td class="receipt-index">{{ i + 1 }}</td>
                <td>
                  <strong>{{ line.tenSanPham || 'Sản phẩm' }}</strong>
                  <small>{{ line.maSanPhamChiTiet || '—' }}<template v-if="line.tenMau || line.tenKichCo"> · {{ [line.tenMau, line.tenKichCo].filter(Boolean).join(' / ') }}</template></small>
                </td>
                <td class="receipt-number">{{ formatVnd(line.donGia) }}</td>
                <td class="receipt-number">{{ line.soLuong }}</td>
                <td class="receipt-number">{{ formatVnd(line.thanhTien) }}</td>
              </tr>
              <tr v-if="!(data.chiTiet || []).length"><td colspan="5" class="receipt-empty">Không có sản phẩm</td></tr>
            </tbody>
          </table>

          <section class="receipt-totals">
            <p><span>Tiền hàng</span><strong>{{ formatVnd(tienHang) }}</strong></p>
            <p v-if="coGiamGia"><span>Giảm giá <small v-if="data.maPhieuGiamGia">({{ data.maPhieuGiamGia }})</small></span><strong>− {{ formatVnd(data.tienGiam) }}</strong></p>
            <p v-if="Number(data.phiVanChuyen) > 0"><span>Phí vận chuyển</span><strong>{{ formatVnd(data.phiVanChuyen) }}</strong></p>
            <p class="receipt-grand-total"><span>Tổng thanh toán</span><strong>{{ formatVnd(data.tienSauGiamGia) }}</strong></p>
            <p><span>Thanh toán</span><strong>{{ data.tenPhuongThucThanhToan || '—' }}</strong></p>
          </section>

          <footer class="receipt-footer">
            <div class="receipt-signatures"><span>Khách hàng<br><small>(Ký, ghi rõ họ tên)</small></span><span>Người bán hàng<br><small>(Ký, ghi rõ họ tên)</small></span></div>
            <strong>Cảm ơn quý khách và hẹn gặp lại!</strong>
            <small>Hóa đơn được in từ hệ thống quản lý PolyShoes.</small>
          </footer>
        </article>
        <div class="print-head print-only">
          <h2>PolyShoes — Hóa đơn {{ data.maHoaDon }}</h2>
          <p>Ngày tạo: {{ formatDateTime(data.ngayTao) }}</p>
        </div>

        <div class="main-col">
          <section class="card status-card">
            <div class="card-head">
              <span class="card-icon">
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
                  <rect x="4" y="3" width="16" height="18" rx="2" />
                  <path d="M8 8h8M8 12h8M8 16h5" />
                </svg>
              </span>
              <h3 class="card-title">Trạng thái đơn hàng</h3>
              <span class="inv-pill" :class="pillClass(data.trangThai)">{{ data.trangThai }}</span>
              <button class="status-history-link" type="button" @click="moLichSu">
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
                  <circle cx="12" cy="12" r="9" />
                  <path d="M12 7v5l3 2" />
                </svg>
                Lịch sử thao tác
              </button>
            </div>

            <div v-if="isTerminal" class="terminal-box">
              <span class="terminal-icon">
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
                  <circle cx="12" cy="12" r="9" />
                  <path d="M12 7v6M12 16.5v.5" />
                </svg>
              </span>
              <div class="terminal-text">
                <strong>{{ data.trangThai }}</strong>
                <span>
                  {{ formatDateTime(data.ngayCapNhat) }}
                  <template v-if="chot(data.nguoiCapNhat)"> • {{ data.nguoiCapNhat }}</template>
                </span>
              </div>
            </div>

            <div class="stepper">
                <div
                  v-for="(s, i) in visibleSteps"
                  :key="s"
                  class="stepper-step"
                  :class="{
                    'is-done': laDaQua(s),
                    'is-active': laTrangThaiHienTai(s),
                    'is-fail':
                      s === 'Giao hàng thất bại' ||
                      s === 'Đã hủy' ||
                      s === 'Đã hoàn tiền',
                    'is-next': laTrangThaiTiepTheo(s) && !laDaQua(s),
                    'is-clickable': laTrangThaiTiepTheo(s) && !laDaQua(s),
                  }"
                  :title="
                    laTrangThaiTiepTheo(s)
                      ? `Bấm để xác nhận chuyển sang: ${nhanBuoc(s)}`
                      : (laTrangThaiHienTai(s) ? 'Trạng thái hiện tại' : (laDaQua(s) ? 'Đã hoàn thành' : nhanBuoc(s)))
                  "
                  @click="handleStepClick(s)"
                >
                  <span class="stepper-node">
                    <svg
                      v-if="
                        s === 'Giao hàng thất bại' ||
                        s === 'Đã hủy' ||
                        s === 'Đã hoàn tiền'
                      "
                      viewBox="0 0 24 24"
                      fill="none"
                      stroke="currentColor"
                      stroke-width="2"
                      stroke-linecap="round"
                      stroke-linejoin="round"
                    >
                      <circle cx="12" cy="12" r="9" />
                      <path d="M15 9l-6 6M9 9l6 6" />
                    </svg>
                    <svg v-else-if="s === 'Chờ thanh toán' || s === 'Chờ xác nhận'" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                      <circle cx="12" cy="12" r="9" />
                      <path d="M12 7v5l3 2" />
                    </svg>
                    <svg v-else-if="s === 'Đã xác nhận'" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                      <path d="M9 11l2.5 2.5L16 8" />
                      <rect x="4" y="4" width="16" height="16" rx="3" />
                    </svg>
                    <svg v-else-if="s === 'Chờ giao hàng'" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                      <path d="M3 8l9-4 9 4v8l-9 4-9-4V8z" />
                      <path d="M3 8l9 4 9-4M12 12v8" />
                    </svg>
                    <svg v-else-if="s === 'Đang giao hàng'" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                      <path d="M3 7h11v9H3zM14 10h4l3 3v3h-7" />
                      <circle cx="7" cy="18" r="2" />
                      <circle cx="17" cy="18" r="2" />
                    </svg>
                    <svg v-else viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                      <path d="M12 3l2.5 5 5.5.8-4 3.9.9 5.5L12 16.5 7.1 18.2l.9-5.5-4-3.9L9.5 8z" />
                    </svg>
                  </span>
                  <span class="stepper-label">{{ nhanBuoc(s) }}</span>
                  <span v-if="i === 0" class="stepper-time">{{ formatDateTime(data.ngayTao) }}</span>
                  <span v-else-if="laTrangThaiHienTai(s) && i > 0" class="stepper-time">
                    {{ thoiGianBuoc(s) || formatDateTime(data.ngayCapNhat) }}
                  </span>
                  <span v-else-if="laDaQua(s)" class="stepper-time stepper-done">
                    {{ thoiGianBuoc(s) || '✓ Hoàn thành' }}
                  </span>
                  <span v-else class="stepper-time">&nbsp;</span>
                </div>
              </div>

              <!-- Thanh button thao tác thay đổi trạng thái đơn hàng -->
              <div v-if="!isTerminal && tiepTheoList.length" class="status-action-bar">
                <div class="status-action-info">
                  <span v-if="data.ngayCapNhat" class="status-updated">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                      <circle cx="12" cy="12" r="10" />
                      <polyline points="12 6 12 12 16 14" />
                    </svg>
                    Cập nhật lần cuối: {{ formatDateTime(data.ngayCapNhat) }}
                    <template v-if="chot(data.nguoiCapNhat)"> • {{ data.nguoiCapNhat }}</template>
                  </span>
                </div>

                <div class="status-action-btns">
                  <span
                    v-if="laChoThanhToan"
                    class="inv-pill inv-pill-amber"
                    style="padding: 8px 12px; font-size: 13px;"
                  >
                    Đơn hàng đang chờ khách thanh toán. Sau khi thanh toán thành công mới có thể xác nhận đơn.
                  </span>
                  <!-- Nút chuyển bước tiếp theo chính (Action chính nổi bật) -->
                  <button
                    v-if="buocTiepTheoChinh"
                    class="btn-status-action btn-status-primary"
                    type="button"
                    :disabled="updatingStatus || isCheDoXem"
                    :title="isCheDoXem ? 'Chưa mở ca làm việc (chế độ xem)' : `Chuyển đơn hàng sang: ${buocTiepTheoChinh}`"
                    @click="chuyenTrangThai(buocTiepTheoChinh)"
                  >
                    <span v-if="updatingStatus" class="btn-spinner"></span>
                    <svg v-else width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round">
                      <path d="M5 12h14M12 5l7 7-7 7" />
                    </svg>
                    <span>{{ nhanHanhDongChinh(buocTiepTheoChinh) }}</span>
                  </button>

                  <!-- Nút sửa địa chỉ / ghi chú đơn hàng khi đang Chờ xác nhận -->
                  <button
                    v-if="laChoXacNhan && !isTerminal"
                    class="btn-status-action btn-sua-don"
                    type="button"
                    :disabled="updatingStatus || isCheDoXem"
                    :title="isCheDoXem ? 'Chưa mở ca làm việc (chế độ xem)' : 'Sửa địa chỉ nhận hàng và ghi chú khi đơn đang Chờ xác nhận'"
                    @click="router.push(`/hoa-don/${data.id}/sua`)"
                  >
                    <span>Sửa địa chỉ đơn hàng</span>
                  </button>

                  <!-- Các nút chuyển trạng thái phụ (Chờ hoàn tiền, Giao thất bại, Hủy) -->
                  <button
                    v-for="phu in cacBuocPhu"
                    :key="phu"
                    class="btn-status-action"
                    :class="classNutPhu(phu)"
                    type="button"
                    :disabled="updatingStatus || isCheDoXem"
                    :title="isCheDoXem ? 'Chưa mở ca làm việc (chế độ xem)' : `Chuyển sang: ${phu}`"
                    @click="phu === 'Đã hủy' ? huyDon() : chuyenTrangThai(phu)"
                  >
                    <svg v-if="phu === 'Chờ hoàn tiền' || phu === 'Đã hoàn tiền'" width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                      <path d="M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8" />
                      <path d="M3 3v5h5" />
                    </svg>
                    <svg v-else-if="phu === 'Giao hàng thất bại'" width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                      <circle cx="12" cy="12" r="10" />
                      <line x1="12" y1="8" x2="12" y2="12" />
                      <line x1="12" y1="16" x2="12.01" y2="16" />
                    </svg>
                    <svg v-else-if="phu === 'Đã hủy'" width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                      <circle cx="12" cy="12" r="10" />
                      <line x1="15" y1="9" x2="9" y2="15" />
                      <line x1="9" y1="9" x2="15" y2="15" />
                    </svg>
                    <svg v-else width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                      <polyline points="9 18 15 12 9 6" />
                    </svg>
                    <span>{{ nhanNutPhu(phu) }}</span>
                  </button>
                </div>
              </div>

              <!-- Nếu là đơn kết thúc (Đã hoàn thành / Đã hủy / Đã hoàn tiền) -->
              <p v-else-if="data.ngayCapNhat" class="status-updated">
                Cập nhật lần cuối: {{ formatDateTime(data.ngayCapNhat) }}
                <template v-if="chot(data.nguoiCapNhat)"> • {{ data.nguoiCapNhat }}</template>
              </p>
          </section>

          <div class="info-row">
            <section class="card info-card">
              <div class="card-head">
                <span class="card-icon">
                  <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
                    <circle cx="12" cy="8" r="4" />
                    <path d="M4 20c1.5-3.5 4.5-5 8-5s6.5 1.5 8 5" />
                  </svg>
                </span>
                <h3 class="card-title">Thông tin khách hàng</h3>
              </div>
              <div class="kv">
                <div class="kv-row">
                  <span class="kv-label">Tên khách hàng</span>
                  <span class="kv-value">{{ data.tenKhachHang || 'Khách lẻ' }}</span>
                </div>
                <div class="kv-row">
                  <span class="kv-label">Mã khách hàng</span>
                  <span class="kv-value">{{ khInfo?.maKhachHang || '—' }}</span>
                </div>
                <div class="kv-row">
                  <span class="kv-label">Số điện thoại</span>
                  <span class="kv-value">{{ data.soDienThoaiKhachHang || '—' }}</span>
                </div>
                <div class="kv-row">
                  <span class="kv-label">Email</span>
                  <div class="kv-value-with-btn">
                    <span class="kv-value kv-email-text">{{ customerEmail || '—' }}</span>
                    <button
                      v-if="customerEmail && customerEmail !== '—'"
                      class="btn-resend-email"
                      type="button"
                      :disabled="sendingEmail"
                      @click="handleResendEmail"
                      title="Gửi lại thông tin đơn hàng tới email khách hàng"
                    >
                      <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                        <path d="M4 4h16c1.1 0 2 .9 2 2v12c0 1.1-.9 2-2 2H4c-1.1 0-2-.9-2-2V6c0-1.1.9-2 2-2z"></path>
                        <polyline points="22,6 12,13 2,6"></polyline>
                      </svg>
                      <span>{{ sendingEmail ? 'Đang gửi...' : 'Gửi lại email' }}</span>
                    </button>
                  </div>
                </div>
              </div>
            </section>

            <section class="card info-card">
              <div class="card-head">
                <span class="card-icon">
                  <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
                    <path d="M12 21s7-5.5 7-11a7 7 0 1 0-14 0c0 5.5 7 11 7 11z" />
                    <circle cx="12" cy="10" r="2.5" />
                  </svg>
                </span>
                <h3 class="card-title">Thông tin giao hàng</h3>
              </div>
              <div class="kv">
                <div class="kv-row">
                  <span class="kv-label">Địa chỉ nhận hàng</span>
                  <span class="kv-value">{{ data.diaChiNhanHang || '—' }}</span>
                </div>
                <div class="kv-row">
                  <span class="kv-label">Loại đơn</span>
                  <span class="kv-value">{{ data.loaiDon || '—' }}</span>
                </div>
                <div class="kv-row">
                  <span class="kv-label">Ghi chú</span>
                  <span class="kv-value">{{ data.ghiChu || '—' }}</span>
                </div>
                <div class="kv-row">
                  <span class="kv-label">Nhân viên</span>
                  <span class="kv-value">{{ data.tenNhanVien || '—' }}</span>
                </div>
              </div>
            </section>
          </div>

          <section class="card products-card">
            <div class="card-head">
              <span class="card-icon">
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
                  <path d="M3 8l9-4 9 4v8l-9 4-9-4V8z" />
                  <path d="M3 8l9 4 9-4M12 12v8" />
                </svg>
              </span>
              <h3 class="card-title">Danh sách sản phẩm</h3>
              <span class="count-pill">{{ (data.chiTiet || []).length }} SP</span>
            </div>

            <div class="prod-filters">
              <div class="filter-search">
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                  <circle cx="11" cy="11" r="8" />
                  <path d="M21 21l-4.35-4.35" />
                </svg>
                <input v-model="timKiemSp" type="text" placeholder="Tìm theo tên hoặc SKU..." />
              </div>
              <SearchableSelect
                v-model="locMau"
                :options="mauLocOptions"
                value-key="value"
                label-key="label"
                placeholder="Tất cả màu sắc"
                search-placeholder="Tìm màu sắc..."
                style="width: auto; min-width: 160px"
                @change="(v) => { locMau = v ?? '' }" />
              <SearchableSelect
                v-model="locKichCo"
                :options="kichCoLocOptions"
                value-key="value"
                label-key="label"
                placeholder="Tất cả kích cỡ"
                search-placeholder="Tìm kích cỡ..."
                style="width: auto; min-width: 160px"
                @change="(v) => { locKichCo = v ?? '' }" />
            </div>

            <div class="table-wrap">
              <table class="prod-table">
                <thead>
                  <tr>
                    <th class="th-stt text-center">STT</th>
                    <th class="th-img text-center">Ảnh</th>
                    <th>Tên sản phẩm</th>
                    <th class="text-center">Màu sắc</th>
                    <th class="text-center">Kích cỡ</th>
                    <th class="text-center">Số lượng</th>
                    <th class="num">Đơn giá</th>
                    <th class="num">Thành tiền</th>
                  </tr>
                </thead>
                <tbody>
                  <tr v-if="!chiTietLoc.length">
                    <td colspan="8" class="empty">Không có dòng sản phẩm nào</td>
                  </tr>
                  <tr v-for="(line, i) in chiTietLoc" :key="line.id || i">
                    <td class="td-stt text-center">{{ i + 1 }}</td>
                    <td class="td-img text-center">
                      <div class="prod-thumb-wrap">
                        <img
                          :src="getLineImage(line)"
                          :alt="line.tenSanPham || 'Ảnh sản phẩm'"
                          class="prod-thumb-img"
                          @error="onLineImgError(line, $event)"
                        />
                        <span v-if="getLineDiscountBadge(line)" class="prod-img-discount-badge">
                          {{ getLineDiscountBadge(line) }}
                        </span>
                      </div>
                    </td>
                    <td>
                      <div class="p-name">{{ line.tenSanPham || '—' }}</div>
                      <div class="p-sku">{{ line.maSanPhamChiTiet || '—' }}</div>
                    </td>
                    <td class="text-center">
                      <div class="inv-color-cell">
                        <span class="inv-color-dot" :style="{ backgroundColor: getLineColorHex(line) }"></span>
                        <span>{{ line.tenMau || '—' }}</span>
                      </div>
                    </td>
                    <td class="text-center">
                      <span class="inv-size-pill">{{ line.tenKichCo || '—' }}</span>
                    </td>
                    <td class="text-center">
                      <span class="inv-qty-badge">{{ line.soLuong }}</span>
                    </td>
                    <td class="num">
                      <div class="inv-total-stack">
                        <span
                          class="strong inv-total-now"
                          :class="{ 'inv-total-discounted': getLineOriginalUnit(line) > getLineUnitPrice(line) && getLineUnitPrice(line) > 0 }"
                        >
                          {{ formatVnd(getLineUnitPrice(line)) }}
                        </span>
                        <span
                          v-if="getLineOriginalUnit(line) > getLineUnitPrice(line) && getLineUnitPrice(line) > 0"
                          class="inv-total-was"
                        >
                          {{ formatVnd(getLineOriginalUnit(line)) }}
                        </span>
                      </div>
                    </td>
                    <td class="num">
                      <div class="inv-total-stack">
                        <span
                          class="strong inv-total-now"
                          :class="{ 'inv-total-discounted': getLineOriginalTotal(line) > Number(line.thanhTien || 0) }"
                        >
                          {{ formatVnd(line.thanhTien) }}
                        </span>
                        <span
                          v-if="getLineOriginalTotal(line) > Number(line.thanhTien || 0)"
                          class="inv-total-was"
                        >
                          {{ formatVnd(getLineOriginalTotal(line)) }}
                        </span>
                      </div>
                    </td>
                  </tr>
                </tbody>
              </table>
            </div>
          </section>
        </div>

        <div class="side-col">
          <section class="card totals-card">
            <div class="card-head">
              <span class="card-icon">
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
                  <rect x="4" y="3" width="16" height="18" rx="2" />
                  <path d="M8 8h8M8 12h8M8 16h4" />
                </svg>
              </span>
              <h3 class="card-title">Tổng kết thanh toán</h3>
            </div>
            <div class="sum-rows">
              <div class="sum-row">
                <span>Tổng tiền hàng</span>
                <span>{{ formatVnd(tienHang) }}</span>
              </div>
              <div class="sum-row" v-if="data.tenDotGiamGia">
                <span>Đợt giảm giá <small class="text-muted">({{ data.tenDotGiamGia }})</small></span>
                <span class="sum-discount">Đã áp dụng</span>
              </div>
              <div class="sum-row" v-if="coGiamGia">
                <span class="d-inline-flex align-items-center gap-1">
                  <span>Phiếu giảm giá</span>
                  <span v-if="data.maPhieuGiamGia" class="voucher-badge" :title="tenGiamGia">
                    {{ data.maPhieuGiamGia }}
                  </span>
                </span>
                <span class="sum-discount">
                  − {{ formatVnd(data.tienGiam) }}
                </span>
              </div>
              <div class="sum-row" v-else>
                <span>Giảm giá</span>
                <span>− 0 ₫</span>
              </div>
              <div class="sum-row" v-if="Number(data.phiVanChuyen) > 0">
                <span>Phí vận chuyển</span>
                <span>+ {{ formatVnd(data.phiVanChuyen) }}</span>
              </div>
              <div class="sum-row sum-final">
                <span>Tổng tiền</span>
                <span class="sum-total">{{ formatVnd(data.tienSauGiamGia) }}</span>
              </div>
            </div>
          </section>

          <section class="card pay-card">
            <div class="card-head">
              <span class="card-icon">
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
                  <rect x="3" y="6" width="18" height="12" rx="2" />
                  <path d="M3 10h18" />
                </svg>
              </span>
              <h3 class="card-title">Lịch sử thanh toán</h3>
            </div>
            <div class="pay-row">
              <div class="pay-main">
                <span class="pay-label">Phương thức thanh toán</span>
                <strong>{{ data.tenPhuongThucThanhToan || '—' }}</strong>
              </div>
              <span class="inv-pill" :class="pillClass(payStatusOf(data))">
                {{ payStatusOf(data) }}
              </span>
            </div>
            <div class="pay-amount-row">
              <span class="pay-label">Số tiền</span>
              <span class="pay-amount">{{ formatVnd(data.tienSauGiamGia) }}</span>
            </div>
            <p class="pay-note">Lập đơn: {{ formatDateTime(data.ngayTao) }}</p>
          </section>

          <div class="side-actions">
            <button class="btn btn-primary" type="button" @click="inHoaDon">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
                <path d="M6 9V3h12v6M6 18H4a2 2 0 0 1-2-2v-4a2 2 0 0 1 2-2h16a2 2 0 0 1 2 2v4a2 2 0 0 1-2 2h-2" />
                <rect x="6" y="14" width="12" height="7" />
              </svg>
              In hóa đơn
            </button>
            <button
              v-if="coTheHuy && !isTerminal"
              class="btn btn-outline btn-huy-don"
              type="button"
              :disabled="updatingStatus || isCheDoXem"
              :title="isCheDoXem ? 'Chưa mở ca làm việc (đang ở chế độ xem)' : 'Hủy đơn'"
              @click="huyDon"
            >
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
                <circle cx="12" cy="12" r="10" />
                <path d="M15 9l-6 6M9 9l6 6" />
              </svg>
              {{ updatingStatus ? 'Đang xử lý...' : 'Hủy đơn' }}
            </button>

          </div>
        </div>
      </div>
    </div>

    <div v-if="showHistory" class="history-overlay" @click.self="dongLichSu">
      <div class="history-modal" role="dialog" aria-modal="true" aria-label="Lịch sử thao tác hóa đơn">
        <div class="history-head">
          <h3 class="history-title">
            Lịch sử thao tác
            <span v-if="data" class="history-code">{{ data.maHoaDon }}</span>
          </h3>
          <button class="history-close" type="button" aria-label="Đóng" @click="dongLichSu">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
              <path d="M18 6L6 18M6 6l12 12" />
            </svg>
          </button>
        </div>
        <div class="history-body">
          <section v-if="historyLoading" class="history-state">
            Đang tải lịch sử thao tác...
          </section>
          <section v-else-if="historyError" class="history-state is-error">
            <p>{{ historyError }}</p>
            <button class="btn btn-outline" type="button" @click="moLichSu">Thử lại</button>
          </section>
          <section v-else-if="!historyList.length" class="history-state">
            Chưa có lịch sử thao tác cho hóa đơn này.
          </section>
          <ol v-else class="history-timeline">
            <li v-for="row in historyList" :key="row.id" class="history-item">
              <span class="history-dot" aria-hidden="true"></span>
              <div class="history-content">
                <p class="history-transition">
                  <span v-if="row.trangThaiTruoc">{{ row.trangThaiTruoc }}</span>
                  <span v-else class="history-muted">—</span>
                  <span class="history-arrow">→</span>
                  <strong>{{ row.trangThaiSau }}</strong>
                </p>
                <div class="history-meta">
                  <span class="history-time">
                    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" class="history-meta-icon"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>
                    <time>{{ formatDateTime(row.thoiGian) }}</time>
                  </span>
                  <span class="history-actor">
                    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" class="history-meta-icon"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg>
                    <span>Người thao tác: <strong>{{ row.nguoiThaoTac || 'Hệ thống' }}</strong></span>
                  </span>
                </div>
                <p v-if="row.ghiChu" class="history-note">{{ row.ghiChu }}</p>
              </div>
            </li>
          </ol>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.inv-top-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 14px;
  flex-wrap: wrap;
}

.inv-top-actions {
  display: flex;
  align-items: center;
  gap: 10px;
}

.btn-top-nav {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 6px 14px;
  background: #ffffff;
  border: 1px solid #cbd5e1;
  border-radius: 6px;
  font-size: 13px;
  font-weight: 500;
  color: #334155;
  cursor: pointer;
  transition: all 0.15s ease;
}

.btn-top-nav:hover {
  background: #f8fafc;
  border-color: #94a3b8;
  color: #0f172a;
}

.inv-header-banner-card {
  background: #ffffff;
  border: 1px solid #e2e8f0;
  border-radius: 8px;
  padding: 16px 24px;
  margin-bottom: 18px;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.03);
}

.banner-grid {
  display: grid;
  grid-template-columns: 1.15fr 1fr 1.15fr;
  gap: 20px;
  align-items: center;
}

.banner-col {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.banner-col.has-divider {
  border-left: 1px solid #e2e8f0;
  padding-left: 20px;
}

.banner-row {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 13px;
}

.banner-lbl {
  color: #64748b;
  min-width: 135px;
  font-weight: 500;
}

.banner-val {
  color: #1e293b;
  font-weight: 600;
}

.banner-val.val-code {
  color: #1e3a8a;
  font-weight: 700;
}

.banner-val.val-creator {
  font-weight: 700;
  color: #0f172a;
}

.banner-pill-type {
  display: inline-flex;
  align-items: center;
  padding: 2px 9px;
  background: #f1f5f9;
  color: #475569;
  border: 1px solid #cbd5e1;
  border-radius: 4px;
  font-size: 11.5px;
  font-weight: 600;
}

@media (max-width: 900px) {
  .banner-grid {
    grid-template-columns: 1fr;
  }
  .banner-col.has-divider {
    border-left: none;
    padding-left: 0;
  }
}

.inv-crumb {
  display: flex;
  align-items: center;
  gap: 7px;
  font-size: 12.5px;
  color: #94a3b8;
  margin-bottom: 16px;
}

.crumb-link {
  color: #64748b;
  text-decoration: none;
  font-weight: 500;
}

.crumb-link:hover {
  color: #dc2626;
  text-decoration: underline;
}

.crumb-sep {
  color: #cbd5e1;
  font-weight: 500;
}

.crumb-current {
  color: #475569;
  font-weight: 600;
}

.inv-layout {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  gap: 16px;
  align-items: start;
}

.inv-print-area {
  display: flex;
  gap: 16px;
  align-items: flex-start;
  min-width: 0;
  max-width: 100%;
}

.main-col {
  flex: 1 1 0;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.side-col {
  flex: 0 0 340px;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.info-row {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 16px;
}

.side-actions {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.print-only {
  display: none;
}

.card {
  background: #fff;
  border: 1px solid #f1f5f9;
  border-radius: 14px;
  box-shadow: 0 4px 6px -1px rgba(0, 0, 0, 0.02), 0 2px 4px -2px rgba(0, 0, 0, 0.02);
  padding: 18px 20px;
  min-width: 0;
  max-width: 100%;
}

.card-head {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 9px;
  margin-bottom: 14px;
  min-width: 0;
}

.card-icon {
  width: 28px;
  height: 28px;
  border-radius: 8px;
  background: #fef2f2;
  color: #dc2626;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 auto;
}

.card-icon svg {
  width: 15px;
  height: 15px;
}

.card-title {
  font-size: 13.5px;
  font-weight: 700;
  color: #0f172a;
  margin: 0;
  flex: 1;
}

.inv-pill {
  display: inline-block;
  padding: 4px 12px;
  border-radius: 9999px;
  font-size: 12px;
  font-weight: 600;
  white-space: nowrap;
}

.inv-pill-green { background: #f0fdf4; color: #15803d; }
.inv-pill-red { background: #fef2f2; color: #dc2626; }
.inv-pill-amber { background: #fffbeb; color: #b45309; }
.inv-pill-teal { background: #f0fdfa; color: #0f766e; }
.inv-pill-gray { background: #f1f5f9; color: #64748b; }

.status-history-link {
  appearance: none;
  border: 0;
  background: transparent;
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 12px;
  font-weight: 600;
  color: #dc2626;
  cursor: pointer;
  white-space: nowrap;
  padding: 4px 6px;
  border-radius: 8px;
  transition: background 0.15s ease, color 0.15s ease;
}

.status-history-link:hover {
  background: #fef2f2;
  color: #b91c1c;
}

.status-history-link svg {
  width: 14px;
  height: 14px;
}

.stepper {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 4px;
  padding: 14px 6px 8px;
}

.stepper-step {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  position: relative;
  text-align: center;
  min-width: 0;
  background: none;
  border: none;
  padding: 0;
  font-family: inherit;
  cursor: default;
}

.stepper-step {
  cursor: default;
}

.stepper-step.is-clickable,
.stepper-step.is-next {
  cursor: pointer;
}

.stepper-step.is-clickable:hover .stepper-node,
.stepper-step.is-next:hover .stepper-node {
  background: #fef2f2 !important;
  border-color: #dc2626 !important;
  color: #dc2626 !important;
  box-shadow: 0 0 0 4px rgba(220, 38, 38, 0.18) !important;
  transform: scale(1.1) !important;
  transition: all 0.2s ease;
}

.stepper-step.is-clickable:hover .stepper-label,
.stepper-step.is-next:hover .stepper-label {
  color: #dc2626 !important;
  font-weight: 700 !important;
}

.stepper-step::before {
  content: '';
  position: absolute;
  top: 17px;
  right: 50%;
  width: 100%;
  height: 2px;
  background: #e2e8f0;
  z-index: 0;
}

.stepper-step:first-child::before {
  display: none;
}

.stepper-step.is-done::before,
.stepper-step.is-active::before,
.stepper-step.is-fail::before {
  background: #dc2626;
}

.stepper-node {
  position: relative;
  z-index: 1;
  width: 36px;
  height: 36px;
  border-radius: 50%;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  background: #f1f5f9;
  color: #94a3b8;
  border: 2px solid #e2e8f0;
  transition: background 0.2s, border-color 0.2s, color 0.2s, box-shadow 0.2s, transform 0.2s;
}

.stepper-node svg {
  width: 16px;
  height: 16px;
}

.stepper-step.is-done .stepper-node {
  background: #dc2626;
  border-color: #dc2626;
  color: #fff;
}

.stepper-step.is-active .stepper-node {
  background: #fff;
  border-color: #dc2626;
  color: #dc2626;
  box-shadow: 0 0 0 3px rgba(220, 38, 38, 0.12);
}

.stepper-step.is-fail .stepper-node {
  background: #dc2626;
  border-color: #dc2626;
  color: #fff;
  box-shadow: 0 0 0 3px rgba(220, 38, 38, 0.16);
}

.stepper-step.is-next .stepper-node {
  border-color: #e2e8f0;
  background: #f8fafc;
  color: #94a3b8;
}

.stepper-label {
  font-size: 11px;
  font-weight: 600;
  color: #475569;
  line-height: 1.25;
}

.stepper-step.is-done .stepper-label,
.stepper-step.is-active .stepper-label,
.stepper-step.is-fail .stepper-label {
  color: #1e293b;
}

.stepper-step.is-fail .stepper-label {
  color: #dc2626;
  font-weight: 700;
}

.stepper-step:not(.is-done):not(.is-active):not(.is-fail) .stepper-label {
  color: #94a3b8;
  font-weight: 500;
}

.stepper-time {
  font-size: 10px;
  color: #94a3b8;
  line-height: 1.3;
  white-space: nowrap;
}

.stepper-hint {
  color: #dc2626;
  font-weight: 600;
  font-size: 10px;
}

.stepper-done {
  color: #15803d;
  font-weight: 600;
  font-size: 10px;
}

.count-pill {
  background: #f1f5f9;
  color: #64748b;
  font-size: 11.5px;
  font-weight: 600;
  padding: 3px 9px;
  border-radius: 9999px;
  white-space: nowrap;
}

.prod-filters {
  display: flex;
  gap: 10px;
  margin-bottom: 14px;
  flex-wrap: wrap;
}

.filter-search {
  flex: 1 1 200px;
  display: flex;
  align-items: center;
  gap: 8px;
  border: 1px solid #e2e8f0;
  border-radius: 8px;
  padding: 0 11px;
  background: #f8fafc;
  transition: border-color 0.15s, background 0.15s;
}

.filter-search:focus-within {
  border-color: #dc2626;
  background: #fff;
}

.filter-search svg {
  width: 15px;
  height: 15px;
  color: #94a3b8;
  flex: 0 0 auto;
}

.filter-search input {
  border: none;
  outline: none;
  background: transparent;
  font-size: 13px;
  color: #1e293b;
  padding: 8px 0;
  width: 100%;
}

.filter-search input::placeholder {
  color: #94a3b8;
}

.btn-primary {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  height: 40px;
  padding: 0 18px;
  border: none;
  border-radius: 8px;
  background: linear-gradient(135deg, #dc2626 0%, #b91c1c 100%);
  color: #fff;
  font-size: 13.5px;
  font-weight: 600;
  cursor: pointer;
  transition: transform 0.15s, box-shadow 0.15s;
  box-shadow: 0 2px 6px rgba(220, 38, 38, 0.25);
}

.btn-primary:hover {
  transform: translateY(-1px);
  box-shadow: 0 4px 10px rgba(220, 38, 38, 0.3);
}

.btn-primary svg {
  width: 16px;
  height: 16px;
}

/* ===== Action Bar thay đổi trạng thái đơn hàng ===== */
.status-action-bar {
  margin-top: 18px;
  padding: 12px 16px;
  background: #f8fafc;
  border: 1px solid #e2e8f0;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px;
}

.status-action-info {
  display: flex;
  align-items: center;
}

.status-action-info .status-updated {
  margin-top: 0;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  color: #64748b;
  font-weight: 500;
}

.status-action-btns {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.btn-status-action {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  font-size: 13px;
  font-weight: 600;
  padding: 8px 18px;
  border-radius: 9px;
  cursor: pointer;
  transition: all 0.2s cubic-bezier(0.4, 0, 0.2, 1);
  border: 1px solid transparent;
  line-height: 1.4;
  white-space: nowrap;
}

.btn-status-action:hover:not(:disabled) {
  transform: translateY(-1px);
}

.btn-status-action:disabled {
  opacity: 0.55;
  cursor: not-allowed;
  transform: none;
}

/* Nút chính chuyển tiếp (Xác nhận, Giao GHN, Vận chuyển, v.v.) */
.btn-status-primary {
  background: linear-gradient(135deg, #d02a2a 0%, #b31f1f 100%);
  color: #fff;
  border-color: #b31f1f;
  box-shadow: 0 3px 10px rgba(208, 42, 42, 0.28);
}

.btn-status-primary:hover:not(:disabled) {
  background: linear-gradient(135deg, #be2222 0%, #9a1818 100%);
  box-shadow: 0 5px 14px rgba(208, 42, 42, 0.38);
}

/* Nút hoàn tiền */
.btn-status-refund {
  background: #fffbeb;
  color: #b45309;
  border-color: #fde68a;
}

.btn-status-refund:hover:not(:disabled) {
  background: #fef3c7;
  color: #92400e;
  border-color: #fcd34d;
}

/* Nút giao thất bại */
.btn-status-fail {
  background: #fef2f2;
  color: #dc2626;
  border-color: #fecaca;
}

.btn-status-fail:hover:not(:disabled) {
  background: #fee2e2;
  color: #b91c1c;
  border-color: #fca5a5;
}

/* Nút hủy đơn */
.btn-status-cancel {
  background: #f8fafc;
  color: #64748b;
  border-color: #cbd5e1;
}

.btn-status-cancel:hover:not(:disabled) {
  background: #f1f5f9;
  color: #334155;
  border-color: #94a3b8;
}

.btn-status-outline {
  background: #fff;
  color: #334155;
  border-color: #e2e8f0;
}

.btn-status-outline:hover:not(:disabled) {
  background: #f8fafc;
  border-color: #cbd5e1;
}

.btn-outline {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  height: 40px;
  padding: 0 18px;
  border-radius: 8px;
  border: 1px solid #e2e8f0;
  background: #fff;
  color: #475569;
  font-size: 13.5px;
  font-weight: 600;
  cursor: pointer;
  transition: background 0.15s, border-color 0.15s;
}

.btn-outline:hover {
  background: #f8fafc;
  border-color: #cbd5e1;
  color: #1e293b;
}

.btn-sua-don {
  border-color: #fde047;
  color: #ca8a04;
}

.btn-sua-don:hover {
  background: #fefce8;
  border-color: #eab308;
  color: #a16207;
}

.btn-edit-order {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  background: #eff6ff;
  border-color: #93c5fd;
  color: #1d4ed8;
}

.btn-edit-order:hover {
  background: #dbeafe;
  border-color: #60a5fa;
  color: #1e40af;
}

.btn-huy-don {
  border-color: #fecaca;
  color: #dc2626;
}

.btn-huy-don:hover {
  background: #fef2f2;
  border-color: #f87171;
  color: #b91c1c;
}

.btn-huy-don:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

.status-updated {
  margin-top: 10px;
  font-size: 11.5px;
  color: #94a3b8;
}

.terminal-box {
  display: flex;
  align-items: center;
  gap: 13px;
  background: #fef2f2;
  border: 1px solid #fecdd3;
  border-radius: 12px;
  padding: 16px 18px;
}

.terminal-icon {
  width: 42px;
  height: 42px;
  border-radius: 50%;
  background: #dc2626;
  color: #fff;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 auto;
}

.terminal-icon svg {
  width: 22px;
  height: 22px;
}

.terminal-text {
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.terminal-text strong {
  font-size: 15px;
  color: #dc2626;
}

.terminal-text span {
  font-size: 12px;
  color: #7f1d1d;
}

.kv {
  display: flex;
  flex-direction: column;
  gap: 11px;
}

.kv-value-with-btn {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.kv-email-text {
  font-weight: 600;
  color: #1e293b;
}

.btn-resend-email {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 4px 10px;
  background: #eff6ff;
  border: 1px solid #93c5fd;
  border-radius: 6px;
  color: #1d4ed8;
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.15s ease;
  box-shadow: 0 1px 2px rgba(29, 78, 216, 0.05);
}

.btn-resend-email:hover:not(:disabled) {
  background: #dbeafe;
  border-color: #60a5fa;
  color: #1e40af;
  box-shadow: 0 2px 5px rgba(29, 78, 216, 0.15);
}

.btn-resend-email:disabled {
  opacity: 0.6;
  cursor: wait;
}

.kv-row {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
  gap: 14px;
}

.kv-label {
  font-size: 12.5px;
  color: #94a3b8;
  flex: 0 0 auto;
}

.kv-value {
  font-size: 13px;
  color: #1e293b;
  font-weight: 500;
  text-align: right;
  word-break: break-word;
}

.sum-rows {
  display: flex;
  flex-direction: column;
  gap: 11px;
}

.sum-row {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
  gap: 12px;
  font-size: 13.5px;
  color: #475569;
}

.sum-row span:last-child {
  font-weight: 600;
  color: #0f172a;
}

.sum-discount {
  color: #15803d !important;
}

.sum-voucher {
  color: #1d4ed8 !important;
  font-size: 12.5px !important;
  text-align: right;
  word-break: break-word;
}

.voucher-badge {
  display: inline-flex;
  align-items: center;
  padding: 1px 7px;
  background: #eff6ff;
  color: #2563eb;
  border: 1px dashed #93c5fd;
  border-radius: 4px;
  font-size: 11.5px;
  font-weight: 700;
  letter-spacing: 0.3px;
  line-height: 1.4;
  vertical-align: middle;
}

.sum-final {
  border-top: 1px dashed #e2e8f0;
  padding-top: 11px;
  margin-top: 2px;
}

.sum-final span {
  font-size: 15px !important;
  font-weight: 700 !important;
}

.sum-final span:last-child {
  color: #dc2626 !important;
  font-size: 17px !important;
}

.pay-row {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 10px;
  padding-bottom: 10px;
  border-bottom: 1px solid #f1f5f9;
}

.pay-label {
  font-size: 11.5px;
  color: #94a3b8;
  display: block;
  margin-bottom: 2px;
}

.pay-main {
  display: flex;
  flex-direction: column;
  gap: 3px;
  min-width: 0;
}

.pay-main strong {
  font-size: 13.5px;
  color: #0f172a;
}

.pay-amount-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-top: 10px;
}

.pay-amount {
  font-size: 16px;
  font-weight: 700;
  color: #dc2626;
}

.pay-note {
  margin: 12px 0 0;
  font-size: 11px;
  color: #94a3b8;
  line-height: 1.5;
}

.status-menu-wrap {
  position: relative;
  width: 100%;
}

.status-menu-wrap > .btn {
  width: 100%;
  justify-content: space-between;
}

.status-menu {
  position: absolute;
  z-index: 40;
  top: calc(100% + 6px);
  left: 0;
  right: 0;
  background: #fff;
  border: 1px solid #fecdd3;
  border-radius: 10px;
  box-shadow: 0 12px 28px rgba(15, 23, 42, 0.12);
  overflow: hidden;
  display: flex;
  flex-direction: column;
}

.status-menu-item {
  appearance: none;
  border: 0;
  background: transparent;
  text-align: left;
  padding: 10px 14px;
  font-size: 13px;
  font-weight: 600;
  color: #0f172a;
  cursor: pointer;
  transition: background 0.15s ease, color 0.15s ease;
}

.status-menu-item:hover,
.status-menu-item:focus-visible {
  background: #fef2f2;
  color: #dc2626;
  outline: none;
}

.history-overlay {
  position: fixed;
  inset: 0;
  z-index: 80;
  background: rgba(15, 23, 42, 0.45);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 20px;
}

.history-modal {
  width: min(560px, 100%);
  max-height: min(80vh, 640px);
  background: #fff;
  border-radius: 14px;
  box-shadow: 0 24px 60px rgba(15, 23, 42, 0.22);
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.history-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 16px 18px;
  border-bottom: 1px solid #e2e8f0;
}

.history-title {
  margin: 0;
  font-size: 15px;
  font-weight: 700;
  color: #0f172a;
  display: flex;
  align-items: center;
  gap: 8px;
}

.history-code {
  font-size: 12px;
  font-weight: 700;
  color: #dc2626;
  background: #fef2f2;
  border: 1px solid #fecdd3;
  border-radius: 999px;
  padding: 3px 10px;
}

.history-close {
  appearance: none;
  border: 0;
  background: transparent;
  width: 30px;
  height: 30px;
  border-radius: 8px;
  display: grid;
  place-items: center;
  color: #64748b;
  cursor: pointer;
  transition: background 0.15s ease, color 0.15s ease;
}

.history-close:hover {
  background: #f1f5f9;
  color: #0f172a;
}

.history-close svg {
  width: 16px;
  height: 16px;
}

.history-body {
  padding: 16px 18px 20px;
  overflow-y: auto;
}

.history-state {
  margin: 0;
  padding: 22px 12px;
  text-align: center;
  font-size: 13px;
  color: #64748b;
}

.history-state.is-error {
  color: #dc2626;
}

.history-state .btn {
  margin-top: 10px;
}

.history-timeline {
  list-style: none;
  margin: 0;
  padding: 0 0 0 18px;
  position: relative;
}

.history-timeline::before {
  content: '';
  position: absolute;
  left: 4px;
  top: 6px;
  bottom: 6px;
  width: 2px;
  background: #fecdd3;
}

.history-item {
  position: relative;
  padding: 0 0 16px 10px;
}

.history-item:last-child {
  padding-bottom: 0;
}

.history-dot {
  position: absolute;
  left: -18px;
  top: 4px;
  width: 10px;
  height: 10px;
  border-radius: 50%;
  background: #dc2626;
  border: 2px solid #fff;
  box-shadow: 0 0 0 2px #fecdd3;
}

.history-transition {
  margin: 0;
  font-size: 13px;
  color: #0f172a;
  line-height: 1.5;
}

.history-transition strong {
  color: #dc2626;
}

.history-arrow {
  color: #94a3b8;
  margin: 0 6px;
}

.history-muted {
  color: #94a3b8;
}

.history-meta {
  margin: 6px 0 0;
  font-size: 11.5px;
  color: #64748b;
  display: flex;
  align-items: center;
  gap: 14px;
  flex-wrap: wrap;
}

.history-time,
.history-actor {
  display: inline-flex;
  align-items: center;
  gap: 5px;
}

.history-meta-icon {
  width: 13px;
  height: 13px;
  flex-shrink: 0;
  color: #94a3b8;
}

.history-actor strong {
  color: #1e293b;
  font-weight: 600;
}

.history-note {
  margin: 6px 0 0;
  font-size: 12px;
  color: #475569;
  background: #f8fafc;
  border-left: 3px solid #fecdd3;
  border-radius: 0 8px 8px 0;
  padding: 6px 10px;
  line-height: 1.5;
}

.table-wrap {
  overflow-x: auto;
}

.prod-table {
  width: 100%;
  border-collapse: collapse;
}

.prod-table th {
  font-size: 11.5px;
  font-weight: 700;
  color: #475569;
  text-transform: uppercase;
  letter-spacing: 0.04em;
  text-align: left;
  padding: 10px 12px;
  border-bottom: 1px solid #e2e8f0;
  background: #f8fafc;
}

.prod-table td {
  padding: 11px 12px;
  border-bottom: 1px solid #f1f5f9;
  font-size: 13px;
  color: #334155;
  vertical-align: middle;
}

.prod-table .num {
  text-align: right;
  white-space: nowrap;
}

.prod-table .strong {
  font-weight: 700;
}

.th-img {
  width: 68px;
  text-align: center !important;
}

.th-stt {
  width: 48px;
  text-align: center !important;
}

.td-stt {
  text-align: center !important;
  color: #94a3b8;
  font-size: 12px;
  font-weight: 600;
}

.td-img {
  width: 68px;
  text-align: center !important;
}

.prod-table .text-center {
  text-align: center !important;
}

.prod-thumb-wrap {
  position: relative;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 50px;
  height: 50px;
  border-radius: 10px;
  background: #f8fafc;
  border: 1px solid #e2e8f0;
}

.prod-thumb-img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  border-radius: 9px;
  display: block;
}

.prod-img-discount-badge {
  position: absolute;
  top: -5px;
  right: -7px;
  background: linear-gradient(135deg, #ef4444 0%, #dc2626 100%);
  color: #ffffff;
  font-size: 9.5px;
  font-weight: 800;
  padding: 2px 5px;
  border-radius: 5px;
  line-height: 1.15;
  box-shadow: 0 2px 5px rgba(220, 38, 38, 0.35);
  border: 1.5px solid #ffffff;
  pointer-events: none;
  z-index: 2;
  white-space: nowrap;
}

.inv-color-cell {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 7px;
  font-weight: 500;
  color: #334155;
}

.inv-color-dot {
  width: 12px;
  height: 12px;
  border-radius: 50%;
  border: 1px solid rgba(15, 23, 42, 0.16);
  flex-shrink: 0;
}

.inv-size-pill {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 32px;
  padding: 3px 9px;
  border-radius: 6px;
  background: #f1f5f9;
  border: 1px solid #e2e8f0;
  font-size: 12.5px;
  font-weight: 700;
  color: #1e293b;
}

.inv-qty-badge {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 28px;
  font-weight: 700;
  color: #0f172a;
}

.inv-total-stack {
  display: inline-flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 2px;
}

.inv-total-now {
  color: #334155;
  font-size: 13.5px;
  font-weight: 600;
}

.inv-total-now.inv-total-discounted {
  color: #020617;
  font-size: 14.5px;
  font-weight: 900;
  letter-spacing: -0.01em;
}

.inv-total-was {
  font-size: 11.5px;
  color: #94a3b8;
  text-decoration: line-through;
  font-weight: 500;
}

.p-name {
  font-weight: 700;
  color: #0f172a;
}

.p-sku {
  font-size: 11.5px;
  color: #94a3b8;
  margin-top: 2px;
}

.p-variant {
  font-size: 12.5px;
  color: #475569;
}

.empty {
  text-align: center;
  color: #94a3b8;
  padding: 22px 0 !important;
}

.btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  height: 42px;
  padding: 0 20px;
  border: none;
  border-radius: 8px;
  font-size: 13.5px;
  font-weight: 700;
  cursor: pointer;
  transition: all 0.2s cubic-bezier(0.4, 0, 0.2, 1);
}

.btn svg {
  width: 16px;
  height: 16px;
}

.btn-ghost {
  background: #ffffff;
  color: #475569;
  border: 1px solid #e2e8f0;
}

.btn-ghost:hover {
  background: #f8fafc;
  color: #0f172a;
}

.state-card {
  background: #fff;
  border: 1px solid #f1f5f9;
  border-radius: 14px;
  box-shadow: 0 4px 6px -1px rgba(0, 0, 0, 0.02), 0 2px 4px -2px rgba(0, 0, 0, 0.02);
  padding: 8px 20px;
}

.state-box {
  padding: 26px 0;
  text-align: center;
  color: #94a3b8;
  font-size: 13.5px;
}

.state-box.is-error .state-msg {
  color: #dc2626;
  font-weight: 600;
  margin-bottom: 10px;
}

@media (max-width: 1320px) {
  .inv-print-area {
    flex-direction: column;
    align-items: stretch;
  }

  .main-col {
    flex: 0 0 auto;
    width: 100%;
    max-width: 100%;
    min-width: 0;
  }

  .side-col {
    flex: 1 1 auto;
    width: 100%;
    min-width: 0;
  }

  .table-wrap {
    width: 100%;
    max-width: 100%;
    overflow-x: auto;
  }

  .kv,
  .kv-row,
  .kv-value {
    min-width: 0;
  }

  .kv-value {
    overflow-wrap: anywhere;
    word-break: break-word;
  }
}

@media (max-width: 980px) {
  .inv-layout {
    grid-template-columns: minmax(0, 1fr);
  }

  .inv-print-area {
    flex-direction: column;
  }

  .side-col {
    flex: 1 1 auto;
    width: 100%;
  }

  .info-row {
    grid-template-columns: 1fr;
  }

  .stepper {
    flex-wrap: wrap;
    gap: 12px;
  }

  .stepper-step {
    flex: 1 1 30%;
  }

  .stepper-step::before {
    display: none;
  }
}

.banner-pill-type.inv-type-pos {
  background: #eff6ff !important;
  color: #1d4ed8 !important;
  border-color: #bfdbfe !important;
}
.banner-pill-type.inv-type-pos-delivery {
  background: #fffbeb !important;
  color: #b45309 !important;
  border-color: #fde68a !important;
}
.banner-pill-type.inv-type-online {
  background: #f0fdf4 !important;
  color: #15803d !important;
  border-color: #bbf7d0 !important;
}

</style>

<style>
@media print {
  @page {
    size: A4 portrait;
    margin: 8mm;
  }

  body * {
    visibility: hidden !important;
  }

  .invoice-print-sheet,
  .invoice-print-sheet * {
    visibility: visible !important;
  }

  .inv-print-area {
    position: absolute;
    left: 0;
    top: 0;
    width: 100% !important;
    display: block !important;
  }

  .invoice-print-sheet {
    display: block !important;
    width: 100%;
    max-width: 180mm;
    margin: 0 auto;
    color: #202124;
    background: #fff;
    font-family: Arial, sans-serif;
    font-size: 9.5pt;
    line-height: 1.35;
    zoom: var(--receipt-zoom, 1);
  }

  .receipt-header {
    padding-bottom: 8px;
    border-bottom: 2px solid #222;
  }

  .receipt-header-top {
    display: flex;
    justify-content: space-between;
    align-items: flex-start;
  }

  .receipt-brand-block {
    flex: 1;
  }

  .receipt-brand {
    color: #c90016;
    font-size: 19pt;
    font-weight: 800;
    letter-spacing: 2px;
    margin: 0;
  }

  .receipt-brand span {
    color: #222;
  }

  .receipt-tagline {
    margin: 2px 0 0;
    color: #555;
    font-size: 8.5pt;
  }

  .receipt-qr-block {
    flex: 0 0 auto;
    text-align: right;
    margin-left: 10px;
  }

  .receipt-qr-block .qr-img {
    display: block;
    width: 95px;
    height: 95px;
    image-rendering: pixelated;
  }

  .receipt-qr-block .qr-code {
    margin: 2px 0 0;
    font-size: 7.5pt;
    font-weight: 700;
    letter-spacing: 0.5px;
    color: #444;
  }

  .receipt-header h1 {
    margin: 8px 0 2px;
    font-size: 14pt;
    letter-spacing: 1px;
    text-align: center;
  }

  .receipt-code {
    margin: 0;
    color: #444;
    text-align: center;
  }

  .receipt-code strong {
    font-size: 11pt;
    color: #c90016;
    letter-spacing: 0.5px;
  }

  .receipt-meta {
    display: grid;
    grid-template-columns: 1fr 1fr;
    gap: 3px 20px;
    padding: 8px 0;
    border-bottom: 1px solid #bbb;
  }

  .receipt-meta div,
  .receipt-customer p,
  .receipt-totals p {
    display: flex;
    justify-content: space-between;
    gap: 14px;
    margin: 0;
  }

  .receipt-meta span,
  .receipt-customer p span,
  .receipt-totals p span {
    color: #555;
  }

  .receipt-customer {
    padding: 8px 0;
    border-bottom: 1px solid #bbb;
  }

  .receipt-customer h2 {
    margin: 0 0 5px;
    font-size: 9pt;
    text-transform: uppercase;
  }

  .receipt-customer p + p {
    margin-top: 2px;
  }

  .receipt-customer p strong {
    text-align: right;
    overflow-wrap: anywhere;
  }

  .receipt-table {
    width: 100%;
    margin-top: 8px;
    border-collapse: collapse;
    table-layout: auto;
  }

  .receipt-table th {
    padding: 5px 4px;
    border-top: 1px solid #222;
    border-bottom: 1px solid #222;
    text-align: left;
    font-size: 8.5pt;
  }

  .receipt-table td {
    padding: 4px;
    border-bottom: 1px solid #ddd;
    vertical-align: top;
  }

  .receipt-table td strong,
  .receipt-table td small {
    display: block;
  }

  .receipt-table td small {
    margin-top: 1px;
    color: #555;
    font-size: 7.5pt;
  }

  .receipt-number {
    text-align: right !important;
    white-space: nowrap;
  }

  .receipt-index {
    width: 22px;
    text-align: center !important;
  }

  .receipt-empty {
    padding: 12px !important;
    text-align: center;
  }

  .receipt-totals {
    width: 72%;
    margin: 8px 0 0 auto;
  }

  .receipt-totals p {
    padding: 2px 0;
  }

  .receipt-totals p small {
    color: #666;
  }

  .receipt-grand-total {
    margin: 3px 0 !important;
    padding: 6px 0 !important;
    border-top: 1px solid #222;
    border-bottom: 1px solid #222;
    font-size: 11pt;
  }

  .receipt-grand-total strong {
    color: #b00014;
    font-size: 13pt;
  }

  .receipt-footer {
    margin-top: 12px;
    text-align: center;
  }

  .receipt-signatures {
    display: flex;
    justify-content: space-between;
    margin-bottom: 18px;
    text-align: center;
    font-weight: 700;
  }

  .receipt-signatures span {
    width: 40%;
  }

  .receipt-signatures small,
  .receipt-footer > small {
    color: #666;
    font-weight: 400;
  }

  .receipt-footer > strong,
  .receipt-footer > small {
    display: block;
  }

  .receipt-footer > strong {
    margin-bottom: 3px;
    font-size: 10pt;
  }

  .print-head,
  .inv-crumb,
  .main-col,
  .side-col,
  .status-card,
  .products-card,
  .state-card,
  .side-actions,
  .history-overlay {
    display: none !important;
  }
}
</style>
