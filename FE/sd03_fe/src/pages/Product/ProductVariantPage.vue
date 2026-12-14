<script setup>
import { ref, reactive, computed, watch, onMounted, onUnmounted } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import QRCode from 'qrcode'
import QuickAddModal from '@/components/QuickAddModal.vue'
import SearchableSelect from '@/components/SearchableSelect.vue'
import CurrencyInput from '@/components/CurrencyInput.vue'
import PaginationBar from '@/components/PaginationBar.vue'
import { notifySuccess, notifyWarning, notifyError, notifyDeleteConfirm, notifyConfirm } from '@/utils/notify'
import { formatNumber, formatVnd } from '@/utils/format'
import http, { API_ORIGIN } from '@/api/http'
import { getToken } from '@/utils/auth'
import { checkImageMagicBytes, compressImageToBase64 } from '@/utils/imageCompressor'

const router = useRouter()
const route = useRoute()
const API_BASE = `${API_ORIGIN}/api/v1`

const apiFetch = async (url, options = {}) => {
  const parsed = new URL(url, window.location.origin)
  const apiPath = `${parsed.pathname.replace(/^\/api/, '')}${parsed.search}`
  try {
    const response = await http.request({
      url: apiPath,
      method: options.method || 'GET',
      data: options.body ? JSON.parse(options.body) : undefined,
      signal: options.signal,
    })
    return { ok: true, status: response.status, json: async () => response.data }
  } catch (error) {
    return {
      ok: false,
      status: error.status || error.response?.status || 500,
      json: async () => error.response?.data || { message: error.message },
    }
  }
}

const isLoading = ref(false)

const variants = ref([])
const totalElements = ref(0)
const totalPages = ref(1)
const currentPage = ref(0)
const pageSize = ref(10)
const pageSizeOptions = [5, 10, 20, 50]

const selectedIds = ref([])

const getAvailableVariantStock = (item) => {
  return Math.max(0, Number(item?.stock ?? item?.soLuong ?? 0))
}

const getStockStatus = (item) => {
  if (!item || item.trangThai === false) {
    return { label: 'Ngừng bán', cls: 'stock-stop' }
  }
  const avail = getAvailableVariantStock(item)
  if (avail <= 0) return { label: 'Hết hàng', cls: 'stock-out' }
  if (avail < 5) return { label: 'Sắp hết hàng', cls: 'stock-low' }
  return { label: 'Đang bán', cls: 'stock-in' }
}

let lastFocusRefreshAt = 0
const handleWindowFocus = () => {
  if (isEditModalOpen.value || isAddModalOpen.value || isQuickAddModalOpen.value) return
  const now = Date.now()
  if (now - lastFocusRefreshAt < 1500) return
  lastFocusRefreshAt = now
  fetchVariants(false)
}

const handlePosStorageSync = (e) => {
  if (e?.key === 'polyshoes_pos_sync_signal') {
    fetchVariants(false)
  }
}
const isAllSelected = computed({
  get: () => variants.value.length > 0 && selectedIds.value.length === variants.value.length,
  set: (val) => {
    if (val) {
      selectedIds.value = variants.value.map(v => v.id)
    } else {
      selectedIds.value = []
    }
  }
})

const filters = reactive({
  search: '',
  idSanPham: '',
  idMauSac: '',
  idKichCo: '',
  trangThai: ''
})

const colorsList = ref([])
const sizesList = ref([])

const selectedProductCode = ref('')
const selectedProductName = ref('')
const isFilteredByProduct = computed(() => !!route.query.idSanPham || !!filters.idSanPham)

const initProductHeaderInfo = () => {
  if (route.query.idSanPham) {
    filters.idSanPham = Number(route.query.idSanPham)
    selectedProductName.value = route.query.tenSanPham || `Sản phẩm #${route.query.idSanPham}`
    selectedProductCode.value = route.query.maSanPham || `SP0${route.query.idSanPham}`
  } else {
    selectedProductName.value = ''
    selectedProductCode.value = ''
  }
}

const clearProductFilter = () => {
  filters.idSanPham = ''
  selectedProductName.value = ''
  selectedProductCode.value = ''
  if (route.query.idSanPham) {
    router.push('/san-pham/bien-the')
  } else {
    onFilterChange()
  }
}

let debounceTimer = null
let currentAbortController = null

const productsList = ref([])

const formattedProductsOptions = computed(() => {
  return (productsList.value || []).map(p => ({
    id: p.id,
    ten: p.maSanPham ? `[${p.maSanPham}] ${p.tenSanPham}` : p.tenSanPham,
    tenSanPham: p.tenSanPham,
    maSanPham: p.maSanPham
  }))
})

watch(() => filters.idSanPham, (newVal) => {
  if (newVal) {
    const p = productsList.value.find(item => item.id === Number(newVal))
    if (p) {
      selectedProductName.value = p.tenSanPham || ''
      selectedProductCode.value = p.maSanPham || `SP0${p.id}`
    }
  } else if (!route.query.idSanPham) {
    selectedProductName.value = ''
    selectedProductCode.value = ''
  }
})

const fetchFilterOptions = async () => {
  try {
    const cached = sessionStorage.getItem('variant_page_filter_options')
    if (cached) {
      const data = JSON.parse(cached)
      if (data) {
        if (Array.isArray(data.colors)) colorsList.value = data.colors
        if (Array.isArray(data.sizes)) sizesList.value = data.sizes
        if (Array.isArray(data.products)) productsList.value = data.products
        if (colorsList.value.length > 0) return
      }
    }
  } catch { }

  try {
    const [resColor, resSize, resProd] = await Promise.all([
      apiFetch(`${API_BASE}/attributes/mau_sac`),
      apiFetch(`${API_BASE}/attributes/kich_co`),
      apiFetch(`${API_BASE}/san-pham/lua-chon`)
    ])
    if (resColor.ok) colorsList.value = await resColor.json()
    if (resSize.ok) sizesList.value = await resSize.json()
    if (resProd.ok) {
      const pData = await resProd.json()
      productsList.value = Array.isArray(pData) ? pData : (pData.content || [])
    }
    try {
      sessionStorage.setItem('variant_page_filter_options', JSON.stringify({
        colors: colorsList.value,
        sizes: sizesList.value,
        products: productsList.value
      }))
    } catch { }
  } catch (e) {
    console.error('Lỗi khi tải danh mục màu sắc / kích cỡ / sản phẩm:', e)
  }
}

const buildParams = (pageIndex) => {
  const params = new URLSearchParams()
  params.append('page', pageIndex)
  params.append('size', pageSize.value)

  if (filters.search && filters.search.trim()) {
    params.append('search', filters.search.trim())
  }
  const currentSpId = filters.idSanPham || route.query.idSanPham
  if (currentSpId) {
    params.append('idSanPham', currentSpId)
  }
  if (filters.idMauSac) {
    params.append('idMauSac', filters.idMauSac)
  }
  if (filters.idKichCo) {
    params.append('idKichCo', filters.idKichCo)
  }
  if (filters.trangThai !== '') {
    params.append('trangThai', filters.trangThai)
  }

  return params
}

const fetchVariants = async (useCache = true) => {
  isLoading.value = true
  selectedIds.value = []

  if (currentAbortController) {
    currentAbortController.abort()
  }
  currentAbortController = new AbortController()

  try {
    const params = buildParams(currentPage.value)
    const res = await apiFetch(`${API_BASE}/san-pham-chi-tiet?${params.toString()}`, {
      signal: currentAbortController.signal
    })

    if (res.ok) {
      const data = await res.json()
      const content = data.content || []
      const total = data.totalElements !== undefined ? data.totalElements : content.length
      const pages = data.totalPages || 1

      variants.value = content
      totalElements.value = total
      totalPages.value = pages
    } else {
      if (variants.value.length === 0 && !route.query.idSanPham) {
        useFallbackData()
      }
    }
  } catch (err) {
    if (err.name !== 'AbortError') {
      console.error('Lỗi khi tải biến thể sản phẩm:', err)
      if (variants.value.length === 0 && !route.query.idSanPham) {
        useFallbackData()
      }
    }
  } finally {
    isLoading.value = false
  }
}

watch(
  () => route.query,
  () => {
    initProductHeaderInfo()
    currentPage.value = 0
    fetchVariants(false)
  },
  { immediate: true }
)

const useFallbackData = () => {
  variants.value = []
  totalElements.value = 0
  totalPages.value = 1
}

const onSearchInput = () => {
  clearTimeout(debounceTimer)
  debounceTimer = setTimeout(() => {
    currentPage.value = 0
    fetchVariants(false)
  }, 200)
}

const onFilterChange = () => {
  currentPage.value = 0
  fetchVariants(false)
}

const changePage = (p) => {
  if (p >= 0 && p < totalPages.value && p !== currentPage.value) {
    currentPage.value = p
    fetchVariants(false)
  }
}

const onSizeChange = (s) => {
  pageSize.value = s
  currentPage.value = 0
  fetchVariants(false)
}

const formatPrice = (val) => {
  if (!val) return '0 đ'
  return new Intl.NumberFormat('vi-VN').format(val) + ' đ'
}

const hasDiscount = (item) => {
  return item && item.discount && item.discount !== '-' && item.discount !== '0%'
}

const getColorHex = (item) => {
  if (item.colorHex && item.colorHex.startsWith('#')) return item.colorHex
  const name = (item.color || '').toLowerCase()
  if (name.includes('đen')) return '#000000'
  if (name.includes('trắng')) return '#ffffff'
  if (name.includes('đỏ')) return '#dc2626'
  if (name.includes('xanh rêu')) return '#15803d'
  if (name.includes('xanh')) return '#2563eb'
  if (name.includes('vàng')) return '#eab308'
  if (name.includes('bạc') || name.includes('xám')) return '#94a3b8'
  return '#475569'
}

const showToastNotice = (title, message, type = 'success') => {
  const content = message || title
  const heading = message && title ? title : ''
  if (type === 'success') {
    notifySuccess(heading || content, heading ? content : '')
  } else if (type === 'warning') {
    notifyWarning(heading || content, heading ? content : '')
  } else {
    notifyError(heading || content, heading ? content : '')
  }
}

const toggleStatus = async (item) => {
  const oldStatus = item.trangThai
  const newStatus = !oldStatus
  item.trangThai = newStatus
  const statusLabel = newStatus ? 'Kinh doanh' : 'Ngưng kinh doanh'
  const itemCode = item.maCtsp || item.maSp || `SKU-${item.id}`

  try {
    const res = await apiFetch(`${API_BASE}/san-pham-chi-tiet/${item.id}/toggle-status`, { method: 'PATCH' })
    if (res.ok) {
      try {
        localStorage.setItem('polyshoes_pos_sync_signal', String(Date.now()))
      } catch {
        // Tín hiệu đồng bộ POS liên tab là tùy chọn.
      }
      showToastNotice(
        'Cập nhật trạng thái thành công',
        `Đã chuyển trạng thái biến thể (${itemCode}) sang "${statusLabel}"`,
        newStatus ? 'success' : 'warning'
      )
    } else {
      item.trangThai = oldStatus
      showToastNotice('Lỗi cập nhật', 'Không thể chuyển đổi trạng thái biến thể sản phẩm', 'danger')
    }
  } catch (err) {
    item.trangThai = oldStatus
    showToastNotice('Lỗi kết nối', 'Không thể kết nối tới máy chủ', 'danger')
  }
}

const deleteVariant = async (item) => {
  const itemCode = item?.maCtsp || item?.maSp || `SKU-${item?.id}`
  const ok = await notifyDeleteConfirm(`biến thể "${itemCode}"`)
  if (!ok) return

  try {
    const res = await apiFetch(`${API_BASE}/san-pham-chi-tiet/${item.id}`, { method: 'DELETE' })
    if (res.ok) {
      selectedIds.value = selectedIds.value.filter(id => id !== item.id)
      notifySuccess('Thành công', `Đã xóa biến thể "${itemCode}" thành công!`)
      fetchVariants(false)
    } else {
      const err = await res.json().catch(() => ({}))
      const errorMsg = err.message || err.error || 'Không thể xóa biến thể này!'
      notifyError('Không thể xóa biến thể', errorMsg)
    }
  } catch (err) {
    console.error('Delete variant error:', err)
    notifyError('Lỗi kết nối', 'Không thể kết nối tới máy chủ')
  }
}

const isExporting = ref(false)

const exportVariantsToExcel = async () => {
  if (isExporting.value) return
  isExporting.value = true

  try {
    let itemsToExport = []

    if (selectedIds.value.length > 0) {
      itemsToExport = variants.value.filter(v => selectedIds.value.includes(v.id))
    } else {
      const params = buildParams(0)
      params.set('size', '10000')
      const res = await apiFetch(`${API_BASE}/san-pham-chi-tiet?${params.toString()}`)
      if (res.ok) {
        const data = await res.json()
        itemsToExport = data.content || variants.value
      } else {
        itemsToExport = variants.value
      }
    }

    if (!itemsToExport || itemsToExport.length === 0) {
      showToastNotice('Không có dữ liệu', 'Không có biến thể nào để xuất Excel', 'warning')
      return
    }

    let xml = `<?xml version="1.0" encoding="UTF-8"?>
<?mso-application progid="Excel.Sheet"?>
<Workbook xmlns="urn:schemas-microsoft-com:office:spreadsheet"
 xmlns:o="urn:schemas-microsoft-com:office:office"
 xmlns:x="urn:schemas-microsoft-com:office:excel"
 xmlns:ss="urn:schemas-microsoft-com:office:spreadsheet"
 xmlns:html="http://www.w3.org/TR/REC-html40">
 <Styles>
  <Style ss:ID="Default" ss:Name="Normal">
   <Alignment ss:Vertical="Center"/>
   <Borders/>
   <Font ss:FontName="Arial" ss:Size="11" ss:Color="#1E293B"/>
   <Interior/>
   <NumberFormat/>
   <Protection/>
  </Style>
  <Style ss:ID="Header">
   <Alignment ss:Horizontal="Center" ss:Vertical="Center"/>
   <Borders>
    <Border ss:Position="Bottom" ss:LineStyle="Continuous" ss:Weight="1" ss:Color="#CBD5E1"/>
    <Border ss:Position="Left" ss:LineStyle="Continuous" ss:Weight="1" ss:Color="#CBD5E1"/>
    <Border ss:Position="Right" ss:LineStyle="Continuous" ss:Weight="1" ss:Color="#CBD5E1"/>
    <Border ss:Position="Top" ss:LineStyle="Continuous" ss:Weight="1" ss:Color="#CBD5E1"/>
   </Borders>
   <Font ss:FontName="Arial" ss:Size="11" ss:Color="#FFFFFF" ss:Bold="1"/>
   <Interior ss:Color="#166534" ss:Pattern="Solid"/>
  </Style>
  <Style ss:ID="RowEven">
   <Borders>
    <Border ss:Position="Bottom" ss:LineStyle="Continuous" ss:Weight="1" ss:Color="#E2E8F0"/>
    <Border ss:Position="Left" ss:LineStyle="Continuous" ss:Weight="1" ss:Color="#E2E8F0"/>
    <Border ss:Position="Right" ss:LineStyle="Continuous" ss:Weight="1" ss:Color="#E2E8F0"/>
    <Border ss:Position="Top" ss:LineStyle="Continuous" ss:Weight="1" ss:Color="#E2E8F0"/>
   </Borders>
   <Interior ss:Color="#F8FAFC" ss:Pattern="Solid"/>
  </Style>
  <Style ss:ID="RowOdd">
   <Borders>
    <Border ss:Position="Bottom" ss:LineStyle="Continuous" ss:Weight="1" ss:Color="#E2E8F0"/>
    <Border ss:Position="Left" ss:LineStyle="Continuous" ss:Weight="1" ss:Color="#E2E8F0"/>
    <Border ss:Position="Right" ss:LineStyle="Continuous" ss:Weight="1" ss:Color="#E2E8F0"/>
    <Border ss:Position="Top" ss:LineStyle="Continuous" ss:Weight="1" ss:Color="#E2E8F0"/>
   </Borders>
   <Interior ss:Color="#FFFFFF" ss:Pattern="Solid"/>
  </Style>
  <Style ss:ID="CenterCell">
   <Alignment ss:Horizontal="Center" ss:Vertical="Center"/>
   <Borders>
    <Border ss:Position="Bottom" ss:LineStyle="Continuous" ss:Weight="1" ss:Color="#E2E8F0"/>
    <Border ss:Position="Left" ss:LineStyle="Continuous" ss:Weight="1" ss:Color="#E2E8F0"/>
    <Border ss:Position="Right" ss:LineStyle="Continuous" ss:Weight="1" ss:Color="#E2E8F0"/>
    <Border ss:Position="Top" ss:LineStyle="Continuous" ss:Weight="1" ss:Color="#E2E8F0"/>
   </Borders>
  </Style>
  <Style ss:ID="PriceCell">
   <Alignment ss:Horizontal="Right" ss:Vertical="Center"/>
   <NumberFormat ss:Format="#,##0 &quot;₫&quot;"/>
   <Borders>
    <Border ss:Position="Bottom" ss:LineStyle="Continuous" ss:Weight="1" ss:Color="#E2E8F0"/>
    <Border ss:Position="Left" ss:LineStyle="Continuous" ss:Weight="1" ss:Color="#E2E8F0"/>
    <Border ss:Position="Right" ss:LineStyle="Continuous" ss:Weight="1" ss:Color="#E2E8F0"/>
    <Border ss:Position="Top" ss:LineStyle="Continuous" ss:Weight="1" ss:Color="#E2E8F0"/>
   </Borders>
  </Style>
  <Style ss:ID="ActiveStatus">
   <Alignment ss:Horizontal="Center" ss:Vertical="Center"/>
   <Font ss:FontName="Arial" ss:Size="11" ss:Color="#059669" ss:Bold="1"/>
   <Borders>
    <Border ss:Position="Bottom" ss:LineStyle="Continuous" ss:Weight="1" ss:Color="#E2E8F0"/>
    <Border ss:Position="Left" ss:LineStyle="Continuous" ss:Weight="1" ss:Color="#E2E8F0"/>
    <Border ss:Position="Right" ss:LineStyle="Continuous" ss:Weight="1" ss:Color="#E2E8F0"/>
    <Border ss:Position="Top" ss:LineStyle="Continuous" ss:Weight="1" ss:Color="#E2E8F0"/>
   </Borders>
  </Style>
  <Style ss:ID="InactiveStatus">
   <Alignment ss:Horizontal="Center" ss:Vertical="Center"/>
   <Font ss:FontName="Arial" ss:Size="11" ss:Color="#DC2626" ss:Bold="1"/>
   <Borders>
    <Border ss:Position="Bottom" ss:LineStyle="Continuous" ss:Weight="1" ss:Color="#E2E8F0"/>
    <Border ss:Position="Left" ss:LineStyle="Continuous" ss:Weight="1" ss:Color="#E2E8F0"/>
    <Border ss:Position="Right" ss:LineStyle="Continuous" ss:Weight="1" ss:Color="#E2E8F0"/>
    <Border ss:Position="Top" ss:LineStyle="Continuous" ss:Weight="1" ss:Color="#E2E8F0"/>
   </Borders>
  </Style>
 </Styles>
 <Worksheet ss:Name="Danh sách biến thể">
  <Table ss:DefaultRowHeight="24">
   <Column ss:Width="40"/>
   <Column ss:Width="110"/>
   <Column ss:Width="130"/>
   <Column ss:Width="200"/>
   <Column ss:Width="110"/>
   <Column ss:Width="80"/>
   <Column ss:Width="80"/>
   <Column ss:Width="130"/>
   <Column ss:Width="130"/>
   <Row ss:Height="28">
    <Cell ss:StyleID="Header"><Data ss:Type="String">STT</Data></Cell>
    <Cell ss:StyleID="Header"><Data ss:Type="String">Mã SP</Data></Cell>
    <Cell ss:StyleID="Header"><Data ss:Type="String">Mã CTSP</Data></Cell>
    <Cell ss:StyleID="Header"><Data ss:Type="String">Tên sản phẩm</Data></Cell>
    <Cell ss:StyleID="Header"><Data ss:Type="String">Màu sắc</Data></Cell>
    <Cell ss:StyleID="Header"><Data ss:Type="String">Kích cỡ</Data></Cell>
    <Cell ss:StyleID="Header"><Data ss:Type="String">Số lượng tồn</Data></Cell>
    <Cell ss:StyleID="Header"><Data ss:Type="String">Giá bán</Data></Cell>
    <Cell ss:StyleID="Header"><Data ss:Type="String">Trạng thái</Data></Cell>
   </Row>`

    const escapeXml = (str) => {
      if (!str) return ''
      return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&apos;')
    }

    itemsToExport.forEach((item, index) => {
      const styleId = index % 2 === 0 ? 'RowEven' : 'RowOdd'
      const statusStyle = item.trangThai !== false ? 'ActiveStatus' : 'InactiveStatus'
      const statusText = item.trangThai !== false ? 'Kinh doanh' : 'Ngưng kinh doanh'

      xml += `
   <Row ss:Height="22">
    <Cell ss:StyleID="CenterCell"><Data ss:Type="Number">${index + 1}</Data></Cell>
    <Cell ss:StyleID="${styleId}"><Data ss:Type="String">${escapeXml(item.maSp || '')}</Data></Cell>
    <Cell ss:StyleID="${styleId}"><Data ss:Type="String">${escapeXml(item.maCtsp || `SPCT0${item.id}`)}</Data></Cell>
    <Cell ss:StyleID="${styleId}"><Data ss:Type="String">${escapeXml(item.tenSp || selectedProductName.value || '')}</Data></Cell>
    <Cell ss:StyleID="${styleId}"><Data ss:Type="String">${escapeXml(item.color || '')}</Data></Cell>
    <Cell ss:StyleID="CenterCell"><Data ss:Type="String">${escapeXml(item.size || '')}</Data></Cell>
    <Cell ss:StyleID="CenterCell"><Data ss:Type="Number">${item.stock !== undefined ? item.stock : 0}</Data></Cell>
    <Cell ss:StyleID="PriceCell"><Data ss:Type="Number">${item.price || 0}</Data></Cell>
    <Cell ss:StyleID="${statusStyle}"><Data ss:Type="String">${statusText}</Data></Cell>
   </Row>`
    })

    xml += `
  </Table>
 </Worksheet>
</Workbook>`

    const blob = new Blob([xml], { type: 'application/vnd.ms-excel;charset=utf-8;' })
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    const now = new Date()
    const pad = (n) => String(n).padStart(2, '0')
    const dateStr = `${now.getFullYear()}${pad(now.getMonth() + 1)}${pad(now.getDate())}_${pad(now.getHours())}${pad(now.getMinutes())}${pad(now.getSeconds())}`
    link.href = url
    link.download = `Danh_sach_bien_the_${dateStr}.xls`
    document.body.appendChild(link)
    link.click()
    document.body.removeChild(link)
    URL.revokeObjectURL(url)

    showToastNotice('Thành công', `Đã xuất ${itemsToExport.length} biến thể ra file Excel!`, 'success')
  } catch (err) {
    console.error('Lỗi xuất Excel:', err)
    showToastNotice('Lỗi', 'Không thể xuất file Excel', 'danger')
  } finally {
    isExporting.value = false
  }
}

const isGeneratingQr = ref(false)
const qrModal = reactive({
  isOpen: false,
  title: '',
  subtitle: '',
  items: []
})

const generateVariantQrDataUrl = async (item) => {
  const payload = JSON.stringify({
    maCtsp: item.maCtsp || `SPCT0${item.id}`,
    maSp: item.maSp || '',
    tenSp: item.tenSp || selectedProductName.value || '',
    color: item.color || '',
    size: item.size || '',
    price: item.price || 0,
    stock: item.stock || 0,
    id: item.id
  })
  return await QRCode.toDataURL(payload, {
    width: 260,
    margin: 2,
    color: {
      dark: '#0f172a',
      light: '#ffffff'
    }
  })
}

const openSingleQrModal = async (item) => {
  isGeneratingQr.value = true
  try {
    const dataUrl = await generateVariantQrDataUrl(item)
    qrModal.title = `Mã QR Biến thể: ${item.maCtsp || `SPCT0${item.id}`}`
    qrModal.subtitle = `${item.tenSp || selectedProductName.value || ''} (${item.color || ''} - Size ${item.size || ''})`
    qrModal.items = [
      {
        ...item,
        qrDataUrl: dataUrl
      }
    ]
    qrModal.isOpen = true
  } catch (err) {
    console.error('Lỗi tạo QR:', err)
    showToastNotice('Lỗi', 'Không thể tạo mã QR', 'danger')
  } finally {
    isGeneratingQr.value = false
  }
}

const openBatchQrModal = async () => {
  const targetItems = selectedIds.value.length > 0
    ? variants.value.filter(v => selectedIds.value.includes(v.id))
    : variants.value

  if (targetItems.length === 0) {
    showToastNotice('Thông báo', 'Không có biến thể nào trong danh sách để tạo QR', 'warning')
    return
  }

  isGeneratingQr.value = true
  try {
    const itemsWithQr = await Promise.all(
      targetItems.map(async (item) => ({
        ...item,
        qrDataUrl: await generateVariantQrDataUrl(item)
      }))
    )

    qrModal.title = `Danh sách ${itemsWithQr.length} Mã QR Biến thể`
    qrModal.subtitle = selectedIds.value.length > 0
      ? `Đang hiển thị mã QR của các biến thể đã chọn`
      : `Đang hiển thị mã QR của tất cả biến thể trang hiện tại`
    qrModal.items = itemsWithQr
    qrModal.isOpen = true
  } catch (err) {
    console.error('Lỗi tạo batch QR:', err)
    showToastNotice('Lỗi', 'Không thể tạo mã QR hàng loạt', 'danger')
  } finally {
    isGeneratingQr.value = false
  }
}

const downloadQrImage = (item) => {
  if (!item.qrDataUrl) return
  const link = document.createElement('a')
  link.href = item.qrDataUrl
  link.download = `QR_${item.maCtsp || item.id}.png`
  link.click()
}

const downloadAllQrImages = () => {
  if (!qrModal.items || qrModal.items.length === 0) return
  qrModal.items.forEach((item, index) => {
    setTimeout(() => {
      downloadQrImage(item)
    }, index * 200)
  })
  showToastNotice('Thành công', `Đang tải xuống ${qrModal.items.length} ảnh mã QR...`, 'success')
}

const printQrLabels = () => {
  window.print()
}

const isVisualSearchOpen = ref(false)
const isVisualSearching = ref(false)
const visualImagePreview = ref(null)
const visualImageFile = ref(null)
const visualSearchResult = ref(null)

const openVisualSearch = () => {
  visualImagePreview.value = null
  visualImageFile.value = null
  visualSearchResult.value = null
  isVisualSearching.value = false
  isVisualSearchOpen.value = true
}

const onVisualFileSelect = (e) => {
  const file = e.target.files?.[0]
  if (!file) return
  if (!file.type.startsWith('image/')) {
    showToastNotice('Lỗi định dạng', 'Vui lòng chọn file hình ảnh (JPG, PNG, WEBP)', 'warning')
    return
  }
  if (file.size > 5 * 1024 * 1024) {
    showToastNotice('File quá lớn', 'Kích thước file ảnh tối đa 5MB', 'warning')
    return
  }
  visualImageFile.value = file
  const reader = new FileReader()
  reader.onload = (evt) => {
    visualImagePreview.value = evt.target.result
    executeVisualSearch(evt.target.result, file.type)
  }
  reader.readAsDataURL(file)
}

const onVisualDrop = (e) => {
  e.preventDefault()
  const file = e.dataTransfer?.files?.[0]
  if (file && file.type.startsWith('image/')) {
    visualImageFile.value = file
    const reader = new FileReader()
    reader.onload = (evt) => {
      visualImagePreview.value = evt.target.result
      executeVisualSearch(evt.target.result, file.type)
    }
    reader.readAsDataURL(file)
  }
}

const executeVisualSearch = async (base64, mimeType) => {
  isVisualSearching.value = true
  visualSearchResult.value = null

  try {
    const res = await apiFetch(`${API_BASE}/san-pham-chi-tiet/ai-visual-search`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        imageBase64: base64,
        mimeType: mimeType || 'image/jpeg'
      })
    })

    if (res.ok) {
      visualSearchResult.value = await res.json()
      showToastNotice('Thành công', '✨ Gemini AI đã phân tích ảnh và tìm thấy biến thể tương thích!', 'success')
    } else {
      showToastNotice('Lỗi', 'Không thể phân tích ảnh bằng AI', 'danger')
    }
  } catch (err) {
    console.error('Visual search error:', err)
    showToastNotice('Lỗi kết nối', 'Không thể kết nối máy chủ AI Vision', 'danger')
  } finally {
    isVisualSearching.value = false
  }
}

const applyMatchedVariant = (item) => {
  isVisualSearchOpen.value = false
  if (item.idSanPham) {
    filters.idSanPham = item.idSanPham
  }
  filters.search = item.maCtsp || ''
  currentPage.value = 0
  fetchVariants(false)
  showToastNotice('Đã chọn', `Đang lọc danh sách theo biến thể "${item.maCtsp || item.color}"`, 'success')
}

const isAddModalOpen = ref(false)
const isSubmittingAdd = ref(false)
const addFormError = ref('')
const addForm = reactive({
  idSanPham: '',
  idMauSac: '',
  idKichCo: '',
  stock: '',
  price: '',
  trongLuong: '',
  trangThai: true,
  imagePreview: null,
  existingColorImage: null
})

const isQuickAddModalOpen = ref(false)
const quickAddModalType = ref('color')

const openQuickAdd = (type) => {
  quickAddModalType.value = type
  isQuickAddModalOpen.value = true
}

const handleQuickAttributeAdded = async (item) => {
  try {
    const endpoint = item.type === 'color' ? 'mau_sac' : 'kich_co'
    const payload = {
      ten: item.name.trim(),
      moTa: item.code || item.description || '',
      trangThai: true
    }

    const res = await apiFetch(`${API_BASE}/attributes/${endpoint}`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload)
    })

    if (res.ok) {
      const saved = await res.json()
      if (item.type === 'color') {
        const newCol = { id: saved.id, ten: saved.ten, tenMau: saved.ten, ma: saved.moTa || item.code || '#111827' }
        colorsList.value.push(newCol)
        addForm.idMauSac = saved.id
        onAddColorChange()
        showToastNotice('Thành công', `Đã lưu màu sắc mới: ${saved.ten}`, 'success')
      } else {
        const newSz = { id: saved.id, ten: saved.ten, tenKichCo: saved.ten }
        sizesList.value.push(newSz)
        addForm.idKichCo = saved.id
        showToastNotice('Thành công', `Đã lưu kích cỡ mới: ${saved.ten}`, 'success')
      }
    } else {
      const errData = await res.json().catch(() => ({}))
      showToastNotice('Lỗi', errData.message || 'Không thể lưu thuộc tính', 'danger')
    }
  } catch (err) {
    console.error('Quick add attribute error:', err)
    showToastNotice('Lỗi kết nối', 'Không thể thêm nhanh thuộc tính', 'danger')
  }
}

const openAddVariantModal = () => {
  addFormError.value = ''
  const currentSpId = filters.idSanPham || route.query.idSanPham
  addForm.idSanPham = currentSpId ? Number(currentSpId) : (productsList.value.length > 0 ? productsList.value[0].id : '')
  addForm.idMauSac = ''
  addForm.idKichCo = ''
  addForm.stock = ''
  addForm.price = ''
  addForm.trongLuong = ''
  addForm.trangThai = true
  addForm.imagePreview = null
  addForm.existingColorImage = null
  isAddModalOpen.value = true
}

const onAddColorChange = () => {
  addForm.existingColorImage = null
  addForm.imagePreview = null
  if (!addForm.idMauSac) return

  const targetSpId = addForm.idSanPham
  const match = variants.value.find(v =>
    (!targetSpId || Number(v.idSanPham) === Number(targetSpId)) &&
    Number(v.idMauSac) === Number(addForm.idMauSac) &&
    v.img
  )
  if (match) {
    addForm.existingColorImage = match.img
  }
}

let activeVariantFileInput = null
const pickVariantImageFile = (onDataUrl) => {
  if (activeVariantFileInput && activeVariantFileInput.parentNode) {
    activeVariantFileInput.parentNode.removeChild(activeVariantFileInput)
  }
  const input = document.createElement('input')
  input.type = 'file'
  input.accept = 'image/*,.jpg,.jpeg,.png,.webp,.gif,.avif,.jfif,.bmp'
  input.style.display = 'none'
  document.body.appendChild(input)
  activeVariantFileInput = input
  input.onchange = async (e) => {
    const file = e.target.files?.[0]
    if (input.parentNode) input.parentNode.removeChild(input)
    activeVariantFileInput = null
    if (!file) return

    const MAX_SIZE = 10 * 1024 * 1024 // 10MB
    if (file.size > MAX_SIZE) {
      notifyWarning('Ảnh quá lớn', `Ảnh "${file.name}" vượt quá dung lượng tối đa 10MB!`)
      return
    }

    const isValid = await checkImageMagicBytes(file)
    if (!isValid) {
      notifyError('Tệp không hợp lệ', `Tệp "${file.name}" không phải là ảnh hợp lệ!`)
      return
    }

    try {
      const compressed = await compressImageToBase64(file)
      onDataUrl(compressed)
    } catch {
      const reader = new FileReader()
      reader.onload = (ev) => onDataUrl(ev.target.result)
      reader.readAsDataURL(file)
    }
  }
  input.click()
}

const triggerAddImageUpload = () => {
  pickVariantImageFile((dataUrl) => {
    addForm.imagePreview = dataUrl
  })
}

const saveAddVariant = async () => {
  addFormError.value = ''
  const targetIdSanPham = addForm.idSanPham
  if (!targetIdSanPham) {
    addFormError.value = 'Vui lòng chọn sản phẩm cần thêm biến thể!'
    return
  }
  if (!addForm.idMauSac) {
    addFormError.value = 'Vui lòng chọn màu sắc cho biến thể!'
    return
  }
  if (!addForm.idKichCo) {
    addFormError.value = 'Vui lòng chọn kích cỡ cho biến thể!'
    return
  }
  if (addForm.stock === '' || addForm.stock === null || addForm.stock === undefined) {
    addFormError.value = 'Vui lòng nhập số lượng biến thể!'
    return
  }
  const stockNum = Number(addForm.stock)
  if (!Number.isFinite(stockNum) || !Number.isInteger(stockNum)) {
    addFormError.value = 'Số lượng biến thể phải là số nguyên hợp lệ!'
    return
  }
  if (stockNum < 0 || stockNum > 100000) {
    addFormError.value = 'Số lượng biến thể phải từ 0 đến 100,000 sản phẩm!'
    return
  }
  if (addForm.price === '' || addForm.price === null || addForm.price === undefined) {
    addFormError.value = 'Vui lòng nhập giá bán biến thể!'
    return
  }
  const priceNum = Number(addForm.price)
  if (!Number.isFinite(priceNum) || !Number.isInteger(priceNum)) {
    addFormError.value = 'Giá bán biến thể phải là số nguyên hợp lệ!'
    return
  }
  if (priceNum < 1000 || priceNum > 1000000000) {
    addFormError.value = 'Giá bán biến thể phải từ 1.000 VNĐ đến 1.000.000.000 VNĐ!'
    return
  }
  if (addForm.trongLuong === '' || addForm.trongLuong === null || addForm.trongLuong === undefined) {
    addFormError.value = 'Vui lòng nhập trọng lượng (gram)!'
    return
  }
  const weightNum = Number(addForm.trongLuong)
  if (!Number.isFinite(weightNum) || weightNum < 0 || weightNum > 10000) {
    addFormError.value = 'Trọng lượng phải từ 0 đến 10,000 gram!'
    return
  }

  const isDuplicate = variants.value.some(v =>
    v.idSanPham && Number(v.idSanPham) === Number(targetIdSanPham) &&
    Number(v.idMauSac) === Number(addForm.idMauSac) &&
    Number(v.idKichCo) === Number(addForm.idKichCo)
  )
  if (isDuplicate) {
    const colorObj = colorsList.value.find(c => c.id === Number(addForm.idMauSac))
    const sizeObj = sizesList.value.find(s => s.id === Number(addForm.idKichCo))
    addFormError.value = `Biến thể [Màu: ${colorObj?.ten || colorObj?.tenMau || addForm.idMauSac}, Size: ${sizeObj?.ten || sizeObj?.tenKichCo || addForm.idKichCo}] đã tồn tại trong sản phẩm này!`
    return
  }

  const ok = await notifyConfirm(
    'Xác nhận thêm biến thể',
    'Bạn có chắc chắn muốn thêm biến thể mới này không?',
    'Xác nhận thêm',
    'Hủy'
  )
  if (!ok) return

  isSubmittingAdd.value = true
  try {
    const payload = [{
      idSanPham: Number(targetIdSanPham),
      idMauSac: Number(addForm.idMauSac),
      idKichCo: Number(addForm.idKichCo),
      soLuong: stockNum,
      giaBan: priceNum,
      trongLuong: weightNum,
      trangThai: addForm.trangThai !== false,
      hinhAnh: addForm.imagePreview || addForm.existingColorImage || null
    }]

    const res = await apiFetch(`${API_BASE}/san-pham-chi-tiet/batch`, {
      method: 'POST',
      body: JSON.stringify(payload)
    })

    if (res.ok) {
      isAddModalOpen.value = false
      notifySuccess('Thành công', 'Thêm mới biến thể sản phẩm thành công!')
      fetchVariants(false)
    } else {
      const err = await res.json().catch(() => ({}))
      const errorMsg = err.message || 'Không thể thêm biến thể mới'
      addFormError.value = errorMsg
      notifyError('Lỗi thêm biến thể', errorMsg)
    }
  } catch (err) {
    console.error('Error adding variant:', err)
    addFormError.value = 'Lỗi kết nối máy chủ'
    notifyError('Lỗi kết nối', 'Không thể kết nối đến máy chủ')
  } finally {
    isSubmittingAdd.value = false
  }
}

const isEditModalOpen = ref(false)
const isSubmittingEdit = ref(false)
const editingVariantId = ref(null)
const editForm = reactive({
  idSanPham: null,
  tenSanPham: '',
  maSanPham: '',
  maCtsp: '',
  idMauSac: '',
  idKichCo: '',
  stock: 10,
  price: 1000000,
  trongLuong: '',
  trangThai: true,
  imagePreview: null,
  existingColorImage: null
})
const editErrors = reactive({
  idMauSac: '',
  idKichCo: '',
  stock: '',
  price: '',
  trongLuong: ''
})
const formError = ref('')

const resetEditErrors = () => {
  editErrors.idMauSac = ''
  editErrors.idKichCo = ''
  editErrors.stock = ''
  editErrors.price = ''
  editErrors.trongLuong = ''
  formError.value = ''
}


const preventInvalidQtyKey = (e) => {
  if (['e', 'E', '+'].includes(e.key)) {
    e.preventDefault()
  }
}

const handleQtyFocus = (e) => {
  setTimeout(() => {
    if (e.target && typeof e.target.select === 'function') {
      e.target.select()
    }
  }, 20)
}

const normalizeEditStock = () => {
  validateEditField('stock')
}

const normalizeAddStock = () => {
}

const handleEditPriceInput = (val) => {
  if (val !== undefined) {
    editForm.price = val
  }
  if (editForm.price === '' || editForm.price === null || editForm.price === undefined) {
    editErrors.price = ''
    return
  }
  const num = Number(editForm.price)
  if (!isNaN(num) && Number.isInteger(num) && num >= 1000 && num <= 1000000000) {
    editErrors.price = ''
  } else {
    validateEditField('price')
  }
}

const validateEditField = (field) => {
  if (field === 'idMauSac') {
    if (!editForm.idMauSac) {
      editErrors.idMauSac = 'Vui lòng chọn màu sắc cho biến thể!'
    } else {
      editErrors.idMauSac = ''
    }
  }

  if (field === 'idKichCo') {
    if (!editForm.idKichCo) {
      editErrors.idKichCo = 'Vui lòng chọn kích cỡ cho biến thể!'
    } else {
      editErrors.idKichCo = ''
    }
  }

  if (field === 'stock') {
    const val = editForm.stock
    if (val === '' || val === null || val === undefined) {
      editErrors.stock = 'Số lượng tồn kho không được để trống!'
    } else {
      const num = Number(val)
      if (!Number.isInteger(num)) {
        editErrors.stock = 'Số lượng tồn kho phải là số nguyên!'
      } else if (num < 0) {
        editErrors.stock = 'Số lượng tồn kho không được nhỏ hơn 0!'
      } else if (num > 100000) {
        editErrors.stock = 'Số lượng tồn kho tối đa là 100,000 sản phẩm!'
      } else {
        editErrors.stock = ''
      }
    }
  }

  if (field === 'price') {
    const val = editForm.price
    if (val === '' || val === null || val === undefined) {
      editErrors.price = 'Giá bán không được để trống!'
    } else {
      const num = Number(val)
      if (isNaN(num)) {
        editErrors.price = 'Giá bán phải là số hợp lệ!'
      } else if (!Number.isInteger(num)) {
        editErrors.price = 'Giá bán phải là số nguyên hợp lệ!'
      } else if (num < 1000) {
        editErrors.price = 'Giá bán phải từ 1.000 VNĐ trở lên!'
      } else if (num > 1000000000) {
        editErrors.price = 'Giá bán tối đa là 1.000.000.000 VNĐ!'
      } else {
        editErrors.price = ''
      }
    }
  }

  if (field === 'trongLuong') {
    const val = editForm.trongLuong
    if (val === '' || val === null || val === undefined) {
      editErrors.trongLuong = ''
    } else {
      const num = Number(val)
      if (!Number.isFinite(num) || num < 0 || num > 10000) {
        editErrors.trongLuong = 'Trọng lượng phải từ 0 đến 10,000 gram!'
      } else {
        editErrors.trongLuong = ''
      }
    }
  }
}

const validateEditForm = () => {
  validateEditField('idMauSac')
  validateEditField('idKichCo')
  validateEditField('stock')
  validateEditField('price')
  validateEditField('trongLuong')

  const hasFieldError = !!(editErrors.idMauSac || editErrors.idKichCo || editErrors.stock || editErrors.price || editErrors.trongLuong)
  if (hasFieldError) {
    formError.value = 'Vui lòng điền đầy đủ và chính xác các thông tin bắt buộc!'
    return false
  }

  const currentId = editingVariantId.value
  const targetIdx = variants.value.findIndex(v => v.id === currentId)
  const currentVariant = targetIdx !== -1 ? variants.value[targetIdx] : null
  const targetSpId = editForm.idSanPham || (currentVariant ? currentVariant.idSanPham : null)

  if (targetSpId) {
    const isDuplicate = variants.value.some(v =>
      v.id !== currentId &&
      v.idSanPham && Number(v.idSanPham) === Number(targetSpId) &&
      Number(v.idMauSac) === Number(editForm.idMauSac) &&
      Number(v.idKichCo) === Number(editForm.idKichCo)
    )
    if (isDuplicate) {
      const colorObj = colorsList.value.find(c => c.id === Number(editForm.idMauSac))
      const sizeObj = sizesList.value.find(s => s.id === Number(editForm.idKichCo))
      const colorName = colorObj?.ten || colorObj?.tenMau || 'này'
      const sizeName = sizeObj?.ten || sizeObj?.tenKichCo || 'này'
      formError.value = `Biến thể [Màu: ${colorName}, Size: ${sizeName}] đã tồn tại trong sản phẩm!`
      editErrors.idMauSac = 'Màu và Size này đã tồn tại!'
      editErrors.idKichCo = 'Màu và Size này đã tồn tại!'
      return false
    }
  }

  formError.value = ''
  return true
}

const openEditModal = (item) => {
  editingVariantId.value = item.id
  resetEditErrors()
  isSubmittingEdit.value = false

  editForm.idSanPham = item.idSanPham || null
  editForm.tenSanPham = item.tenSp || (productsList.value.find(p => p.id === item.idSanPham)?.tenSanPham || selectedProductName.value || '')
  editForm.maSanPham = item.maSp || (productsList.value.find(p => p.id === item.idSanPham)?.maSanPham || selectedProductCode.value || '')
  editForm.maCtsp = item.maCtsp || `SPCT0${item.id}`

  let foundColorId = item.idMauSac
  if (!foundColorId && item.color) {
    const matchedColor = colorsList.value.find(c => (c.ten || c.tenMau) === item.color)
    if (matchedColor) foundColorId = matchedColor.id
  }
  editForm.idMauSac = foundColorId || ''

  let foundSizeId = item.idKichCo
  if (!foundSizeId && item.size) {
    const matchedSize = sizesList.value.find(s => String(s.ten || s.tenKichCo) === String(item.size))
    if (matchedSize) foundSizeId = matchedSize.id
  }
  editForm.idKichCo = foundSizeId || ''

  editForm.stock = item.dbStock !== undefined && item.dbStock !== null
    ? Number(item.dbStock)
    : (item.stock !== undefined && item.stock !== null ? Number(item.stock) : 10)
  editForm.price = item.price !== undefined && item.price !== null ? Number(item.price) : 1000000
  editForm.trongLuong = item.trongLuong !== undefined && item.trongLuong !== null ? Number(item.trongLuong) : ''
  editForm.trangThai = item.trangThai !== false

  editForm.imagePreview = null
  editForm.existingColorImage = item.img || null

  isEditModalOpen.value = true
}

const onEditColorChange = () => {
  editErrors.idMauSac = ''
  formError.value = ''
  if (!editForm.idMauSac) return
  const targetSpId = editForm.idSanPham || filters.idSanPham || route.query.idSanPham
  const match = variants.value.find(v =>
    (!targetSpId || Number(v.idSanPham) === Number(targetSpId)) &&
    Number(v.idMauSac) === Number(editForm.idMauSac) &&
    v.img
  )
  if (match) {
    editForm.existingColorImage = match.img
  }
}

const triggerEditImageUpload = () => {
  pickVariantImageFile((dataUrl) => {
    editForm.imagePreview = dataUrl
  })
}

const closeEditModal = () => {
  isEditModalOpen.value = false
  resetEditErrors()
  isSubmittingEdit.value = false
}

const saveEditVariant = async () => {
  if (!validateEditForm()) {
    return
  }

  const currentId = editingVariantId.value
  const stockNum = Number(editForm.stock)
  const priceNum = Number(editForm.price)
  const targetSpId = editForm.idSanPham

  const ok = await notifyConfirm(
    'Xác nhận cập nhật biến thể',
    `Bạn có chắc chắn muốn lưu thay đổi cho biến thể "${editForm.maCtsp}" (Giá: ${formatVnd(priceNum)}, Tồn: ${stockNum})?`,
    'Xác nhận lưu',
    'Hủy'
  )
  if (!ok) return

  isSubmittingEdit.value = true
  try {
    const payload = {
      idSanPham: targetSpId ? Number(targetSpId) : null,
      idMauSac: Number(editForm.idMauSac),
      idKichCo: Number(editForm.idKichCo),
      soLuong: stockNum,
      giaBan: priceNum,
      trongLuong: (editForm.trongLuong === '' || editForm.trongLuong === null || editForm.trongLuong === undefined) ? null : Number(editForm.trongLuong),
      trangThai: editForm.trangThai !== false,
      maChiTietSanPham: editForm.maCtsp,
      hinhAnh: editForm.imagePreview || editForm.existingColorImage || null
    }

    const res = await apiFetch(`${API_BASE}/san-pham-chi-tiet/${currentId}`, {
      method: 'PUT',
      body: JSON.stringify(payload)
    })

    if (res.ok) {
      try {
        localStorage.setItem('polyshoes_pos_sync_signal', String(Date.now()))
      } catch {
      }
      isEditModalOpen.value = false
      notifySuccess('Thành công', `Đã cập nhật biến thể "${editForm.maCtsp}" thành công!`)
      fetchVariants(false)
    } else {
      const err = await res.json().catch(() => ({}))
      const errorMsg = err.message || 'Không thể lưu thay đổi vào hệ thống'
      formError.value = errorMsg
      notifyError('Lỗi cập nhật', errorMsg)
    }
  } catch (e) {
    console.error('Update variant error:', e)
    formError.value = 'Không thể kết nối máy chủ'
    notifyError('Lỗi kết nối', 'Không thể kết nối máy chủ')
  } finally {
    isSubmittingEdit.value = false
  }
}

const resetFilters = () => {
  filters.search = ''
  filters.idSanPham = ''
  filters.idMauSac = ''
  filters.idKichCo = ''
  filters.trangThai = ''
  currentPage.value = 0
  if (route.query.idSanPham || route.query.tenSanPham || route.query.maSanPham) {
    router.push({ path: '/san-pham/bien-the' })
  } else {
    fetchVariants(false)
  }
}

onMounted(() => {
  window.addEventListener('storage', handlePosStorageSync)
  window.addEventListener('focus', handleWindowFocus)
  fetchFilterOptions()
})

onUnmounted(() => {
  window.removeEventListener('storage', handlePosStorageSync)
  window.removeEventListener('focus', handleWindowFocus)
  if (debounceTimer) clearTimeout(debounceTimer)
  if (currentAbortController) currentAbortController.abort()
})
</script>

<template>
  <div class="product-variant-page">
    <div class="page-top-bar">
      <div class="title-info">
        <template v-if="isFilteredByProduct">
          <div class="product-filter-header-group">
            <h1 class="heading-title">
              Biến thể: <span class="highlight-product">{{ selectedProductName }}</span>
              <span class="product-code-tag">{{ selectedProductCode }}</span>
            </h1>
            <button class="clear-product-filter-btn" @click="clearProductFilter" title="Xem tất cả biến thể">
              ✕ Xem tất cả
            </button>
          </div>
        </template>
        <template v-else>
          <h1 class="heading-title">Biến thể sản phẩm</h1>
        </template>
      </div>

      <div class="top-actions-group">
        <button class="btn btn-primary-add" @click="openAddVariantModal" title="Thêm biến thể mới cho sản phẩm này">
          <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5">
            <line x1="12" y1="5" x2="12" y2="19"></line>
            <line x1="5" y1="12" x2="19" y2="12"></line>
          </svg>
          Thêm biến thể
        </button>

        <button class="btn btn-outline-refresh" @click="fetchVariants(false)" :class="{ 'is-loading': isLoading }"
          title="Tải lại danh sách">
          <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
            <polyline points="23 4 23 10 17 10"></polyline>
            <polyline points="1 20 1 14 7 14"></polyline>
            <path d="M3.51 9a9 9 0 0 1 14.85-3.36L23 10M1 14l4.64 4.36A9 9 0 0 0 20.49 15"></path>
          </svg>
          Làm mới
        </button>
      </div>
    </div>

    <div class="filter-card">
      <div class="filter-row-top">
        <div class="search-col">
          <label class="filter-lbl">Tìm kiếm biến thể</label>
          <div class="search-row-box">
            <div class="search-input-wrap">
              <svg class="search-icon" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor"
                stroke-width="2">
                <circle cx="11" cy="11" r="8"></circle>
                <line x1="21" y1="21" x2="16.65" y2="16.65"></line>
              </svg>
              <input v-model="filters.search" type="text" class="form-control"
                placeholder="Nhập mã sản phẩm, mã CTSP, màu sắc..." @input="onSearchInput" />
              <button v-if="filters.search" class="clear-search-btn" @click="filters.search = ''; onFilterChange()"
                title="Xóa tìm kiếm">×</button>
            </div>

            <button type="button" class="btn-visual-search-standalone" @click="openVisualSearch"
              title="Nhận diện & tìm biến thể bằng ảnh (AI Vision)">
              <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                <path d="M23 19a2 2 0 0 1-2 2H3a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h4l2-3h6l2 3h4a2 2 0 0 1 2 2z"></path>
                <circle cx="12" cy="13" r="4"></circle>
              </svg>
              <span>Tìm bằng ảnh</span>
            </button>
          </div>
        </div>

        <div class="filter-actions-group">
          <button class="btn-card-action" @click="resetFilters" title="Đặt lại bộ lọc về mặc định">
            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
              <path d="M23 4v6h-6"></path>
              <path d="M20.49 15a9 9 0 1 1-2.12-9.36L23 10"></path>
            </svg>
            Đặt lại bộ lọc
          </button>

          <button class="btn-card-action btn-card-qr" @click="openBatchQrModal"
            :disabled="isGeneratingQr" title="Xem và tải mã QR cho các biến thể đã chọn">
            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
              <rect x="3" y="3" width="7" height="7"></rect>
              <rect x="14" y="3" width="7" height="7"></rect>
              <rect x="14" y="14" width="7" height="7"></rect>
              <rect x="3" y="14" width="7" height="7"></rect>
            </svg>
            {{ isGeneratingQr ? 'Đang tạo QR...' : (selectedIds.length > 0 ? `Tải QR (${selectedIds.length})` : 'Tải QR') }}
          </button>

          <button class="btn-card-action btn-card-excel" @click="exportVariantsToExcel" :disabled="isExporting"
            title="Xuất danh sách biến thể ra file Excel">
            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
              <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"></path>
              <polyline points="14 2 14 8 20 8"></polyline>
              <line x1="8" y1="13" x2="16" y2="13"></line>
              <line x1="8" y1="17" x2="16" y2="17"></line>
              <polyline points="10 9 9 9 8 9"></polyline>
            </svg>
            {{ isExporting ? 'Đang xuất...' : (selectedIds.length > 0 ? `Xuất Excel (${selectedIds.length})` : 'Xuất Excel') }}
          </button>
        </div>
      </div>

      <div class="filter-row-bottom">
        <div class="filter-col">
          <label class="filter-lbl">Sản phẩm</label>
          <SearchableSelect v-model="filters.idSanPham" :options="formattedProductsOptions" label-key="ten"
            value-key="id" placeholder="Tất cả sản phẩm" search-placeholder="Tìm tên hoặc mã SP..."
            @change="onFilterChange" />
        </div>

        <div class="filter-col">
          <label class="filter-lbl">Màu sắc</label>
          <SearchableSelect v-model="filters.idMauSac" :options="colorsList" label-key="ten" value-key="id"
            color-key="ma" placeholder="Tất cả màu sắc" search-placeholder="Tìm màu sắc..." @change="onFilterChange" />
        </div>

        <div class="filter-col">
          <label class="filter-lbl">Kích cỡ</label>
          <SearchableSelect v-model="filters.idKichCo" :options="sizesList" label-key="ten" value-key="id"
            prefix="Size " placeholder="Tất cả kích cỡ" search-placeholder="Tìm size..." @change="onFilterChange" />
        </div>

        <div class="filter-col">
          <label class="filter-lbl">Trạng thái</label>
          <SearchableSelect v-model="filters.trangThai" :options="[
            { value: true, label: 'Kinh doanh' },
            { value: false, label: 'Ngưng kinh doanh' }
          ]" label-key="label" value-key="value" placeholder="Tất cả trạng thái" @change="onFilterChange" />
        </div>
      </div>
    </div>

    <!-- Table Card -->
    <div class="table-card">
      <div class="table-card-head">
        <div class="head-left">
          <h2 class="card-title">Danh sách biến thể chi tiết</h2>
          <span class="items-count-pill">{{ variants.length }}/{{ totalElements }} biến thể</span>
          <span v-if="selectedIds.length > 0" class="selected-badge">Đã chọn: {{ selectedIds.length }}</span>
          <button v-if="selectedIds.length > 0" class="btn-table-head-qr" @click="openBatchQrModal"
            :disabled="isGeneratingQr" title="Tải mã QR cho các biến thể đã chọn">
            <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2">
              <rect x="3" y="3" width="7" height="7"></rect>
              <rect x="14" y="3" width="7" height="7"></rect>
              <rect x="14" y="14" width="7" height="7"></rect>
              <rect x="3" y="14" width="7" height="7"></rect>
            </svg>
            Tải QR ({{ selectedIds.length }})
          </button>
        </div>
      </div>

      <div class="table-responsive">
        <table class="variant-data-table">
          <thead>
            <tr>
              <th width="44" class="text-center">
                <input type="checkbox" v-model="isAllSelected" class="custom-chk" />
              </th>
              <th width="50" class="text-center">STT</th>
              <th width="80" class="text-center">ẢNH</th>
              <th width="100" class="text-center">MÃ SP</th>
              <th width="140" class="text-center">MÃ BIẾN THỂ</th>
              <th width="180" class="text-left">TÊN SẢN PHẨM</th>
              <th width="130" class="text-center">MÀU SẮC</th>
              <th width="75" class="text-center">KÍCH CỠ</th>
              <th width="90" class="text-center">SỐ LƯỢNG</th>
              <th width="130" class="text-center">GIÁ BÁN</th>
              <th width="130" class="text-center">TÌNH TRẠNG KHO</th>
              <th width="130" class="text-center">TRẠNG THÁI</th>
              <th width="170" class="text-center">THAO TÁC</th>
            </tr>
          </thead>
          <tbody>
            <template v-if="isLoading && variants.length === 0">
              <tr v-for="n in 5" :key="`skel-${n}`" class="skel-row">
                <td class="text-center">
                  <div class="skel-box skel-check"></div>
                </td>
                <td class="text-center">
                  <div class="skel-box skel-num"></div>
                </td>
                <td class="text-center">
                  <div class="skel-box skel-img"></div>
                </td>
                <td>
                  <div class="skel-box skel-text"></div>
                </td>
                <td>
                  <div class="skel-box skel-text"></div>
                </td>
                <td>
                  <div class="skel-box skel-text"></div>
                </td>
                <td>
                  <div class="skel-box skel-text"></div>
                </td>
                <td class="text-center">
                  <div class="skel-box skel-num"></div>
                </td>
                <td class="text-center">
                  <div class="skel-box skel-num"></div>
                </td>
                <td>
                  <div class="skel-box skel-text"></div>
                </td>
                <td class="text-center">
                  <div class="skel-box skel-pill"></div>
                </td>
                <td class="text-center">
                  <div class="skel-box skel-pill"></div>
                </td>
                <td class="text-center">
                  <div class="skel-box skel-actions"></div>
                </td>
              </tr>
            </template>

            <template v-else-if="variants.length > 0">
              <tr v-for="(item, idx) in variants" :key="item.id"
                :class="{ 'row-selected': selectedIds.includes(item.id) }">
                <td class="text-center">
                  <input type="checkbox" :value="item.id" v-model="selectedIds" class="custom-chk" />
                </td>
                <td class="text-center index-col">{{ currentPage * pageSize + idx + 1 }}</td>
                <td class="text-center">
                  <div class="variant-thumb-wrapper">
                    <img v-if="item.img" :src="item.img" alt="Thumbnail" class="variant-thumb"
                      @error="item.img = null" />
                    <div v-else class="variant-thumb-placeholder"
                      :style="{ backgroundColor: getColorHex(item) + '22', color: getColorHex(item) }">
                      <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor"
                        stroke-width="1.8">
                        <path
                          d="M4 16l4.586-4.586a2 2 0 012.828 0L16 16m-2-2l1.586-1.586a2 2 0 012.828 0L20 14m-6-6h.01M6 20h12a2 2 0 002-2V6a2 2 0 00-2-2H6a2 2 0 00-2 2v12a2 2 0 002 2z">
                        </path>
                      </svg>
                    </div>
                    <span v-if="hasDiscount(item)" class="image-discount-badge">{{ item.discount }}</span>
                  </div>
                </td>
                <td class="text-center code-col">{{ item.maSp || '---' }}</td>
                <td class="text-center code-ctsp-col">
                  <span class="sku-badge">{{ item.maCtsp || `SPCT0${item.id}` }}</span>
                </td>
                <td class="product-name-col" :title="item.tenSp || selectedProductName || ''">
                  {{ item.tenSp || selectedProductName || '---' }}
                </td>
                <td class="text-center">
                  <div class="color-cell">
                    <span class="color-dot" :style="{ backgroundColor: getColorHex(item) }"></span>
                    <span class="color-name">{{ item.color || 'Mặc định' }}</span>
                  </div>
                </td>
                <td class="text-center size-col">
                  <span class="size-pill">{{ item.size || '-' }}</span>
                </td>
                <td class="text-center stock-col">
                  <span class="stock-badge">
                    {{ formatNumber(getAvailableVariantStock(item)) }}
                  </span>
                </td>
                <td class="text-center price-val">
                  <div v-if="hasDiscount(item)" class="price-discount-box">
                    <span class="sale-price">{{ formatPrice(item.giaSauGiam || item.price) }}</span>
                    <span class="original-price">{{ formatPrice(item.price || 0) }}</span>
                  </div>
                  <span v-else>{{ formatPrice(item.price || 0) }}</span>
                </td>
                <td class="text-center">
                  <span class="stock-status-pill" :class="getStockStatus(item).cls">
                    {{ getStockStatus(item).label }}
                  </span>
                </td>
                <td class="text-center">
                  <span class="simple-status-badge" :class="item.trangThai ? 'status-active' : 'status-inactive'">
                    {{ item.trangThai ? 'Kinh doanh' : 'Ngưng kinh doanh' }}
                  </span>
                </td>
                <td class="text-center">
                  <div class="action-icon-group">
                    <!-- Switch Toggle -->
                    <label class="switch-toggle"
                      :title="item.trangThai ? 'Click để ngưng kinh doanh' : 'Click để bật kinh doanh'">
                      <input type="checkbox" :checked="item.trangThai" @change="toggleStatus(item)" />
                      <span class="slider round"></span>
                    </label>

                    <!-- QR Button -->
                    <button class="act-circle-btn qr-btn" title="Xem & tải mã QR" @click="openSingleQrModal(item)">
                      <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor"
                        stroke-width="2">
                        <rect x="3" y="3" width="7" height="7"></rect>
                        <rect x="14" y="3" width="7" height="7"></rect>
                        <rect x="14" y="14" width="7" height="7"></rect>
                        <rect x="3" y="14" width="7" height="7"></rect>
                      </svg>
                    </button>

                    <!-- Edit Button -->
                    <button class="act-circle-btn edit-btn" title="Chỉnh sửa biến thể" @click="openEditModal(item)">
                      <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor"
                        stroke-width="2.2">
                        <path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"></path>
                        <path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"></path>
                      </svg>
                    </button>

                    <!-- Delete Button -->
                    <button class="act-circle-btn del-btn" title="Xóa biến thể" @click="deleteVariant(item)">
                      <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor"
                        stroke-width="2.2">
                        <polyline points="3 6 5 6 21 6"></polyline>
                        <path d="M19 6l-1 14a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2L5 6"></path>
                        <path d="M10 11v6"></path>
                        <path d="M14 11v6"></path>
                        <path d="M9 6V4a1 1 0 0 1 1-1h4a1 1 0 0 1 1 1v2"></path>
                      </svg>
                    </button>
                  </div>
                </td>
              </tr>
            </template>

            <!-- Empty State -->
            <tr v-else>
              <td colspan="13" class="empty-state-cell">
                <div class="empty-state-box">
                  <div class="empty-icon">👟</div>
                  <div class="empty-title">Không tìm thấy biến thể nào</div>
                  <p class="empty-desc">Thử tìm kiếm với từ khóa khác hoặc bấm đặt lại bộ lọc.</p>
                  <button class="btn-action-outline" @click="resetFilters">Đặt lại bộ lọc</button>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>

      <!-- Pagination -->
      <div v-if="totalElements > 0" class="table-card-foot">
        <PaginationBar :page="currentPage" :total-pages="totalPages" :total-elements="totalElements"
          :page-size="pageSize" :sizes="pageSizeOptions" :show-size-selector="false"
          :from="variants.length ? currentPage * pageSize + 1 : 0"
          :to="currentPage * pageSize + variants.length" label="biến thể" @change="changePage"
          @size-change="onSizeChange" />
      </div>
    </div>

    <!-- QR CODE MODAL (Single or Batch) -->
    <transition name="modal-fade">
      <div v-if="qrModal.isOpen" class="modal-overlay" @click.self="qrModal.isOpen = false">
        <div class="modal-dialog qr-dialog">
          <div class="modal-header">
            <div class="modal-title-group">
              <h3 class="modal-title">{{ qrModal.title }}</h3>
              <p v-if="qrModal.subtitle" class="modal-subtitle">{{ qrModal.subtitle }}</p>
            </div>
            <button class="modal-close" @click="qrModal.isOpen = false">×</button>
          </div>

          <div class="modal-body qr-modal-body">
            <div class="qr-gallery-grid" :class="{ 'single-view': qrModal.items.length === 1 }">
              <div v-for="qrItem in qrModal.items" :key="qrItem.id" class="qr-card-item">
                <div class="qr-image-wrapper">
                  <img :src="qrItem.qrDataUrl" alt="QR Code" class="qr-img-tag" />
                </div>
                <div class="qr-info-box">
                  <div class="qr-sku-tag">{{ qrItem.maCtsp || `SPCT0${qrItem.id}` }}</div>
                  <div class="qr-prod-title">{{ qrItem.tenSp || selectedProductName || 'Sản phẩm' }}</div>
                  <div class="qr-attr-pills">
                    <span class="qr-pill color">{{ qrItem.color || 'Màu mặc định' }}</span>
                    <span class="qr-pill size">Size {{ qrItem.size || '-' }}</span>
                  </div>
                  <div class="qr-price">{{ formatPrice(qrItem.price) }}</div>
                </div>
                <button class="btn-download-single-qr" @click="downloadQrImage(qrItem)" title="Tải ảnh PNG">
                  <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                    <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"></path>
                    <polyline points="7 10 12 15 17 10"></polyline>
                    <line x1="12" y1="15" x2="12" y2="3"></line>
                  </svg>
                  Tải ảnh QR
                </button>
              </div>
            </div>
          </div>

          <div class="modal-footer">
            <button class="btn btn-secondary" @click="qrModal.isOpen = false">Đóng</button>
            <button class="btn btn-outline" @click="printQrLabels">
              <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                <polyline points="6 9 6 2 18 2 18 9"></polyline>
                <path d="M6 18H4a2 2 0 0 1-2-2v-5a2 2 0 0 1 2-2h16a2 2 0 0 1 2 2v5a2 2 0 0 1-2 2h-2"></path>
                <rect x="6" y="14" width="12" height="8"></rect>
              </svg>
              In tem QR
            </button>
            <button v-if="qrModal.items.length > 1" class="btn btn-primary" @click="downloadAllQrImages">
              <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"></path>
                <polyline points="7 10 12 15 17 10"></polyline>
                <line x1="12" y1="15" x2="12" y2="3"></line>
              </svg>
              Tải tất cả ảnh QR ({{ qrModal.items.length }})
            </button>
          </div>
        </div>
      </div>
    </transition>

    <transition name="modal-fade">
      <div v-if="isEditModalOpen" class="modal-overlay">
        <div class="modal-dialog" @click.stop>
          <div class="modal-header">
            <div class="modal-title-group">
              <h3 class="modal-title">Chỉnh sửa biến thể sản phẩm</h3>
              <p class="modal-subtitle">
                Sản phẩm: <strong>{{ editForm.tenSanPham || 'Sản phẩm' }}</strong>
                <span v-if="editForm.maSanPham" class="modal-code-tag">{{ editForm.maSanPham }}</span>
              </p>
            </div>
            <button class="modal-close" @click="closeEditModal" :disabled="isSubmittingEdit">×</button>
          </div>

          <div class="modal-body">
            <div v-if="formError" class="modal-alert-error">
              {{ formError }}
            </div>

            <div class="edit-grid">
              <div class="form-group span-2">
                <label class="form-lbl">Mã CTSP (SKU)</label>
                <input v-model="editForm.maCtsp" type="text" class="modal-input input-readonly" readonly disabled />
              </div>

              <div class="form-group" :class="{ 'has-error': editErrors.idMauSac }">
                <div class="field-label-row">
                  <label class="form-lbl">Màu sắc <span class="required">*</span></label>
                  <button type="button" class="btn-quick-add-link" @click="openQuickAdd('color')"
                    title="Thêm nhanh màu sắc">+ Thêm nhanh</button>
                </div>
                <SearchableSelect v-model="editForm.idMauSac" :options="colorsList" label-key="ten" value-key="id"
                  color-key="ma" placeholder="-- Chọn màu sắc --" search-placeholder="Tìm màu..."
                  @change="onEditColorChange" />
                <span v-if="editErrors.idMauSac" class="field-error-msg">
                  <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5">
                    <circle cx="12" cy="12" r="10"></circle>
                    <line x1="12" y1="8" x2="12" y2="12"></line>
                    <line x1="12" y1="16" x2="12.01" y2="16"></line>
                  </svg>
                  {{ editErrors.idMauSac }}
                </span>
              </div>

              <div class="form-group" :class="{ 'has-error': editErrors.idKichCo }">
                <div class="field-label-row">
                  <label class="form-lbl">Kích cỡ <span class="required">*</span></label>
                  <button type="button" class="btn-quick-add-link" @click="openQuickAdd('size')"
                    title="Thêm nhanh kích cỡ">+ Thêm nhanh</button>
                </div>
                <SearchableSelect v-model="editForm.idKichCo" :options="sizesList" label-key="ten" value-key="id"
                  prefix="Size " placeholder="-- Chọn kích cỡ --" search-placeholder="Tìm size..."
                  @change="editErrors.idKichCo = ''; formError = ''" />
                <span v-if="editErrors.idKichCo" class="field-error-msg">
                  <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5">
                    <circle cx="12" cy="12" r="10"></circle>
                    <line x1="12" y1="8" x2="12" y2="12"></line>
                    <line x1="12" y1="16" x2="12.01" y2="16"></line>
                  </svg>
                  {{ editErrors.idKichCo }}
                </span>
              </div>

              <div class="form-group">
                <label class="form-lbl">Số lượng tồn kho <span class="required">*</span></label>
                <input v-model.number="editForm.stock" type="number" min="0" max="100000" class="modal-input"
                  :class="{ 'input-error': editErrors.stock }" placeholder="Nhập số lượng tồn..."
                  @keydown="preventInvalidQtyKey" @focus="handleQtyFocus" @input="validateEditField('stock')"
                  @blur="normalizeEditStock" />
                <span v-if="editErrors.stock" class="field-error-msg">
                  <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5">
                    <circle cx="12" cy="12" r="10"></circle>
                    <line x1="12" y1="8" x2="12" y2="12"></line>
                    <line x1="12" y1="16" x2="12.01" y2="16"></line>
                  </svg>
                  {{ editErrors.stock }}
                </span>
              </div>

              <div class="form-group">
                <label class="form-lbl">Giá bán (VNĐ) <span class="required">*</span></label>
                <CurrencyInput v-model="editForm.price" placeholder="Nhập giá bán..." :has-error="!!editErrors.price"
                  :reject-decimal="true" @update:modelValue="handleEditPriceInput"
                  @blur="validateEditField('price')" />
                <span v-if="editErrors.price" class="field-error-msg">
                  <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5">
                    <circle cx="12" cy="12" r="10"></circle>
                    <line x1="12" y1="8" x2="12" y2="12"></line>
                    <line x1="12" y1="16" x2="12.01" y2="16"></line>
                  </svg>
                  {{ editErrors.price }}
                </span>
              </div>

              <div class="form-group">
                <label class="form-lbl">Trọng lượng (gram)</label>
                <input v-model.number="editForm.trongLuong" data-field="trongLuong" type="number" min="0" max="10000"
                  class="modal-input" :class="{ 'input-error': editErrors.trongLuong }"
                  placeholder="Nhập trọng lượng (gram)..." @keydown="preventInvalidQtyKey"
                  @input="validateEditField('trongLuong')" />
                <span v-if="editErrors.trongLuong" class="field-error-msg">
                  <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5">
                    <circle cx="12" cy="12" r="10"></circle>
                    <line x1="12" y1="8" x2="12" y2="12"></line>
                    <line x1="12" y1="16" x2="12.01" y2="16"></line>
                  </svg>
                  {{ editErrors.trongLuong }}
                </span>
              </div>

              <div class="form-group">
                <label class="form-lbl">Trạng thái</label>
                <SearchableSelect v-model="editForm.trangThai" :options="[
                  { value: true, label: 'Kinh doanh' },
                  { value: false, label: 'Ngưng kinh doanh' }
                ]" label-key="label" value-key="value" :allow-clear="false" />
              </div>

              <div class="form-group span-2 image-section-box">
                <label class="form-lbl">Hình ảnh biến thể / màu sắc</label>

                <div v-if="editForm.imagePreview" class="new-image-preview-box">
                  <img :src="editForm.imagePreview" class="existing-img-thumb" />
                  <div class="existing-img-info">
                    <span class="badge-new-img">📷 Ảnh mới đã chọn</span>
                    <p class="img-hint">Ảnh này sẽ được lưu cho phân loại màu này.</p>
                  </div>
                  <button type="button" class="btn-remove-img" @click="editForm.imagePreview = null">Hủy ảnh
                    mới</button>
                </div>

                <div v-else-if="editForm.existingColorImage" class="existing-image-box">
                  <img :src="editForm.existingColorImage" class="existing-img-thumb" />
                  <div class="existing-img-info">
                    <span class="badge-auto-img">✓ Ảnh đại diện hiện tại</span>
                    <p class="img-hint">Bạn có thể tải ảnh mới lên để thay đổi ảnh này.</p>
                  </div>
                  <button type="button" class="btn-change-img" @click="triggerEditImageUpload">Tải ảnh khác</button>
                </div>

                <div v-else class="upload-image-box" @click="triggerEditImageUpload">
                  <div class="upload-icon">🖼</div>
                  <p class="upload-text">Nhấn để tải lên ảnh cho biến thể này (Tùy chọn)</p>
                  <p class="upload-sub">Hỗ trợ JPG, PNG, WEBP (Tối đa 5MB)</p>
                </div>
              </div>
            </div>
          </div>

          <div class="modal-footer">
            <button class="btn btn-secondary" @click="closeEditModal" :disabled="isSubmittingEdit">Hủy bỏ</button>
            <button class="btn btn-primary" @click="saveEditVariant" :disabled="isSubmittingEdit">
              <span v-if="isSubmittingEdit">Đang lưu...</span>
              <span v-else>Lưu thay đổi</span>
            </button>
          </div>
        </div>
      </div>
    </transition>

    <transition name="modal-fade">
      <div v-if="isAddModalOpen" class="modal-overlay">
        <div class="modal-dialog" @click.stop>
          <div class="modal-header">
            <div class="modal-title-group">
              <h3 class="modal-title">Thêm biến thể mới</h3>
              <p class="modal-subtitle">
                Sản phẩm: <strong>{{selectedProductName || (productsList.find(p => p.id ===
                  addForm.idSanPham)?.tenSanPham)
                  || 'Chọn sản phẩm'}}</strong>
                <span v-if="selectedProductCode" class="modal-code-tag">{{ selectedProductCode }}</span>
              </p>
            </div>
            <button class="modal-close" @click="isAddModalOpen = false" :disabled="isSubmittingAdd">×</button>
          </div>

          <div class="modal-body">
            <div v-if="addFormError" class="modal-alert-error">
              {{ addFormError }}
            </div>

            <div class="edit-grid">
              <div class="form-group span-2">
                <label class="form-lbl">Sản phẩm áp dụng biến thể <span class="required">*</span></label>
                <SearchableSelect v-model="addForm.idSanPham" :options="formattedProductsOptions" label-key="ten"
                  value-key="id" placeholder="-- Chọn sản phẩm --" search-placeholder="Tìm sản phẩm theo mã, tên..."
                  @change="onAddColorChange" />
              </div>

              <div class="form-group">
                <div class="field-label-row">
                  <label class="form-lbl">Màu sắc <span class="required">*</span></label>
                  <button type="button" class="btn-quick-add-link" @click="openQuickAdd('color')"
                    title="Thêm nhanh màu sắc">+ Thêm nhanh</button>
                </div>
                <SearchableSelect v-model="addForm.idMauSac" :options="colorsList" label-key="ten" value-key="id"
                  color-key="ma" placeholder="-- Chọn màu sắc --" search-placeholder="Tìm màu..."
                  @change="onAddColorChange" />
              </div>

              <div class="form-group">
                <div class="field-label-row">
                  <label class="form-lbl">Kích cỡ <span class="required">*</span></label>
                  <button type="button" class="btn-quick-add-link" @click="openQuickAdd('size')"
                    title="Thêm nhanh kích cỡ">+ Thêm nhanh</button>
                </div>
                <SearchableSelect v-model="addForm.idKichCo" :options="sizesList" label-key="ten" value-key="id"
                  prefix="Size " placeholder="-- Chọn kích cỡ --" search-placeholder="Tìm size..." />
              </div>

              <div class="form-group">
                <label class="form-lbl">Số lượng tồn kho <span class="required">*</span></label>
                <input v-model.number="addForm.stock" type="number" min="0" max="100000" class="modal-input"
                  placeholder="Nhập số lượng..." @keydown="preventInvalidQtyKey" @focus="handleQtyFocus"
                  @blur="normalizeAddStock" />
              </div>

              <div class="form-group">
                <label class="form-lbl">Giá bán (VNĐ) <span class="required">*</span></label>
                <CurrencyInput v-model="addForm.price" placeholder="Nhập giá bán..."
                  :has-error="!!addFormError && addFormError.includes('Giá bán')"
                  :reject-decimal="true" @update:modelValue="addFormError = ''" />
              </div>

              <div class="form-group span-2">
                <label class="form-lbl">Trọng lượng (gram) <span class="required">*</span></label>
                <input v-model.number="addForm.trongLuong" data-field="trongLuong" type="number" min="0" max="10000"
                  class="modal-input" placeholder="Nhập trọng lượng (gram)..." @keydown="preventInvalidQtyKey" />
              </div>

              <div class="form-group span-2 image-section-box">
                <label class="form-lbl">Hình ảnh đại diện cho màu sắc</label>

                <div v-if="addForm.existingColorImage && !addForm.imagePreview" class="existing-image-box">
                  <img :src="addForm.existingColorImage" class="existing-img-thumb" />
                  <div class="existing-img-info">
                    <span class="badge-auto-img">✓ Tự động dùng lại ảnh của màu này</span>
                    <p class="img-hint">Màu này đã có ảnh đại diện trong sản phẩm. Bạn có thể tải ảnh mới nếu muốn thay
                      đổi.
                    </p>
                  </div>
                  <button type="button" class="btn-change-img" @click="triggerAddImageUpload">Tải ảnh khác</button>
                </div>

                <div v-else-if="addForm.imagePreview" class="new-image-preview-box">
                  <img :src="addForm.imagePreview" class="existing-img-thumb" />
                  <div class="existing-img-info">
                    <span class="badge-new-img">📷 Ảnh mới đã chọn</span>
                    <p class="img-hint">Ảnh này sẽ được lưu cho phân loại màu này.</p>
                  </div>
                  <button type="button" class="btn-remove-img" @click="addForm.imagePreview = null">Xóa ảnh này</button>
                </div>

                <!-- Case 3: Màu chưa có ảnh và chưa upload -->
                <div v-else class="upload-image-box" @click="triggerAddImageUpload">
                  <div class="upload-icon">🖼</div>
                  <p class="upload-text">Nhấn để tải lên ảnh cho màu này (Tùy chọn)</p>
                  <p class="upload-sub">Hỗ trợ JPG, PNG, WEBP (Tối đa 5MB)</p>
                </div>
              </div>
            </div>
          </div>

          <div class="modal-footer">
            <button class="btn btn-secondary" @click="isAddModalOpen = false" :disabled="isSubmittingAdd">Hủy
              bỏ</button>
            <button class="btn btn-primary" @click="saveAddVariant" :disabled="isSubmittingAdd">
              <span v-if="isSubmittingAdd">Đang lưu...</span>
              <span v-else>+ Thêm biến thể</span>
            </button>
          </div>
        </div>
      </div>
    </transition>

    <!-- AI Visual Variant Search Modal -->
    <transition name="modal-fade">
      <div v-if="isVisualSearchOpen" class="modal-overlay" @click.self="isVisualSearchOpen = false">
        <div class="modal-dialog visual-search-dialog">
          <div class="modal-header">
            <div class="modal-title-group">
              <h3 class="modal-title">
                <span class="ai-sparkle-icon">📷</span>
                Nhận diện & Tìm biến thể qua hình ảnh (Gemini AI Vision)
              </h3>
              <p class="modal-subtitle">Tải ảnh mẫu giày để AI tự động trích xuất màu sắc, dòng giày và tìm các biến thể
                phù
                hợp trong kho</p>
            </div>
            <button class="modal-close" @click="isVisualSearchOpen = false">×</button>
          </div>

          <div class="modal-body">
            <div class="visual-search-layout">
              <!-- Upload Area -->
              <div class="visual-upload-zone" :class="{ 'has-image': visualImagePreview }" @dragover.prevent
                @drop="onVisualDrop">
                <input type="file" ref="visualFileInput" accept="image/jpeg,image/png,image/webp" class="d-none"
                  @change="onVisualFileSelect" />

                <template v-if="!visualImagePreview">
                  <div class="upload-placeholder" @click="$refs.visualFileInput.click()">
                    <div class="upload-icon-circle">
                      <svg width="28" height="28" viewBox="0 0 24 24" fill="none" stroke="currentColor"
                        stroke-width="1.8">
                        <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"></path>
                        <polyline points="17 8 12 3 7 8"></polyline>
                        <line x1="12" y1="3" x2="12" y2="15"></line>
                      </svg>
                    </div>
                    <span class="upload-primary-text">Bấm vào đây để chọn ảnh hoặc kéo thả ảnh mẫu giày vào đây</span>
                    <span class="upload-secondary-text">Hỗ trợ định dạng JPG, PNG, WEBP (Tối đa 5MB)</span>
                  </div>
                </template>

                <template v-else>
                  <div class="preview-container">
                    <img :src="visualImagePreview" alt="Xem trước" class="visual-preview-img" />
                    <button class="btn-change-image" @click="$refs.visualFileInput.click()">
                      <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor"
                        stroke-width="2">
                        <path d="M23 4v6h-6"></path>
                        <path d="M20.49 15a9 9 0 1 1-2.12-9.36L23 10"></path>
                      </svg>
                      Đổi ảnh khác
                    </button>
                  </div>
                </template>
              </div>

              <!-- AI Scanning State -->
              <div v-if="isVisualSearching" class="ai-scanning-state">
                <div class="radar-spinner"></div>
                <h4 class="scanning-title">✨ Gemini AI đang quét và phân tích hình ảnh...</h4>
                <p class="scanning-desc">Đang bóc tách nhận diện màu sắc, kiểu dáng, thương hiệu và so khớp dữ liệu kho
                  PolyShoes</p>
              </div>

              <div v-else-if="visualSearchResult" class="ai-results-wrapper">
                <div class="ai-analysis-card">
                  <div class="card-title-row">
                    <span class="badge-gemini">✨ Kết quả nhận diện AI</span>
                    <span class="brand-tag" v-if="visualSearchResult.thuongHieu">{{ visualSearchResult.thuongHieu
                    }}</span>
                  </div>
                  <div class="tags-cloud">
                    <span class="detect-tag">
                      <strong>Dòng giày:</strong> {{ visualSearchResult.tenGoiY || 'Sneaker' }}
                    </span>
                    <span class="detect-tag">
                      <strong>Màu sắc:</strong> {{ visualSearchResult.mauSac || 'Đa màu' }}
                    </span>
                    <span class="detect-tag">
                      <strong>Kiểu dáng:</strong> {{ visualSearchResult.kieuDang || 'Cổ thấp' }}
                    </span>
                    <span class="detect-tag">
                      <strong>Đối tượng:</strong> {{ visualSearchResult.doiTuong || 'Unisex' }}
                    </span>
                  </div>
                  <p class="summary-text">{{ visualSearchResult.tomTat }}</p>
                </div>

                <div class="matched-section">
                  <h4 class="matched-section-title">
                    Biến thể khớp trong kho ({{ (visualSearchResult.matchingVariants || []).length }})
                  </h4>

                  <div v-if="(visualSearchResult.matchingVariants || []).length > 0" class="matched-grid">
                    <div v-for="(v, idx) in visualSearchResult.matchingVariants" :key="v.id" class="matched-item-card"
                      :class="{ 'is-top-match': idx === 0 && v.matchScore >= 80 }" @click="applyMatchedVariant(v)">
                      <div class="card-thumb-wrap">
                        <img v-if="v.img" :src="v.img" class="card-thumb-img" />
                        <div v-else class="card-thumb-placeholder">👟</div>
                      </div>
                      <div class="card-info">
                        <div class="card-top-header">
                          <span class="card-code">{{ v.maCtsp || `SPCT0${v.id}` }}</span>
                          <span v-if="v.matchScore" class="match-score-pill"
                            :class="v.matchScore >= 80 ? 'high-match' : 'medium-match'">
                            {{ idx === 0 && v.matchScore >= 80 ? '⭐ Khớp ' + v.matchScore + '%' : 'Độ khớp ' +
                              v.matchScore
                              + '%' }}
                          </span>
                        </div>
                        <span class="card-name">{{ v.tenSp || selectedProductName || 'Sản phẩm' }}</span>
                        <div class="card-props">
                          <span class="prop-badge">{{ v.color || 'Màu mặc định' }}</span>
                          <span class="prop-badge">Size {{ v.size || '39' }}</span>
                          <span class="stock-pill" :class="v.stock > 0 ? 'in-stock' : 'out-stock'">
                            {{ v.stock > 0 ? `Còn ${v.stock} đôi` : 'Hết hàng' }}
                          </span>
                        </div>
                        <div v-if="v.matchReason" class="card-match-reason">
                          <small>{{ v.matchReason }}</small>
                        </div>
                        <div class="card-price-row">
                          <span class="card-price">{{ formatPrice(v.price) }}</span>
                          <button class="btn-select-variant">Lọc biến thể →</button>
                        </div>
                      </div>
                    </div>
                  </div>
                  <div v-else class="no-match-box">
                    <p>Không tìm thấy biến thể nào trong kho có thuộc tính tương ứng.</p>
                  </div>
                </div>
              </div>
            </div>
          </div>

          <div class="modal-footer">
            <button class="btn btn-secondary" @click="isVisualSearchOpen = false">Đóng</button>
          </div>
        </div>
      </div>
    </transition>

    <QuickAddModal :is-open="isQuickAddModalOpen" :type="quickAddModalType" @close="isQuickAddModalOpen = false"
      @add="handleQuickAttributeAdded" />
  </div>
</template>

<style scoped src="@/assets/styles/ProductVariantPage.css"></style>
