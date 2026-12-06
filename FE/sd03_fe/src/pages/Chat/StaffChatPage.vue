<script setup>
import { ref, computed, watch, onMounted, onUnmounted, nextTick } from 'vue'
import {
  dsHoiThoaiNhanVien,
  guiTinNhanVien,
  layTinNhanVien,
  danhDaDocNhanVien,
  dongHoiThoai,
  tiepNhanHoiThoai,
  danhDauDaXuLyDanhGia,
} from '@/api/chat'
import { initialsOf } from '@/utils/format'

const STAFF_SESSION_TIMEOUT_MS = 10 * 60 * 1000

const dsHoiThoai = ref([])
const tab = ref('all') // 'all' | 'mo' | 'lich-su'
const ratingFilter = ref('all')
const hoiThoaiChon = ref(null)
const tinNhan = ref([])
const noiDung = ref('')
const dangGui = ref(false)
const danhDauDangXuLy = ref(false)
const loi = ref('')
const danhSachRef = ref(null)
const nowMs = ref(Date.now())
const deadlineMap = ref({})
const autoPolledIds = ref({})
let timer = null
let countdownTimer = null
let tuId = 0

const syncDeadlines = (list) => {
  const next = { ...deadlineMap.value }
  for (const h of list) {
    if (!h?.id || h.trangThai === 'DONG') {
      if (h?.id) delete next[h.id]
      continue
    }
    if (h.thoiGianConLaiGiay != null && Number.isFinite(Number(h.thoiGianConLaiGiay))) {
      next[h.id] = Date.now() + Math.max(0, Number(h.thoiGianConLaiGiay)) * 1000
    } else {
      const raw = h.ngayCapNhat || h.ngayTao
      const ts = raw ? new Date(raw).getTime() : NaN
      next[h.id] = Number.isNaN(ts) ? Date.now() + STAFF_SESSION_TIMEOUT_MS : ts + STAFF_SESSION_TIMEOUT_MS
    }
  }
  deadlineMap.value = next
}

const displayNameOf = (h) => h?.hoTenKhach || h?.tenKhach || 'Khách ẩn danh'

const remSecOf = (h) => {
  if (!h || h.trangThai === 'DONG') return null
  const dl = deadlineMap.value[h.id]
  if (dl) return Math.max(0, Math.floor((dl - nowMs.value) / 1000))
  const raw = h.ngayCapNhat || h.ngayTao
  if (!raw) return null
  const ts = new Date(raw).getTime()
  if (Number.isNaN(ts)) return null
  return Math.max(0, Math.floor((ts + STAFF_SESSION_TIMEOUT_MS - nowMs.value) / 1000))
}

const thoiGianConLai = (h) => {
  const sec = remSecOf(h)
  if (sec == null) return ''
  const m = String(Math.floor(sec / 60)).padStart(2, '0')
  const s = String(sec % 60).padStart(2, '0')
  return `${m}:${s}`
}

const canhBaoThoiGian = computed(() => {
  const sec = remSecOf(hoiThoaiChon.value)
  if (sec == null || sec > 120) return ''
  if (sec <= 0) return '⌛ Phiên hỗ trợ đã hết 10 phút không hoạt động, đang cập nhật...'
  if (sec <= 30) return `⚠️ Sắp tự động đóng sau ${sec} giây nếu hai bên chưa nhắn thêm tin!`
  return `⏰ Sắp hết thời gian hỗ trợ (còn ${thoiGianConLai(hoiThoaiChon.value)}). Hãy nhắn tin để tiếp tục phiên!`
})

const ratedList = computed(() => dsHoiThoai.value.filter((h) => Number(h.soSao) >= 1 && Number(h.soSao) <= 5))
const ratedCount = computed(() => ratedList.value.length)
const avgRatingText = computed(() => {
  if (!ratedCount.value) return '0.0'
  const total = ratedList.value.reduce((s, h) => s + Number(h.soSao || 0), 0)
  return (total / ratedCount.value).toFixed(1)
})
const goodCount = computed(() => ratedList.value.filter((h) => Number(h.soSao) >= 4).length)
const midCount = computed(() => ratedList.value.filter((h) => Number(h.soSao) === 3).length)
const badCount = computed(() => ratedList.value.filter((h) => Number(h.soSao) <= 2).length)
const needHandleCount = computed(() =>
  ratedList.value.filter((h) => Number(h.soSao) <= 2 && !h.daXuLyDanhGia).length,
)
const unratedCount = computed(() =>
  dsHoiThoai.value.filter((h) => h.trangThai === 'DONG' && h.soSao == null).length,
)

const chonRatingFilter = (key) => {
  ratingFilter.value = key
  if (key !== 'all') {
    tab.value = 'all'
  }
}

const dsHienThi = computed(() =>
  dsHoiThoai.value.filter((h) => {
    if (tab.value === 'mo' && h.trangThai === 'DONG') return false
    if (tab.value === 'lich-su' && h.trangThai !== 'DONG') return false

    const rf = ratingFilter.value
    if (rf === 'all') return true
    if (rf === 'good') return Number(h.soSao) >= 4
    if (rf === 'mid') return Number(h.soSao) === 3
    if (rf === 'bad') return Number(h.soSao) >= 1 && Number(h.soSao) <= 2
    if (rf === 'need_handle') return Number(h.soSao) >= 1 && Number(h.soSao) <= 2 && !h.daXuLyDanhGia
    if (rf === 'unrated') return h.trangThai === 'DONG' && h.soSao == null
    if (rf.startsWith('star_')) return Number(h.soSao) === Number(rf.slice(5))
    return true
  }),
)

const ratingPillClass = (star) => {
  const n = Number(star)
  if (n >= 4) return 'rate-good'
  if (n === 3) return 'rate-mid'
  return 'rate-bad'
}

const taiDanhSach = async () => {
  try {
    const ds = await dsHoiThoaiNhanVien()
    dsHoiThoai.value = ds
    syncDeadlines(ds)
    if (hoiThoaiChon.value) {
      const capNhat = ds.find((h) => h.id === hoiThoaiChon.value.id)
      if (capNhat) hoiThoaiChon.value = capNhat
    }
  } catch (e) {
    loi.value = e.message
  }
}

const chonHoiThoai = async (h) => {
  hoiThoaiChon.value = h
  tinNhan.value = []
  tuId = 0
  loi.value = ''
  try {
    const ds = await layTinNhanVien(h.id, tuId)
    tinNhan.value = [...ds]
    if (ds.length) tuId = ds[ds.length - 1].id
    danhDaDocNhanVien(h.id).catch(() => {})
    await nextTick()
    cuonDuoi()
  } catch (e) {
    loi.value = e.message
  }
}

const poll = async () => {
  try {
    await taiDanhSach()
    if (!hoiThoaiChon.value) return
    const ds = await layTinNhanVien(hoiThoaiChon.value.id, tuId)
    if (ds.length) {
      tinNhan.value = [...tinNhan.value, ...ds]
      tuId = ds[ds.length - 1].id
      danhDaDocNhanVien(hoiThoaiChon.value.id).catch(() => {})
      await nextTick()
      cuonDuoi()
    }
  } catch {
    /* bỏ qua poll lỗi */
  }
}

const cuonDuoi = () => {
  const el = danhSachRef.value
  if (el) el.scrollTop = el.scrollHeight
}

const gui = async () => {
  const text = noiDung.value.trim()
  if (!text || dangGui.value || !hoiThoaiChon.value) return
  dangGui.value = true
  loi.value = ''
  try {
    const tin = await guiTinNhanVien(hoiThoaiChon.value.id, text)
    tinNhan.value = [...tinNhan.value, tin]
    tuId = tin.id
    noiDung.value = ''
    deadlineMap.value = {
      ...deadlineMap.value,
      [hoiThoaiChon.value.id]: Date.now() + STAFF_SESSION_TIMEOUT_MS,
    }
    delete autoPolledIds.value[hoiThoaiChon.value.id]
    await taiDanhSach()
    await nextTick()
    cuonDuoi()
  } catch (e) {
    loi.value = e.message
    await poll()
  } finally {
    dangGui.value = false
  }
}

const dong = async () => {
  if (!hoiThoaiChon.value) return
  try {
    await dongHoiThoai(hoiThoaiChon.value.id)
    hoiThoaiChon.value = null
    tinNhan.value = []
    await taiDanhSach()
  } catch (e) {
    loi.value = e.message
  }
}

const tiepNhan = async () => {
  if (!hoiThoaiChon.value) return
  try {
    hoiThoaiChon.value = await tiepNhanHoiThoai(hoiThoaiChon.value.id)
    deadlineMap.value = {
      ...deadlineMap.value,
      [hoiThoaiChon.value.id]: Date.now() + STAFF_SESSION_TIMEOUT_MS,
    }
    await taiDanhSach()
  } catch (e) {
    loi.value = e.message
  }
}

const danhDauDaXuLy = async () => {
  if (!hoiThoaiChon.value?.id || danhDauDangXuLy.value) return
  danhDauDangXuLy.value = true
  loi.value = ''
  try {
    const capNhat = await danhDauDaXuLyDanhGia(hoiThoaiChon.value.id)
    hoiThoaiChon.value = capNhat
    await taiDanhSach()
  } catch (e) {
    loi.value = e.message
  } finally {
    danhDauDangXuLy.value = false
  }
}

watch(
  () => remSecOf(hoiThoaiChon.value),
  (sec) => {
    const h = hoiThoaiChon.value
    if (sec === 0 && h?.id && h.trangThai !== 'DONG' && !autoPolledIds.value[h.id]) {
      autoPolledIds.value[h.id] = true
      poll()
    }
  },
)

const tenNguoiGui = (t) => {
  if (t.loaiNguoiGui === 'KHACH') return t.tenNguoiGui || 'Khách'
  if (t.loaiNguoiGui === 'AI') return 'AI'
  if (t.loaiNguoiGui === 'HE_THONG') return 'Hệ thống'
  return t.tenNguoiGui || 'Nhân viên'
}

const gio = (s) => {
  if (!s) return ''
  try {
    return new Date(s).toLocaleTimeString('vi-VN', { hour: '2-digit', minute: '2-digit' })
  } catch {
    return ''
  }
}

onMounted(() => {
  taiDanhSach()
  timer = setInterval(poll, 3000)
  countdownTimer = setInterval(() => {
    nowMs.value = Date.now()
  }, 1000)
})
onUnmounted(() => {
  if (timer) clearInterval(timer)
  if (countdownTimer) clearInterval(countdownTimer)
})
</script>

<template>
  <div class="staff-chat">
    <aside class="conv-list">
      <div class="conv-header-block">
        <div class="conv-title-row">
          <h2>Hội thoại khách hàng</h2>
        </div>

        <div class="rating-summary-box">
          <div class="rating-avg">
            <strong>{{ avgRatingText }}</strong>
            <span>/5 ★</span>
          </div>
          <div class="rating-meta-lines">
            <span class="rating-total">{{ ratedCount }} đánh giá</span>
            <span v-if="needHandleCount > 0" class="rating-urgent-cnt">
              {{ needHandleCount }} cần xử lý
            </span>
          </div>
        </div>

        <div class="rating-pills-row">
          <button type="button" class="rate-pill pill-all" :class="{ active: ratingFilter === 'all' }" @click="chonRatingFilter('all')">
            Tất cả
          </button>
          <button type="button" class="rate-pill pill-good" :class="{ active: ratingFilter === 'good' }" @click="chonRatingFilter('good')">
            Tốt {{ goodCount }}
          </button>
          <button type="button" class="rate-pill pill-mid" :class="{ active: ratingFilter === 'mid' }" @click="chonRatingFilter('mid')">
            TB {{ midCount }}
          </button>
          <button type="button" class="rate-pill pill-bad" :class="{ active: ratingFilter === 'bad' }" @click="chonRatingFilter('bad')">
            Xấu {{ badCount }}
          </button>
          <button type="button" class="rate-pill pill-handle" :class="{ active: ratingFilter === 'need_handle' }" @click="chonRatingFilter('need_handle')">
            Cần xử lý {{ needHandleCount }}
          </button>
        </div>

        <div class="rating-pills-row">
          <button type="button" class="rate-pill pill-sub" :class="{ active: ratingFilter === 'unrated' }" @click="chonRatingFilter('unrated')">
            Chưa đánh giá {{ unratedCount }}
          </button>
          <button
            v-for="s in [5, 4, 3, 2, 1]"
            :key="s"
            type="button"
            class="rate-pill pill-sub"
            :class="{ active: ratingFilter === `star_${s}` }"
            @click="chonRatingFilter(`star_${s}`)"
          >
            {{ s }}★
          </button>
        </div>
      </div>

      <nav class="chat-queue-tabs">
        <button type="button" :class="{ active: tab === 'all' }" @click="tab = 'all'">Tất cả</button>
        <button type="button" :class="{ active: tab === 'mo' }" @click="tab = 'mo'">Đang mở</button>
        <button type="button" :class="{ active: tab === 'lich-su' }" @click="tab = 'lich-su'">Đã đóng</button>
      </nav>

      <div class="conv-items-scroll">
        <p v-if="!dsHoiThoai.length" class="empty">Chưa có hội thoại nào</p>
        <p v-if="dsHoiThoai.length && !dsHienThi.length" class="empty">Không có hội thoại trong mục này</p>
        <button
          v-for="h in dsHienThi"
          :key="h.id"
          type="button"
          class="conv-item"
          :class="{ active: hoiThoaiChon?.id === h.id }"
          @click="chonHoiThoai(h)"
        >
          <div class="conv-avatar">{{ initialsOf(displayNameOf(h)) }}</div>
          <div class="conv-body">
            <div class="conv-top">
              <strong class="conv-name">{{ displayNameOf(h) }}</strong>
              <div class="conv-right-meta">
                <span v-if="h.tinChuaDoc" class="badge">{{ h.tinChuaDoc }}</span>
                <span class="conv-time">{{ gio(h.thoiGianTinCuoi || h.ngayCapNhat || h.ngayTao) }}</span>
              </div>
            </div>
            <div v-if="h.soDienThoaiKhach" class="conv-phone">{{ h.soDienThoaiKhach }}</div>
            <div class="conv-snippet">
              <template v-if="h.soSao != null">
                <span class="snippet-star">⭐</span>
                <span>Đánh giá: {{ h.soSao }} sao</span>
                <span v-if="h.nhanXetDanhGia" class="text-muted"> · {{ h.nhanXetDanhGia }}</span>
              </template>
              <template v-else>
                {{ h.tinNhanCuoi || 'Chưa có tin nhắn' }}
              </template>
            </div>
            <div class="conv-bottom">
              <div class="conv-bottom-left">
                <span class="conv-status-chip" :class="h.trangThai">
                  {{ h.trangThai === 'CHO_TIEP_NHAN' ? 'Chờ tiếp nhận' : h.trangThai === 'DANG_MO' ? 'Đang mở' : 'Đã đóng' }}
                </span>
                <span
                  v-if="h.trangThai !== 'DONG' && thoiGianConLai(h)"
                  class="conv-mini-ttl"
                  :class="{
                    'is-warn': remSecOf(h) != null && remSecOf(h) <= 120 && remSecOf(h) > 30,
                    'is-urgent': remSecOf(h) != null && remSecOf(h) <= 30,
                  }"
                >
                  {{ thoiGianConLai(h) }}
                </span>
                <span v-if="h.soSao != null && h.soSao <= 2 && !h.daXuLyDanhGia" class="conv-need-handle">
                  Cần xử lý
                </span>
              </div>
              <span v-if="h.soSao != null" class="conv-star-badge" :class="ratingPillClass(h.soSao)">
                ⭐ {{ h.soSao }}★
              </span>
            </div>
          </div>
        </button>
      </div>
    </aside>

    <section class="chat-area">
      <div v-if="!hoiThoaiChon" class="chat-placeholder">
        <p>Chọn một hội thoại bên trái để bắt đầu trả lời khách</p>
      </div>
      <template v-else>
        <header class="chat-top">
          <div>
            <strong>{{ displayNameOf(hoiThoaiChon) }}</strong>
            <span v-if="hoiThoaiChon.soDienThoaiKhach" class="top-phone">· {{ hoiThoaiChon.soDienThoaiKhach }}</span>
            <span class="status" :class="hoiThoaiChon.trangThai">
              {{ hoiThoaiChon.trangThai === 'CHO_TIEP_NHAN' ? 'Chờ tiếp nhận' : hoiThoaiChon.trangThai === 'DANG_MO' ? 'Đang mở' : 'Đã đóng' }}
            </span>
            <span
              v-if="thoiGianConLai(hoiThoaiChon)"
              class="session-ttl"
              :class="{
                'is-warn': remSecOf(hoiThoaiChon) != null && remSecOf(hoiThoaiChon) <= 120 && remSecOf(hoiThoaiChon) > 30,
                'is-urgent': remSecOf(hoiThoaiChon) != null && remSecOf(hoiThoaiChon) <= 30,
              }"
            >
              Tự đóng sau {{ thoiGianConLai(hoiThoaiChon) }}
            </span>
          </div>
          <button v-if="hoiThoaiChon.trangThai === 'DANG_MO'" type="button" class="btn-chat-action" @click="dong">
            Đóng hội thoại
          </button>
          <button v-if="hoiThoaiChon.trangThai === 'CHO_TIEP_NHAN'" type="button" class="btn-chat-action" @click="tiepNhan">
            Tiếp nhận
          </button>
        </header>

        <div v-if="canhBaoThoiGian" class="staff-time-alert">
          {{ canhBaoThoiGian }}
        </div>

        <div v-if="hoiThoaiChon.soSao != null" class="rating-detail-banner">
          <div class="rating-detail-left">
            <span class="conv-star-badge" :class="ratingPillClass(hoiThoaiChon.soSao)">
              ⭐ {{ hoiThoaiChon.soSao }}/5 sao
            </span>
            <span v-if="hoiThoaiChon.nhanXetDanhGia" class="rating-detail-comment">
              “{{ hoiThoaiChon.nhanXetDanhGia }}”
            </span>
            <span v-else class="rating-detail-comment text-muted">Khách hàng không để lại nhận xét thêm.</span>
          </div>
          <div class="rating-detail-right">
            <span v-if="hoiThoaiChon.daXuLyDanhGia" class="rating-handled-tag">✓ Đã xử lý</span>
            <button
              v-else-if="hoiThoaiChon.soSao <= 2"
              type="button"
              class="btn-mark-handled"
              :disabled="danhDauDangXuLy"
              @click="danhDauDaXuLy"
            >
              {{ danhDauDangXuLy ? 'Đang lưu...' : 'Đánh dấu đã xử lý' }}
            </button>
          </div>
        </div>

        <div ref="danhSachRef" class="messages">
          <p v-if="loi" class="error">{{ loi }}</p>
          <p v-if="!tinNhan.length && !loi" class="empty-msg">Chưa có tin nhắn</p>
          <div v-for="t in tinNhan" :key="t.id" class="msg" :class="{
            me: t.loaiNguoiGui === 'NHAN_VIEN',
            guest: t.loaiNguoiGui === 'KHACH',
            ai: t.loaiNguoiGui === 'AI',
            system: t.loaiNguoiGui === 'HE_THONG',
          }">
            <div class="msg-head">
              <span>{{ tenNguoiGui(t) }}</span>
              <span class="time">{{ gio(t.ngayTao) }}</span>
            </div>
            <p class="msg-text">{{ t.noiDung }}</p>
          </div>
        </div>

        <form class="composer" @submit.prevent="gui">
          <input
            v-model="noiDung"
            type="text"
            :placeholder="hoiThoaiChon.trangThai === 'DONG' ? 'Hội thoại đã kết thúc' : hoiThoaiChon.trangThai === 'CHO_TIEP_NHAN' ? 'Tiếp nhận hội thoại để trả lời' : 'Nhập trả lời cho khách...'"
            :disabled="dangGui || hoiThoaiChon.trangThai !== 'DANG_MO'"
            maxlength="2000"
          />
          <button type="submit" :disabled="dangGui || !noiDung.trim() || hoiThoaiChon.trangThai !== 'DANG_MO'">
            {{ dangGui ? '...' : 'Gửi' }}
          </button>
        </form>
      </template>
    </section>
  </div>
</template>

<style scoped>
.staff-chat {
  display: flex;
  height: calc(100vh - 120px);
  min-height: 480px;
  border: 1px solid #e2e8f0;
  border-radius: 12px;
  overflow: hidden;
  background: #fff;
}

.conv-list {
  width: 345px;
  border-right: 1px solid #e2e8f0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  background: #f8fafc;
}

.conv-header-block {
  padding: 12px 12px 10px;
  background: #fff;
  border-bottom: 1px solid #e2e8f0;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.conv-title-row h2 {
  margin: 0;
  font-size: 14px;
  font-weight: 700;
  color: #0f172a;
}

.rating-summary-box {
  display: flex;
  align-items: center;
  gap: 12px;
}

.rating-avg {
  display: flex;
  align-items: baseline;
  gap: 3px;
}

.rating-avg strong {
  font-size: 26px;
  font-weight: 800;
  color: #d97706;
  line-height: 1;
}

.rating-avg span {
  font-size: 13px;
  font-weight: 700;
  color: #64748b;
}

.rating-meta-lines {
  display: flex;
  flex-direction: column;
  font-size: 12px;
  line-height: 1.35;
}

.rating-total {
  color: #475569;
  font-weight: 600;
}

.rating-urgent-cnt {
  color: #b91c1c;
  font-weight: 700;
}

.rating-pills-row {
  display: flex;
  flex-wrap: wrap;
  gap: 5px;
}

.rate-pill {
  border-radius: 999px;
  padding: 3px 9px;
  font-size: 11px;
  font-weight: 600;
  cursor: pointer;
  background: #fff;
  border: 1px solid #cbd5e1;
  color: #334155;
  white-space: nowrap;
}

.rate-pill.pill-all.active {
  background: #334155;
  border-color: #334155;
  color: #fff;
}

.rate-pill.pill-good {
  border-color: #bbf7d0;
  color: #15803d;
}
.rate-pill.pill-good.active {
  background: #16a34a;
  border-color: #16a34a;
  color: #fff;
}

.rate-pill.pill-mid {
  border-color: #fde68a;
  color: #b45309;
}
.rate-pill.pill-mid.active {
  background: #d97706;
  border-color: #d97706;
  color: #fff;
}

.rate-pill.pill-bad,
.rate-pill.pill-handle {
  border-color: #fecaca;
  color: #b91c1c;
}
.rate-pill.pill-bad.active,
.rate-pill.pill-handle.active {
  background: #dc2626;
  border-color: #dc2626;
  color: #fff;
}

.rate-pill.pill-sub.active {
  background: #1e293b;
  border-color: #1e293b;
  color: #fff;
}

.chat-queue-tabs { display: grid; grid-template-columns: repeat(3, 1fr); gap: 4px; padding: 6px 8px; background: #fff; border-bottom: 1px solid #e2e8f0; }
.chat-queue-tabs button { border: 0; border-radius: 7px; padding: 6px 4px; background: transparent; color: #475569; font-size: 11.5px; cursor: pointer; }
.chat-queue-tabs button.active { background: #eff6ff; color: #1d4ed8; font-weight: 700; }

.conv-items-scroll {
  flex: 1;
  overflow-y: auto;
  padding: 6px;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.conv-item {
  border: 1px solid #e2e8f0;
  border-radius: 10px;
  background: #fff;
  padding: 10px;
  text-align: left;
  cursor: pointer;
  width: 100%;
  display: flex;
  gap: 10px;
  align-items: flex-start;
  transition: all 0.15s ease;
}

.conv-item:hover {
  background: #f8fafc;
  border-color: #cbd5e1;
}

.conv-item.active {
  background: #eff6ff;
  border: 1.5px solid #0f172a;
}

.conv-avatar {
  width: 34px;
  height: 34px;
  border-radius: 50%;
  background: #f1f5f9;
  color: #334155;
  font-size: 12px;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.conv-body {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.conv-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 6px;
}

.conv-name {
  font-size: 13px;
  font-weight: 700;
  color: #0f172a;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.conv-right-meta {
  display: flex;
  align-items: center;
  gap: 5px;
  flex-shrink: 0;
}

.conv-time {
  font-size: 11px;
  color: #94a3b8;
  font-variant-numeric: tabular-nums;
}

.badge {
  background: #dc2626;
  color: #fff;
  font-size: 10.5px;
  font-weight: 700;
  border-radius: 10px;
  padding: 1px 6px;
}

.conv-phone {
  font-size: 11.5px;
  color: #64748b;
  font-variant-numeric: tabular-nums;
}

.conv-snippet {
  font-size: 12px;
  color: #334155;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.snippet-star {
  margin-right: 3px;
}

.conv-bottom {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
  margin-top: 2px;
}

.conv-bottom-left {
  display: flex;
  align-items: center;
  gap: 5px;
  flex-wrap: wrap;
}

.conv-status-chip {
  font-size: 11px;
  font-weight: 600;
  padding: 2px 8px;
  border-radius: 999px;
  background: #f1f5f9;
  color: #334155;
}
.conv-status-chip.DANG_MO {
  background: #dcfce7;
  color: #15803d;
}
.conv-status-chip.CHO_TIEP_NHAN {
  background: #fef3c7;
  color: #b45309;
}

.conv-mini-ttl {
  font-size: 10.5px;
  font-weight: 700;
  padding: 1px 6px;
  border-radius: 999px;
  background: #fffbeb;
  color: #92400e;
  border: 1px solid #fde68a;
  font-variant-numeric: tabular-nums;
}
.conv-mini-ttl.is-warn {
  background: #ffedd5;
  border-color: #fdba74;
  color: #c2410c;
}
.conv-mini-ttl.is-urgent {
  background: #fee2e2;
  border-color: #fca5a5;
  color: #b91c1c;
}

.conv-need-handle {
  font-size: 10.5px;
  font-weight: 700;
  color: #dc2626;
}

.conv-star-badge {
  font-size: 11px;
  font-weight: 700;
  padding: 2px 8px;
  border-radius: 999px;
  white-space: nowrap;
}
.conv-star-badge.rate-good {
  background: #dcfce7;
  color: #15803d;
}
.conv-star-badge.rate-mid {
  background: #fef3c7;
  color: #b45309;
}
.conv-star-badge.rate-bad {
  background: #fee2e2;
  color: #b91c1c;
}

.top-phone {
  margin-left: 6px;
  font-size: 12.5px;
  color: #64748b;
}

.staff-time-alert {
  padding: 7px 16px;
  background: #fef2f2;
  border-bottom: 1px solid #fecaca;
  color: #b91c1c;
  font-size: 12.5px;
  font-weight: 700;
}

.rating-detail-banner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px;
  padding: 8px 16px;
  background: #f8fafc;
  border-bottom: 1px solid #e2e8f0;
}

.rating-detail-left {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.rating-detail-comment {
  font-size: 12.5px;
  color: #334155;
  font-style: italic;
}

.btn-mark-handled {
  border: 1px solid #dc2626;
  background: #dc2626;
  color: #fff;
  border-radius: 7px;
  padding: 4px 10px;
  font-size: 12px;
  font-weight: 700;
  cursor: pointer;
}

.rating-handled-tag {
  font-size: 12px;
  font-weight: 700;
  color: #15803d;
  background: #dcfce7;
  padding: 3px 9px;
  border-radius: 999px;
}

.chat-area {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.chat-placeholder {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #64748b;
}

.chat-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  padding: 12px 16px;
  border-bottom: 1px solid #e2e8f0;
}

.status {
  margin-left: 10px;
  font-size: 12px;
  color: #64748b;
}

.status.DANG_MO {
  color: #16a34a;
  font-weight: 600;
}

.session-ttl {
  margin-left: 8px;
  padding: 2px 8px;
  border-radius: 999px;
  background: #fffbeb;
  border: 1px solid #fde68a;
  color: #92400e;
  font-size: 11.5px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
}

.session-ttl.is-warn {
  background: #ffedd5;
  border-color: #fdba74;
  color: #c2410c;
}

.session-ttl.is-urgent {
  background: #fee2e2;
  border-color: #fca5a5;
  color: #b91c1c;
}

.btn-chat-action {
  border: 1px solid #fecaca;
  background: #fef2f2;
  color: #dc2626;
  border-radius: 8px;
  padding: 6px 12px;
  font-size: 12.5px;
  font-weight: 600;
  white-space: nowrap;
  flex-shrink: 0;
  cursor: pointer;
}

.messages {
  flex: 1;
  overflow-y: auto;
  padding: 16px;
  display: flex;
  flex-direction: column;
  gap: 10px;
  background: #f8fafc;
}

.msg {
  max-width: 70%;
  background: #fff;
  border: 1px solid #e2e8f0;
  border-radius: 12px;
  padding: 8px 12px;
  align-self: flex-start;
}

.msg.me {
  align-self: flex-end;
  background: #2563eb;
  border-color: #2563eb;
  color: #fff;
}

.msg.ai {
  background: #f0f9ff;
  border-color: #bae6fd;
}

.msg.system {
  align-self: center;
  max-width: 85%;
  background: #f1f5f9;
  border-color: #cbd5e1;
  color: #475569;
  text-align: center;
  font-style: italic;
}

.msg.me .msg-head {
  color: #bfdbfe;
}

.msg-head {
  display: flex;
  gap: 8px;
  font-size: 11px;
  font-weight: 700;
  color: #64748b;
  margin-bottom: 2px;
  text-transform: uppercase;
}

.time {
  font-weight: 500;
  opacity: 0.8;
}

.msg-text {
  margin: 0;
  font-size: 13.5px;
  line-height: 1.45;
  white-space: pre-wrap;
  word-break: break-word;
}

.empty-msg {
  text-align: center;
  color: #94a3b8;
  margin-top: 32px;
}

.error {
  color: #dc2626;
  text-align: center;
  font-size: 13px;
}

.empty {
  padding: 16px;
  color: #94a3b8;
  font-size: 13px;
}

.composer {
  display: flex;
  gap: 8px;
  padding: 12px;
  border-top: 1px solid #e2e8f0;
  background: #fff;
}

.composer input {
  flex: 1;
  min-width: 0;
  border: 1px solid #cbd5e1;
  border-radius: 8px;
  padding: 10px 12px;
  font-size: 13.5px;
  outline: none;
  box-sizing: border-box;
}

.composer button {
  border: none;
  background: #2563eb;
  color: #fff;
  border-radius: 8px;
  padding: 0 18px;
  font-weight: 700;
  font-size: 13.5px;
  white-space: nowrap;
  flex-shrink: 0;
  cursor: pointer;
}

.composer button:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}

@media (max-width: 960px) {
  .conv-list {
    width: 260px;
    flex-shrink: 0;
  }
  .composer {
    padding: 8px;
    gap: 6px;
  }
  .composer button {
    padding: 0 12px;
  }
}
</style>
