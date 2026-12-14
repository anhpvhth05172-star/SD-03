<script setup>
import {
  reactive,
  computed,
  watch,
  inject,
  ref,
  nextTick,
  onMounted,
} from "vue";
import axios from "axios";
import Swal from "sweetalert2";
import { useRouter, useRoute } from "vue-router";
import SearchableSelect from "@/components/SearchableSelect.vue";
import CurrencyInput from "@/components/CurrencyInput.vue";

const router = useRouter();
const route = useRoute();
const baseAPI = inject("baseAPI");
const saving = ref(false);
const loadingForm = ref(true);
const hydrating = ref(true); // true khi đang đổ dữ liệu cũ vào form -> tắt các watcher reset

/* ⚠️ Route cần có param :id, ví dụ /admin/phieu-giam-gia/update/:id */
const id = route.params.id;

const LOAI_GIAM = { percent: "PERCENT", cash: "AMOUNT" };
const LOAI_GIAM_NGUOC = { PERCENT: "percent", AMOUNT: "cash" };
const PHAM_VI = { public: "CONG_KHAI", private: "CA_NHAN" };
const PHAM_VI_NGUOC = { CONG_KHAI: "public", CA_NHAN: "private" };

/* Thời điểm hiện tại theo giờ local, dạng "YYYY-MM-DDTHH:mm" (khớp datetime-local) */
const getNow = () => {
  const d = new Date();
  return new Date(d.getTime() - d.getTimezoneOffset() * 60000)
    .toISOString()
    .slice(0, 16);
};
const nowStr = ref(getNow());

const form = reactive({
  code: "", // mã phiếu: chỉ hiển thị, không cho sửa
  name: "",
  quantity: null,
  usedCount: 0, // soLuongDaSuDung: chỉ đọc
  limitPerUser: null, // gioiHanMoiTaiKhoan
  minOrder: null,
  discountType: "percent",
  discountValue: null,
  maxDiscount: null,
  startDate: "",
  endDate: "",
  description: "",
  scope: "public",
  status: true,
  customerIds: [],
});

/* Ngày gốc của phiếu: chỉ kiểm tra "quá khứ" khi người dùng đổi ngày */
const original = reactive({ startDate: "", endDate: "" });

const isPercent = computed(() => form.discountType === "percent");
const isPrivate = computed(() => form.scope === "private");

/* Gợi ý min cho trình duyệt */
const minStart = computed(() =>
  original.startDate && original.startDate < nowStr.value
    ? original.startDate
    : nowStr.value,
);
const minEnd = computed(() => form.startDate || nowStr.value);

/* ---------------- Validate (hiện lỗi ngay khi người dùng tác động vào ô) ---------------- */
const submitted = ref(false);
const touched = reactive({});
const touch = (key) => (touched[key] = true);

/* ---------------- Handlers tiền tệ ---------------- */
const onMinOrderUpdate = () => {
  touch("minOrder");
  if (form.discountValue !== null) {
    touch("discountValue");
  }
};

/* "2025-06-01T08:00:00" -> "2025-06-01T08:00" (đúng định dạng datetime-local) */
const toInputDateTime = (v) => (v ? String(v).slice(0, 16) : "");
const toLocalDateTime = (v) => (v && v.length === 16 ? v + ":00" : v);

const usedCustomerIds = ref([]);
const errors = computed(() => {
  const e = {};
  const ten = (form.name || "").trim().replace(/\s+/g, " ");
  if (!ten) e.name = "Vui lòng nhập tên phiếu giảm giá.";
  else if (ten.length < 1 || ten.length > 200)
    e.name = "Tên phiếu tối đa 200 ký tự.";

  if (
    form.quantity === null ||
    form.quantity === "" ||
    !Number.isInteger(Number(form.quantity)) ||
    Number(form.quantity) < 1
  )
    e.quantity = "Số lượng phải là số nguyên lớn hơn hoặc bằng 1.";
  else if (Number(form.quantity) < form.usedCount)
    e.quantity = `Số lượng không được nhỏ hơn số đã sử dụng (${form.usedCount}).`;
  else if (Number(form.quantity) > 100000)
    e.quantity = "Số lượng không được vượt quá 100000.";

  if (!form.limitPerUser || form.limitPerUser < 1 || form.limitPerUser > 1000)
    e.limitPerUser = "Giới hạn mỗi tài khoản phải từ 1 đến 1000.";
  else if (!Number.isInteger(Number(form.limitPerUser)))
    e.limitPerUser = "Giới hạn mỗi tài khoản phải là số nguyên.";
  else if (form.quantity && Number(form.limitPerUser) > Number(form.quantity))
    e.limitPerUser = `Giới hạn mỗi tài khoản không được vượt quá số lượng (${form.quantity}).`;

  const minOrdRaw = form.minOrder;
  const minOrdNum = minOrdRaw === "-" ? NaN : Number(minOrdRaw);
  if (minOrdRaw === null || minOrdRaw === "") {
    e.minOrder = "Vui lòng nhập đơn hàng tối thiểu.";
  } else if (!Number.isFinite(minOrdNum) || !Number.isInteger(minOrdNum)) {
    e.minOrder = "Hóa đơn tối thiểu phải là số nguyên hợp lệ.";
  } else if (minOrdNum < 0) {
    e.minOrder = "Hóa đơn tối thiểu không được âm.";
  } else if (minOrdNum > 1000000000) {
    e.minOrder = "Hóa đơn tối thiểu không được vượt quá 1.000.000.000đ.";
  }

  if (isPercent.value) {
    if (
      form.discountValue === null ||
      form.discountValue === "" ||
      !Number.isInteger(Number(form.discountValue)) ||
      Number(form.discountValue) < 1 ||
      Number(form.discountValue) > 100
    ) {
      e.discountValue =
        !form.discountValue || Number(form.discountValue) < 1 || Number(form.discountValue) > 100
          ? "Mức giảm (%) phải nằm trong khoảng từ 1% đến 100%."
          : "Mức giảm (%) phải là số nguyên hợp lệ từ 1% đến 100%.";
    }
    const maxDiscRaw = form.maxDiscount;
    if (maxDiscRaw !== null && maxDiscRaw !== "") {
      const maxDiscNum = maxDiscRaw === "-" ? NaN : Number(maxDiscRaw);
      if (!Number.isFinite(maxDiscNum) || !Number.isInteger(maxDiscNum)) {
        e.maxDiscount = "Mức giảm tối đa phải là số nguyên hợp lệ.";
      } else if (maxDiscNum < 0) {
        e.maxDiscount = "Mức giảm tối đa không được âm.";
      } else if (maxDiscNum === 0) {
        e.maxDiscount = "Mức giảm tối đa phải lớn hơn 0.";
      } else if (maxDiscNum > 1000000000) {
        e.maxDiscount = "Mức giảm tối đa không được vượt quá 1.000.000.000đ.";
      }
    }
  } else {
    const discRaw = form.discountValue;
    const discNum = Number(discRaw);
    if (discRaw === null || discRaw === "") {
      e.discountValue = "Vui lòng nhập số tiền giảm.";
    } else if (!Number.isFinite(discNum) || !Number.isInteger(discNum)) {
      e.discountValue = "Số tiền giảm phải là số nguyên hợp lệ.";
    } else if (discNum < 0) {
      e.discountValue = "Số tiền giảm không được âm.";
    } else if (discNum < 1000) {
      e.discountValue = "Số tiền giảm tối thiểu phải từ 1.000đ trở lên.";
    } else if (discNum > 1000000000) {
      e.discountValue = "Số tiền giảm không được vượt quá 1.000.000.000đ.";
    } else if (Number.isFinite(minOrdNum) && minOrdNum > 0 && discNum > minOrdNum) {
      e.discountValue = "Số tiền giảm không được lớn hơn đơn hàng tối thiểu.";
    }
  }

  if (!form.startDate) {
    e.startDate = "Vui lòng chọn ngày bắt đầu.";
  } else if (
    form.startDate !== original.startDate &&
    form.startDate < nowStr.value
  ) {
    e.startDate = "Ngày bắt đầu không được ở quá khứ.";
  }

  if (!form.endDate) {
    e.endDate = "Vui lòng chọn ngày kết thúc.";
  } else if (form.startDate && form.endDate <= form.startDate) {
    e.endDate = "Ngày kết thúc phải sau ngày bắt đầu.";
  } else if (form.endDate !== original.endDate && form.endDate < nowStr.value) {
    e.endDate = "Ngày kết thúc không được ở quá khứ.";
  }

  if (isPrivate.value && form.customerIds.length === 0)
    e.customerIds = "Vui lòng chọn ít nhất 1 khách hàng.";

  return e;
});

const err = (key) => (submitted.value || touched[key]) && errors.value[key];

/* ---------------- Khách hàng ---------------- */
const customers = ref([]);
const loadingCustomers = ref(false);
const customerKeyword = ref("");
let customersLoaded = false;

const formatDate = (s) => (s ? new Date(s).toLocaleDateString("en-GB") : "—");

const loadCustomers = async () => {
  if (customersLoaded) return;
  loadingCustomers.value = true;
  try {
    // ⚠️ Đổi endpoint + tên field cho khớp backend của bạn
    const res = await axios.get(baseAPI + "api/khach-hang/all");
    const list = res.data?.data ?? res.data ?? [];
    customers.value = list.map((k) => ({
      id: k.id,
      code: k.maKhachHang,
      name: k.tenKhachHang,
      dob: k.ngaySinh,
      phone: k.soDienThoai,
      email: k.email,
      orders: k.soDonHang ?? 0,
    }));
    customersLoaded = true;
  } catch (e) {
    Swal.fire({
      icon: "error",
      title: "Không tải được danh sách khách hàng",
      text: e.response?.data?.message || "Không kết nối được máy chủ",
      confirmButtonColor: "#dc2626",
    });
  } finally {
    loadingCustomers.value = false;
  }
};

const filteredCustomers = computed(() => {
  const kw = customerKeyword.value.trim().toLowerCase();
  if (!kw) return customers.value;
  return customers.value.filter((c) =>
    [c.code, c.name, c.phone].some((v) => (v || "").toLowerCase().includes(kw)),
  );
});

const allFilteredSelected = computed(
  () =>
    filteredCustomers.value.length > 0 &&
    filteredCustomers.value.every((c) => form.customerIds.includes(c.id)),
);

const toggleAll = (checked) => {
  const ids = filteredCustomers.value.map((c) => c.id);
  form.customerIds = checked
    ? [...new Set([...form.customerIds, ...ids])]
    : form.customerIds.filter((cid) => !ids.includes(cid) || usedCustomerIds.value.includes(cid));
  touch("customerIds");
};

/* ---------------- Watchers ---------------- */
watch(
  () => form.scope,
  (value) => {
    if (value === "private") {
      loadCustomers();
      if (!hydrating.value) form.quantity = form.customerIds.length || null;
    } else if (!hydrating.value) {
      form.customerIds = [];
      customerKeyword.value = "";
      form.quantity = null; // về công khai thì cho nhập lại
      touched.customerIds = false;
      touched.quantity = false;
    }
  },
);

/* Cá nhân: số lượng = số khách hàng đã chọn */
watch(
  () => form.customerIds.length,
  (len) => {
    if (hydrating.value) return;
    if (isPrivate.value) form.quantity = len || null;
  },
);

/* Đổi loại giảm: reset giá trị giảm để tránh giữ nhầm số (50% -> 50₫) */
watch(
  () => form.discountType,
  () => {
    if (hydrating.value) return;
    form.discountValue = null;
    form.maxDiscount = null;
    touched.discountValue = false;
  },
);

/* ---------------- Tải dữ liệu phiếu cần sửa ---------------- */
const loadDetail = async () => {
  loadingForm.value = true;
  try {
    // ⚠️ Đổi endpoint + tên field cho khớp backend của bạn
    const res = await axios.get(baseAPI + "admin/phieu-giam-gia/detail/" + id);
    const d = res.data?.data ?? res.data;

    hydrating.value = true;
    form.code = d.maPhieuGiamGia;
    form.name = d.tenPhieuGiamGia || "";
    form.quantity = d.soLuong ?? null;
    form.usedCount = d.soLuongDaSuDung ?? 0;
    form.limitPerUser = d.gioiHanMoiTaiKhoan ?? 1;
    form.minOrder = d.hoaDonToiThieu ?? 0;
    form.discountType = LOAI_GIAM_NGUOC[d.loaiGiamGia] || "percent";
    form.discountValue = d.giaTriGiam ?? null;
    form.maxDiscount = d.giamToiDa ?? null;
    form.startDate = toInputDateTime(d.ngayBatDau);
    form.endDate = toInputDateTime(d.ngayKetThuc);
    original.startDate = form.startDate;
    original.endDate = form.endDate;
    form.description = d.moTa || "";
    form.scope = PHAM_VI_NGUOC[d.phamVi] || "public";
    form.status = d.trangThai ?? true;
    // API trả khachHangs: [{ idKhachHang, maKhachHang, ... }]
    form.customerIds = (d.khachHangs ?? []).map((k) => k.idKhachHang);
    usedCustomerIds.value = (d.khachHangs ?? []).filter((k) => k.ngaySuDung).map((k) => k.idKhachHang);
    if (form.scope === "private")
      form.quantity = form.customerIds.length || null;

    if (form.scope === "private") loadCustomers();

    await nextTick(); // đợi watcher chạy xong rồi mới bật lại
    hydrating.value = false;
  } catch (e) {
    await Swal.fire({
      icon: "error",
      title: "Không tải được phiếu giảm giá",
      text: e.response?.data?.message || "Không kết nối được máy chủ",
      confirmButtonColor: "#dc2626",
    });
    router.push("/admin/phieu-giam-gia");
  } finally {
    hydrating.value = false;
    loadingForm.value = false;
  }
};

onMounted(loadDetail);

/* ---------------- Submit ---------------- */
const submit = async () => {
  nowStr.value = getNow(); // cập nhật mốc "hiện tại" trước khi kiểm tra
  submitted.value = true;
  if (Object.keys(errors.value).length) return;

  const data = {
    id,
    maPhieuGiamGia: form.code,
    tenPhieuGiamGia: (form.name || "").trim().replace(/\s+/g, " "),
    loaiGiamGia: LOAI_GIAM[form.discountType],
    giaTriGiam: form.discountValue,
    giamToiDa:
      isPercent.value && form.maxDiscount > 0 ? form.maxDiscount : null,
    hoaDonToiThieu: form.minOrder || 0,
    ngayBatDau: toLocalDateTime(form.startDate),
    ngayKetThuc: toLocalDateTime(form.endDate),
    soLuong: form.quantity,
    gioiHanMoiTaiKhoan: form.limitPerUser,
    trangThai: form.status,
    phamVi: PHAM_VI[form.scope],
    danhSachKhachHangId: isPrivate.value ? form.customerIds : [],
    moTa: form.description || null,
  };

  saving.value = true;
  try {
    // ⚠️ Đổi endpoint/method (PUT hoặc POST) cho khớp backend
    await axios.put(baseAPI + "admin/phieu-giam-gia/update/" + id, data);
    try {
      localStorage.removeItem("voucher_initial_list_cache");
    } catch {
      // ignore storage failure
    }
    await Swal.fire({
      icon: "success",
      title: "Cập nhật phiếu giảm giá thành công",
      timer: 1500,
      showConfirmButton: false,
    });
    router.push("/admin/phieu-giam-gia");
  } catch (e) {
    Swal.fire({
      icon: "error",
      title: "Cập nhật thất bại",
      text: e.response?.data?.message || "Không kết nối được máy chủ",
      confirmButtonColor: "#dc2626",
    });
  } finally {
    saving.value = false;
  }
};
</script>

<template>
  <div class="screen">
    <!-- Đầu trang -->
    <header class="page-head">
      <h1 class="page-title">
        <svg
          viewBox="0 0 24 24"
          fill="none"
          stroke="currentColor"
          stroke-width="2"
          stroke-linejoin="round"
        >
          <path
            d="M3 8a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2v2a2 2 0 0 0 0 4v2a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-2a2 2 0 0 0 0-4V8z"
          />
          <path d="M9 9h6M9 15h6" stroke-linecap="round" />
        </svg>
        Cập nhật phiếu giảm giá
        <span v-if="form.code" class="code-badge">{{ form.code }}</span>
      </h1>
      <RouterLink to="/admin/phieu-giam-gia" class="btn-back">
        <svg
          viewBox="0 0 24 24"
          fill="none"
          stroke="currentColor"
          stroke-width="2"
          stroke-linecap="round"
          stroke-linejoin="round"
        >
          <path d="M19 12H5M11 6l-6 6 6 6" />
        </svg>
        Quay lại danh sách
      </RouterLink>
    </header>

    <p v-if="loadingForm" class="loading">Đang tải dữ liệu phiếu giảm giá...</p>

    <form v-else novalidate @submit.prevent="submit">
      <!-- ============ Thông tin chung ============ -->
      <section class="card">
        <h2 class="card-title">
          <svg
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            stroke-width="2"
            stroke-linecap="round"
            stroke-linejoin="round"
          >
            <rect x="3" y="4" width="18" height="16" rx="2" />
            <path d="M7 9h10M7 13h10M7 17h6" />
          </svg>
          Thông tin chung
        </h2>

        <div class="grid">
          <!-- Mã phiếu (chỉ đọc) -->
          <div class="field" style="display: none">
            <label>Mã phiếu giảm giá</label>
            <input :value="form.code" type="text" readonly class="readonly" />
          </div>

          <!-- Trạng thái -->
          <div class="field" style="display: none">
            <label>Trạng thái</label>
            <SearchableSelect
              v-model="form.status"
              :options="[
                { value: true, label: 'Đang hoạt động' },
                { value: false, label: 'Ngừng hoạt động' },
              ]"
              label-key="label"
              value-key="value"
              placeholder="Chọn trạng thái..."
              :allow-clear="false"
            />
          </div>

          <!-- Tên phiếu -->
          <div class="field span-2">
            <label>Tên phiếu giảm giá <b class="req">*</b></label>
            <input
              v-model.trim="form.name"
              type="text"
              maxlength="200"
              :class="{ invalid: err('name') }"
              @input="touch('name')"
              @blur="touch('name')"
            />
            <p v-if="err('name')" class="err">
              <i class="err-ico">!</i>{{ errors.name }}
            </p>
          </div>

          <!-- Số lượng -->
          <div class="field">
            <label>
              Số lượng <b class="req">*</b>
              <small v-if="isPrivate"
                >(Tự động theo số khách hàng đã chọn)</small
              >
            </label>
            <input
              v-model.number="form.quantity"
              type="number"
              min="1"
              :readonly="isPrivate"
              :tabindex="isPrivate ? -1 : 0"
              :class="{ invalid: err('quantity'), locked: isPrivate }"
              @input="touch('quantity')"
              @blur="touch('quantity')"
            />
            <small class="hint">Đã sử dụng: {{ form.usedCount }}</small>
            <p v-if="err('quantity')" class="err">
              <i class="err-ico">!</i>{{ errors.quantity }}
            </p>
          </div>

          <!-- Giới hạn mỗi tài khoản -->
          <div class="field">
            <label>Giới hạn mỗi tài khoản <b class="req">*</b></label>
            <input
              v-model.number="form.limitPerUser"
              type="number"
              min="1"
              :class="{ invalid: err('limitPerUser') }"
              @input="touch('limitPerUser')"
              @blur="touch('limitPerUser')"
            />
            <small class="hint">Số lần tối đa một khách được dùng phiếu</small>
            <p v-if="err('limitPerUser')" class="err">
              <i class="err-ico">!</i>{{ errors.limitPerUser }}
            </p>
          </div>

          <!-- Loại giảm -->
          <div class="field">
            <label>Loại giảm <b class="req">*</b></label>
            <SearchableSelect
              v-model="form.discountType"
              :options="[
                { value: 'percent', label: 'Giảm theo %' },
                { value: 'cash', label: 'Giảm theo số tiền' },
              ]"
              label-key="label"
              value-key="value"
              placeholder="Chọn loại giảm..."
              :allow-clear="false"
            />
          </div>

          <!-- Đơn hàng tối thiểu -->
          <div class="field">
            <label>Đơn hàng tối thiểu <b class="req">*</b></label>
            <CurrencyInput
              v-model="form.minOrder"
              :empty-value="null"
              :allow-zero="true"
              :reject-decimal="true"
              align="left"
              placeholder="0"
              :has-error="Boolean(err('minOrder'))"
              @update:modelValue="onMinOrderUpdate"
              @blur="touch('minOrder')"
            />
            <p v-if="err('minOrder')" class="err">
              <i class="err-ico">!</i>{{ errors.minOrder }}
            </p>
          </div>

          <!-- Giá trị giảm -->
          <div class="field">
            <label>Giá trị giảm <b class="req">*</b></label>
            <div v-if="isPercent" class="affix" :class="{ invalid: err('discountValue') }">
              <input
                v-model.number="form.discountValue"
                type="number"
                min="1"
                max="100"
                @input="touch('discountValue')"
                @blur="touch('discountValue')"
              />
              <span class="affix-text">%</span>
            </div>
            <CurrencyInput
              v-else
              v-model="form.discountValue"
              :empty-value="null"
              :allow-zero="true"
              :reject-decimal="true"
              align="left"
              placeholder="Nhập số tiền giảm..."
              :has-error="Boolean(err('discountValue'))"
              @update:modelValue="touch('discountValue')"
              @blur="touch('discountValue')"
            />
            <p v-if="err('discountValue')" class="err">
              <i class="err-ico">!</i>{{ errors.discountValue }}
            </p>
          </div>

          <!-- Giảm tối đa (chỉ khi giảm theo %) -->
          <div v-if="isPercent" class="field">
            <label>Giảm tối đa (VNĐ)</label>
            <CurrencyInput
              v-model="form.maxDiscount"
              :empty-value="null"
              :allow-zero="true"
              :reject-decimal="true"
              align="left"
              placeholder="Để trống nếu không giới hạn"
              :has-error="Boolean(err('maxDiscount'))"
              @update:modelValue="touch('maxDiscount')"
              @blur="touch('maxDiscount')"
            />
            <p v-if="err('maxDiscount')" class="err">
              <i class="err-ico">!</i>{{ errors.maxDiscount }}
            </p>
          </div>

          <!-- Ngày bắt đầu -->
          <div class="field">
            <label>Ngày bắt đầu <b class="req">*</b></label>
            <input
              v-model="form.startDate"
              type="datetime-local"
              :min="minStart"
              :class="{ invalid: err('startDate') }"
              @input="touch('startDate')"
              @change="touch('startDate')"
              @blur="touch('startDate')"
            />
            <p v-if="err('startDate')" class="err">
              <i class="err-ico">!</i>{{ errors.startDate }}
            </p>
          </div>

          <!-- Ngày kết thúc -->
          <div class="field">
            <label>Ngày kết thúc <b class="req">*</b></label>
            <input
              v-model="form.endDate"
              type="datetime-local"
              :min="minEnd"
              :class="{ invalid: err('endDate') }"
              @input="touch('endDate')"
              @change="touch('endDate')"
              @blur="touch('endDate')"
            />
            <p v-if="err('endDate')" class="err">
              <i class="err-ico">!</i>{{ errors.endDate }}
            </p>
          </div>

          <!-- Mô tả -->
          <div class="field span-2">
            <label>Mô tả phiếu giảm giá <small>(Không bắt buộc)</small></label>
            <textarea
              v-model.trim="form.description"
              rows="3"
              maxlength="500"
              placeholder="Nhập ghi chú hoặc mô tả"
            ></textarea>
          </div>
        </div>
      </section>

      <!-- ============ Đối tượng áp dụng ============ -->
      <section class="card">
        <h2 class="card-title">
          <svg viewBox="0 0 24 24" fill="currentColor">
            <circle cx="9" cy="8" r="3.2" />
            <path
              d="M2.5 19c0-3.3 2.9-5.5 6.5-5.5s6.5 2.2 6.5 5.5v.5h-13V19z"
            />
            <circle cx="17" cy="9" r="2.5" />
            <path
              d="M16.5 13.6c3 0 5 1.8 5 4.4v.5h-4.4c0-1.9-.8-3.6-2.1-4.6.4-.2.9-.3 1.5-.3z"
            />
          </svg>
          Đối tượng áp dụng
        </h2>

        <div class="radio-row">
          <label class="radio">
            <input v-model="form.scope" type="radio" value="public" disabled />
            <span>Tất cả (Công khai)</span>
          </label>
          <label class="radio">
            <input v-model="form.scope" type="radio" value="private" disabled />
            <span>Nhóm chỉ định (Cá nhân)</span>
          </label>
        </div>

        <div v-if="isPrivate" class="picker">
          <div class="picker-head">
            <h3>Danh sách khách hàng nhận phiếu</h3>
            <span class="picked">Đã chọn: {{ form.customerIds.length }}</span>
          </div>

          <div class="search">
            <svg
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              stroke-width="2"
              stroke-linecap="round"
            >
              <circle cx="11" cy="11" r="6.5" />
              <path d="M16 16l4.5 4.5" />
            </svg>
            <input
              v-model="customerKeyword"
              type="text"
              placeholder="Tìm kiếm theo mã, tên, SDT..."
            />
          </div>
          <p v-if="err('customerIds')" class="err">
            <i class="err-ico">!</i>{{ errors.customerIds }}
          </p>

          <div class="table-wrap">
            <table class="cus-table">
              <thead>
                <tr>
                  <th class="w-check">
                    <input
                      type="checkbox"
                      :checked="allFilteredSelected"
                      :disabled="!filteredCustomers.length"
                      aria-label="Chọn tất cả"
                      @change="toggleAll($event.target.checked)"
                    />
                  </th>
                  <th>Mã KH</th>
                  <th>Tên Khách Hàng</th>
                  <th>Ngày sinh</th>
                  <th>Số điện thoại</th>
                  <th>Email</th>
                  <th class="right">Đã mua</th>
                </tr>
              </thead>
              <tbody>
                <tr v-if="loadingCustomers">
                  <td colspan="7" class="empty">Đang tải khách hàng...</td>
                </tr>
                <tr v-else-if="!filteredCustomers.length">
                  <td colspan="7" class="empty">Không có khách hàng phù hợp</td>
                </tr>
                <tr
                  v-for="c in filteredCustomers"
                  v-else
                  :key="c.id"
                  :class="{ selected: form.customerIds.includes(c.id) }"
                >
                  <td class="w-check">
                    <input
                      v-model="form.customerIds"
                      type="checkbox"
                      :value="c.id"
                      :disabled="usedCustomerIds.includes(c.id)"
                      :title="usedCustomerIds.includes(c.id) ? 'Khách hàng đã sử dụng phiếu này' : ''"
                      @change="touch('customerIds')"
                    />
                  </td>
                  <td class="muted">{{ c.code }}</td>
                  <td class="strong">{{ c.name }}</td>
                  <td>{{ formatDate(c.dob) }}</td>
                  <td>{{ c.phone || "—" }}</td>
                  <td>{{ c.email || "—" }}</td>
                  <td class="right strong">{{ c.orders }} đơn</td>
                </tr>
              </tbody>
            </table>
          </div>
        </div>
      </section>

      <!-- Nút thao tác -->
      <div class="actions">
        <RouterLink to="/admin/phieu-giam-gia" class="btn-cancel"
          >Hủy</RouterLink
        >
        <button type="submit" class="btn-save" :disabled="saving">
          {{ saving ? "Đang lưu..." : "Cập nhật phiếu giảm giá" }}
        </button>
      </div>
    </form>
  </div>
</template>

<style scoped>
.screen {
  --red: #dc2626;
  --red-soft: #fef2f2;
  --line: #e2e8f0;
  --ink: #0f172a;
  --muted: #64748b;
  padding: 0.5rem 0.75rem 2rem;
  color: var(--ink);
}

/* ---- Đầu trang ---- */
.page-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0.5rem 0 0.9rem;
  margin-bottom: 1.1rem;
  border-bottom: 1px solid var(--line);
}
.page-title {
  display: flex;
  align-items: center;
  gap: 0.6rem;
  margin: 0;
  font-size: 1.35rem;
  font-weight: 700;
}
.page-title svg {
  width: 24px;
  height: 24px;
}
.code-badge {
  padding: 0.15rem 0.7rem;
  border-radius: 999px;
  background: var(--red-soft);
  color: var(--red);
  font-size: 0.82rem;
  font-weight: 600;
}
.loading {
  padding: 3rem 0;
  text-align: center;
  color: var(--muted);
}
.btn-back {
  display: inline-flex;
  align-items: center;
  gap: 0.45rem;
  padding: 0.55rem 1.1rem;
  border: 1px solid var(--line);
  border-radius: 999px;
  background: #fff;
  color: #374151;
  font-weight: 600;
  text-decoration: none;
}
.btn-back svg {
  width: 16px;
  height: 16px;
}
.btn-back:hover {
  border-color: var(--red);
  color: var(--red);
}

/* ---- Card ---- */
.card {
  background: #fff;
  border-radius: 14px;
  padding: 1.4rem 1.6rem 1.6rem;
  margin-bottom: 1.25rem;
  box-shadow: 0 1px 3px rgba(17, 24, 39, 0.06);
}
.card-title {
  display: flex;
  align-items: center;
  gap: 0.55rem;
  margin: 0 0 1.25rem;
  padding-bottom: 0.8rem;
  border-bottom: 1px solid var(--line);
  font-size: 1rem;
  font-weight: 700;
}
.card-title svg {
  width: 18px;
  height: 18px;
}

/* ---- Lưới form ---- */
.grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 1.1rem 1.5rem;
}
.field {
  min-width: 0;
}
.span-2 {
  grid-column: 1 / -1;
}
.field label {
  display: block;
  margin-bottom: 0.4rem;
  font-size: 0.88rem;
  font-weight: 600;
}
.field label small {
  font-weight: 400;
  color: var(--muted);
}
.req {
  color: var(--red);
}
.hint {
  display: block;
  margin-top: 0.35rem;
  font-size: 0.8rem;
  color: var(--muted);
}

.field input,
.field textarea {
  width: 100%;
  padding: 0.7rem 0.9rem;
  border: 1px solid var(--line);
  border-radius: 8px;
  background: #fff;
  font: inherit;
  color: var(--ink);
  outline: none;
  transition:
    border-color 0.15s,
    box-shadow 0.15s;
}
.field textarea {
  resize: vertical;
}
.field input:focus,
.field textarea:focus {
  border-color: var(--red);
  box-shadow: 0 0 0 3px rgba(204, 0, 0, 0.12);
}
.field input.invalid {
  border-color: var(--red);
}
.field input.readonly {
  background: #f3f4f6;
  color: var(--muted);
  cursor: not-allowed;
}

/* Ô có hậu tố (%, ₫) */
.affix {
  display: flex;
  border: 1px solid var(--line);
  border-radius: 8px;
  overflow: hidden;
  background: #fff;
}
.affix:focus-within {
  border-color: var(--red);
  box-shadow: 0 0 0 3px rgba(204, 0, 0, 0.12);
}
.affix.invalid {
  border-color: var(--red);
}
.affix input {
  border: 0;
  border-radius: 0;
  box-shadow: none !important;
}
.affix-text {
  display: grid;
  place-items: center;
  min-width: 48px;
  background: #f3f4f6;
  border-left: 1px solid var(--line);
  color: var(--muted);
  font-weight: 600;
}

/* Thông báo lỗi */
.err {
  display: flex;
  align-items: center;
  gap: 0.4rem;
  margin: 0.4rem 0 0;
  font-size: 0.82rem;
  color: var(--red);
}
.err-ico {
  display: inline-grid;
  place-items: center;
  width: 14px;
  height: 14px;
  border: 1.5px solid var(--red);
  border-radius: 50%;
  font-size: 0.6rem;
  font-style: normal;
  font-weight: 800;
  flex: none;
}

/* ---- Đối tượng áp dụng ---- */
.radio-row {
  display: flex;
  gap: 3rem;
  margin-bottom: 1.1rem;
}
.radio {
  display: inline-flex;
  align-items: center;
  gap: 0.6rem;
  cursor: pointer;
  font-weight: 600;
}
.radio input {
  width: 18px;
  height: 18px;
  accent-color: var(--red);
}

.picker {
  padding: 1.2rem;
  border: 1px solid var(--line);
  border-radius: 12px;
  background: #fafafa;
}
.picker-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 0.9rem;
}
.picker-head h3 {
  margin: 0;
  font-size: 0.95rem;
  font-weight: 700;
}
.picked {
  padding: 0.2rem 0.7rem;
  border-radius: 999px;
  background: var(--red-soft);
  color: var(--red);
  font-size: 0.82rem;
  font-weight: 600;
}

.search {
  position: relative;
  max-width: 460px;
  margin-bottom: 1rem;
}
.search svg {
  position: absolute;
  left: 14px;
  top: 50%;
  width: 18px;
  height: 18px;
  transform: translateY(-50%);
  color: var(--muted);
}
.search input {
  width: 100%;
  padding: 0.65rem 1rem 0.65rem 2.6rem;
  border: 1px solid var(--line);
  border-radius: 999px;
  background: #fff;
  font: inherit;
  outline: none;
}
.search input:focus {
  border-color: var(--red);
  box-shadow: 0 0 0 3px rgba(204, 0, 0, 0.12);
}

.table-wrap {
  max-height: 340px;
  overflow: auto;
  overflow-x: auto;
  border: 1px solid var(--line);
  border-radius: 10px;
  background: #fff;
}
.cus-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 0.92rem;
}
.cus-table th {
  position: sticky;
  top: 0;
  padding: 0.75rem 1rem;
  background: #f9fafb;
  border-bottom: 1px solid var(--line);
  text-align: left;
  font-weight: 600;
  color: #4b5563;
  white-space: nowrap;
}
.cus-table td {
  padding: 0.75rem 1rem;
  border-bottom: 1px solid #f1f2f4;
  white-space: normal;
  word-break: break-word;
}
.cus-table tbody tr:last-child td {
  border-bottom: 0;
}
.cus-table tbody tr:hover {
  background: #fff7f7;
}
.cus-table tr.selected {
  background: var(--red-soft);
}
.cus-table input[type="checkbox"] {
  width: 17px;
  height: 17px;
  accent-color: var(--red);
  cursor: pointer;
}
.w-check {
  width: 44px;
}
.right {
  text-align: right !important;
}
.muted {
  color: var(--muted);
}
.strong {
  font-weight: 700;
}
.empty {
  padding: 2rem 1rem !important;
  text-align: center;
  color: var(--muted);
}

/* ---- Nút ---- */
.actions {
  display: flex;
  justify-content: flex-end;
  gap: 0.75rem;
}
.btn-cancel,
.btn-save {
  padding: 0.7rem 1.6rem;
  border-radius: 8px;
  font: inherit;
  font-weight: 600;
  cursor: pointer;
  text-decoration: none;
}
.btn-cancel {
  border: 1px solid var(--line);
  background: #fff;
  color: #374151;
}
.btn-cancel:hover {
  border-color: #9ca3af;
}
.btn-save {
  border: 1px solid var(--red);
  background: var(--red);
  color: #fff;
}
.btn-save:hover {
  background: #a80000;
}
.btn-save:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

@media (max-width: 1024px) {
  .grid {
    grid-template-columns: 1fr;
  }
  .radio-row {
    flex-direction: column;
    gap: 0.75rem;
  }
}
.field input.locked {
  background: #f3f4f6;
  color: var(--muted);
  cursor: not-allowed;
}
.field input.locked:focus {
  border-color: var(--line);
  box-shadow: none;
}

/* Ẩn nút tăng/giảm khi bị khóa */
.field input.locked::-webkit-inner-spin-button,
.field input.locked::-webkit-outer-spin-button {
  -webkit-appearance: none;
  margin: 0;
}
.field input.locked {
  -moz-appearance: textfield;
}
</style>
