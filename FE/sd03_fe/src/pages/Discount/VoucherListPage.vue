<script setup>
import axios from "axios";
import Swal from "sweetalert2";
import { computed, inject, onMounted, reactive, ref } from "vue";
import PaginationBar from "@/components/PaginationBar.vue";
import SearchableSelect from "@/components/SearchableSelect.vue";

const apiDiscount = inject("baseAPI");

const listDiscount = ref([]);
const page = ref(0);
const pageSize = ref(10);
const totalPages = ref(0);
const totalElements = ref(0);

/* ---------------- Bộ lọc ---------------- */
const emptyFilter = () => ({
  keyword: "",
  discountType: "",
  status: "",
  scope: "",
  fromDate: "",
  toDate: "",
});

// Giá trị đang nhập trên form
const filter = reactive(emptyFilter());
// Giá trị đã áp dụng (dùng để gọi API / phân trang)
const applied = reactive(emptyFilter());

const hasFilter = computed(() => Object.values(applied).some((v) => v));

/* ---------------- Cache danh sách ban đầu ---------------- */
try {
  const cachedVouchers = localStorage.getItem("voucher_initial_list_cache");
  if (cachedVouchers) {
    const parsed = JSON.parse(cachedVouchers);
    if (parsed && Array.isArray(parsed.content)) {
      listDiscount.value = parsed.content;
      page.value = parsed.number || 0;
      totalPages.value = parsed.totalPages || 1;
      totalElements.value = parsed.totalElements || parsed.content.length;
    }
  }
} catch {
  // Cache sai định dạng hoặc bị chặn thì tải lại danh sách từ API.
}

/* ---------------- Tải dữ liệu ---------------- */
const getData = async (p = 0) => {
  try {
    const res = await axios.get(apiDiscount + "admin/phieu-giam-gia", {
      params: {
        page: p,
        size: pageSize.value,
        // ⚠️ đổi tên param cho khớp backend
        keyword: applied.keyword || undefined,
        loaiGiamGia: applied.discountType || undefined,
        trangThai: applied.status || undefined,
        phamVi: applied.scope || undefined,
        tuNgay: applied.fromDate || undefined,
        denNgay: applied.toDate || undefined,
      },
    });
    if (res.status === 200) {
      listDiscount.value = res.data.content;
      page.value = res.data.number;
      totalPages.value = res.data.totalPages;
      totalElements.value = res.data.totalElements;

      // chỉ cache khi không có bộ lọc
      if (p === 0 && !hasFilter.value) {
        localStorage.setItem(
          "voucher_initial_list_cache",
          JSON.stringify(res.data),
        );
      }
    }
  } catch (error) {
    console.error(error);
  }
};

/* Nhấn "Áp dụng" (hoặc Enter trong ô tìm kiếm) */
const applyFilter = () => {
  Object.assign(applied, filter);
  getData(0);
};

const resetFilter = () => {
  Object.assign(filter, emptyFilter());
  Object.assign(applied, emptyFilter());
  getData(0);
};

const isExhausted = (d) =>
  d?.soLuong != null && Number(d.soLuongDaSuDung ?? 0) >= Number(d.soLuong);

/* ---------------- Bật / tắt trạng thái ---------------- */
const toggleTrangThai = async (item) => {
  const willActivate = !item.trangThai;

  // Không cho kích hoạt lại nếu đã hết hạn hoặc hết lượt
  if (willActivate && item.ngayKetThuc && new Date(item.ngayKetThuc) < new Date()) {
    Swal.fire({
      icon: "warning",
      title: "Không thể kích hoạt",
      text: "Phiếu đã hết hạn, không thể kích hoạt lại",
      confirmButtonColor: "#dc2626",
    });
    return;
  }
  if (willActivate && isExhausted(item)) {
    Swal.fire({
      icon: "warning",
      title: "Không thể kích hoạt",
      text: "Phiếu đã hết lượt sử dụng, hãy tăng số lượng trước khi kích hoạt lại",
      confirmButtonColor: "#dc2626",
    });
    return;
  }

  const { isConfirmed } = await Swal.fire({
    icon: "question",
    title: willActivate ? "Kích hoạt phiếu?" : "Bỏ kích hoạt phiếu?",
    text: `Bạn có chắc muốn ${
      willActivate ? "kích hoạt" : "bỏ kích hoạt"
    } phiếu "${item.tenPhieuGiamGia}" không?`,
    showCancelButton: true,
    confirmButtonText: "Xác nhận",
    cancelButtonText: "Hủy",
    confirmButtonColor: "#dc2626",
    cancelButtonColor: "#6b7280",
    reverseButtons: true,
  });

  if (!isConfirmed) return; // Hủy -> giữ nguyên trạng thái cũ

  const oldValue = item.trangThai;
  item.trangThai = willActivate; // optimistic

  try {
    const res = await axios.put(
      apiDiscount + `admin/phieu-giam-gia/toggle-trang-thai/${item.id}`,
      { trangThai: willActivate },
    );
    item.trangThai = res.data.trangThai; // đồng bộ lại từ server
    try {
      localStorage.removeItem("voucher_initial_list_cache");
    } catch {
      // ignore storage failure
    }
    await getData(page.value);
    Swal.fire({
      icon: "success",
      title: res.data?.message || "Cập nhật thành công",
      timer: 1200,
      showConfirmButton: false,
    });
  } catch (error) {
    item.trangThai = oldValue; // rollback
    Swal.fire({
      icon: "error",
      title: "Cập nhật thất bại",
      text: error.response?.data?.message || "Vui lòng thử lại",
      confirmButtonColor: "#dc2626",
    });
  }
};

/* ---------------- Phân trang ---------------- */
const goToPage = (p) => {
  if (p < 0 || p >= totalPages.value || p === page.value) return;
  getData(p);
};

const onSizeChange = (s) => {
  pageSize.value = s;
  getData(0);
};

/* ---------------- Định dạng ---------------- */
const formatDiscount = (d) => {
  if (d && typeof d === "object") {
    return d.loaiGiamGia === "PERCENT"
      ? `${d.giaTriGiam}%`
      : `${Number(d.giaTriGiam || 0).toLocaleString("vi-VN")}đ`;
  }
  return d <= 100 ? d + "%" : Number(d || 0).toLocaleString("vi-VN") + "đ";
};

const formatMoney = (v) => `${Number(v || 0).toLocaleString("vi-VN")}đ`;

const formatDate = (s) => {
  if (!s) return "";
  const d = new Date(s);
  if (Number.isNaN(d.getTime())) return String(s);
  const p = (x) => String(x).padStart(2, "0");
  return `${p(d.getDate())}/${p(d.getMonth() + 1)}/${d.getFullYear()} ${p(d.getHours())}:${p(d.getMinutes())}`;
};

const getStatus = (d) => {
  const now = new Date();
  const start = new Date(d.ngayBatDau);
  const end = new Date(d.ngayKetThuc);

  if (!d.trangThai) return "Ngừng hoạt động";
  if (end < now) return "Hết hạn";
  if (isExhausted(d)) return "Hết lượt";
  if (start > now) return "Sắp diễn ra";
  return "Đang hoạt động";
};

const statusPill = (value) => {
  if (value === "Đang hoạt động") return "pill-green";
  if (value === "Sắp diễn ra") return "pill-amber";
  if (value === "Ngừng hoạt động") return "pill-red";
  return "pill-gray"; // Hết hạn
};

onMounted(() => getData(0));
</script>

<template>
  <div class="screen">
    <div class="screen-head">
      <div>
        <h1 class="screen-title">Quản lý phiếu giảm giá</h1>
      </div>
      <RouterLink
        :to="`/admin/phieu-giam-gia/add`"
        class="btn-add"
        type="button"
      >
        <svg
          viewBox="0 0 24 24"
          fill="none"
          stroke="currentColor"
          stroke-width="2.2"
          stroke-linecap="round"
        >
          <path d="M12 6v12M6 12h12" />
        </svg>
        Thêm phiếu giảm giá
      </RouterLink>
    </div>

    <!-- ============ Tìm kiếm & bộ lọc ============ -->
    <section class="panel filter-panel">
      <div class="filter-head">
        <div class="filter-title">
          <svg viewBox="0 0 24 24" fill="currentColor" aria-hidden="true">
            <path d="M3 4.6h18l-7.1 8.5v5.9l-3.8 2v-7.9L3 4.6z" />
          </svg>
          <h3>Tìm kiếm &amp; bộ lọc</h3>
        </div>
      </div>

      <form class="filter-row" @submit.prevent="applyFilter">
        <div class="f-item f-keyword">
          <label for="f-keyword">Mã / tên phiếu giảm giá</label>
          <input
            id="f-keyword"
            v-model.trim="filter.keyword"
            type="text"
            class="f-control"
            placeholder="Nhập mã hoặc tên phiếu"
          />
        </div>

        <div class="f-item">
          <label>Loại giảm</label>
          <SearchableSelect
            v-model="filter.discountType"
            :options="[
              { value: '', label: 'Tất cả' },
              { value: 'PERCENT', label: 'Giảm theo %' },
              { value: 'AMOUNT', label: 'Giảm tiền (VNĐ)' },
            ]"
            label-key="label"
            value-key="value"
            placeholder="Tất cả"
            search-placeholder="Tìm loại giảm..."
            @change="
              (v) => {
                filter.discountType = v === null || v === undefined ? '' : v;
              }
            "
          />
        </div>

        <div class="f-item">
          <label>Trạng thái</label>
          <SearchableSelect
            v-model="filter.status"
            :options="[
              { value: '', label: 'Tất cả' },
              { value: 'active', label: 'Đang hoạt động' },
              { value: 'upcoming', label: 'Sắp diễn ra' },
              { value: 'exhausted', label: 'Hết lượt' },
              { value: 'expired', label: 'Hết hạn' },
              { value: 'inactive', label: 'Ngừng hoạt động' },
            ]"
            label-key="label"
            value-key="value"
            placeholder="Tất cả"
            search-placeholder="Tìm trạng thái..."
            @change="
              (v) => {
                filter.status = v === null || v === undefined ? '' : v;
              }
            "
          />
        </div>

        <div class="f-item">
          <label>Loại phiếu</label>
          <SearchableSelect
            v-model="filter.scope"
            :options="[
              { value: '', label: 'Tất cả' },
              { value: 'CONG_KHAI', label: 'Công khai' },
              { value: 'CA_NHAN', label: 'Cá nhân' },
            ]"
            label-key="label"
            value-key="value"
            placeholder="Tất cả"
            search-placeholder="Tìm loại phiếu..."
            @change="
              (v) => {
                filter.scope = v === null || v === undefined ? '' : v;
              }
            "
          />
        </div>

        <div class="f-item">
          <label for="f-from">Từ ngày</label>
          <input
            id="f-from"
            v-model="filter.fromDate"
            type="date"
            class="f-control"
            :max="filter.toDate || undefined"
          />
        </div>

        <div class="f-item">
          <label for="f-to">Đến ngày</label>
          <input
            id="f-to"
            v-model="filter.toDate"
            type="date"
            class="f-control"
            :min="filter.fromDate || undefined"
          />
        </div>

        <div class="f-actions">
          <button
            type="button"
            class="btn-icon-reset"
            aria-label="Đặt lại bộ lọc"
            title="Đặt lại bộ lọc"
            @click="resetFilter"
          >
            <svg
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              stroke-width="2"
              stroke-linecap="round"
              stroke-linejoin="round"
            >
              <path d="M20 12a8 8 0 1 1-2.6-5.9" />
              <path d="M20 4v5h-5" />
            </svg>
          </button>
          <button type="submit" class="btn-apply">
            <svg
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              stroke-width="2"
              stroke-linecap="round"
            >
              <path d="M4 7h16M7 12h10M10 17h4" />
            </svg>
            Áp dụng
          </button>
        </div>
      </form>
    </section>

    <!-- ============ Danh sách ============ -->
    <section class="panel">
      <div class="panel-head">
        <span class="panel-icon is-red">
          <svg viewBox="0 0 24 24" fill="currentColor">
            <path
              d="M21.41 11.58l-9-9C12.05 2.22 11.55 2 11 2H4c-1.1 0-2 .9-2 2v7c0 .55.22 1.05.59 1.42l9 9c.36.36.86.58 1.41.58s1.05-.22 1.41-.59l7-7c.37-.36.59-.86.59-1.41s-.23-1.06-.59-1.42zM5.5 7C4.67 7 4 6.33 4 5.5S4.67 4 5.5 4 7 4.67 7 5.5 6.33 7 5.5 7z"
            />
          </svg>
        </span>
        <h3 class="panel-title">Danh sách phiếu giảm giá</h3>
        <span class="count-pill">{{ totalElements }} phiếu</span>
      </div>

      <div class="table-wrap">
        <table class="data-table">
          <thead>
            <tr>
              <th>STT</th>
              <th>Mã phiếu</th>
              <th>Tên phiếu</th>
              <th>Loại giảm</th>
              <th>Giá trị giảm</th>
              <th>Đơn tối thiểu</th>
              <th>Số lượng</th>
              <th>Phạm vi</th>
              <th>Thời gian</th>
              <th>Trạng thái</th>
              <th>Thao tác</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="(d, i) in listDiscount" :key="d.id || i">
              <td>{{ page * pageSize + i + 1 }}</td>
              <td>{{ d.maPhieuGiamGia }}</td>
              <td>{{ d.tenPhieuGiamGia }}</td>
              <td>{{ d.loaiGiamGia === "PERCENT" ? "Giảm theo %" : "Giảm tiền" }}</td>
              <td style="font-weight: bold">
                {{ formatDiscount(d) }}
              </td>
              <td>{{ formatMoney(d.hoaDonToiThieu) }}</td>
              <td>{{ d.soLuongDaSuDung ?? 0 }} / {{ d.soLuong }}</td>
              <td>
                <span
                  class="badge"
                  :class="
                    d.phamVi === 'CONG_KHAI' ? 'bg-success' : 'bg-secondary'
                  "
                >
                  {{ d.phamVi === "CONG_KHAI" ? "Công khai" : "Cá nhân" }}
                </span>
              </td>
              <td>
                {{ formatDate(d.ngayBatDau) }} - {{ formatDate(d.ngayKetThuc) }}
              </td>

              <td>
                <span class="pill" :class="statusPill(getStatus(d))">
                  {{ getStatus(d) }}
                </span>
              </td>
              <td>
                <div class="act-group">
                  <!-- Switch bật/tắt trạng thái (cho phép tắt phiếu đang bật kể cả đã hết hạn/hết lượt) -->
                  <label class="switch">
                    <input
                      type="checkbox"
                      :checked="Boolean(d.trangThai)"
                      :disabled="
                        !d.trangThai &&
                        (new Date(d.ngayKetThuc) < new Date() || isExhausted(d))
                      "
                      :title="
                        d.trangThai
                          ? 'Bấm để bỏ kích hoạt phiếu'
                          : new Date(d.ngayKetThuc) < new Date()
                            ? 'Phiếu đã hết hạn, không thể kích hoạt lại'
                            : isExhausted(d)
                              ? 'Phiếu đã hết lượt sử dụng'
                              : 'Bấm để kích hoạt phiếu'
                      "
                      @click.prevent="toggleTrangThai(d)"
                    />
                    <span class="slider"></span>
                  </label>

                  <!-- Nút sửa -->
                  <RouterLink
                    :to="`/admin/phieu-giam-gia/update/${d.id}`"
                    class="act-btn is-red"
                    aria-label="Sửa"
                  >
                    <svg
                      viewBox="0 0 24 24"
                      fill="none"
                      stroke="currentColor"
                      stroke-width="1.9"
                      stroke-linecap="round"
                      stroke-linejoin="round"
                    >
                      <path
                        d="M4 20h4l10.5-10.5a2.1 2.1 0 0 0-3-3L5 17v3zM14.5 6.5l3 3"
                      />
                    </svg>
                  </RouterLink>
                </div>
              </td>
            </tr>
            <tr v-if="!listDiscount.length">
              <td colspan="11" style="text-align: center">Không có dữ liệu</td>
            </tr>
          </tbody>
        </table>
      </div>

      <div v-if="totalPages > 1" class="table-card-foot">
        <PaginationBar
          :page="page"
          :total-pages="totalPages"
          :total-elements="totalElements"
          :page-size="pageSize"
          :sizes="[5, 10, 20, 50]"
          :from="listDiscount.length ? page * pageSize + 1 : 0"
          :to="page * pageSize + listDiscount.length"
          label="phiếu giảm giá"
          @change="goToPage"
          @size-change="onSizeChange"
        />
      </div>
    </section>
  </div>
</template>

<style scoped>
/* ---- Switch bật/tắt ---- */
.switch {
  position: relative;
  display: inline-block;
  width: 38px;
  height: 21px;
  flex-shrink: 0;
  margin: 0;
}

.switch input {
  opacity: 0;
  width: 0;
  height: 0;
}

.slider {
  position: absolute;
  cursor: pointer;
  inset: 0;
  background-color: #cbd5e1;
  border-radius: 999px;
  transition: 0.25s;
}

.slider::before {
  position: absolute;
  content: "";
  width: 15px;
  height: 15px;
  left: 3px;
  top: 3px;
  background-color: white;
  border-radius: 50%;
  transition: 0.25s;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.2);
}

.switch input:checked + .slider {
  background-color: #16a34a;
}

.switch input:checked + .slider::before {
  transform: translateX(17px);
}

.switch input:disabled + .slider {
  opacity: 0.5;
  cursor: not-allowed;
}

.switch input:focus-visible + .slider {
  outline: 2px solid #2563eb;
  outline-offset: 2px;
}

.act-group {
  display: flex;
  align-items: center;
  gap: 10px;
}

/* ---- Tìm kiếm & bộ lọc (cùng layout với đợt giảm giá) ---- */
.filter-panel {
  --red: #dc2626;
  --red-dark: #b91c1c;
  --line: #e2e8f0;
  --ink: #0f172a;
  --muted: #64748b;
}

.filter-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 1rem;
  margin-bottom: 1.1rem;
}

.filter-title {
  display: flex;
  align-items: center;
  gap: 0.7rem;
  color: var(--ink);
}
.filter-title svg {
  width: 22px;
  height: 22px;
  color: #374151;
}
.filter-title h3 {
  margin: 0;
  font-size: 14.5px;
  font-weight: 700;
}

.filter-head-right {
  display: flex;
  align-items: center;
  gap: 1rem;
}
.filter-count {
  font-size: 11.5px;
  color: var(--muted);
}
.filter-toggle {
  display: inline-flex;
  align-items: center;
  gap: 0.35rem;
  padding: 0;
  border: 0;
  background: none;
  font: inherit;
  font-weight: 600;
  color: var(--red);
  cursor: pointer;
}
.filter-toggle svg {
  width: 16px;
  height: 16px;
  transition: transform 0.2s;
}
.filter-toggle svg.is-flipped {
  transform: rotate(180deg);
}
.filter-toggle:focus-visible {
  outline: 2px solid var(--red);
  outline-offset: 3px;
  border-radius: 4px;
}

/* Lưới 12 cột, các ô rộng đều nhau (mỗi ô 1/4 hàng):
   Hàng 1: Tìm kiếm | Loại giảm | Trạng thái | Loại phiếu
   Hàng 2: Từ ngày | Đến ngày | (cụm nút căn phải) */
.filter-row {
  display: grid;
  grid-template-columns: repeat(12, minmax(0, 1fr));
  gap: 1.1rem 1.25rem;
  align-items: end;
}
.filter-row > .f-item {
  grid-column: span 3;
  min-width: 0;
}

.f-item label {
  display: block;
  margin-bottom: 0.4rem;
  font-size: 11.5px;
  color: var(--muted);
}

/* Ô nhập dùng chung, bo góc 8px */
.f-control {
  width: 100%;
  height: 44px;
  padding: 0 0.9rem;
  border: 1px solid var(--line);
  border-radius: 8px;
  background: #fff;
  font: inherit;
  font-size: 13px;
  color: var(--ink);
  outline: none;
  transition:
    border-color 0.15s,
    box-shadow 0.15s;
}
.f-control::placeholder {
  color: #9ca3af;
}
.f-control:focus {
  border-color: var(--red);
  box-shadow: 0 0 0 3px rgba(204, 0, 0, 0.12);
}

/* Cụm nút: reset (chỉ icon) + Áp dụng */
.f-actions {
  grid-column: span 6;
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 0.6rem;
}
.f-actions .btn-apply {
  min-width: 150px;
}

.btn-icon-reset {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 44px;
  height: 44px;
  padding: 0;
  border: 1px solid var(--line);
  border-radius: 8px;
  background: #fff;
  color: #374151;
  cursor: pointer;
  transition:
    background-color 0.15s,
    border-color 0.15s;
}
.btn-icon-reset svg {
  width: 18px;
  height: 18px;
}
.btn-icon-reset:hover {
  background: #f5f5f5;
  border-color: #9ca3af;
}
.btn-icon-reset:focus-visible,
.btn-apply:focus-visible {
  outline: 2px solid var(--red);
  outline-offset: 2px;
}

.btn-apply {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 0.5rem;
  height: 44px;
  padding: 0 1.4rem;
  border: 0;
  border-radius: 8px;
  background: var(--red);
  color: #fff;
  font: inherit;
  font-size: 13px;
  font-weight: 600;
  white-space: nowrap;
  cursor: pointer;
  transition: background-color 0.15s;
}
.btn-apply svg {
  width: 18px;
  height: 18px;
}
.btn-apply:hover {
  background: var(--red-dark);
}

/* Tablet: 2 cột, cụm nút chiếm cả hàng */
@media (max-width: 1100px) {
  .filter-row > .f-item {
    grid-column: span 6;
  }
  .filter-row > .f-actions {
    grid-column: 1 / -1;
  }
}

/* Điện thoại: 1 cột */
@media (max-width: 640px) {
  .filter-row > .f-item {
    grid-column: 1 / -1;
  }
  .filter-head {
    flex-wrap: wrap;
  }
  .f-actions .btn-apply {
    flex: 1;
  }
}
</style>
