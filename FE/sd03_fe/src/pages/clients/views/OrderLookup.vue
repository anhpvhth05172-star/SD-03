<script setup>
import { ref, computed, watch, onMounted, onUnmounted } from "vue";
import { useRoute } from "vue-router";
import QRCode from "qrcode";
import * as store from "../store";
import { updateMyOrderAddress } from "@/api/invoice";
import { getUser, getToken as getSessionToken, isKhachHangDangNhap } from "@/utils/auth";
import { notifyToast } from "@/utils/notify";

const { money } = store;
const route = useRoute();

/* ================= CẤU HÌNH API ================= */
const HOA_DON_API = "/api/hoa-don";

const getToken = () => {
  const sessionToken = getSessionToken();
  if (sessionToken) return sessionToken;
  for (const area of [localStorage, sessionStorage]) {
    const t = area.getItem("token") || area.getItem("accessToken");
    if (t) return t;
  }
  return "";
};
const authHeaders = () => {
  const t = getToken();
  return t ? { Authorization: `Bearer ${t}` } : {};
};
async function getJson(url) {
  const res = await fetch(url, { headers: authHeaders() });
  if (!res.ok) {
    const e = new Error(String(res.status));
    e.status = res.status;
    throw e;
  }
  return res.json();
}

/* >>> ADAPTER: đổi tên field cho khớp HoaDonDTO của back-end <<< */
const HD = {
  id: (h) => h.id,
  customerId: (h) => h.idKhachHang ?? h.khachHang?.id ?? h.khachHangId,
  code: (h) => h.maHoaDon ?? h.ma ?? h.id,
  date: (h) => h.ngayTao ?? h.ngayDat ?? h.createdAt,
  status: (h) => String(h.trangThai ?? "").toUpperCase(),
  name: (h) => h.tenKhachHang ?? h.khachHang?.tenKhachHang ?? "",
  phone: (h) =>
    h.soDienThoaiKhachHang ?? h.soDienThoai ?? h.khachHang?.soDienThoai ?? "",
  address: (h) => h.diaChiNhanHang ?? h.diaChi ?? "",
  note: (h) => h.ghiChu ?? "",
  payId: (h) => h.idPhuongThucThanhToan ?? h.phuongThucThanhToan?.id,
  payName: (h) => h.tenPhuongThucThanhToan ?? h.phuongThucThanhToan?.ten ?? "",
  ship: (h) => Number(h.phiVanChuyen ?? 0),
  discount: (h) => Number(h.tienGiam ?? h.giamGia ?? h.soTienGiam ?? 0),
  total: (h) => Number(h.tienSauGiamGia ?? h.tongTienSauGiam ?? h.tongTien ?? h.thanhTien ?? 0),
  items: (h) => h.chiTiet ?? h.danhSachChiTiet ?? h.hoaDonChiTiets ?? [],
};
const HDI = {
  name: (i) => i.tenSanPham ?? i.sanPham?.tenSanPham ?? i.name ?? "",
  size: (i) => i.kichCo ?? i.tenKichCo ?? i.size ?? "",
  qty: (i) => Number(i.soLuong ?? i.qty ?? 0),
  price: (i) => Number(i.donGia ?? i.price ?? 0),
  image: (i) => i.hinhAnh ?? i.img ?? null,
};

// id cố định theo bảng phuong_thuc_thanh_toan (khớp trang thanh toán)
const PAY_LABEL = {
  11: "Thanh toán khi nhận hàng (COD)",
  2: "Chuyển khoản ngân hàng",
  3: "Chuyển khoản ngân hàng (VietQR)",
  4: "Thanh toán qua VNPAY",
  5: "Ví điện tử MoMo",
};

// Chuẩn hóa mã trạng thái bất kể back-end trả về tiếng Việt hay code
function toStandardStatusCode(st) {
  if (!st) return 'CHO_XAC_NHAN';
  const s = String(st).toUpperCase().trim();
  if (s.includes('CHO_THANH_TOAN') || s.includes('CHỜ THANH TOÁN')) return 'CHO_THANH_TOAN';
  if (s.includes('DA_THANH_TOAN') || s.includes('ĐÃ THANH TOÁN')) return 'DA_THANH_TOAN';
  if (s.includes('CHO_XAC_NHAN') || s.includes('CHỜ XÁC NHẬN')) return 'CHO_XAC_NHAN';
  if (s.includes('DA_XAC_NHAN') || s.includes('ĐÃ XÁC NHẬN')) return 'DA_XAC_NHAN';
  if (s.includes('CHO_GIAO_HANG') || s.includes('CHỜ GIAO HÀNG')) return 'CHO_GIAO_HANG';
  if (s.includes('DANG_GIAO_HANG') || s.includes('ĐANG GIAO HÀNG')) return 'DANG_GIAO_HANG';
  if (s.includes('DA_GIAO_HANG') || s.includes('ĐÃ GIAO HÀNG')) return 'DA_GIAO_HANG';
  if (s.includes('GIAO_HANG_THAT_BAI') || s.includes('GIAO HÀNG THẤT BẠI')) return 'GIAO_HANG_THAT_BAI';
  if (s.includes('DA_HOAN_THANH') || s.includes('ĐÃ HOÀN THÀNH')) return 'DA_HOAN_THANH';
  if (s.includes('CHO_HOAN_TIEN') || s.includes('CHỜ HOÀN TIỀN')) return 'CHO_HOAN_TIEN';
  if (s.includes('DA_HOAN_TIEN') || s.includes('ĐÃ HOÀN TIỀN')) return 'DA_HOAN_TIEN';
  if (s.includes('DA_HUY') || s.includes('ĐÃ HỦY')) return 'DA_HUY';
  return s;
}

// Trạng thái đơn (khớp TRANG_THAI_MAP của BE) -> nhãn, màu, bước tiến độ
const STATUS = {
  CHO_THANH_TOAN: { label: "Chờ thanh toán", tone: "warn", step: 0 },
  DA_THANH_TOAN: { label: "Đã thanh toán", tone: "ok", step: 1 },
  CHO_XAC_NHAN: { label: "Chờ xác nhận", tone: "warn", step: 0 },
  DA_XAC_NHAN: { label: "Đã xác nhận", tone: "info", step: 1 },
  CHO_GIAO_HANG: { label: "Chờ giao hàng", tone: "info", step: 2 },
  DANG_GIAO_HANG: { label: "Đang vận chuyển", tone: "info", step: 3 },
  DA_GIAO_HANG: { label: "Đã giao hàng", tone: "ok", step: 4 },
  DA_HOAN_THANH: { label: "Đã hoàn thành", tone: "ok", step: 5 },
  GIAO_HANG_THAT_BAI: { label: "Giao hàng thất bại", tone: "danger", step: 4 },
  DA_HUY: { label: "Đã hủy", tone: "danger", step: -1 },
  CHO_HOAN_TIEN: { label: "Chờ hoàn tiền (Sự cố kho)", tone: "danger", step: -1 },
  DA_HOAN_TIEN: { label: "Đã hoàn tiền", tone: "danger", step: -1 },
};
const statusInfo = (code) => {
  const std = toStandardStatusCode(code);
  return STATUS[std] || { label: code || "Đang xử lý", tone: "info", step: 0 };
};

function fmtDate(raw) {
  if (!raw) return "";
  const d = new Date(raw);
  return isNaN(d) ? String(raw) : d.toLocaleString("vi-VN");
}

// Chuẩn hóa 1 hóa đơn từ BE thành object dùng cho giao diện
function normalize(h) {
  const rawStatus = h.maTrangThai || h.trangThai;
  const st = toStandardStatusCode(rawStatus);
  const payId = HD.payId(h);
  return {
    id: HD.id(h),
    customerId: HD.customerId(h),
    code: String(HD.code(h)),
    date: fmtDate(HD.date(h)),
    updatedDate: fmtDate(h.ngayCapNhat),
    rawDate: HD.date(h),
    rawUpdatedDate: h.ngayCapNhat,
    history: h.lichSu || h.history || [],
    ts: new Date(HD.date(h) || 0).getTime() || 0,
    status: st,
    maTrangThai: st,
    rawStatusText: h.trangThai || "",
    loaiDon: h.loaiDon || "",
    maLoaiDon: h.maLoaiDon || "",
    statusInfo: statusInfo(st),
    name: HD.name(h),
    phone: HD.phone(h),
    address: HD.address(h),
    note: HD.note(h),
    payId,
    pay: PAY_LABEL[payId] || HD.payName(h) || "Thanh toán khi nhận hàng (COD)",
    ship: HD.ship(h),
    discount: HD.discount(h),
    total: h.tienSauGiamGia != null ? Number(h.tienSauGiamGia) : HD.total(h),
    items: HD.items(h).map((i) => ({
      name: HDI.name(i),
      size: HDI.size(i),
      qty: HDI.qty(i),
      price: HDI.price(i),
      image: HDI.image(i),
    })),
    hasItems: HD.items(h).length > 0,
  };
}

/* ================= CHỈ XEM ĐƠN CỦA TÀI KHOẢN ĐANG ĐĂNG NHẬP ================= */

// Thông tin đăng nhập hiện có (id có thể chưa có, chỉ có tên đăng nhập)
function getLoginInfo() {
  const u = getUser();
  return {
    loggedIn: isKhachHangDangNhap(),
    id: u?.idKhachHang ?? u?.id ?? null,
  };
}

// Xác định ID khách hàng từ phiên đăng nhập, dự phòng bằng API thông tin phiên.
async function resolveCustomerId() {
  const info = getLoginInfo();
  if (!info.loggedIn) return null;
  if (info.id != null) return info.id;
  try {
    const profile = await getJson("/api/auth/thong-tin");
    return profile?.id ?? null;
  } catch (e) {
    console.warn("[Auth] Không tra được id khách hàng:", e.message);
    return null;
  }
}

const myId = ref(null); // id khách hàng (được xác định khi trang tải)
const isLoggedIn = ref(getLoginInfo().loggedIn);
const isMine = (o) =>
  o && o.customerId != null && String(o.customerId) === String(myId.value);

// Lấy chi tiết hóa đơn theo id; trả về null nếu không phải đơn của mình
async function fetchById(id) {
  const o = normalize(await getJson(`${HOA_DON_API}/cua-toi/${id}`));
  if (!o.history || !o.history.length) {
    try {
      const history = await getJson(`${HOA_DON_API}/cua-toi/${id}/lich-su`);
      o.history = history || [];
    } catch {
      o.history = [];
    }
  }
  if (o.status === "DA_HUY") {
    o.cancelReason = (o.history || []).find((item) =>
      item.maTrangThaiSau === "DA_HUY" && /3 lần giao hàng thất bại/i.test(item.ghiChu || ""),
    )?.ghiChu || "";
  }
  return isMine(o) ? o : null;
}

/* ================= ĐƠN GẦN ĐÂY (đồng bộ trạng thái từ BE) ================= */
// localStorage chỉ giữ tham chiếu (mã + id) để biết khách đã đặt đơn nào,
// toàn bộ dữ liệu hiển thị được tải lại từ back-end.
const storedRefs = () => {
  try {
    const list = JSON.parse(localStorage.getItem("ps_orders")) || [];
    return list.filter((o) => o && o.orderId);
  } catch {
    return [];
  }
};

const recentOrders = ref([]);
const loadingRecent = ref(false);

async function loadRecent() {
  // Chưa đăng nhập -> không hiện đơn nào
  if (!myId.value) {
    recentOrders.value = [];
    return;
  }
  loadingRecent.value = true;
  try {
    // 1) Lấy danh sách đơn của khách hàng đang đăng nhập từ BE
    const page = await getJson(
      `${HOA_DON_API}/cua-toi?size=50`,
    );
    const list = (page.content || page || [])
      .map(normalize)
      .filter(isMine) // chốt chặn phía FE: chỉ giữ đơn của mình
      .sort((a, b) => b.ts - a.ts)
      .slice(0, 10);

    // 2) Danh sách có thể không kèm chi tiết sản phẩm -> tải lại theo id
    const full = await Promise.all(
      list.map((o) => (o.hasItems ? o : fetchById(o.id).catch(() => null))),
    );
    recentOrders.value = full.filter(Boolean);
  } catch (e) {
    console.warn("[TraCuu] Không tải được danh sách đơn:", e.message);
    // 3) Dự phòng: dùng id đơn đã lưu ở máy, vẫn chỉ giữ đơn của mình
    const refs = storedRefs().slice(0, 10);
    const results = await Promise.all(
      refs.map((r) => fetchById(r.orderId).catch(() => null)),
    );
    recentOrders.value = results.filter(Boolean);
  } finally {
    loadingRecent.value = false;
  }
}

/* ================= TRA CỨU ================= */
const searchInput = ref(route.query.code || "");
const searched = ref(false);
const searching = ref(false);
const currentResult = ref(null);
const errorMessage = ref("");

const isPhone = (s) => /^0\d{9}$/.test(s);

async function findOrder(query) {
  // 1) Chuỗi toàn số (không phải SĐT) -> coi là id hóa đơn
  if (/^\d+$/.test(query) && !isPhone(query)) {
    try {
      const r = await fetchById(query);
      if (r) return r;
    } catch (e) {
      if (e.status !== 404) throw e;
    }
  }

  // 2) Tìm theo mã hóa đơn / số điện thoại
  const page = await getJson(
    `${HOA_DON_API}/cua-toi?keyword=${encodeURIComponent(query)}&size=50`,
  );
  const list = page.content || page || [];
  // Chỉ giữ đơn khớp mã/SĐT VÀ thuộc về tài khoản đang đăng nhập
  const matches = list.filter(
    (h) =>
      (String(HD.code(h)).toUpperCase() === query ||
        (isPhone(query) && HD.phone(h) === query)) &&
      String(HD.customerId(h)) === String(myId.value),
  );
  if (!matches.length) return null;

  // Nhiều đơn cùng SĐT -> lấy đơn mới nhất
  const newest = matches
    .map((h) => ({ h, ts: new Date(HD.date(h) || 0).getTime() || 0 }))
    .sort((a, b) => b.ts - a.ts)[0].h;

  // 3) Danh sách có thể không kèm chi tiết sản phẩm -> tải lại theo id
  const n = normalize(newest);
  if (!n.hasItems || n.status === "DA_HUY") return await fetchById(n.id);
  return n;
}

const phoneOrders = ref([]);
const phoneFilter = ref("PENDING"); // 'PENDING' (chưa hoàn thành) | 'COMPLETED' (đã hoàn thành)

const isPendingOrder = (o) => {
  const s = String(o?.status || "").toUpperCase();
  const finished =
    s.includes("HOÀN THÀNH") ||
    s.includes("HOAN_THANH") ||
    (s.includes("GIAO HÀNG") && s.includes("ĐÃ")) ||
    s.includes("DA_GIAO_HANG") ||
    s.includes("HỦY") ||
    s.includes("HUY") ||
    s.includes("HOÀN TIỀN") ||
    s.includes("HOAN_TIEN");
  return !finished;
};

const isCompletedOrder = (o) => !isPendingOrder(o);

const pendingCount = computed(() =>
  phoneOrders.value.filter(isPendingOrder).length
);

const completedCount = computed(() =>
  phoneOrders.value.filter(isCompletedOrder).length
);

// Mặc định chỉ hiển thị đơn chưa hoàn thành; đơn hoàn thành chỉ hiện khi khách bấm chọn bộ lọc
const displayedPhoneOrders = computed(() => {
  if (phoneFilter.value === "COMPLETED") {
    return phoneOrders.value.filter(isCompletedOrder);
  }
  return phoneOrders.value.filter(isPendingOrder);
});

const ADDRESS_PATTERN = /^[\p{L}\p{N}\s.,\x2f()-]+$/u;
const editingAddress = ref(false);
const addressDraft = ref("");
const addressSaving = ref(false);
const addressError = ref("");

const canEditCurrentAddress = computed(() => {
  const order = currentResult.value;
  if (!order || !order.id || !isKhachHangDangNhap() || !isMine(order)) {
    return false;
  }
  return toStandardStatusCode(order.status || order.maTrangThai) === "CHO_XAC_NHAN";
});

function startEditAddress() {
  if (!canEditCurrentAddress.value) return;
  addressDraft.value = String(currentResult.value?.address || "").trim();
  addressError.value = "";
  editingAddress.value = true;
}

function cancelEditAddress() {
  editingAddress.value = false;
  addressError.value = "";
  addressDraft.value = "";
}

async function saveEditedAddress() {
  if (!canEditCurrentAddress.value || addressSaving.value) return;
  const trimmed = String(addressDraft.value || "").trim();
  if (!trimmed) {
    addressError.value = "Địa chỉ nhận hàng không được để trống";
    return;
  }
  if (trimmed.length < 2) {
    addressError.value = "Địa chỉ nhận hàng phải có ít nhất 2 ký tự";
    return;
  }
  if (trimmed.length > 500) {
    addressError.value = "Địa chỉ nhận hàng quá độ dài tối đa (500 ký tự)";
    return;
  }
  if (!ADDRESS_PATTERN.test(trimmed)) {
    addressError.value = "Địa chỉ nhận hàng chứa ký tự không hợp lệ";
    return;
  }

  const orderId = currentResult.value.id;
  addressSaving.value = true;
  addressError.value = "";
  try {
    const updated = await updateMyOrderAddress(orderId, trimmed);
    const savedAddress = String(updated?.diaChiNhanHang || trimmed).trim();
    if (currentResult.value?.id === orderId) {
      currentResult.value.address = savedAddress;
      if (updated?.ngayCapNhat) {
        currentResult.value.updatedDate = updated.ngayCapNhat;
        currentResult.value.rawUpdatedDate = updated.ngayCapNhat;
      }
    }
    for (const listRef of [recentOrders, phoneOrders]) {
      const idx = listRef.value.findIndex((item) => item?.id === orderId);
      if (idx !== -1) {
        listRef.value[idx].address = savedAddress;
      }
    }
    try {
      const history = await getJson(`${HOA_DON_API}/cua-toi/${orderId}/lich-su`);
      if (Array.isArray(history) && currentResult.value?.id === orderId) {
        currentResult.value.history = history;
      }
    } catch {
      // ignore history refresh failure
    }
    cancelEditAddress();
    notifyToast("Đã cập nhật địa chỉ", "Địa chỉ giao hàng đã được lưu.", "success", 2500);
  } catch (err) {
    addressError.value = err?.response?.data?.message || err?.message || "Không thể cập nhật địa chỉ giao hàng";
  } finally {
    addressSaving.value = false;
  }
}

watch(
  () => [
    currentResult.value?.id,
    toStandardStatusCode(currentResult.value?.status || currentResult.value?.maTrangThai),
  ],
  ([nextId, nextStatus], [prevId, prevStatus] = []) => {
    if (!nextId || nextId !== prevId || (prevStatus === "CHO_XAC_NHAN" && nextStatus !== "CHO_XAC_NHAN")) {
      cancelEditAddress();
    }
  },
  { flush: "sync" },
);

async function selectOrder(o) {
  cancelEditAddress();
  currentResult.value = o;
  window.scrollTo({ top: 0, behavior: "smooth" });
  if (o && o.id && (!o.history || !o.history.length)) {
    try {
      const history = await getJson(`${HOA_DON_API}/cua-toi/${o.id}/lich-su`);
      if (history && history.length && currentResult.value?.id === o.id) {
        currentResult.value.history = history;
      }
    } catch {
      // ignore
    }
  }
}

function backFromDetail() {
  cancelEditAddress();
  if (phoneOrders.value.length > 1) {
    currentResult.value = null;
  } else {
    backToList();
  }
}

const doSearch = async (codeToSearch) => {
  if (searching.value) return;
  const raw = String(codeToSearch ?? searchInput.value ?? "").trim();
  const query = (raw.startsWith("#") ? raw.slice(1) : raw).toUpperCase();
  if (!query) {
    errorMessage.value = "Vui lòng nhập mã đơn hàng hoặc số điện thoại.";
    return;
  }
  errorMessage.value = "";
  searchInput.value = query;
  searched.value = true;
  currentResult.value = null;
  phoneOrders.value = [];

  searching.value = true;
  try {
    const data = await getJson(`/api/v1/hoa-don/tra-cuu?maHoaDon=${encodeURIComponent(query)}`);
    const list = (Array.isArray(data) ? data : [data]).map(normalize);
    if (!list.length) {
      currentResult.value = null;
      phoneOrders.value = [];
    } else if (list.length === 1) {
      currentResult.value = list[0];
      phoneOrders.value = [];
    } else {
      phoneOrders.value = list;
      currentResult.value = null;
      const hasPending = list.some(isPendingOrder);
      phoneFilter.value = hasPending ? "PENDING" : "COMPLETED";
    }
  } catch (e) {
    if (e.status === 404) {
      currentResult.value = null;
      phoneOrders.value = [];
    } else {
      errorMessage.value = "Không tra cứu được đơn hàng, vui lòng thử lại.";
    }
  } finally {
    searching.value = false;
  }
};

function backToList() {
  searched.value = false;
  searchInput.value = "";
  currentResult.value = null;
  phoneOrders.value = [];
  phoneFilter.value = "PENDING";
  loadRecent(); // làm mới trạng thái đơn
}

/* ---------- Tiến độ đơn hàng đồng bộ theo bán hàng tại quầy ---------- */
const DELIVERY_STEPS = [
  { code: 'CHO_XAC_NHAN', name: 'Đã đặt hàng', icon: 'bi-check-lg' },
  { code: 'DA_XAC_NHAN', name: 'Đã xác nhận', icon: 'bi-box-seam' },
  { code: 'CHO_GIAO_HANG', name: 'Chờ giao hàng', icon: 'bi-boxes' },
  { code: 'DANG_GIAO_HANG', name: 'Đang vận chuyển', icon: 'bi-truck' },
  { code: 'DA_HOAN_THANH', name: 'Đã hoàn thành', icon: 'bi-patch-check-fill' },
];

const DELIVERY_PREPAID_STEPS = [
  { code: 'CHO_THANH_TOAN', name: 'Chờ thanh toán', icon: 'bi-wallet2' },
  ...DELIVERY_STEPS,
];

const POS_STEPS = [
  { code: 'CHO_XAC_NHAN', name: 'Tạo đơn hàng', icon: 'bi-receipt' },
  { code: 'DA_XAC_NHAN', name: 'Đã thanh toán', icon: 'bi-credit-card-2-front' },
  { code: 'DA_HOAN_THANH', name: 'Đã hoàn thành', icon: 'bi-bag-check-fill' },
];

const FAILED_DELIVERY_STEP = {
  code: 'GIAO_HANG_THAT_BAI',
  name: 'Giao thất bại',
  icon: 'bi-exclamation-triangle-fill'
};

const isDeliveryOrder = computed(() => {
  const o = currentResult.value;
  if (!o) return true;
  const loai = String(o.loaiDon || o.maLoaiDon || '').toUpperCase();
  if (loai.includes('ONLINE')) return true;
  if (loai.includes('GIAO_HANG') || loai.includes('GIAO HÀNG')) return true;
  if (o.address && o.address.trim() && o.address.trim() !== 'Nhận tại quầy') return true;
  if (Number(o.ship) > 0) return true;
  return false;
});

const activeStepsList = computed(() => {
  const o = currentResult.value;
  if (!o) return DELIVERY_STEPS;
  const stCode = toStandardStatusCode(o.status || o.maTrangThai);
  const hasPrepaid =
    stCode === 'CHO_THANH_TOAN' ||
    stCode === 'DA_THANH_TOAN' ||
    (Array.isArray(o.history) &&
      o.history.some((h) => {
        const c = toStandardStatusCode(h.maTrangThaiSau || h.trangThaiSau || h.trangThai);
        return c === 'CHO_THANH_TOAN' || c === 'DA_THANH_TOAN';
      }));
  const baseDelivery = hasPrepaid ? DELIVERY_PREPAID_STEPS : DELIVERY_STEPS;
  if (stCode === 'GIAO_HANG_THAT_BAI') {
    const failedIdx = baseDelivery.findIndex((s) => s.code === 'DANG_GIAO_HANG');
    const prefix = failedIdx !== -1 ? baseDelivery.slice(0, failedIdx + 1) : DELIVERY_STEPS.slice(0, 4);
    return [...prefix, FAILED_DELIVERY_STEP];
  }
  if (!isDeliveryOrder.value) {
    return POS_STEPS;
  }
  return baseDelivery;
});

const currentStepIdx = computed(() => {
  const o = currentResult.value;
  if (!o) return 0;
  let stCode = toStandardStatusCode(o.status || o.maTrangThai);
  if (stCode === 'CHO_THANH_TOAN') return 0;
  if (stCode === 'DA_THANH_TOAN') stCode = 'CHO_XAC_NHAN';
  if (stCode === 'DA_GIAO_HANG') stCode = 'DANG_GIAO_HANG';
  const steps = activeStepsList.value;
  const idx = steps.findIndex(s => s.code === stCode);
  if (idx !== -1) return idx;
  return 0;
});

// Đơn đã kết thúc theo hướng không giao (hủy / hoàn tiền)
const isEnded = (o) => {
  if (!o) return false;
  const st = toStandardStatusCode(o.status || o.maTrangThai);
  return ['DA_HUY', 'DA_HOAN_TIEN', 'CHO_HOAN_TIEN'].includes(st);
};

const endedText = (o) => {
  const st = toStandardStatusCode(o?.status || o?.maTrangThai);
  if (st === 'CHO_HOAN_TIEN') return 'Đơn hàng đang chờ hoàn tiền (Sự cố tồn kho)';
  if (st === 'DA_HOAN_TIEN') return 'Đơn hàng đã được hoàn tiền thành công';
  return 'Đơn hàng này đã bị hủy';
};

const isCancelled = computed(() => isEnded(currentResult.value));

function formatStepTime(raw) {
  if (!raw) return '';
  if (typeof raw === 'string' && /^\d{2}:\d{2}:\d{2}\s+\d{2}\/\d{2}\/\d{4}$/.test(raw.trim())) {
    return raw.trim();
  }
  const d = new Date(raw);
  if (isNaN(d.getTime())) return String(raw);
  const pad = (n) => String(n).padStart(2, '0');
  const hh = pad(d.getHours());
  const mm = pad(d.getMinutes());
  const ss = pad(d.getSeconds());
  const dd = pad(d.getDate());
  const MM = pad(d.getMonth() + 1);
  const yyyy = d.getFullYear();
  return `${hh}:${mm}:${ss} ${dd}/${MM}/${yyyy}`;
}

function getStepNote(step, idx) {
  if (!currentResult.value) return '';
  const o = currentResult.value;
  const curIdx = currentStepIdx.value;
  const isAllDone = toStandardStatusCode(o.status || o.maTrangThai) === 'DA_HOAN_THANH';

  // Nếu bước này chưa tới, không hiển thị gì
  if (idx > curIdx && !isAllDone) {
    return '';
  }

  const historyList = o.history || [];

  // 1. Bước 0: Tạo đơn / Đã đặt hàng
  if (step.code === 'CHO_XAC_NHAN' || step.code === 'CHO_THANH_TOAN') {
    const rec = historyList.slice().reverse().find((h) => {
      const code = toStandardStatusCode(h.maTrangThaiSau || h.trangThaiSau || h.trangThai);
      return code === step.code;
    });
    if (rec && rec.thoiGian) return formatStepTime(rec.thoiGian);
    return formatStepTime(o.rawDate || o.date);
  }

  // 2. Tìm thời gian thao tác trong lịch sử khớp mã trạng thái của bước này
  const rec = historyList.find((h) => {
    const code = toStandardStatusCode(h.maTrangThaiSau || h.trangThaiSau || h.trangThai);
    return code === step.code;
  });
  if (rec && rec.thoiGian) {
    return formatStepTime(rec.thoiGian);
  }

  // 3. Nếu là bước hiện tại mà chưa có bản ghi lịch sử riêng
  if (idx === curIdx) {
    return formatStepTime(o.rawUpdatedDate || o.updatedDate || o.rawDate || o.date);
  }

  // 4. Nếu bước đã qua mà thiếu log lịch sử (ví dụ đơn cũ)
  if (idx < curIdx || isAllDone) {
    return formatStepTime(o.rawUpdatedDate || o.updatedDate || o.rawDate || o.date);
  }

  return '';
}

/* ================= PHẦN THÊM CHO GIAO DIỆN ================= */
// Tab lọc theo trạng thái
const FILTERS = [
  { key: "ALL", label: "Tất cả", icon: "bi-collection", match: () => true },
  {
    key: "pending",
    label: "Chờ xử lý",
    icon: "bi-hourglass-split",
    match: (s) =>
      [
        "CHO_THANH_TOAN",
        "DA_THANH_TOAN",
        "CHO_XAC_NHAN",
        "DA_XAC_NHAN",
        "CHO_GIAO_HANG",
      ].includes(s),
  },
  {
    key: "shipping",
    label: "Đang giao",
    icon: "bi-truck",
    match: (s) => s === "DANG_GIAO_HANG",
  },
  {
    key: "done",
    label: "Hoàn thành",
    icon: "bi-bag-check",
    match: (s) => ["DA_GIAO_HANG", "DA_HOAN_THANH"].includes(s),
  },
  {
    key: "cancel",
    label: "Hủy / Hoàn tiền",
    icon: "bi-x-circle",
    match: (s) => ["DA_HUY", "DA_HOAN_TIEN"].includes(s),
  },
];
const activeFilter = ref("ALL");
const countOf = (key) =>
  recentOrders.value.filter((o) =>
    FILTERS.find((f) => f.key === key).match(o.status),
  ).length;
const filteredOrders = computed(() => {
  const f = FILTERS.find((x) => x.key === activeFilter.value) || FILTERS[0];
  return recentOrders.value.filter((o) => f.match(o.status));
});

// Thu gọn / mở rộng danh sách sản phẩm trong thẻ đơn
const MAX_ITEMS = 2;
const expandedIds = ref({});
const visibleItems = (o) =>
  expandedIds.value[o.id] ? o.items : o.items.slice(0, MAX_ITEMS);
const toggleExpand = (o) => {
  expandedIds.value = {
    ...expandedIds.value,
    [o.id]: !expandedIds.value[o.id],
  };
};

const miniStepCount = (o) => {
  const loai = String(o?.loaiDon || o?.maLoaiDon || '').toUpperCase();
  const coGiao = loai.includes('ONLINE') || loai.includes('GIAO_HANG') || (o?.address && o.address.trim() !== 'Nhận tại quầy') || Number(o?.ship) > 0;
  return coGiao ? 5 : 3;
};

// Thanh tiến độ mini trong thẻ đơn
const miniActive = (o, i) => {
  const stCode = toStandardStatusCode(o?.status || o?.maTrangThai);
  if (stCode === 'CHO_THANH_TOAN') return i === 0;
  const count = miniStepCount(o);
  let cur = 0;
  if (count === 3) {
    if (stCode === 'CHO_XAC_NHAN') cur = 1;
    else if (stCode === 'DA_XAC_NHAN') cur = 2;
    else if (stCode === 'DA_HOAN_THANH') cur = 3;
  } else {
    const normalizedCode =
      stCode === 'DA_THANH_TOAN'
        ? 'CHO_XAC_NHAN'
        : stCode === 'DA_GIAO_HANG'
          ? 'DANG_GIAO_HANG'
          : stCode;
    const list = ['CHO_XAC_NHAN', 'DA_XAC_NHAN', 'CHO_GIAO_HANG', 'DANG_GIAO_HANG', 'DA_HOAN_THANH'];
    const found = list.indexOf(normalizedCode);
    cur = found !== -1 ? found + 1 : 1;
  }
  return cur > i;
};

// Tạm tính = tổng các dòng sản phẩm
const subtotal = (o) => o.items.reduce((s, i) => s + i.price * i.qty, 0);
const itemCount = (o) => o.items.reduce((s, i) => s + i.qty, 0);

// Sao chép mã đơn
const copiedCode = ref("");
async function copyCode(code) {
  try {
    await navigator.clipboard.writeText(code);
    copiedCode.value = code;
    setTimeout(() => {
      if (copiedCode.value === code) copiedCode.value = "";
    }, 1800);
  } catch (e) {
    console.warn("Không sao chép được:", e);
  }
}

// Polling và Realtime listener
let pollTimer = null;

async function pollRealtimeUpdate() {
  if (typeof document !== 'undefined' && document.hidden) return;

  const targetCode = currentResult.value?.code || (searched.value ? searchInput.value : null);
  if (!targetCode && !myId.value) return;

  try {
    if (targetCode) {
      const data = await getJson(`/api/v1/hoa-don/tra-cuu?maHoaDon=${encodeURIComponent(targetCode)}`);
      const list = (Array.isArray(data) ? data : [data]).map(normalize);
      if (!list.length) return;

      if (currentResult.value) {
        const fresh = list.find((o) => o.code === currentResult.value.code) || list[0];
        if (fresh && currentResult.value) {
          const oldCode = toStandardStatusCode(currentResult.value.status);
          const newCode = toStandardStatusCode(fresh.status);
          if (oldCode !== newCode) {
            const oldLabel = currentResult.value.statusInfo?.label || oldCode;
            const newLabel = fresh.statusInfo?.label || newCode;

            // Cập nhật kết quả đơn hàng ngay tức thì
            currentResult.value = fresh;

            // Cập nhật trong phoneOrders nếu đang có danh sách
            const pIdx = phoneOrders.value.findIndex((o) => o.code === fresh.code);
            if (pIdx !== -1) {
              phoneOrders.value[pIdx] = fresh;
            }

            // Hiển thị thông báo Toast realtime góc trên bên phải
            notifyToast(
              'Đơn hàng vừa cập nhật trạng thái!',
              `Mã #${fresh.code}: "${oldLabel}" → "${newLabel}"`,
              newCode === 'DA_HUY' || newCode === 'CHO_HOAN_TIEN' || newCode === 'GIAO_HANG_THAT_BAI' ? 'warning' : 'success',
              5000
            );
          } else {
            if (!editingAddress.value) {
              currentResult.value.address = fresh.address;
            }
            currentResult.value.note = fresh.note;
            currentResult.value.updatedDate = fresh.updatedDate;
            currentResult.value.rawUpdatedDate = fresh.rawUpdatedDate;
            if (fresh.history && fresh.history.length) {
              currentResult.value.history = fresh.history;
            }
          }
        }
      } else if (phoneOrders.value.length > 0) {
        phoneOrders.value = list;
      }
    } else if (myId.value && !searched.value) {
      loadRecent();
    }
  } catch {
    // Polling ngầm không bắn lỗi
  }
}

function startRealtime() {
  stopRealtime();
  pollTimer = window.setInterval(pollRealtimeUpdate, 3500);
}

function stopRealtime() {
  if (pollTimer) {
    window.clearInterval(pollTimer);
    pollTimer = null;
  }
}

function handleVisibilityChange() {
  if (!document.hidden) {
    pollRealtimeUpdate();
  }
}

function handleStorageEvent(e) {
  if (e.key === 'polyshoes:order-updated') {
    pollRealtimeUpdate();
  }
}

function handleCustomStatusEvent() {
  pollRealtimeUpdate();
}

onMounted(async () => {
  myId.value = await resolveCustomerId();
  loadRecent();
  if (route.query.code) doSearch(route.query.code);
  startRealtime();
  document.addEventListener('visibilitychange', handleVisibilityChange);
  window.addEventListener('storage', handleStorageEvent);
  window.addEventListener('polyshoes:order-status-changed', handleCustomStatusEvent);
});

onUnmounted(() => {
  stopRealtime();
  document.removeEventListener('visibilitychange', handleVisibilityChange);
  window.removeEventListener('storage', handleStorageEvent);
  window.removeEventListener('polyshoes:order-status-changed', handleCustomStatusEvent);
});

const retryModalOrder = ref(null);
const retryMethod = ref("vnpay"); // 'vnpay' | 'vietqr' | 'momo'
const retryStep = ref("choose"); // 'choose' | 'qr'
const retryQrData = ref(null);
const retrySubmitting = ref(false);
const retryConfirming = ref(false);
const RETRY_PAY_ID_MAP = { vietqr: 3, vnpay: 4, momo: 5 };

function openRetryPaymentModal(order) {
  if (!order?.id) return;
  retryModalOrder.value = order;
  retryMethod.value = order.payId === 3 ? "vietqr" : order.payId === 5 ? "momo" : "vnpay";
  retryStep.value = "choose";
  retryQrData.value = null;
  retrySubmitting.value = false;
  retryConfirming.value = false;
}

function closeRetryPaymentModal() {
  retryModalOrder.value = null;
  retryStep.value = "choose";
  retryQrData.value = null;
  retrySubmitting.value = false;
  retryConfirming.value = false;
}

async function proceedRetryPayment() {
  const order = retryModalOrder.value;
  if (!order?.id || retrySubmitting.value) return;
  retrySubmitting.value = true;
  try {
    const payId = RETRY_PAY_ID_MAP[retryMethod.value] || 4;
    const res = await fetch(
      `/api/vnpay/retry-payment/${order.id}?idPhuongThucThanhToan=${payId}`,
      { method: "POST", headers: authHeaders() },
    );
    const data = await res.json().catch(() => ({}));
    if (!res.ok) {
      notifyToast(
        "Không thể thanh toán lại",
        data?.message || "Không thể khởi tạo giao dịch thanh toán.",
        "error",
        3500,
      );
      return;
    }

    if (retryMethod.value === "vnpay") {
      if (data?.paymentUrl) {
        window.location.href = data.paymentUrl;
        return;
      }
      notifyToast("Không thể thanh toán lại", "Không nhận được liên kết VNPay.", "error", 3500);
      return;
    }

    const amount = Number(data?.amount ?? order.total ?? 0);
    const maHoaDon = data?.maHoaDon || order.code;
    const customerName = String(order.name || "Khách hàng").trim().replace(/\s+/g, " ");
    const transferContent = String(
      data?.transferContent || `${customerName} trả tiền hóa đơn ${maHoaDon || ""}`,
    ).trim();
    let momoQrDataUrl = "";
    if (retryMethod.value === "momo") {
      const payload = `2|99|0922010408|POLYSHOES STORE||0|0|${Math.max(0, Math.round(amount))}|${transferContent || maHoaDon || "POLYSHOES"}|transfer_myqr`;
      try {
        momoQrDataUrl = await QRCode.toDataURL(payload, {
          width: 240,
          margin: 2,
          color: { dark: "#a50064", light: "#ffffff" },
        });
      } catch {
        momoQrDataUrl = "";
      }
    }

    retryQrData.value = {
      orderId: data?.orderId || order.id,
      maHoaDon,
      transferContent,
      amount,
      qrUrl: data?.qrUrl || "",
      momoQrDataUrl,
    };
    retryStep.value = "qr";
  } catch {
    notifyToast(
      "Lỗi kết nối",
      "Lỗi kết nối khi tạo lại phiên thanh toán.",
      "error",
      3500,
    );
  } finally {
    retrySubmitting.value = false;
  }
}

async function confirmRetryQrPayment() {
  const orderId = retryQrData.value?.orderId || retryModalOrder.value?.id;
  if (!orderId || retryConfirming.value) return;
  retryConfirming.value = true;
  try {
    const res = await fetch(`/api/vnpay/xac-nhan-qr/${orderId}`, {
      method: "POST",
      headers: authHeaders(),
    });
    const data = await res.json().catch(() => ({}));
    if (res.ok && data?.success) {
      closeRetryPaymentModal();
      notifyToast(
        "Thanh toán thành công!",
        data.message || "Đơn hàng đã chuyển sang Chờ xác nhận.",
        "success",
        4000,
      );
      loadRecent();
      if (currentResult.value?.id === orderId) {
        try {
          const fresh = await fetchById(orderId);
          if (fresh) currentResult.value = fresh;
        } catch {
          // ignore refresh errors after confirmation
        }
      }
      return;
    }
    notifyToast(
      "Xác nhận thất bại",
      data?.message || "Chưa thể xác nhận thanh toán cho đơn hàng này.",
      "error",
      3500,
    );
  } catch {
    notifyToast("Lỗi kết nối", "Không thể xác nhận thanh toán, vui lòng thử lại.", "error", 3500);
  } finally {
    retryConfirming.value = false;
  }
}
</script>

<template>
  <div class="ol-page">
    <!-- Breadcrumb -->
    <nav class="small mb-3 text-muted-ps">
      <RouterLink to="/trang-chu" class="text-muted-ps text-decoration-none"
        >Trang chủ</RouterLink
      >
      <span class="mx-1">/</span>
      <span class="text-dark fw-semibold">Tra cứu đơn hàng</span>
    </nav>

    <!-- ================= HERO TÌM KIẾM ================= -->
    <section class="ol-hero mb-4">
      <div class="ol-hero-shape" aria-hidden="true">
        <i class="bi bi-box-seam"></i>
      </div>
      <div class="ol-hero-dots" aria-hidden="true"></div>

      <div class="ol-hero-body">
        <div class="ol-hero-eyebrow">Kiểm tra tiến độ đơn hàng</div>
        <h1 class="ol-hero-title">
          Theo dõi đơn hàng<br />
          <span>cùng Poly Shoes</span>
        </h1>
        <p class="ol-hero-sub">
          Nhập mã đơn hàng (ví dụ: <strong>HD123456</strong>) hoặc số điện thoại
          đặt hàng để xem tình trạng vận chuyển và chi tiết đơn.
        </p>

        <div class="ol-search">
          <i class="bi bi-search ol-search-ico"></i>
          <input
            v-model="searchInput"
            class="ol-search-input"
            placeholder="Nhập mã đơn hàng hoặc số điện thoại..."
            @keyup.enter="doSearch()"
          />
          <button
            v-if="searchInput"
            type="button"
            class="ol-search-clear"
            title="Xóa"
            @click="searchInput = ''"
          >
            <i class="bi bi-x-lg"></i>
          </button>
          <button
            class="ol-search-btn"
            :disabled="searching"
            @click="doSearch()"
          >
            <span
              v-if="searching"
              class="spinner-border spinner-border-sm me-1"
            ></span>
            {{ searching ? "Đang tra cứu" : "Tra cứu ngay" }}
          </button>
        </div>

        <div v-if="errorMessage" class="ol-error">
          <i class="bi bi-exclamation-circle me-1"></i>{{ errorMessage }}
        </div>

        <div v-if="recentOrders.length" class="ol-recent">
          <span class="ol-recent-label">Đơn bạn đã đặt gần đây:</span>
          <div class="d-flex flex-wrap gap-2 mt-2">
            <button
              v-for="o in recentOrders.slice(0, 4)"
              :key="o.id"
              type="button"
              class="ol-chip"
              @click="doSearch(o.code)"
            >
              <i class="bi bi-receipt me-1"></i>#{{ o.code }}
            </button>
          </div>
        </div>
      </div>
    </section>



    <!-- ================= DANH SÁCH ĐƠN ================= -->
    <section v-if="!searched && loadingRecent" class="mb-5">
      <div class="d-flex flex-column gap-3">
        <div v-for="n in 3" :key="n" class="ol-skel">
          <div class="sk sk-h"></div>
          <div class="sk sk-row"></div>
          <div class="sk sk-row w-75"></div>
        </div>
      </div>
    </section>

    <section v-else-if="!searched && recentOrders.length" class="mb-5">
      <!-- Thống kê -->
      <div class="ol-stats mb-4">
        <div class="ol-stat">
          <div class="ol-stat-ico"><i class="bi bi-receipt"></i></div>
          <div>
            <div class="ol-stat-num">{{ recentOrders.length }}</div>
            <div class="ol-stat-lbl">Tổng đơn hàng</div>
          </div>
        </div>
        <div class="ol-stat warn">
          <div class="ol-stat-ico"><i class="bi bi-hourglass-split"></i></div>
          <div>
            <div class="ol-stat-num">{{ countOf("pending") }}</div>
            <div class="ol-stat-lbl">Chờ xử lý</div>
          </div>
        </div>
        <div class="ol-stat info">
          <div class="ol-stat-ico"><i class="bi bi-truck"></i></div>
          <div>
            <div class="ol-stat-num">{{ countOf("shipping") }}</div>
            <div class="ol-stat-lbl">Đang giao</div>
          </div>
        </div>
        <div class="ol-stat ok">
          <div class="ol-stat-ico"><i class="bi bi-bag-check"></i></div>
          <div>
            <div class="ol-stat-num">{{ countOf("done") }}</div>
            <div class="ol-stat-lbl">Hoàn thành</div>
          </div>
        </div>
      </div>

      <div class="ol-head">
        <div class="ol-eyebrow">/ Lịch sử đặt hàng</div>
        <h3 class="ol-h">Đơn hàng bạn đã đặt</h3>
      </div>

      <!-- Tab lọc -->
      <div class="ol-tabs mb-3">
        <button
          v-for="f in FILTERS"
          :key="f.key"
          type="button"
          class="ol-tab"
          :class="{ active: activeFilter === f.key }"
          @click="activeFilter = f.key"
        >
          <i class="bi" :class="f.icon"></i>
          {{ f.label }}
          <span class="ol-tab-count">{{ countOf(f.key) }}</span>
        </button>
      </div>

      <div v-if="filteredOrders.length" class="d-flex flex-column gap-3">
        <article
          v-for="o in filteredOrders"
          :key="o.id"
          class="ol-order"
          :class="o.statusInfo.tone"
        >
          <!-- Đầu thẻ -->
          <div class="ol-order-top">
            <div>
              <div class="d-flex align-items-center flex-wrap gap-2">
                <span class="ol-order-code">#{{ o.code }}</span>
                <button
                  type="button"
                  class="ol-copy"
                  :title="copiedCode === o.code ? 'Đã sao chép' : 'Sao chép mã'"
                  @click="copyCode(o.code)"
                >
                  <i
                    class="bi"
                    :class="copiedCode === o.code ? 'bi-check2' : 'bi-copy'"
                  ></i>
                </button>
                <span class="ol-status" :class="o.statusInfo.tone">
                  <i class="bi bi-dot"></i>{{ o.statusInfo.label }}
                </span>
              </div>
              <div class="text-muted-ps small mt-1">
                <i class="bi bi-clock me-1"></i>{{ o.date }} ·
                {{ itemCount(o) }} sản phẩm
              </div>
            </div>
            <div class="text-sm-end">
              <div class="text-muted-ps small">Tổng tiền</div>
              <span class="price fs-5">{{ money(o.total) }}</span>
            </div>
          </div>

          <!-- Tiến độ mini -->
          <div v-if="!isEnded(o)" class="ol-mini" :class="o.statusInfo.tone">
            <span
              v-for="i in miniStepCount(o)"
              :key="i"
              class="ol-mini-seg"
              :class="{ on: miniActive(o, i - 1) }"
            ></span>
          </div>
          <div v-else class="ol-mini-cancel">
            <i class="bi bi-x-circle me-1"></i>{{ endedText(o) }}
          </div>

          <!-- Sản phẩm -->
          <div class="ol-items">
            <div
              v-for="(item, idx) in visibleItems(o)"
              :key="idx + '-' + item.size"
              class="ol-item"
            >
              <div class="ol-thumb">
                <img
                  v-if="item.image"
                  :src="item.image"
                  :alt="item.name"
                  class="ol-thumb-img"
                />
                <template v-else>👟</template>
              </div>
              <div class="flex-grow-1 min-w-0">
                <div class="fw-semibold text-dark small ol-item-name">
                  {{ item.name }}
                </div>
                <div class="small text-muted-ps">
                  <span class="ol-tag">Size {{ item.size }}</span>
                  <span class="ms-1">× {{ item.qty }}</span>
                </div>
              </div>
              <span class="fw-semibold text-dark small">{{
                money(item.price * item.qty)
              }}</span>
            </div>

            <button
              v-if="o.items.length > MAX_ITEMS"
              type="button"
              class="ol-more"
              @click="toggleExpand(o)"
            >
              <template v-if="expandedIds[o.id]">
                Thu gọn <i class="bi bi-chevron-up ms-1"></i>
              </template>
              <template v-else>
                Xem thêm {{ o.items.length - MAX_ITEMS }} sản phẩm
                <i class="bi bi-chevron-down ms-1"></i>
              </template>
            </button>
          </div>

          <!-- Chân thẻ -->
          <div class="ol-order-foot">
            <div class="small text-muted-ps ol-foot-info">
              <i class="bi bi-geo-alt-fill text-primary me-1"></i>
              <span class="fw-semibold text-dark">{{ o.name }}</span> ·
              {{ o.phone }}
              <span
                v-if="o.address"
                class="text-truncate d-inline-block align-bottom ol-addr"
              >
                · {{ o.address }}
              </span>
            </div>
            <div class="d-flex align-items-center gap-2 flex-wrap justify-content-end">
              <button
                v-if="o.status === 'CHO_THANH_TOAN'"
                type="button"
                class="btn btn-warning btn-sm ol-pill-btn fw-bold"
                @click="openRetryPaymentModal(o)"
              >
                <i class="bi bi-arrow-repeat me-1"></i>Thanh toán lại
              </button>
              <button
                class="btn btn-primary btn-sm ol-pill-btn"
                @click="doSearch(o.code)"
              >
                <i class="bi bi-geo me-1"></i>Theo dõi tiến độ
              </button>
            </div>
          </div>
        </article>
      </div>

      <div v-else class="ol-state ol-state-sm">
        <div class="ol-empty-ico"><i class="bi bi-inbox"></i></div>
        <h6 class="fw-bold mb-1">Không có đơn nào ở mục này</h6>
        <button
          class="btn btn-link btn-sm text-decoration-none"
          @click="activeFilter = 'ALL'"
        >
          Xem tất cả đơn hàng
        </button>
      </div>
    </section>

    <!-- ================= KẾT QUẢ TRA CỨU ================= -->
    <section v-if="searched" class="mb-5">
      <button class="ol-back" @click="backFromDetail">
        <i class="bi bi-arrow-left me-1"></i>
        {{ currentResult && phoneOrders.length > 1 ? `Quay lại danh sách đơn (${phoneOrders.length} đơn)` : 'Quay lại tìm kiếm' }}
      </button>

      <!-- Loading -->
      <div v-if="searching" class="ol-skel">
        <div class="sk sk-h"></div>
        <div class="sk sk-row"></div>
        <div class="sk sk-row w-75"></div>
        <div class="sk sk-row w-50"></div>
      </div>

      <!-- Trường hợp 1: Có nhiều đơn hàng theo SĐT và đang hiển thị danh sách để chọn -->
      <div v-else-if="!currentResult && phoneOrders.length > 1">
        <div class="ol-head d-flex justify-content-between align-items-center flex-wrap gap-3 mb-3">
          <div>
            <div class="ol-eyebrow">/ Kết quả tra cứu số điện thoại</div>
            <h3 class="ol-h">Tìm thấy {{ phoneOrders.length }} đơn hàng của số <span>{{ searchInput }}</span></h3>
            <div class="text-muted-ps small">
              Chọn bất kỳ đơn hàng nào bên dưới để xem chi tiết và theo dõi tiến độ giao nhận.
            </div>
          </div>
          <div class="d-flex align-items-center flex-wrap gap-2">
            <button
              type="button"
              class="btn btn-sm rounded-pill px-3"
              :class="phoneFilter === 'PENDING' ? 'btn-primary' : 'btn-outline-secondary'"
              @click="phoneFilter = 'PENDING'"
            >
              <i class="bi bi-hourglass-split me-1"></i>
              Chưa hoàn thành
              <span class="badge ms-1" :class="phoneFilter === 'PENDING' ? 'bg-white text-primary' : 'bg-secondary'">{{ pendingCount }}</span>
            </button>
            <button
              v-if="completedCount > 0"
              type="button"
              class="btn btn-sm rounded-pill px-3"
              :class="phoneFilter === 'COMPLETED' ? 'btn-primary' : 'btn-outline-secondary'"
              @click="phoneFilter = 'COMPLETED'"
            >
              <i class="bi bi-check2-circle me-1"></i>
              Đã hoàn thành
              <span class="badge ms-1" :class="phoneFilter === 'COMPLETED' ? 'bg-white text-primary' : 'bg-secondary'">{{ completedCount }}</span>
            </button>
          </div>
        </div>

        <div v-if="displayedPhoneOrders.length" class="d-flex flex-column gap-3">
          <article
            v-for="o in displayedPhoneOrders"
            :key="o.id"
            class="ol-order"
            :class="o.statusInfo.tone"
          >
            <!-- Đầu thẻ -->
            <div class="ol-order-top">
              <div>
                <div class="d-flex align-items-center flex-wrap gap-2">
                  <span class="ol-order-code">#{{ o.code }}</span>
                  <button
                    type="button"
                    class="ol-copy"
                    :title="copiedCode === o.code ? 'Đã sao chép' : 'Sao chép mã'"
                    @click="copyCode(o.code)"
                  >
                    <i
                      class="bi"
                      :class="copiedCode === o.code ? 'bi-check2' : 'bi-copy'"
                    ></i>
                  </button>
                  <span class="ol-status" :class="o.statusInfo.tone">
                    <i class="bi bi-dot"></i>{{ o.statusInfo.label }}
                  </span>
                </div>
                <div class="text-muted-ps small mt-1">
                  <i class="bi bi-clock me-1"></i>{{ o.date }} ·
                  {{ itemCount(o) }} sản phẩm
                </div>
              </div>
              <div class="text-sm-end">
                <div class="text-muted-ps small">Tổng tiền</div>
                <span class="price fs-5">{{ money(o.total) }}</span>
              </div>
            </div>

            <!-- Tiến độ mini -->
            <div v-if="!isEnded(o)" class="ol-mini" :class="o.statusInfo.tone">
              <span
                v-for="i in miniStepCount(o)"
                :key="i"
                class="ol-mini-seg"
                :class="{ on: miniActive(o, i - 1) }"
              ></span>
            </div>
            <div v-else class="ol-mini-cancel">
              <i class="bi bi-x-circle me-1"></i>{{ endedText(o) }}
            </div>

            <!-- Sản phẩm -->
            <div class="ol-items">
              <div
                v-for="(item, idx) in visibleItems(o)"
                :key="idx + '-' + item.size"
                class="ol-item"
              >
                <div class="ol-thumb">
                  <img
                    v-if="item.image"
                    :src="item.image"
                    :alt="item.name"
                    class="ol-thumb-img"
                  />
                  <template v-else>👟</template>
                </div>
                <div class="flex-grow-1 min-w-0">
                  <div class="fw-semibold text-dark small ol-item-name">
                    {{ item.name }}
                  </div>
                  <div class="small text-muted-ps">
                    <span class="ol-tag">Size {{ item.size }}</span>
                    <span class="ms-1">× {{ item.qty }}</span>
                  </div>
                </div>
                <span class="fw-semibold text-dark small">{{
                  money(item.price * item.qty)
                }}</span>
              </div>

              <button
                v-if="o.items.length > MAX_ITEMS"
                type="button"
                class="ol-more"
                @click="toggleExpand(o)"
              >
                <template v-if="expandedIds[o.id]">
                  Thu gọn <i class="bi bi-chevron-up ms-1"></i>
                </template>
                <template v-else>
                  Xem thêm {{ o.items.length - MAX_ITEMS }} sản phẩm
                  <i class="bi bi-chevron-down ms-1"></i>
                </template>
              </button>
            </div>

            <!-- Chân thẻ -->
            <div class="ol-order-foot">
              <div class="small text-muted-ps ol-foot-info">
                <i class="bi bi-geo-alt-fill text-primary me-1"></i>
                <span class="fw-semibold text-dark">{{ o.name }}</span> ·
                {{ o.phone }}
                <span
                  v-if="o.address"
                  class="text-truncate d-inline-block align-bottom ol-addr"
                >
                  · {{ o.address }}
                </span>
              </div>
              <div class="d-flex align-items-center gap-2 flex-wrap justify-content-end">
                <button
                  v-if="o.status === 'CHO_THANH_TOAN'"
                  type="button"
                  class="btn btn-warning btn-sm ol-pill-btn fw-bold"
                  :disabled="retryingOrderId === o.id"
                  @click="retryOrderPayment(o)"
                >
                  <span
                    v-if="retryingOrderId === o.id"
                    class="spinner-border spinner-border-sm me-1"
                  ></span>
                  {{ retryingOrderId === o.id ? "Đang chuyển..." : "Thanh toán lại" }}
                </button>
                <button
                  class="btn btn-primary btn-sm ol-pill-btn"
                  @click="selectOrder(o)"
                >
                  <i class="bi bi-geo me-1"></i>Theo dõi tiến độ
                </button>
              </div>
            </div>
          </article>
        </div>

        <div v-else class="ol-state ol-state-sm">
          <div class="ol-empty-ico"><i class="bi bi-inbox"></i></div>
          <h6 class="fw-bold mb-1">
            {{ phoneFilter === 'PENDING' ? 'Không có đơn hàng nào đang chờ xử lý' : 'Không có đơn hàng nào đã hoàn thành' }}
          </h6>
          <button
            v-if="phoneFilter === 'PENDING' && completedCount > 0"
            class="btn btn-link btn-sm text-decoration-none"
            @click="phoneFilter = 'COMPLETED'"
          >
            Xem {{ completedCount }} đơn đã hoàn thành
          </button>
          <button
            v-else-if="phoneFilter === 'COMPLETED' && pendingCount > 0"
            class="btn btn-link btn-sm text-decoration-none"
            @click="phoneFilter = 'PENDING'"
          >
            Xem {{ pendingCount }} đơn chưa hoàn thành
          </button>
        </div>
      </div>

      <!-- Trường hợp 2: Xem chi tiết 1 đơn hàng -->
      <div v-else-if="currentResult" class="ol-result">
        <!-- Đầu kết quả -->
        <div class="ol-result-top" :class="currentResult.statusInfo.tone">
          <div>
            <div class="ol-result-label">Mã đơn hàng</div>
            <div class="d-flex align-items-center flex-wrap gap-2">
              <h3 class="mb-0 fw-bold">#{{ currentResult.code }}</h3>
              <button
                type="button"
                class="ol-copy light"
                :title="
                  copiedCode === currentResult.code
                    ? 'Đã sao chép'
                    : 'Sao chép mã'
                "
                @click="copyCode(currentResult.code)"
              >
                <i
                  class="bi"
                  :class="
                    copiedCode === currentResult.code ? 'bi-check2' : 'bi-copy'
                  "
                ></i>
              </button>
            </div>
            <div class="ol-result-date">
              <i class="bi bi-clock me-1"></i>Đặt lúc {{ currentResult.date }}
            </div>
          </div>
          <div class="d-flex align-items-center gap-2 flex-wrap justify-content-end">
            <button
              v-if="currentResult.status === 'CHO_THANH_TOAN'"
              type="button"
              class="btn btn-warning btn-sm fw-bold rounded-pill px-3"
              @click="openRetryPaymentModal(currentResult)"
            >
              <i class="bi bi-arrow-repeat me-1"></i>Thanh toán lại
            </button>
            <span class="ol-status big" :class="currentResult.statusInfo.tone">
              <i class="bi bi-dot"></i>{{ currentResult.statusInfo.label }}
            </span>
          </div>
        </div>

        <div class="ol-result-body">
          <!-- Đơn đã hủy / hoàn tiền -->
          <div v-if="isCancelled" class="ol-cancel-box" :class="{
            'is-refund-waiting': currentResult.status === 'CHO_HOAN_TIEN',
            'is-refunded': currentResult.status === 'DA_HOAN_TIEN'
          }">
            <i v-if="currentResult.status === 'CHO_HOAN_TIEN'" class="bi bi-exclamation-triangle-fill text-warning"></i>
            <i v-else-if="currentResult.status === 'DA_HOAN_TIEN'" class="bi bi-arrow-counterclockwise text-info"></i>
            <i v-else class="bi bi-x-circle-fill text-danger"></i>
            <div>
              <div class="fw-bold">{{ endedText(currentResult) }}</div>
              <div class="small">
                <template v-if="currentResult.status === 'CHO_HOAN_TIEN'">
                  Sản phẩm trong kho vừa hết trước thời điểm chốt đơn. Bộ phận CSKH PolyShoes sẽ chủ động liên hệ Quý khách qua SĐT để hoàn 100% tiền. Hotline CSKH: <strong>1900 1234</strong>.
                </template>
                <template v-else-if="currentResult.status === 'DA_HOAN_TIEN'">
                  Số tiền thanh toán cho đơn hàng đã được hoàn trả thành công. Cảm ơn Quý khách đã mua sắm tại PolyShoes!
                </template>
                <template v-else>
                  <template v-if="currentResult.cancelReason">{{ currentResult.cancelReason }}. </template>
                  <template v-else>Đơn hàng đã được hủy trên hệ thống. </template>
                  Vui lòng liên hệ hotline <strong>1900 1234</strong> nếu cần hỗ trợ.
                </template>
              </div>
            </div>
          </div>

          <!-- Tiến độ giao hàng chuẩn theo bên bán hàng tại quầy -->
          <div v-else class="ol-steps">
            <div
              v-for="(step, idx) in activeStepsList"
              :key="step.code"
              class="ol-step"
              :class="{
                done: idx < currentStepIdx || (idx === currentStepIdx && step.code === 'DA_HOAN_THANH'),
                current: idx === currentStepIdx && step.code !== 'DA_HOAN_THANH',
                failed: step.code === 'GIAO_HANG_THAT_BAI' && idx === currentStepIdx,
              }"
            >
              <div class="ol-step-dot">
                <i v-if="idx < currentStepIdx || (idx === currentStepIdx && step.code === 'DA_HOAN_THANH')" class="bi bi-check-lg"></i>
                <i v-else-if="step.code === 'GIAO_HANG_THAT_BAI'" class="bi bi-exclamation-triangle-fill"></i>
                <i v-else :class="['bi', step.icon]"></i>
              </div>
              <div class="ol-step-name">{{ step.name }}</div>
              <div class="ol-step-note">{{ getStepNote(step, idx) }}</div>
            </div>
          </div>

          <div class="row g-4">
            <!-- Người nhận -->
            <div class="col-lg-5">
              <div class="ol-box h-100">
                <h6 class="ol-box-title">
                  <i class="bi bi-person-lines-fill"></i>Thông tin người nhận
                </h6>
                <div class="ol-kv">
                  <span>Họ và tên</span
                  ><strong>{{ currentResult.name || "—" }}</strong>
                </div>
                <div class="ol-kv">
                  <span>Số điện thoại</span
                  ><strong>{{ currentResult.phone || "—" }}</strong>
                </div>
                <div class="ol-kv">
                  <span>Địa chỉ giao</span>
                  <div class="d-flex flex-column align-items-end gap-1" style="max-width: 72%;">
                    <strong>{{ currentResult.address || "—" }}</strong>
                    <button
                      v-if="canEditCurrentAddress && !editingAddress"
                      type="button"
                      class="btn btn-outline-primary btn-sm py-0 px-2"
                      style="font-size: 0.78rem;"
                      @click="startEditAddress"
                    >
                      <i class="bi bi-pencil-square me-1"></i>Sửa địa chỉ
                    </button>
                  </div>
                </div>
                <div
                  v-if="editingAddress && canEditCurrentAddress"
                  class="py-2"
                  style="border-bottom: 1px dashed #e5e7eb;"
                >
                  <label class="form-label small text-muted mb-1">Chỉnh sửa địa chỉ giao hàng</label>
                  <textarea
                    v-model="addressDraft"
                    rows="2"
                    maxlength="500"
                    class="form-control form-control-sm"
                    :class="{ 'is-invalid': Boolean(addressError) }"
                    placeholder="Nhập địa chỉ nhận hàng mới"
                    @input="addressError = ''"
                  ></textarea>
                  <div v-if="addressError" class="invalid-feedback d-block">{{ addressError }}</div>
                  <div class="d-flex justify-content-between align-items-center gap-2 mt-2">
                    <small class="text-muted" style="font-size: 0.75rem;">Phí vận chuyển và tổng tiền giữ nguyên.</small>
                    <div class="d-flex gap-2 flex-shrink-0">
                      <button
                        type="button"
                        class="btn btn-outline-secondary btn-sm py-1 px-2"
                        :disabled="addressSaving"
                        @click="cancelEditAddress"
                      >
                        Hủy
                      </button>
                      <button
                        type="button"
                        class="btn btn-primary btn-sm py-1 px-2"
                        :disabled="addressSaving"
                        @click="saveEditedAddress"
                      >
                        {{ addressSaving ? "Đang lưu..." : "Lưu địa chỉ" }}
                      </button>
                    </div>
                  </div>
                </div>
                <div class="ol-kv">
                  <span>Thanh toán</span
                  ><strong>{{ currentResult.pay }}</strong>
                </div>
                <div v-if="currentResult.note" class="ol-kv">
                  <span>Ghi chú</span><strong>{{ currentResult.note }}</strong>
                </div>
              </div>
            </div>

            <!-- Sản phẩm + tổng -->
            <div class="col-lg-7">
              <div class="ol-box h-100">
                <h6 class="ol-box-title">
                  <i class="bi bi-bag-check"></i>Sản phẩm trong đơn
                  <span class="ol-box-count">{{
                    itemCount(currentResult)
                  }}</span>
                </h6>

                <div
                  v-for="(item, idx) in currentResult.items"
                  :key="idx + '-' + item.size"
                  class="ol-item in-box"
                >
                  <div class="ol-thumb">
                    <img
                      v-if="item.image"
                      :src="item.image"
                      :alt="item.name"
                      class="ol-thumb-img"
                    />
                    <template v-else>👟</template>
                  </div>
                  <div class="flex-grow-1 min-w-0">
                    <div class="fw-semibold text-dark small ol-item-name">
                      {{ item.name }}
                    </div>
                    <div class="small text-muted-ps">
                      <span class="ol-tag">Size {{ item.size }}</span>
                      <span class="ms-1">× {{ item.qty }}</span>
                      <span class="ms-1">· {{ money(item.price) }}</span>
                    </div>
                  </div>
                  <span class="price small">{{
                    money(item.price * item.qty)
                  }}</span>
                </div>

                <div class="ol-totals">
                  <div class="ol-line">
                    <span class="small text-muted-ps">Tạm tính</span>
                    <span class="small fw-semibold">{{
                      money(subtotal(currentResult))
                    }}</span>
                  </div>
                  <div v-if="currentResult.ship" class="ol-line">
                    <span class="small text-muted-ps">Phí vận chuyển</span>
                    <span class="small fw-semibold">{{
                      money(currentResult.ship)
                    }}</span>
                  </div>
                  <div
                    v-if="currentResult.discount"
                    class="ol-line text-success"
                  >
                    <span class="small">Giảm giá</span>
                    <span class="small fw-semibold"
                      >-{{ money(currentResult.discount) }}</span
                    >
                  </div>
                  <div class="ol-sum">
                    <span class="fw-bold">Tổng thanh toán</span>
                    <span class="price fs-4">{{
                      money(currentResult.total)
                    }}</span>
                  </div>
                </div>
              </div>
            </div>
          </div>

          <!-- Hỗ trợ -->
          <div class="ol-help">
            <div class="d-flex align-items-center gap-3">
              <div class="ol-help-ico"><i class="bi bi-headset"></i></div>
              <div>
                <div class="fw-bold">Cần hỗ trợ về đơn hàng này?</div>
                <div class="small text-muted-ps">
                  Gọi hotline kèm mã đơn để được cập nhật nhanh.
                </div>
              </div>
            </div>
            <a href="tel:19001234" class="btn btn-primary ol-pill-btn px-4">
              <i class="bi bi-telephone-fill me-1"></i>1900 1234
            </a>
          </div>
        </div>
      </div>

      <!-- Không tìm thấy -->
      <div v-else class="ol-state">
        <div class="ol-empty-ico"><i class="bi bi-search"></i></div>
        <h4 class="fw-bold mb-2">Không tìm thấy đơn hàng</h4>
        <p class="text-muted-ps mb-4 mx-auto" style="max-width: 450px">
          Không có đơn hàng nào khớp với <strong>"{{ searchInput }}"</strong>.
          Vui lòng kiểm tra lại mã đơn hàng hoặc số điện thoại bạn đã dùng khi
          đặt hàng.
        </p>
        <button class="btn btn-primary ol-pill-btn px-4" @click="backToList">
          Thử lại
        </button>
      </div>
    </section>

    <!-- Modal chọn phương thức thanh toán lại -->
    <div
      v-if="retryModalOrder"
      class="ol-retry-backdrop"
      @click.self="closeRetryPaymentModal"
    >
      <div class="ol-retry-modal" :class="{ 'is-momo': retryStep === 'qr' && retryMethod === 'momo' }">
        <div class="ol-retry-head">
          <div>
            <h5 class="ol-retry-title mb-0">
              <i class="bi bi-credit-card-2-front me-2"></i>
              {{
                retryStep === 'choose'
                  ? 'Chọn phương thức thanh toán lại'
                  : (retryMethod === 'momo' ? 'Thanh toán qua Ví MoMo' : 'Chuyển khoản VietQR (Napas 24/7)')
              }}
            </h5>
            <div class="small text-muted-ps mt-1">
              Đơn hàng <strong>#{{ retryModalOrder.code }}</strong> ·
              <strong class="text-danger">{{ money(retryQrData?.amount ?? retryModalOrder.total) }}</strong>
            </div>
          </div>
          <button
            type="button"
            class="ol-retry-close"
            aria-label="Đóng"
            @click="closeRetryPaymentModal"
          >
            <i class="bi bi-x-lg"></i>
          </button>
        </div>

        <div v-if="retryStep === 'choose'" class="ol-retry-body">
          <div class="ol-retry-options">
            <label
              class="ol-retry-opt"
              :class="{ active: retryMethod === 'vnpay' }"
            >
              <input v-model="retryMethod" type="radio" value="vnpay" name="retryPayMethod" />
              <div class="ol-retry-opt-icon is-vnpay">
                <i class="bi bi-wallet2"></i>
              </div>
              <div class="flex-grow-1">
                <div class="fw-bold">Cổng thanh toán VNPAY</div>
                <div class="small text-muted-ps">Thẻ ATM nội địa, thẻ quốc tế Visa/Master, VNPAY-QR</div>
              </div>
            </label>

            <label
              class="ol-retry-opt"
              :class="{ active: retryMethod === 'vietqr' }"
            >
              <input v-model="retryMethod" type="radio" value="vietqr" name="retryPayMethod" />
              <div class="ol-retry-opt-icon is-vietqr">
                <i class="bi bi-qr-code-scan"></i>
              </div>
              <div class="flex-grow-1">
                <div class="fw-bold">Chuyển khoản VietQR (MB Bank)</div>
                <div class="small text-muted-ps">Quét mã QR bằng ứng dụng ngân hàng bất kỳ</div>
              </div>
            </label>

            <label
              class="ol-retry-opt"
              :class="{ active: retryMethod === 'momo', 'is-momo-opt': retryMethod === 'momo' }"
            >
              <input v-model="retryMethod" type="radio" value="momo" name="retryPayMethod" />
              <div class="ol-retry-opt-icon is-momo">
                <i class="bi bi-phone"></i>
              </div>
              <div class="flex-grow-1">
                <div class="fw-bold">Ví điện tử MoMo</div>
                <div class="small text-muted-ps">Quét mã QR MoMo thanh toán nhanh trên điện thoại</div>
              </div>
            </label>
          </div>
        </div>

        <div v-else class="ol-retry-body">
          <div class="ol-retry-qr-wrap">
            <div class="ol-retry-qr-box" :class="{ 'is-momo': retryMethod === 'momo' }">
              <img
                v-if="retryMethod === 'vietqr' && retryQrData?.qrUrl"
                :src="retryQrData.qrUrl"
                alt="Mã QR VietQR"
                class="ol-retry-qr-img"
              />
              <img
                v-else-if="retryMethod === 'momo' && retryQrData?.momoQrDataUrl"
                :src="retryQrData.momoQrDataUrl"
                alt="Mã QR MoMo"
                class="ol-retry-qr-img"
              />
              <div v-else class="small text-muted-ps py-4">Không tạo được mã QR</div>
            </div>

            <div class="ol-retry-qr-info">
              <div class="ol-retry-info-row">
                <span>{{ retryMethod === 'momo' ? 'Kênh thanh toán' : 'Ngân hàng' }}</span>
                <strong>{{ retryMethod === 'momo' ? 'Ví MoMo' : 'MB Bank (Quân Đội)' }}</strong>
              </div>
              <div class="ol-retry-info-row">
                <span>Số tài khoản</span>
                <strong>0922010408</strong>
              </div>
              <div class="ol-retry-info-row">
                <span>Chủ tài khoản</span>
                <strong>POLYSHOES STORE</strong>
              </div>
              <div class="ol-retry-info-row">
                <span>Số tiền</span>
                <strong :style="{ color: retryMethod === 'momo' ? '#a50064' : '#dc2626' }">
                  {{ money(retryQrData?.amount ?? retryModalOrder.total) }}
                </strong>
              </div>
              <div class="ol-retry-info-row">
                <span>Nội dung CK</span>
                <strong class="ol-retry-memo text-break text-end">{{ retryQrData?.transferContent || retryQrData?.maHoaDon || retryModalOrder.code }}</strong>
              </div>
              <div class="ol-retry-note small text-muted-ps mt-2">
                <i class="bi bi-info-circle me-1"></i>
                Vui lòng giữ đúng nội dung chuyển khoản để hệ thống đối soát nhanh chóng.
              </div>
            </div>
          </div>
        </div>

        <div class="ol-retry-foot">
          <template v-if="retryStep === 'choose'">
            <button
              type="button"
              class="btn btn-light border ol-pill-btn px-3"
              :disabled="retrySubmitting"
              @click="closeRetryPaymentModal"
            >
              Hủy
            </button>
            <button
              type="button"
              class="btn btn-primary ol-pill-btn px-4 fw-bold"
              :class="{ 'ol-btn-momo': retryMethod === 'momo' }"
              :disabled="retrySubmitting"
              @click="proceedRetryPayment"
            >
              <span v-if="retrySubmitting" class="spinner-border spinner-border-sm me-1"></span>
              {{ retrySubmitting ? 'Đang xử lý...' : 'Tiếp tục thanh toán' }}
            </button>
          </template>
          <template v-else>
            <button
              type="button"
              class="btn btn-outline-secondary ol-pill-btn px-3"
              :disabled="retryConfirming"
              @click="retryStep = 'choose'"
            >
              <i class="bi bi-arrow-left me-1"></i>Đổi phương thức
            </button>
            <div class="d-flex gap-2 ms-auto">
              <button
                type="button"
                class="btn btn-light border ol-pill-btn px-3"
                :disabled="retryConfirming"
                @click="closeRetryPaymentModal"
              >
                Đóng
              </button>
              <button
                type="button"
                class="btn btn-primary ol-pill-btn px-4 fw-bold"
                :class="{ 'ol-btn-momo': retryMethod === 'momo' }"
                :disabled="retryConfirming"
                @click="confirmRetryQrPayment"
              >
                <span v-if="retryConfirming" class="spinner-border spinner-border-sm me-1"></span>
                <i v-else class="bi bi-check2-circle me-1"></i>
                {{ retryConfirming ? 'Đang xác nhận...' : 'Tôi đã thanh toán xong' }}
              </button>
            </div>
          </template>
        </div>
      </div>
    </div>

  </div>
</template>

<style scoped>
.ol-page {
  --ol-red: var(--bs-primary, #dc2626);
  --ol-red-soft: rgba(var(--bs-primary-rgb, 214, 40, 40), 0.08);
  --ol-card: #ffffff;
  --ol-border: #eef0f3;
  --ol-shadow: 0 4px 20px rgba(15, 23, 42, 0.06);
}
.min-w-0 {
  min-width: 0;
}

/* ---------- Section head ---------- */
.ol-head {
  margin-bottom: 1rem;
}
.ol-eyebrow {
  color: var(--ol-red);
  font-size: 0.8rem;
  font-weight: 700;
  text-transform: uppercase;
  letter-spacing: 0.02em;
}
.ol-h {
  font-weight: 700;
  margin: 0.15rem 0 0.3rem;
}

/* ---------- Hero ---------- */
.ol-hero {
  position: relative;
  overflow: hidden;
  border-radius: 28px;
  padding: 3.25rem 2.75rem;
  color: #fff;
  background: linear-gradient(115deg, #2a0508 0%, #12090a 55%, #0b0b0b 100%);
  box-shadow: 0 16px 40px rgba(18, 9, 10, 0.25);
}
.ol-hero-shape {
  position: absolute;
  top: -30%;
  right: -6%;
  width: 46%;
  height: 160%;
  display: grid;
  place-items: center;
  background: linear-gradient(140deg, #ef2b3a 0%, #8f0f1b 100%);
  transform: rotate(14deg);
  opacity: 0.95;
}
.ol-hero-shape i {
  font-size: 11rem;
  color: rgba(255, 255, 255, 0.16);
  transform: rotate(-14deg);
}
.ol-hero-dots {
  position: absolute;
  left: 0;
  bottom: 0;
  width: 220px;
  height: 140px;
  background-image: radial-gradient(
    rgba(255, 255, 255, 0.14) 1.5px,
    transparent 1.5px
  );
  background-size: 16px 16px;
  pointer-events: none;
}
.ol-hero-body {
  position: relative;
  z-index: 1;
  max-width: 640px;
}
.ol-hero-eyebrow {
  display: flex;
  align-items: center;
  gap: 0.75rem;
  margin-bottom: 0.75rem;
  font-size: 0.78rem;
  font-weight: 700;
  letter-spacing: 0.12em;
  text-transform: uppercase;
  color: rgba(255, 255, 255, 0.8);
}
.ol-hero-eyebrow::after {
  content: "";
  width: 36px;
  height: 2px;
  background: var(--ol-red);
}
.ol-hero-title {
  margin: 0 0 0.75rem;
  font-size: clamp(1.9rem, 4.2vw, 3rem);
  font-weight: 800;
  line-height: 1.08;
  letter-spacing: -0.02em;
  text-transform: uppercase;
}
.ol-hero-title span {
  color: #ff3b47;
}
.ol-hero-sub {
  margin-bottom: 1.5rem;
  max-width: 520px;
  font-size: 0.95rem;
  color: rgba(255, 255, 255, 0.72);
}
.ol-hero-sub strong {
  color: #fff;
}

.ol-search {
  display: flex;
  align-items: center;
  gap: 0.4rem;
  padding: 0.4rem 0.4rem 0.4rem 1.1rem;
  background: #fff;
  border-radius: 999px;
  box-shadow: 0 12px 34px rgba(0, 0, 0, 0.38);
}
.ol-search-ico {
  color: #9ca3af;
}
.ol-search-input {
  flex: 1;
  min-width: 0;
  border: 0;
  outline: 0;
  background: transparent;
  padding: 0.6rem 0.25rem;
  font-size: 0.95rem;
  color: #111;
}
.ol-search-clear {
  width: 28px;
  height: 28px;
  border: 0;
  border-radius: 50%;
  background: #f1f5f9;
  color: #64748b;
  font-size: 0.65rem;
  display: grid;
  place-items: center;
  cursor: pointer;
}
.ol-search-clear:hover {
  background: #e2e8f0;
}
.ol-search-btn {
  border: 0;
  border-radius: 999px;
  padding: 0.7rem 1.5rem;
  font-weight: 700;
  white-space: nowrap;
  color: #fff;
  background: linear-gradient(135deg, #ef2b3a, #c1121f);
  box-shadow: 0 6px 16px rgba(193, 18, 31, 0.4);
  transition:
    transform 0.15s,
    box-shadow 0.15s;
}
.ol-search-btn:hover:not(:disabled) {
  transform: translateY(-1px);
  box-shadow: 0 8px 20px rgba(193, 18, 31, 0.5);
}
.ol-search-btn:disabled {
  opacity: 0.75;
  cursor: wait;
}
.ol-error {
  margin-top: 0.75rem;
  font-size: 0.85rem;
  color: #ffb4b9;
}
.ol-recent {
  margin-top: 1.5rem;
  padding-top: 1.1rem;
  border-top: 1px solid rgba(255, 255, 255, 0.14);
}
.ol-recent-label {
  font-size: 0.82rem;
  font-weight: 600;
  color: rgba(255, 255, 255, 0.7);
}
.ol-chip {
  padding: 0.4rem 0.9rem;
  font-size: 0.8rem;
  color: #fff;
  background: rgba(255, 255, 255, 0.08);
  border: 1px solid rgba(255, 255, 255, 0.25);
  border-radius: 999px;
  transition:
    background-color 0.15s,
    border-color 0.15s;
  cursor: pointer;
}
.ol-chip:hover {
  background: var(--ol-red);
  border-color: var(--ol-red);
}

/* ---------- Stats ---------- */
.ol-stats {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 14px;
}
.ol-stat {
  display: flex;
  align-items: center;
  gap: 14px;
  background: var(--ol-card);
  border: 1px solid var(--ol-border);
  border-radius: 18px;
  padding: 16px 18px;
  box-shadow: var(--ol-shadow);
}
.ol-stat-ico {
  width: 46px;
  height: 46px;
  border-radius: 14px;
  display: grid;
  place-items: center;
  font-size: 1.3rem;
  color: var(--ol-red);
  background: var(--ol-red-soft);
}
.ol-stat.warn .ol-stat-ico {
  color: #b45309;
  background: #fffbeb;
}
.ol-stat.info .ol-stat-ico {
  color: #1d4ed8;
  background: #eff6ff;
}
.ol-stat.ok .ol-stat-ico {
  color: #15803d;
  background: #ecfdf3;
}
.ol-stat-num {
  font-size: 1.5rem;
  font-weight: 800;
  line-height: 1;
  color: #111827;
}
.ol-stat-lbl {
  font-size: 0.8rem;
  color: #6b7280;
  margin-top: 4px;
}

/* ---------- Tabs ---------- */
.ol-tabs {
  display: flex;
  gap: 8px;
  overflow-x: auto;
  padding-bottom: 4px;
}
.ol-tab {
  flex: 0 0 auto;
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 8px 16px;
  font-size: 0.87rem;
  font-weight: 600;
  color: #475569;
  background: #fff;
  border: 1.5px solid #e2e8f0;
  border-radius: 999px;
  cursor: pointer;
  transition: all 0.2s ease;
}
.ol-tab:hover {
  border-color: #fca5a5;
  color: var(--ol-red);
}
.ol-tab.active {
  color: #fff;
  background: var(--ol-red);
  border-color: var(--ol-red);
  box-shadow: 0 4px 12px rgba(214, 40, 40, 0.28);
}
.ol-tab-count {
  font-size: 0.72rem;
  font-weight: 700;
  padding: 1px 8px;
  border-radius: 999px;
  background: #f1f5f9;
  color: #64748b;
}
.ol-tab.active .ol-tab-count {
  background: rgba(255, 255, 255, 0.25);
  color: #fff;
}

/* ---------- Order card ---------- */
.ol-order {
  position: relative;
  background: var(--ol-card);
  border: 1px solid var(--ol-border);
  border-left: 5px solid #94a3b8;
  border-radius: 18px;
  padding: 1.3rem 1.4rem;
  box-shadow: var(--ol-shadow);
  transition:
    transform 0.2s ease,
    box-shadow 0.2s ease;
}
.ol-order:hover {
  transform: translateY(-2px);
  box-shadow: 0 10px 28px rgba(15, 23, 42, 0.1);
}
.ol-order.ok {
  border-left-color: #22c55e;
}
.ol-order.info {
  border-left-color: #3b82f6;
}
.ol-order.warn {
  border-left-color: #f59e0b;
}
.ol-order.danger {
  border-left-color: #ef4444;
}

.ol-order-top {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  align-items: center;
  gap: 0.75rem;
}
.ol-order-code {
  font-size: 1.1rem;
  font-weight: 800;
  color: #111827;
}

.ol-copy {
  width: 28px;
  height: 28px;
  border: 1px solid #e5e7eb;
  border-radius: 8px;
  background: #fff;
  color: #64748b;
  font-size: 0.8rem;
  display: grid;
  place-items: center;
  cursor: pointer;
  transition: all 0.15s;
}
.ol-copy:hover {
  color: var(--ol-red);
  border-color: var(--ol-red);
}
.ol-copy.light {
  background: rgba(255, 255, 255, 0.7);
  border-color: rgba(0, 0, 0, 0.08);
}

.ol-status {
  display: inline-flex;
  align-items: center;
  padding: 0.15rem 0.8rem 0.15rem 0.3rem;
  font-size: 0.8rem;
  font-weight: 700;
  color: #15803d;
  background: #ecfdf3;
  border-radius: 999px;
}
.ol-status.warn {
  color: #b45309;
  background: #fffbeb;
}
.ol-status.info {
  color: #1d4ed8;
  background: #eff6ff;
}
.ol-status.danger {
  color: #b91c1c;
  background: #fef2f2;
}
.ol-status .bi {
  font-size: 1.3rem;
  line-height: 1;
}
.ol-status.big {
  font-size: 0.92rem;
  padding: 0.3rem 1rem 0.3rem 0.4rem;
}

/* Mini progress */
.ol-mini {
  display: flex;
  gap: 6px;
  margin: 1rem 0 0.4rem;
}
.ol-mini-seg {
  flex: 1;
  height: 6px;
  border-radius: 6px;
  background: #e5e7eb;
  transition: background 0.3s;
}
.ol-mini.ok .ol-mini-seg.on {
  background: #22c55e;
}
.ol-mini.info .ol-mini-seg.on {
  background: #3b82f6;
}
.ol-mini.warn .ol-mini-seg.on {
  background: #f59e0b;
}
.ol-mini-cancel {
  margin: 1rem 0 0.4rem;
  padding: 8px 12px;
  font-size: 0.82rem;
  font-weight: 600;
  color: #b91c1c;
  background: #fef2f2;
  border-radius: 10px;
}

/* Items */
.ol-items {
  margin: 0.8rem 0;
}
.ol-item {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 10px 0;
  border-bottom: 1px dashed #eceff3;
}
.ol-item:last-of-type {
  border-bottom: 0;
}
.ol-item.in-box {
  border-bottom: 1px dashed #e5e7eb;
}
.ol-item-name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.ol-thumb {
  flex-shrink: 0;
  width: 56px;
  height: 56px;
  display: grid;
  place-items: center;
  font-size: 1.6rem;
  border-radius: 14px;
  background: linear-gradient(145deg, #fdf2f2, #fbe9ee);
  overflow: hidden;
}
.ol-thumb-img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}
.ol-tag {
  padding: 0.05rem 0.55rem;
  font-size: 0.75rem;
  font-weight: 600;
  background: #f3f4f6;
  border-radius: 6px;
}
.ol-more {
  display: block;
  width: 100%;
  margin-top: 6px;
  padding: 8px;
  font-size: 0.82rem;
  font-weight: 600;
  color: var(--ol-red);
  background: transparent;
  border: 1px dashed #fecaca;
  border-radius: 10px;
  cursor: pointer;
  transition: background 0.15s;
}
.ol-more:hover {
  background: var(--ol-red-soft);
}

.ol-order-foot {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  align-items: center;
  gap: 0.75rem;
  padding: 0.85rem 1rem;
  background: var(--ol-red-soft);
  border-radius: 14px;
}
.ol-foot-info {
  min-width: 0;
}
.ol-addr {
  max-width: 300px;
}
.ol-pill-btn {
  border-radius: 999px;
  font-weight: 600;
  padding-inline: 1rem;
}

/* ---------- Result ---------- */
.ol-back {
  margin-bottom: 1rem;
  padding: 0.45rem 1.1rem;
  font-size: 0.85rem;
  font-weight: 600;
  color: #374151;
  background: #fff;
  border: 1px solid #e5e7eb;
  border-radius: 999px;
  cursor: pointer;
  transition:
    border-color 0.15s,
    color 0.15s;
}
.ol-back:hover {
  color: var(--ol-red);
  border-color: var(--ol-red);
}

.ol-result {
  background: var(--ol-card);
  border: 1px solid var(--ol-border);
  border-radius: 24px;
  overflow: hidden;
  box-shadow: 0 10px 34px rgba(15, 23, 42, 0.08);
}
.ol-result-top {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  align-items: center;
  gap: 1rem;
  padding: 1.6rem 2rem;
  background: linear-gradient(120deg, #f8fafc, #eef2f7);
  border-bottom: 1px solid var(--ol-border);
}
.ol-result-top.ok {
  background: linear-gradient(120deg, #f0fdf4, #dcfce7);
}
.ol-result-top.info {
  background: linear-gradient(120deg, #eff6ff, #dbeafe);
}
.ol-result-top.warn {
  background: linear-gradient(120deg, #fffbeb, #fef3c7);
}
.ol-result-top.danger {
  background: linear-gradient(120deg, #fef2f2, #fee2e2);
}
.ol-result-label {
  font-size: 0.72rem;
  font-weight: 700;
  letter-spacing: 0.1em;
  text-transform: uppercase;
  color: #64748b;
}
.ol-result-date {
  margin-top: 4px;
  font-size: 0.85rem;
  color: #64748b;
}
.ol-result-body {
  padding: 2rem;
}

.ol-cancel-box {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-bottom: 1.75rem;
  padding: 1rem 1.25rem;
  color: #b91c1c;
  background: #fef2f2;
  border: 1px solid #fecaca;
  border-radius: 14px;
}
.ol-cancel-box.is-refund-waiting {
  background: #fffbeb;
  border-color: #fde68a;
  color: #92400e;
}
.ol-cancel-box.is-refunded {
  background: #f0fdf4;
  border-color: #bbf7d0;
  color: #166534;
}
.ol-cancel-box > .bi {
  font-size: 1.8rem;
}

/* Stepper */
.ol-steps {
  display: flex;
  margin-bottom: 2.25rem;
  padding: 1.5rem 0.5rem 1.25rem;
  background: #fafafa;
  border: 1px solid #f0f0f0;
  border-radius: 18px;
}
.ol-step {
  position: relative;
  flex: 1;
  text-align: center;
  padding: 0 0.25rem;
}
.ol-step:not(:last-child)::after {
  content: "";
  position: absolute;
  top: 22px;
  left: calc(50% + 24px);
  right: calc(-50% + 24px);
  height: 3px;
  border-radius: 3px;
  background: #e5e7eb;
}
.ol-step.done:not(:last-child)::after {
  background: var(--ol-red);
}
.ol-step-dot {
  position: relative;
  z-index: 1;
  width: 46px;
  height: 46px;
  margin: 0 auto 0.6rem;
  display: grid;
  place-items: center;
  font-size: 1.25rem;
  color: #9ca3af;
  background: #f3f4f6;
  border: 1px solid #e5e7eb;
  border-radius: 50%;
}
.ol-step.done .ol-step-dot {
  color: #fff;
  background: var(--ol-red);
  border-color: var(--ol-red);
}
.ol-step.current .ol-step-dot {
  color: var(--ol-red);
  background: #fff;
  border: 2px solid var(--ol-red);
  box-shadow: 0 0 0 5px var(--ol-red-soft);
  animation: pulse 1.8s ease-in-out infinite;
}
.ol-step.failed .ol-step-dot {
  color: #fff;
  background: #dc2626;
  border-color: #dc2626;
  box-shadow: 0 0 0 5px #fee2e2;
  animation: pulse-fail 1.8s ease-in-out infinite;
}
.ol-step.failed .ol-step-name {
  color: #dc2626;
  font-weight: 700;
}
.ol-step.failed:not(:last-child)::after {
  background: #dc2626;
}
@keyframes pulse {
  0%,
  100% {
    box-shadow: 0 0 0 4px var(--ol-red-soft);
  }
  50% {
    box-shadow: 0 0 0 9px rgba(214, 40, 40, 0.02);
  }
}
@keyframes pulse-fail {
  0%,
  100% {
    box-shadow: 0 0 0 4px #fee2e2;
  }
  50% {
    box-shadow: 0 0 0 8px rgba(220, 38, 38, 0.08);
  }
}
.ol-step-name {
  font-size: 0.85rem;
  font-weight: 700;
  color: #9ca3af;
}
.ol-step.done .ol-step-name,
.ol-step.current .ol-step-name {
  color: #111;
}
.ol-step-note {
  font-size: 0.73rem;
  color: #6b7280;
  min-height: 1.15rem;
  line-height: 1.3;
}

@media (max-width: 768px) {
  .ol-steps {
    overflow-x: auto;
    padding-bottom: 1.25rem;
    justify-content: flex-start;
  }
  .ol-step {
    min-width: 100px;
    flex: 0 0 100px;
  }
}

/* Boxes */
.ol-box {
  padding: 1.25rem 1.35rem;
  background: #fafafa;
  border: 1px solid #f0f0f0;
  border-radius: 16px;
}
.ol-box-title {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  margin-bottom: 0.9rem;
  font-weight: 700;
}
.ol-box-title .bi {
  color: var(--ol-red);
}
.ol-box-count {
  margin-left: auto;
  font-size: 0.75rem;
  font-weight: 700;
  padding: 2px 10px;
  color: var(--ol-red);
  background: var(--ol-red-soft);
  border-radius: 999px;
}
.ol-kv {
  display: flex;
  justify-content: space-between;
  gap: 1rem;
  padding: 0.6rem 0;
  font-size: 0.88rem;
  border-bottom: 1px dashed #e5e7eb;
}
.ol-kv:last-child {
  border-bottom: 0;
}
.ol-kv span {
  flex-shrink: 0;
  color: #6b7280;
}
.ol-kv strong {
  text-align: right;
  color: #111;
}

.ol-totals {
  margin-top: 0.75rem;
  padding-top: 0.5rem;
}
.ol-line {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 1rem;
  padding: 0.4rem 0;
}
.ol-sum {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-top: 0.6rem;
  padding-top: 0.85rem;
  border-top: 2px solid #e5e7eb;
}

.ol-help {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  align-items: center;
  gap: 1rem;
  margin-top: 1.75rem;
  padding: 1rem 1.25rem;
  background: var(--ol-red-soft);
  border-radius: 16px;
}
.ol-help-ico {
  width: 46px;
  height: 46px;
  display: grid;
  place-items: center;
  font-size: 1.3rem;
  color: #fff;
  background: var(--ol-red);
  border-radius: 14px;
}

/* ---------- States ---------- */
.ol-state {
  text-align: center;
  padding: 3.5rem 1.5rem;
  background: #fff;
  border: 1px dashed #cbd5e1;
  border-radius: 22px;
}
.ol-state-sm {
  padding: 2rem 1rem;
}
.ol-empty-ico {
  width: 72px;
  height: 72px;
  margin: 0 auto 1rem;
  display: grid;
  place-items: center;
  font-size: 1.9rem;
  color: var(--ol-red);
  background: var(--ol-red-soft);
  border-radius: 50%;
}

/* Skeleton */
.ol-skel {
  padding: 1.4rem;
  background: #fff;
  border: 1px solid var(--ol-border);
  border-radius: 18px;
  box-shadow: var(--ol-shadow);
}
.sk {
  border-radius: 8px;
  background: linear-gradient(90deg, #f1f5f9 25%, #e2e8f0 37%, #f1f5f9 63%);
  background-size: 400% 100%;
  animation: shimmer 1.4s ease infinite;
}
.sk-h {
  height: 22px;
  width: 40%;
  margin-bottom: 18px;
}
.sk-row {
  height: 14px;
  margin-bottom: 12px;
}
.w-75 {
  width: 75%;
}
.w-50 {
  width: 50%;
}
@keyframes shimmer {
  0% {
    background-position: 100% 50%;
  }
  100% {
    background-position: 0 50%;
  }
}



/* ---------- Responsive ---------- */
@media (max-width: 991.98px) {
  .ol-hero {
    padding: 2.25rem 1.5rem;
  }
  .ol-hero-shape {
    width: 70%;
    right: -30%;
    opacity: 0.5;
  }
  .ol-stats {
    grid-template-columns: repeat(2, 1fr);
  }
}
@media (max-width: 575.98px) {
  .ol-search {
    flex-wrap: wrap;
    border-radius: 18px;
    padding: 0.6rem;
  }
  .ol-search-input {
    flex-basis: 70%;
  }
  .ol-search-btn {
    width: 100%;
  }
  .ol-result-top,
  .ol-result-body {
    padding: 1.25rem;
  }
  .ol-order {
    padding: 1.1rem;
  }
  .ol-step:not(:last-child)::after {
    left: calc(50% + 26px);
    right: calc(-50% + 26px);
  }
  .ol-step-name {
    font-size: 0.72rem;
  }
  .ol-step-note {
    display: none;
  }
  .ol-stat {
    padding: 12px;
    gap: 10px;
  }
  .ol-stat-num {
    font-size: 1.25rem;
  }
}

/* ---------- Modal Thanh toán lại ---------- */
.ol-retry-backdrop {
  position: fixed;
  inset: 0;
  background: rgba(15, 23, 42, 0.55);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 16px;
  z-index: 1050;
}
.ol-retry-modal {
  width: 100%;
  max-width: 580px;
  background: #fff;
  border-radius: 18px;
  border-top: 4px solid #dc2626;
  box-shadow: 0 24px 60px rgba(15, 23, 42, 0.25);
  overflow: hidden;
}
.ol-retry-modal.is-momo {
  border-top-color: #a50064;
}
.ol-retry-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  padding: 18px 20px 14px;
  border-bottom: 1px solid #f1f5f9;
}
.ol-retry-title {
  font-size: 1.05rem;
  font-weight: 700;
  color: #0f172a;
}
.ol-retry-close {
  border: none;
  background: #f8fafc;
  color: #475569;
  width: 32px;
  height: 32px;
  border-radius: 50%;
  display: grid;
  place-items: center;
  cursor: pointer;
}
.ol-retry-close:hover {
  background: #e2e8f0;
}
.ol-retry-body {
  padding: 18px 20px;
}
.ol-retry-options {
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.ol-retry-opt {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 14px;
  border: 1.5px solid #e2e8f0;
  border-radius: 12px;
  cursor: pointer;
  transition: all 0.15s ease;
}
.ol-retry-opt input {
  accent-color: #dc2626;
  width: 17px;
  height: 17px;
}
.ol-retry-opt.active {
  border-color: #dc2626;
  background: #fef2f2;
}
.ol-retry-opt.is-momo-opt {
  border-color: #a50064;
  background: #fdf2f8;
}
.ol-retry-opt.is-momo-opt input {
  accent-color: #a50064;
}
.ol-retry-opt-icon {
  width: 38px;
  height: 38px;
  border-radius: 10px;
  display: grid;
  place-items: center;
  font-size: 1.1rem;
  flex-shrink: 0;
}
.ol-retry-opt-icon.is-vnpay {
  background: #fee2e2;
  color: #dc2626;
}
.ol-retry-opt-icon.is-vietqr {
  background: #eff6ff;
  color: #1d4ed8;
}
.ol-retry-opt-icon.is-momo {
  background: #fce7f3;
  color: #a50064;
}
.ol-retry-qr-wrap {
  display: grid;
  grid-template-columns: 220px 1fr;
  gap: 18px;
  align-items: center;
}
.ol-retry-qr-box {
  border: 1.5px solid #fecaca;
  background: #fff;
  border-radius: 14px;
  padding: 10px;
  text-align: center;
}
.ol-retry-qr-box.is-momo {
  border-color: #f9a8d4;
  background: #fdf2f8;
}
.ol-retry-qr-img {
  width: 100%;
  max-width: 200px;
  height: auto;
  border-radius: 8px;
}
.ol-retry-qr-info {
  display: flex;
  flex-direction: column;
  gap: 8px;
  font-size: 0.9rem;
}
.ol-retry-info-row {
  display: flex;
  justify-content: space-between;
  gap: 10px;
  padding-bottom: 6px;
  border-bottom: 1px dashed #e2e8f0;
}
.ol-retry-info-row span {
  color: #64748b;
}
.ol-retry-memo {
  color: #dc2626;
  background: #fef2f2;
  padding: 1px 7px;
  border-radius: 6px;
}
.ol-retry-foot {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  flex-wrap: wrap;
  gap: 10px;
  padding: 14px 20px 18px;
  border-top: 1px solid #f1f5f9;
  background: #fafafa;
}
.ol-btn-momo {
  background-color: #a50064 !important;
  border-color: #a50064 !important;
}
@media (max-width: 575.98px) {
  .ol-retry-qr-wrap {
    grid-template-columns: 1fr;
  }
}
</style>
