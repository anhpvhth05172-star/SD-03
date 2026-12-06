<script setup>
import { ref, computed, onMounted } from "vue";
import { getSanPhamBanChay, getSanPhamClient } from "@/api/product";
import ProductCard from "./ProductCard.vue";

const bestSellers = ref([]);
const catalog = ref([]);
const loading = ref(true);
const activeMode = ref("all"); // all | best | discount | under1m | 1to2m | over2m
const selectedBrand = ref("");

const normalizeCard = (p) => ({
  ...p,
  img: p.img || p.hinhAnhDaiDien || "",
  giaSauGiam: p.giaSauGiam ?? p.giaSauGiamMin ?? p.giaBanMin ?? p.giaBan ?? 0,
  giaGoc: p.giaGoc ?? p.giaBanMax ?? p.giaBanMin ?? p.giaBan ?? 0,
});

const finalPriceOf = (p) =>
  Number(p.giaSauGiamMin ?? p.giaSauGiam ?? p.giaBanMin ?? p.giaBan ?? 0);

const hasDiscount = (p) =>
  (p.discount && p.discount !== "-") ||
  Number(p.giaBanMin || p.giaBan || 0) > finalPriceOf(p);

const topBestSellers = computed(() => bestSellers.value.slice(0, 4).map(normalizeCard));

const mergedAll = computed(() => {
  const map = new Map();
  bestSellers.value.forEach((p) => map.set(p.id, p));
  catalog.value.forEach((p) => {
    if (!map.has(p.id)) map.set(p.id, p);
  });
  return [...map.values()];
});

const brands = computed(() => [
  ...new Set(mergedAll.value.map((p) => p.tenThuongHieu).filter(Boolean)),
]);

const filteredProducts = computed(() => {
  let list = activeMode.value === "best" ? [...bestSellers.value] : [...mergedAll.value];

  if (selectedBrand.value) {
    list = list.filter((p) => p.tenThuongHieu === selectedBrand.value);
  }
  if (activeMode.value === "discount") {
    list = list.filter(hasDiscount);
  } else if (activeMode.value === "under1m") {
    list = list.filter((p) => finalPriceOf(p) < 1_000_000);
  } else if (activeMode.value === "1to2m") {
    list = list.filter((p) => {
      const price = finalPriceOf(p);
      return price >= 1_000_000 && price <= 2_000_000;
    });
  } else if (activeMode.value === "over2m") {
    list = list.filter((p) => finalPriceOf(p) > 2_000_000);
  }

  return list.map(normalizeCard);
});

onMounted(async () => {
  loading.value = true;
  try {
    const [topRes, catRes] = await Promise.all([
      getSanPhamBanChay(12).catch(() => []),
      getSanPhamClient({ page: 0, size: 24 }).catch(() => ({ content: [] })),
    ]);
    bestSellers.value = Array.isArray(topRes) ? topRes : [];
    catalog.value = catRes?.content ?? catRes ?? [];
  } finally {
    loading.value = false;
  }
});
</script>

<template>
  <div class="container py-4">
    <div class="d-flex flex-wrap justify-content-between align-items-end gap-3 mb-4">
      <div>
        <div class="small fw-bold text-danger">/ GỢI Ý DÀNH RIÊNG CHO BẠN</div>
        <h2 class="fw-black text-dark mb-1">Gợi ý sản phẩm nổi bật</h2>
        <p class="text-muted small mb-0">
          Tuyển chọn các mẫu giày bán chạy nhất và ưu đãi tốt nhất tại PolyShoes.
        </p>
      </div>
      <RouterLink to="/cua-hang" class="btn btn-outline-danger btn-sm rounded-pill px-3 fw-semibold">
        Xem toàn bộ cửa hàng <i class="bi bi-arrow-right"></i>
      </RouterLink>
    </div>

    <div v-if="loading" class="text-center py-5 text-muted">Đang tải gợi ý sản phẩm...</div>

    <template v-else>
      <section v-if="topBestSellers.length" class="mb-5">
        <div class="d-flex align-items-center gap-2 mb-3">
          <span class="badge bg-danger rounded-pill px-3 py-2">
            <i class="bi bi-fire me-1"></i> BÁN CHẠY NHẤT
          </span>
          <span class="small text-muted fw-semibold">Top {{ topBestSellers.length }} sản phẩm được đặt mua nhiều nhất</span>
        </div>
        <div class="row g-3 g-md-4">
          <div v-for="(sp, idx) in topBestSellers" :key="sp.id" class="col-6 col-md-3 position-relative">
            <span class="rank-chip">#{{ idx + 1 }}</span>
            <ProductCard :product="sp" />
          </div>
        </div>
      </section>

      <section>
        <div class="filter-bar mb-4 p-3 rounded-4 bg-white border">
          <div class="d-flex flex-wrap gap-2 mb-2">
            <button
              v-for="m in [
                { id: 'all', label: 'Tất cả gợi ý' },
                { id: 'best', label: 'Bán chạy nhất' },
                { id: 'discount', label: 'Đang giảm giá' },
                { id: 'under1m', label: 'Dưới 1 triệu' },
                { id: '1to2m', label: '1 - 2 triệu' },
                { id: 'over2m', label: 'Trên 2 triệu' },
              ]"
              :key="m.id"
              type="button"
              class="btn btn-sm rounded-pill px-3"
              :class="activeMode === m.id ? 'btn-danger fw-bold' : 'btn-outline-secondary'"
              @click="activeMode = m.id"
            >
              {{ m.label }}
            </button>
          </div>
          <div v-if="brands.length" class="d-flex flex-wrap align-items-center gap-2 pt-2 border-top">
            <span class="small text-muted fw-semibold me-1">Thương hiệu:</span>
            <button
              type="button"
              class="btn btn-xs rounded-pill px-2 py-1 small"
              :class="!selectedBrand ? 'btn-dark' : 'btn-outline-secondary'"
              @click="selectedBrand = ''"
            >
              Tất cả
            </button>
            <button
              v-for="b in brands"
              :key="b"
              type="button"
              class="btn btn-xs rounded-pill px-2 py-1 small"
              :class="selectedBrand === b ? 'btn-dark' : 'btn-outline-secondary'"
              @click="selectedBrand = selectedBrand === b ? '' : b"
            >
              {{ b }}
            </button>
          </div>
        </div>

        <div v-if="filteredProducts.length" class="row g-3 g-md-4">
          <div v-for="sp in filteredProducts" :key="sp.id" class="col-6 col-md-4 col-lg-3">
            <ProductCard :product="sp" />
          </div>
        </div>
        <div v-else class="text-center py-5 text-muted bg-white rounded-4 border">
          Không có sản phẩm phù hợp với tiêu chí lọc hiện tại.
        </div>
      </section>
    </template>
  </div>
</template>

<style scoped>
.rank-chip {
  position: absolute;
  top: 10px;
  right: 18px;
  z-index: 4;
  background: #0f172a;
  color: #fde047;
  font-size: 11px;
  font-weight: 800;
  padding: 2px 8px;
  border-radius: 999px;
}
.filter-bar {
  box-shadow: 0 2px 8px rgba(15, 23, 42, 0.04);
}
</style>
