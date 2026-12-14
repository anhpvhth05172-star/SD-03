import assert from 'node:assert/strict'
import {
  DEFAULT_QUIZ_ANSWERS,
  extractAvailableOptions,
  scoreProductsByQuiz,
  summarizeAnswers,
} from '../src/utils/quizMatcher.js'

const sampleProducts = [
  {
    id: 1,
    tenSanPham: 'Adidas Ultraboost 23',
    tenThuongHieu: 'Adidas',
    tenLoaiGiay: 'Running',
    tenKieuDang: 'Running',
    tenChatLieu: 'Primeknit',
    doiTuong: 'Nam',
    tinhNang: 'Đệm Boost đàn hồi, thân Primeknit thoáng khí',
    giaBanMin: 1500000,
    giaSauGiamMin: 1250000,
    tongDaBan: 40,
    trangThai: true,
    soLuong: 10,
  },
  {
    id: 2,
    tenSanPham: 'Nike Air Force 1 Low',
    tenThuongHieu: 'Nike',
    tenLoaiGiay: 'Lifestyle',
    tenKieuDang: 'Cổ thấp',
    tenChatLieu: 'Da thật',
    doiTuong: 'Unisex',
    tinhNang: 'Thân da thật, đệm Nike Air',
    giaBanMin: 1650000,
    giaSauGiamMin: 1650000,
    tongDaBan: 65,
    trangThai: true,
    soLuong: 12,
  },
  {
    id: 3,
    tenSanPham: 'Converse Chuck Taylor High',
    tenThuongHieu: 'Converse',
    tenLoaiGiay: 'Classic',
    tenKieuDang: 'Cổ cao',
    tenChatLieu: 'Vải canvas',
    doiTuong: 'Nữ',
    tinhNang: 'Thân vải canvas, đế cao su vulcanized',
    giaBanMin: 950000,
    giaSauGiamMin: 890000,
    tongDaBan: 30,
    trangThai: true,
    soLuong: 8,
  },
  {
    id: 4,
    tenSanPham: 'Giày ngừng kinh doanh',
    tenThuongHieu: 'Adidas',
    tenLoaiGiay: 'Running',
    tenKieuDang: 'Running',
    tenChatLieu: 'Mesh',
    doiTuong: 'Nam',
    giaBanMin: 1200000,
    giaSauGiamMin: 1200000,
    trangThai: false,
    soLuong: 5,
  },
]

const sampleVariants = [
  { id: 101, idSanPham: 1, size: '41', stock: 5, trangThai: true },
  { id: 102, idSanPham: 1, size: '42', stock: 0, trangThai: true },
  { id: 201, idSanPham: 2, size: '41', stock: 4, trangThai: true },
  { id: 301, idSanPham: 3, size: '37', stock: 3, trangThai: true },
  { id: 401, idSanPham: 4, size: '41', stock: 5, trangThai: true },
]

// 1. Sản phẩm ngừng bán bị loại hoàn toàn
const runRes = scoreProductsByQuiz(sampleProducts, sampleVariants, {
  purpose: 'running_sport',
  gender: 'nam',
  style: 'sporty',
  material: 'mesh_knit',
  budget: '1m_1_5m',
  brands: [],
  size: '41',
})
assert.equal(runRes.isFallback, false)
assert.equal(runRes.topMatches[0].id, 1)
assert.ok(runRes.allScored.every((p) => p.id !== 4))
assert.ok(runRes.topMatches[0].matchPercent >= 90)

// 2. Chọn size 42 (biến thể size 42 của SP 1 hết hàng -> SP 1 không được đánh dấu còn size 42)
const size42Res = scoreProductsByQuiz(sampleProducts, sampleVariants, {
  ...DEFAULT_QUIZ_ANSWERS,
  purpose: 'running_sport',
  gender: 'nam',
  style: 'sporty',
  material: 'mesh_knit',
  budget: '1m_1_5m',
  size: '42',
})
assert.ok(!size42Res.allScored.find((p) => p.id === 1).matchReasons.includes('Còn size 42'))

// 3. Extract options chỉ lấy hãng & size còn tồn từ sản phẩm đang bán
const opts = extractAvailableOptions(sampleProducts, sampleVariants)
assert.deepEqual(opts.brands, ['Adidas', 'Converse', 'Nike'])
assert.deepEqual(opts.sizes, ['37', '41'])

// 4. Trường hợp không có mẫu đạt >= 55% phải bật isFallback và vẫn gợi ý gần nhất
const fallbackRes = scoreProductsByQuiz(sampleProducts, sampleVariants, {
  purpose: 'walking_outdoor',
  gender: 'nam',
  style: 'high',
  material: 'suede_canvas',
  budget: 'over_2m',
  brands: ['Puma'],
  size: '45',
})
assert.equal(fallbackRes.isFallback, true)
assert.ok(fallbackRes.topMatches.length > 0)

// 5. Tóm tắt đáp án trả về đủ nhãn
const tags = summarizeAnswers({
  purpose: 'daily_casual',
  gender: 'unisex',
  style: 'low',
  material: 'leather',
  budget: 'under_1m',
  brands: ['Nike'],
  size: '41',
})
assert.equal(tags.length, 7)

console.log('verify-quiz-matcher: ALL PASS (5 assertions)')
