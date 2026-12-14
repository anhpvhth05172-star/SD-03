/**
 * Bộ câu hỏi và hàm chấm điểm gợi ý giày theo Quiz cho cửa hàng online.
 */

export const QUIZ_STEPS = [
  {
    key: 'purpose',
    title: 'Bạn mua giày chủ yếu để làm gì?',
    subtitle: 'Chọn mục đích sử dụng chính để hệ thống ưu tiên form giày và bộ đệm phù hợp.',
    required: true,
    options: [
      {
        value: 'running_sport',
        label: 'Chạy bộ & Thể thao',
        desc: 'Đệm êm, đàn hồi tốt, hỗ trợ vận động cường độ cao.',
        icon: 'bi-lightning-charge-fill',
      },
      {
        value: 'daily_casual',
        label: 'Đi học / Đi làm hằng ngày',
        desc: 'Gọn nhẹ, dễ phối đồ, thoải mái khi mang cả ngày.',
        icon: 'bi-briefcase-fill',
      },
      {
        value: 'street_fashion',
        label: 'Thời trang & Streetwear',
        desc: 'Thiết kế nổi bật, cá tính, hợp đi chơi và dạo phố.',
        icon: 'bi-stars',
      },
      {
        value: 'walking_outdoor',
        label: 'Đi bộ nhiều & Dã ngoại',
        desc: 'Nâng đỡ bàn chân tốt, bám đường ổn định, bền bỉ.',
        icon: 'bi-compass-fill',
      },
    ],
  },
  {
    key: 'gender',
    title: 'Bạn tìm giày cho đối tượng nào?',
    subtitle: 'Giúp thu hẹp form giày và bảng size phù hợp nhất với người mang.',
    required: true,
    options: [
      {
        value: 'nam',
        label: 'Nam',
        desc: 'Form nam và các mẫu Unisex phù hợp nam giới.',
        icon: 'bi-gender-male',
      },
      {
        value: 'nu',
        label: 'Nữ',
        desc: 'Form nữ thanh thoát và các mẫu Unisex gọn chân.',
        icon: 'bi-gender-female',
      },
      {
        value: 'unisex',
        label: 'Unisex / Không giới hạn',
        desc: 'Ưu tiên thiết kế trung tính hoặc xem tất cả form phù hợp.',
        icon: 'bi-people-fill',
      },
    ],
  },
  {
    key: 'style',
    title: 'Bạn thích kiểu dáng nào?',
    subtitle: 'Lựa chọn phom cổ giày và độ dày đế theo gu của bạn.',
    required: true,
    options: [
      {
        value: 'low',
        label: 'Cổ thấp gọn nhẹ',
        desc: 'Linh hoạt cổ chân, dễ xỏ, hợp mọi trang phục.',
        icon: 'bi-wind',
      },
      {
        value: 'high',
        label: 'Cổ cao cá tính',
        desc: 'Ôm mắt cá chân, đậm chất bóng rổ và streetwear.',
        icon: 'bi-arrow-up-circle-fill',
      },
      {
        value: 'chunky',
        label: 'Đế dày Chunky hack dáng',
        desc: 'Đế cao nổi bật, tăng chiều cao và tạo điểm nhấn.',
        icon: 'bi-layers-fill',
      },
      {
        value: 'sporty',
        label: 'Thể thao ôm chân',
        desc: 'Form khí động học, tối ưu cho chạy bộ và tập luyện.',
        icon: 'bi-trophy-fill',
      },
      {
        value: 'any',
        label: 'Không giới hạn',
        desc: 'Gợi ý đa dạng mọi kiểu dáng miễn hợp nhu cầu.',
        icon: 'bi-grid-fill',
      },
    ],
  },
  {
    key: 'material',
    title: 'Bạn ưu tiên chất liệu nào?',
    subtitle: 'Chất liệu quyết định độ thoáng khí, cảm giác ôm chân và cách bảo quản.',
    required: true,
    options: [
      {
        value: 'mesh_knit',
        label: 'Vải lưới / Knit thoáng nhẹ',
        desc: 'Mesh, Primeknit hoặc Knit thoáng khí, ít hầm bí.',
        icon: 'bi-moisture',
      },
      {
        value: 'leather',
        label: 'Da thật / Da tổng hợp bền đẹp',
        desc: 'Giữ form cứng cáp, dễ lau chùi khi đi mưa nhẹ.',
        icon: 'bi-shield-check',
      },
      {
        value: 'suede_canvas',
        label: 'Da lộn / Vải Canvas cổ điển',
        desc: 'Mềm mại, mang nét retro hoặc phong cách skate.',
        icon: 'bi-palette-fill',
      },
      {
        value: 'any',
        label: 'Bất kỳ chất liệu nào',
        desc: 'Không đặt nặng chất liệu bề mặt.',
        icon: 'bi-check2-all',
      },
    ],
  },
  {
    key: 'budget',
    title: 'Ngân sách dự kiến của bạn?',
    subtitle: 'Hệ thống sẽ tính theo giá sau giảm thực tế đang bán tại PolyShoes.',
    required: true,
    options: [
      {
        value: 'under_1m',
        label: 'Dưới 1.000.000₫',
        desc: 'Tiết kiệm, nhiều mẫu cơ bản và đang khuyến mãi.',
        icon: 'bi-tag-fill',
      },
      {
        value: '1m_1_5m',
        label: '1.000.000₫ – 1.500.000₫',
        desc: 'Tầm giá phổ biến, đa dạng mẫu sneaker & chạy bộ.',
        icon: 'bi-wallet2',
      },
      {
        value: '1_5m_2m',
        label: '1.500.000₫ – 2.000.000₫',
        desc: 'Các dòng hiệu năng cao và thiết kế nổi bật.',
        icon: 'bi-gem',
      },
      {
        value: 'over_2m',
        label: 'Trên 2.000.000₫',
        desc: 'Phân khúc cao cấp và phiên bản đặc biệt.',
        icon: 'bi-award-fill',
      },
      {
        value: 'any',
        label: 'Linh hoạt mọi tầm giá',
        desc: 'Xem mẫu phù hợp nhất mà không giới hạn mức giá.',
        icon: 'bi-infinity',
      },
    ],
  },
  {
    key: 'preferences',
    title: 'Thương hiệu & Size giày mong muốn',
    subtitle: 'Bước tùy chọn: bạn có thể chọn nhanh hãng yêu thích, size còn hàng hoặc bỏ qua để xem kết quả ngay.',
    required: false,
  },
]

export const DEFAULT_QUIZ_ANSWERS = {
  purpose: '',
  gender: '',
  style: '',
  material: '',
  budget: '',
  brands: [],
  size: '',
}

export function normalizeText(value) {
  if (value === null || value === undefined) return ''
  return String(value)
    .replace(/đ/g, 'd')
    .replace(/Đ/g, 'D')
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase()
    .trim()
}

export function finalPriceOf(product) {
  if (!product) return 0
  return Number(
    product.giaSauGiamMin ??
      product.giaSauGiam ??
      product.giaBanMin ??
      product.giaBan ??
      product.price ??
      0,
  )
}

export function hasDiscountOf(product) {
  if (!product) return false
  if (product.discount && product.discount !== '-') return true
  const origin = Number(product.giaGoc ?? product.giaBanMax ?? product.giaBanMin ?? product.giaBan ?? 0)
  return origin > finalPriceOf(product) && finalPriceOf(product) > 0
}

/**
 * Tạo map idSanPham -> Set các size đang hoạt động và còn tồn kho > 0.
 */
export function buildAvailableSizesMap(variants = []) {
  const map = new Map()
  if (!Array.isArray(variants)) return map
  for (const v of variants) {
    if (!v || v.trangThai === false) continue
    const spId = Number(v.idSanPham ?? v.sanPhamId)
    if (!Number.isFinite(spId)) continue
    const stock = Number(v.stock ?? v.soLuong ?? 0)
    if (stock <= 0) continue
    const sizeLabel = String(v.size ?? v.tenKichCo ?? '').trim()
    if (!sizeLabel) continue
    if (!map.has(spId)) map.set(spId, new Set())
    map.get(spId).add(sizeLabel)
  }
  return map
}

/**
 * Trích danh sách thương hiệu & size có sẵn từ dữ liệu kho thật.
 */
export function extractAvailableOptions(products = [], variants = []) {
  const brandSet = new Set()
  for (const p of products) {
    if (!p || p.trangThai === false) continue
    const brand = String(p.tenThuongHieu || '').trim()
    if (brand) brandSet.add(brand)
  }

  const sizeSet = new Set()
  const activeProductIds = new Set(
    products.filter((p) => p && p.trangThai !== false && p.id != null).map((p) => Number(p.id)),
  )
  for (const v of variants) {
    if (!v || v.trangThai === false) continue
    const stock = Number(v.stock ?? v.soLuong ?? 0)
    if (stock <= 0) continue
    const spId = Number(v.idSanPham ?? v.sanPhamId)
    if (activeProductIds.size > 0 && Number.isFinite(spId) && !activeProductIds.has(spId)) continue
    const sz = String(v.size ?? v.tenKichCo ?? '').trim()
    if (sz) sizeSet.add(sz)
  }

  const brands = [...brandSet].sort((a, b) => a.localeCompare(b, 'vi'))
  const sizes = [...sizeSet].sort((a, b) => Number(a) - Number(b))
  return { brands, sizes }
}

function scorePurpose(product, purpose) {
  if (!purpose) return { earned: 0, max: 0, reason: '' }
  const max = 30
  const loai = normalizeText(product.tenLoaiGiay)
  const dang = normalizeText(product.tenKieuDang)
  const tinhNang = normalizeText(product.tinhNang)
  const ten = normalizeText(product.tenSanPham)
  const text = `${loai} ${dang} ${tinhNang} ${ten}`

  if (purpose === 'running_sport') {
    if (
      /running|training|basketball|the thao/.test(`${loai} ${dang}`) ||
      /chay|boost|gel|cloudtec|wave|charged|cmeva|air max|encap|ultra go/.test(text)
    ) {
      return { earned: max, max, reason: 'Hợp chạy bộ & thể thao' }
    }
    if (/walking|sneaker/.test(loai) || /co thap/.test(dang)) {
      return { earned: 14, max, reason: 'Có thể dùng tập nhẹ' }
    }
    return { earned: 0, max, reason: '' }
  }

  if (purpose === 'daily_casual') {
    if (/lifestyle|casual|classic|sneaker|walking/.test(`${loai} ${dang}`)) {
      return { earned: max, max, reason: 'Dễ mang hằng ngày' }
    }
    if (/skate|chunky/.test(`${loai} ${dang}`)) {
      return { earned: 16, max, reason: 'Hợp đi học, đi làm' }
    }
    return { earned: 6, max, reason: '' }
  }

  if (purpose === 'street_fashion') {
    if (
      /chunky|skate|sneaker|classic|lifestyle/.test(`${loai} ${dang}`) ||
      /co cao|jordan|dunk|mlb|chuck|old skool/.test(text)
    ) {
      return { earned: max, max, reason: 'Chuẩn gu streetwear' }
    }
    if (/casual|basketball/.test(`${loai} ${dang}`)) {
      return { earned: 18, max, reason: 'Phối đồ dạo phố nổi bật' }
    }
    return { earned: 4, max, reason: '' }
  }

  if (purpose === 'walking_outdoor') {
    if (
      /walking|outdoor/.test(`${loai} ${dang}`) ||
      /di bo|contagrip|quicklace|ultra go|goga|outdoor/.test(text)
    ) {
      return { earned: max, max, reason: 'Êm & bám tốt khi đi bộ' }
    }
    if (/running|lifestyle|casual/.test(`${loai} ${dang}`)) {
      return { earned: 16, max, reason: 'Thoải mái di chuyển nhiều' }
    }
    return { earned: 4, max, reason: '' }
  }

  return { earned: 0, max: 0, reason: '' }
}

function scoreGender(product, gender) {
  if (!gender) return { earned: 0, max: 0, reason: '' }
  const max = 18
  const target = normalizeText(product.doiTuong)
  if (!target) return { earned: 10, max, reason: '' }

  if (gender === 'unisex') {
    if (target.includes('unisex')) return { earned: max, max, reason: 'Form Unisex dễ mang' }
    return { earned: 12, max, reason: '' }
  }

  if (gender === 'nam') {
    if (target === 'nam') return { earned: max, max, reason: 'Form Nam phù hợp' }
    if (target.includes('unisex')) return { earned: 14, max, reason: 'Form Unisex hợp Nam' }
    return { earned: 0, max, reason: '' }
  }

  if (gender === 'nu') {
    if (target === 'nu') return { earned: max, max, reason: 'Form Nữ phù hợp' }
    if (target.includes('unisex')) return { earned: 14, max, reason: 'Form Unisex hợp Nữ' }
    return { earned: 0, max, reason: '' }
  }

  return { earned: 0, max: 0, reason: '' }
}

function scoreStyle(product, style) {
  if (!style || style === 'any') return { earned: 0, max: 0, reason: '' }
  const max = 18
  const dang = normalizeText(product.tenKieuDang)
  const loai = normalizeText(product.tenLoaiGiay)
  const text = `${dang} ${loai} ${normalizeText(product.tenSanPham)}`

  if (style === 'low') {
    if ((/co thap|\blow\b/.test(text) || /casual|classic|lifestyle|walking|skate/.test(`${dang} ${loai}`)) && !/co cao/.test(dang)) {
      return { earned: max, max, reason: 'Form cổ thấp gọn nhẹ' }
    }
    if (/running|training/.test(`${dang} ${loai}`)) return { earned: 10, max, reason: '' }
    return { earned: 0, max, reason: '' }
  }

  if (style === 'high') {
    if (/co cao|\bhigh\b|\bmid\b/.test(text)) {
      return { earned: max, max, reason: 'Form cổ cao cá tính' }
    }
    return { earned: 0, max, reason: '' }
  }

  if (style === 'chunky') {
    if (/chunky/.test(text)) {
      return { earned: max, max, reason: 'Đế dày Chunky hack dáng' }
    }
    if (/outdoor/.test(text)) return { earned: 8, max, reason: '' }
    return { earned: 0, max, reason: '' }
  }

  if (style === 'sporty') {
    if (/running|training|outdoor|basketball|walking/.test(`${dang} ${loai}`)) {
      return { earned: max, max, reason: 'Kiểu dáng thể thao ôm chân' }
    }
    if (/sneaker|co thap/.test(`${dang} ${loai}`)) return { earned: 8, max, reason: '' }
    return { earned: 0, max, reason: '' }
  }

  return { earned: 0, max: 0, reason: '' }
}

function scoreMaterial(product, material) {
  if (!material || material === 'any') return { earned: 0, max: 0, reason: '' }
  const max = 12
  const chatLieu = normalizeText(product.tenChatLieu)
  const text = `${chatLieu} ${normalizeText(product.tinhNang)}`

  if (material === 'mesh_knit') {
    if (/mesh|knit|primeknit|luoi|thoang/.test(text)) {
      return { earned: max, max, reason: 'Chất liệu thoáng nhẹ' }
    }
    return { earned: 0, max, reason: '' }
  }

  if (material === 'leather') {
    if (/da that|da tong hop|leather/.test(chatLieu)) {
      return { earned: max, max, reason: `Chất liệu ${product.tenChatLieu || 'da bền đẹp'}` }
    }
    if (/da lon/.test(chatLieu)) return { earned: 5, max, reason: '' }
    return { earned: 0, max, reason: '' }
  }

  if (material === 'suede_canvas') {
    if (/da lon|suede|canvas|vai/.test(text)) {
      return { earned: max, max, reason: `Chất liệu ${product.tenChatLieu || 'da lộn / canvas'}` }
    }
    return { earned: 0, max, reason: '' }
  }

  return { earned: 0, max: 0, reason: '' }
}

function scoreBudget(product, budget) {
  if (!budget || budget === 'any') return { earned: 0, max: 0, reason: '' }
  const max = 22
  const price = finalPriceOf(product)
  if (!price || price <= 0) return { earned: 0, max, reason: '' }

  if (budget === 'under_1m') {
    if (price < 1_000_000) return { earned: max, max, reason: 'Đúng tầm giá dưới 1 triệu' }
    if (price <= 1_200_000) return { earned: 9, max, reason: 'Gần tầm giá mong muốn' }
    return { earned: 0, max, reason: '' }
  }

  if (budget === '1m_1_5m') {
    if (price >= 1_000_000 && price <= 1_500_000) {
      return { earned: max, max, reason: 'Đúng tầm giá 1 - 1.5 triệu' }
    }
    if ((price >= 800_000 && price < 1_000_000) || (price > 1_500_000 && price <= 1_800_000)) {
      return { earned: 9, max, reason: 'Gần tầm giá mong muốn' }
    }
    return { earned: 0, max, reason: '' }
  }

  if (budget === '1_5m_2m') {
    if (price >= 1_500_000 && price <= 2_000_000) {
      return { earned: max, max, reason: 'Đúng tầm giá 1.5 - 2 triệu' }
    }
    if ((price >= 1_200_000 && price < 1_500_000) || (price > 2_000_000 && price <= 2_400_000)) {
      return { earned: 9, max, reason: 'Gần tầm giá mong muốn' }
    }
    return { earned: 0, max, reason: '' }
  }

  if (budget === 'over_2m') {
    if (price > 2_000_000) return { earned: max, max, reason: 'Đúng phân khúc trên 2 triệu' }
    if (price >= 1_600_000) return { earned: 9, max, reason: 'Gần tầm giá mong muốn' }
    return { earned: 0, max, reason: '' }
  }

  return { earned: 0, max: 0, reason: '' }
}

/**
 * Chấm điểm danh sách sản phẩm theo câu trả lời Quiz.
 */
export function scoreProductsByQuiz(products = [], variants = [], answers = DEFAULT_QUIZ_ANSWERS) {
  const safeAnswers = { ...DEFAULT_QUIZ_ANSWERS, ...(answers || {}) }
  const sizesByProduct = buildAvailableSizesMap(variants)
  const selectedBrands = Array.isArray(safeAnswers.brands)
    ? safeAnswers.brands.map(normalizeText).filter(Boolean)
    : []
  const selectedSize = String(safeAnswers.size || '').trim()

  const variantKnownIds = new Set()
  if (Array.isArray(variants)) {
    for (const v of variants) {
      if (!v) continue
      const spId = Number(v.idSanPham ?? v.sanPhamId)
      if (Number.isFinite(spId)) variantKnownIds.add(spId)
    }
  }

  const scored = []
  for (const p of products) {
    if (!p || p.trangThai === false) continue

    const parts = [
      scorePurpose(p, safeAnswers.purpose),
      scoreGender(p, safeAnswers.gender),
      scoreStyle(p, safeAnswers.style),
      scoreMaterial(p, safeAnswers.material),
      scoreBudget(p, safeAnswers.budget),
    ]

    let earned = 0
    let possible = 0
    const reasons = []

    for (const part of parts) {
      earned += part.earned
      possible += part.max
      if (part.reason) reasons.push(part.reason)
    }

    if (selectedBrands.length > 0) {
      possible += 16
      const brandNorm = normalizeText(p.tenThuongHieu)
      if (brandNorm && selectedBrands.includes(brandNorm)) {
        earned += 16
        reasons.unshift(`Thương hiệu ${p.tenThuongHieu}`)
      }
    }

    const spId = Number(p.id)
    const availableSizes = Number.isFinite(spId) ? sizesByProduct.get(spId) : undefined
    const hasKnownVariants = Number.isFinite(spId) && variantKnownIds.has(spId)
    const inStock = hasKnownVariants
      ? Boolean(availableSizes && availableSizes.size > 0)
      : p.soLuong == null || Number(p.soLuong) > 0

    if (selectedSize) {
      possible += 16
      if (availableSizes && availableSizes.has(selectedSize)) {
        earned += 16
        reasons.unshift(`Còn size ${selectedSize}`)
      }
    }

    const rawPercent = possible > 0 ? Math.round((earned / possible) * 100) : 85
    const matchPercent = Math.min(99, Math.max(0, rawPercent))

    scored.push({
      ...p,
      img: p.img || p.hinhAnhDaiDien || '',
      giaSauGiam: p.giaSauGiam ?? p.giaSauGiamMin ?? p.giaBanMin ?? p.giaBan ?? 0,
      giaGoc: p.giaGoc ?? p.giaBanMax ?? p.giaBanMin ?? p.giaBan ?? 0,
      matchPercent,
      matchReasons: reasons.slice(0, 3),
      inStock,
      availableSizes: availableSizes ? [...availableSizes].sort((a, b) => Number(a) - Number(b)) : [],
    })
  }

  scored.sort((a, b) => {
    if (a.inStock !== b.inStock) return a.inStock ? -1 : 1
    if (b.matchPercent !== a.matchPercent) return b.matchPercent - a.matchPercent
    const soldDiff = Number(b.tongDaBan || 0) - Number(a.tongDaBan || 0)
    if (soldDiff !== 0) return soldDiff
    return finalPriceOf(a) - finalPriceOf(b)
  })

  const strongMatches = scored.filter((item) => item.matchPercent >= 55 && item.inStock)
  const fallbackPool = scored.filter((item) => item.matchPercent >= 55)
  const chosenStrong = strongMatches.length > 0 ? strongMatches : fallbackPool

  if (chosenStrong.length > 0) {
    return {
      topMatches: chosenStrong.slice(0, 3),
      moreMatches: chosenStrong.slice(3, 15),
      allScored: scored,
      isFallback: false,
    }
  }

  const fallback = scored.slice(0, 8)
  return {
    topMatches: fallback.slice(0, 3),
    moreMatches: fallback.slice(3, 8),
    allScored: scored,
    isFallback: true,
  }
}

/**
 * Tóm tắt các lựa chọn của khách thành danh sách nhãn gọn để hiển thị ở trang kết quả.
 */
export function summarizeAnswers(answers = DEFAULT_QUIZ_ANSWERS) {
  const safe = { ...DEFAULT_QUIZ_ANSWERS, ...(answers || {}) }
  const tags = []
  for (const step of QUIZ_STEPS) {
    if (!step.options) continue
    const val = safe[step.key]
    if (!val) continue
    const found = step.options.find((o) => o.value === val)
    if (found) tags.push({ key: step.key, label: found.label })
  }
  if (Array.isArray(safe.brands) && safe.brands.length > 0) {
    tags.push({ key: 'brands', label: `Hãng: ${safe.brands.join(', ')}` })
  }
  if (safe.size) {
    tags.push({ key: 'size', label: `Size ${safe.size}` })
  }
  return tags
}
