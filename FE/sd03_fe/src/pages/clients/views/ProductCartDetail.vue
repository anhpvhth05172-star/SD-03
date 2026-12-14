<script setup>
import { ref, computed, onMounted } from "vue";
import { useRoute } from "vue-router";
import { getOrder, money } from "../store";
import { updateMyOrderAddress } from "@/api/invoice";
import { getToken, getUser, isKhachHangDangNhap } from "@/utils/auth";
import { notifySuccess } from "@/utils/notify";

const ADDRESS_PATTERN = /^[\p{L}\p{N}\s.,\x2f()-]+$/u;
const STATUS_META = [
  { match: ["CHO_XAC_NHAN", "CHỜ XÁC NHẬN"], code: "CHO_XAC_NHAN", label: "Chờ xác nhận", badgeClass: "bg-warning-subtle text-warning-emphasis" },
  { match: ["CHO_THANH_TOAN", "CHỜ THANH TOÁN"], code: "CHO_THANH_TOAN", label: "Chờ thanh toán", badgeClass: "bg-warning-subtle text-warning-emphasis" },
  { match: ["DA_XAC_NHAN", "ĐÃ XÁC NHẬN"], code: "DA_XAC_NHAN", label: "Đã xác nhận", badgeClass: "bg-info-subtle text-info-emphasis" },
  { match: ["CHO_GIAO_HANG", "CHO_GIAO", "CHỜ GIAO HÀNG", "CHỜ GIAO"], code: "CHO_GIAO_HANG", label: "Chờ giao hàng", badgeClass: "bg-primary-subtle text-primary" },
  { match: ["DANG_GIAO_HANG", "DANG_GIAO", "ĐANG GIAO HÀNG", "ĐANG GIAO"], code: "DANG_GIAO", label: "Đang giao hàng", badgeClass: "bg-primary-subtle text-primary" },
  { match: ["HOAN_THANH", "DA_HOAN_THANH", "HOÀN THÀNH", "ĐÃ HOÀN THÀNH"], code: "HOAN_THANH", label: "Hoàn thành", badgeClass: "bg-success-subtle text-success" },
  { match: ["DA_HUY", "HUY", "ĐÃ HỦY", "HỦY"], code: "DA_HUY", label: "Đã hủy", badgeClass: "bg-danger-subtle text-danger" },
];

function normalizeOrderStatus(rawStatus) {
  const upper = String(rawStatus || "").trim().toUpperCase();
  const matched = STATUS_META.find((item) => item.match.includes(upper));
  if (matched) return matched;
  return {
    code: upper || "CHO_XAC_NHAN",
    label: String(rawStatus || "").trim() || "Chờ xác nhận",
    badgeClass: "bg-secondary-subtle text-secondary",
  };
}

const route = useRoute();
const order = ref(null);
const editingAddress = ref(false);
const addressDraft = ref("");
const addressSaving = ref(false);
const addressError = ref("");

const canEditAddress = computed(() => {
  if (!isKhachHangDangNhap() || !order.value?.dbId) return false;
  if (order.value.statusCode !== "CHO_XAC_NHAN") return false;
  if (order.value.isOwner) return true;
  const user = getUser();
  const myCustomerId = user?.idKhachHang ?? user?.id ?? null;
  return (
    myCustomerId != null &&
    order.value.customerId != null &&
    String(order.value.customerId) === String(myCustomerId)
  );
});

function startEditAddress() {
  if (!canEditAddress.value) return;
  const current = String(order.value?.info?.address || "").trim();
  addressDraft.value = current === "—" ? "" : current;
  addressError.value = "";
  editingAddress.value = true;
}

function cancelEditAddress() {
  editingAddress.value = false;
  addressError.value = "";
  addressDraft.value = "";
}

async function saveEditedAddress() {
  if (!canEditAddress.value || addressSaving.value) return;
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

  addressSaving.value = true;
  addressError.value = "";
  try {
    const updated = await updateMyOrderAddress(order.value.dbId, trimmed);
    if (order.value?.info) {
      order.value.info.address = String(updated?.diaChiNhanHang || trimmed).trim();
    }
    cancelEditAddress();
    notifySuccess("Đã cập nhật địa chỉ giao hàng");
  } catch (err) {
    addressError.value = err?.response?.data?.message || err?.message || "Không thể cập nhật địa chỉ giao hàng";
  } finally {
    addressSaving.value = false;
  }
}

onMounted(async () => {
  const idOrCode = route.params.id;
  try {
    const t = getToken();
    const headers = t ? { Authorization: `Bearer ${t}` } : {};
    let res = null;
    let loadedFromMyOrders = false;
    if (isKhachHangDangNhap() && /^\d+$/.test(String(idOrCode || ""))) {
      res = await fetch(`/api/hoa-don/cua-toi/${idOrCode}`, { headers });
      loadedFromMyOrders = Boolean(res && res.ok);
    }
    if (!res || !res.ok) {
      res = await fetch(`/api/v1/hoa-don/tra-cuu?maHoaDon=${encodeURIComponent(idOrCode)}`);
    }
    if (res && res.ok) {
      const rawData = await res.json();
      const data = Array.isArray(rawData) ? rawData[0] : rawData;
      if (data) {
        const lineItems = (data.chiTiet || []).map(c => ({
          id: c.id,
          name: c.tenSanPham,
          brand: "",
          size: c.tenKichCo,
          qty: c.soLuong,
          price: c.donGia,
          thanhTien: c.thanhTien,
          emoji: "👟"
        }));
        const computedSubtotal = lineItems.reduce(
          (s, c) => s + Number(c.thanhTien ?? (Number(c.price || 0) * Number(c.qty || 0))),
          0,
        );
        const statusMeta = normalizeOrderStatus(data.maTrangThai || data.trangThai);
        order.value = {
          dbId: data.id ?? null,
          isOwner: loadedFromMyOrders,
          customerId: data.idKhachHang ?? null,
          statusCode: statusMeta.code,
          statusLabel: statusMeta.label,
          statusBadgeClass: statusMeta.badgeClass,
          id: data.maHoaDon || data.id,
          date: data.ngayTao || "—",
          info: {
            name: data.tenKhachHang || "—",
            phone: data.soDienThoaiKhachHang || "—",
            address: data.diaChiNhanHang || "—",
            note: data.ghiChu || "",
            pay: data.tenPhuongThucThanhToan || (data.idPhuongThucThanhToan === 4 ? "vnpay" : "cod"),
          },
          items: lineItems,
          subtotal: computedSubtotal > 0 ? computedSubtotal : Math.max(0, Number(data.tongTien || 0) - Number(data.phiVanChuyen || 0)),
          ship: data.phiVanChuyen || 0,
          discount: data.tienGiam || 0,
          total: data.tienSauGiamGia != null ? Number(data.tienSauGiamGia) : Number(data.tongTien || 0),
        };
        return;
      }
    }
  } catch (err) {
    console.warn("Không tải được chi tiết đơn hàng:", err);
  }

  const local = getOrder(idOrCode);
  if (local) {
    const statusMeta = normalizeOrderStatus(local.status || "CHO_XAC_NHAN");
    order.value = {
      ...local,
      dbId: /^\d+$/.test(String(local.id || "")) ? Number(local.id) : null,
      statusCode: statusMeta.code,
      statusLabel: statusMeta.label,
      statusBadgeClass: statusMeta.badgeClass,
    };
  }
});
</script>

<template>
  <div v-if="order" class="ps-order-detail">
    <nav class="small mb-3 text-muted-ps">
      <RouterLink to="/trang-chu" class="text-muted-ps text-decoration-none">Trang chủ</RouterLink>
      /
      <span class="text-dark fw-semibold">Chi tiết đơn hàng #{{ order.id }}</span>
    </nav>

    <div class="row g-4">
      <div class="col-lg-8">
        <div class="ps-card p-4 mb-4">
          <div class="d-flex justify-content-between align-items-center border-bottom pb-3 mb-3">
            <div>
              <h4 class="mb-1">Đơn hàng #{{ order.id }}</h4>
              <div class="text-muted-ps small">Thời gian đặt: {{ order.date }}</div>
            </div>
            <span
              class="badge fs-6 px-3 py-2 rounded-pill"
              :class="order.statusBadgeClass || 'bg-secondary-subtle text-secondary'"
            >
              {{ order.statusLabel || "Chờ xác nhận" }}
            </span>
          </div>

          <h5 class="mb-3">Danh sách sản phẩm</h5>
          <div
            v-for="(i, idx) in order.items"
            :key="`${i.id ?? idx}-${i.size}-${i.price}`"
            class="d-flex align-items-center gap-3 py-3"
            :class="{ 'border-top': idx }"
          >
            <div
              class="ps-thumb flex-shrink-0"
              style="width: 70px; height: 70px; font-size: 2rem"
            >
              {{ i.emoji }}
            </div>
            <div class="flex-grow-1">
              <div class="fw-bold">{{ i.name }}</div>
              <div class="small text-muted-ps">
                {{ i.brand }} · Size: {{ i.size }} · SL: {{ i.qty }}
              </div>
            </div>
            <div class="text-end">
              <div class="price">{{ money(i.price * i.qty) }}</div>
              <div class="small text-muted-ps">{{ money(i.price) }} / đôi</div>
            </div>
          </div>
        </div>
      </div>

      <div class="col-lg-4">
        <div class="ps-card p-4 mb-4">
          <h5 class="mb-3">Thông tin nhận hàng</h5>
          <div class="mb-2">
            <span class="text-muted-ps small d-block">Người nhận</span>
            <strong>{{ order.info?.name }}</strong>
          </div>
          <div class="mb-2">
            <span class="text-muted-ps small d-block">Số điện thoại</span>
            <span>{{ order.info?.phone }}</span>
          </div>
          <div class="mb-2">
            <div class="d-flex justify-content-between align-items-center mb-1">
              <span class="text-muted-ps small d-block">Địa chỉ</span>
              <button
                v-if="canEditAddress && !editingAddress"
                type="button"
                class="btn btn-outline-primary btn-sm py-0 px-2"
                style="font-size: 0.78rem;"
                @click="startEditAddress"
              >
                <i class="bi bi-pencil-square me-1"></i>Sửa địa chỉ
              </button>
            </div>
            <span v-if="!editingAddress">{{ order.info?.address }}</span>
            <div v-else class="mt-1">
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
          </div>
          <div v-if="order.info?.note" class="mb-2">
            <span class="text-muted-ps small d-block">Ghi chú</span>
            <span>{{ order.info?.note }}</span>
          </div>
          <div class="mb-3">
            <span class="text-muted-ps small d-block">Hình thức thanh toán</span>
            <span>
              {{ order.info?.pay === 'bank' ? 'Chuyển khoản ngân hàng' : 'Thanh toán khi nhận hàng (COD)' }}
            </span>
          </div>

          <hr />

          <div class="d-flex justify-content-between mb-2">
            <span class="text-muted-ps">Tạm tính</span>
            <span>{{ money(order.subtotal ?? order.total) }}</span>
          </div>
          <div v-if="Number(order.discount) > 0" class="d-flex justify-content-between mb-2 text-success">
            <span>Giảm giá</span>
            <span>−{{ money(order.discount) }}</span>
          </div>
          <div class="d-flex justify-content-between mb-3">
            <span class="text-muted-ps">Phí giao hàng</span>
            <span v-if="Number(order.ship) > 0">+{{ money(order.ship) }}</span>
            <span v-else class="text-success">Miễn phí</span>
          </div>
          <div class="d-flex justify-content-between border-top pt-3 mb-4">
            <span class="fw-bold">Tổng thanh toán</span>
            <span class="price fs-5">{{ money(order.total) }}</span>
          </div>

          <div class="d-flex flex-column gap-2">
            <RouterLink to="/cua-hang" class="btn btn-primary w-100 py-2">
              Tiếp tục mua hàng
            </RouterLink>
            <RouterLink to="/trang-chu" class="btn btn-light-border w-100 py-2 text-center text-decoration-none">
              Về trang chủ
            </RouterLink>
          </div>
        </div>
      </div>
    </div>
  </div>

  <div v-else class="ps-card text-center p-5">
    <div class="fs-1">🔍</div>
    <h4 class="mt-2">Không tìm thấy đơn hàng</h4>
    <p class="text-muted-ps">
      Mã đơn hàng không tồn tại hoặc đã bị xóa khỏi phiên làm việc.
    </p>
    <RouterLink to="/cua-hang" class="btn btn-primary px-4 mt-2">
      Quay lại cửa hàng
    </RouterLink>
  </div>
</template>
