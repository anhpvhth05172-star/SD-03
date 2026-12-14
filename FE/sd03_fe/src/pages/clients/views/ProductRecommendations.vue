<script setup>
import { ref, computed, watch, onMounted } from "vue";
import {
  getAllBienTheClient,
  getSanPhamBanChay,
  getSanPhamClient,
} from "@/api/product";
import ProductCard from "./ProductCard.vue";
import {
  DEFAULT_QUIZ_ANSWERS,
  QUIZ_STEPS,
  extractAvailableOptions,
  finalPriceOf,
  hasDiscountOf,
  scoreProductsByQuiz,
  summarizeAnswers,
} from "@/utils/quizMatcher";

const QUIZ_STORAGE_KEY = "polyshoes_quiz_state_v1";

const products = ref([]);
const variants = ref([]);
const loading = ref(true);
const loadError = ref("");

const currentStep = ref(0);
const showResults = ref(false);
const resultSort = ref("match"); // match | discount | price_asc | price_desc
const answers = ref({ ...DEFAULT_QUIZ_ANSWERS, brands: [] });

function restoreQuizState() {
  try {
    const raw = sessionStorage.getItem(QUIZ_STORAGE_KEY);
    if (!raw) return;
    const parsed = JSON.parse(raw);
    if (parsed && typeof parsed === "object") {
      const savedAnswers = parsed.answers || {};
      answers.value = {
        ...DEFAULT_QUIZ_ANSWERS,
        ...savedAnswers,
        brands: Array.isArray(savedAnswers.brands) ? savedAnswers.brands : [],
      };
      if (
        Number.isInteger(parsed.currentStep) &&
        parsed.currentStep >= 0 &&
        parsed.currentStep < QUIZ_STEPS.length
      ) {
        currentStep.value = parsed.currentStep;
      }
      showResults.value = Boolean(parsed.showResults);
    }
  } catch {
    // Bỏ qua lỗi đọc sessionStorage
  }
}

function saveQuizState() {
  try {
    sessionStorage.setItem(
      QUIZ_STORAGE_KEY,
      JSON.stringify({
        currentStep: currentStep.value,
        showResults: showResults.value,
        answers: answers.value,
      }),
    );
  } catch {
    // Bỏ qua lỗi ghi sessionStorage
  }
}

restoreQuizState();

watch([currentStep, showResults, answers], saveQuizState, { deep: true });

async function loadCatalog() {
  loading.value = true;
  loadError.value = "";
  try {
    const [prodRes, varRes, topRes] = await Promise.all([
      getSanPhamClient({ page: 0, size: 200, trangThai: true }),
      getAllBienTheClient({ page: 0, size: 500, trangThai: true }).catch(() => ({
        content: [],
      })),
      getSanPhamBanChay(20).catch(() => []),
    ]);

    const rawProducts = prodRes?.content ?? prodRes ?? [];
    const bestList = Array.isArray(topRes) ? topRes : [];
    const soldMap = new Map();
    for (const item of bestList) {
      if (item?.id != null && item.tongDaBan != null) {
        soldMap.set(Number(item.id), Number(item.tongDaBan));
      }
    }

    const mergedMap = new Map();
    for (const p of Array.isArray(rawProducts) ? rawProducts : []) {
      if (!p || p.id == null) continue;
      mergedMap.set(Number(p.id), {
        ...p,
        tongDaBan: p.tongDaBan ?? soldMap.get(Number(p.id)) ?? 0,
      });
    }
    for (const b of bestList) {
      if (b?.id != null && !mergedMap.has(Number(b.id))) {
        mergedMap.set(Number(b.id), b);
      }
    }

    products.value = [...mergedMap.values()];
    const rawVariants = varRes?.content ?? varRes ?? [];
    variants.value = Array.isArray(rawVariants) ? rawVariants : [];
  } catch (err) {
    loadError.value =
      err?.message || "Không thể tải danh sách sản phẩm để gợi ý.";
  } finally {
    loading.value = false;
  }
}

onMounted(loadCatalog);

const activeStepConfig = computed(() => QUIZ_STEPS[currentStep.value]);
const isLastStep = computed(() => currentStep.value === QUIZ_STEPS.length - 1);
const progressPercent = computed(() =>
  Math.round(((currentStep.value + 1) / QUIZ_STEPS.length) * 100),
);

const canGoNext = computed(() => {
  const step = activeStepConfig.value;
  if (!step.required) return true;
  return Boolean(answers.value[step.key]);
});

const availableOptions = computed(() =>
  extractAvailableOptions(products.value, variants.value),
);

function selectSingleOption(key, value) {
  answers.value[key] = value;
}

function toggleBrand(brand) {
  const idx = answers.value.brands.indexOf(brand);
  if (idx >= 0) {
    answers.value.brands.splice(idx, 1);
  } else {
    answers.value.brands.push(brand);
  }
}

function clearBrands() {
  answers.value.brands = [];
}

function toggleSize(size) {
  answers.value.size = answers.value.size === size ? "" : size;
}

function goPrev() {
  if (currentStep.value > 0) currentStep.value -= 1;
}

function goNext() {
  if (!canGoNext.value) return;
  if (isLastStep.value) {
    resultSort.value = "match";
    showResults.value = true;
    return;
  }
  currentStep.value += 1;
}

function jumpToStep(idx) {
  if (idx <= currentStep.value || !QUIZ_STEPS[idx].required || answers.value[QUIZ_STEPS[idx].key]) {
    currentStep.value = idx;
  }
}

function submitPreferences(skipOptional = false) {
  if (skipOptional) {
    answers.value.brands = [];
    answers.value.size = "";
  }
  resultSort.value = "match";
  showResults.value = true;
}

function editAnswers() {
  showResults.value = false;
  currentStep.value = 0;
}

function restartQuiz() {
  answers.value = { ...DEFAULT_QUIZ_ANSWERS, brands: [] };
  currentStep.value = 0;
  showResults.value = false;
  resultSort.value = "match";
  try {
    sessionStorage.removeItem(QUIZ_STORAGE_KEY);
  } catch {
    // Bỏ qua lỗi xóa sessionStorage
  }
}

const quizResult = computed(() =>
  scoreProductsByQuiz(products.value, variants.value, answers.value),
);

const summaryTags = computed(() => summarizeAnswers(answers.value));

const sortedMoreMatches = computed(() => {
  let list = [...quizResult.value.moreMatches];
  if (resultSort.value === "discount") {
    list = list.filter(hasDiscountOf);
  } else if (resultSort.value === "price_asc") {
    list.sort((a, b) => finalPriceOf(a) - finalPriceOf(b));
  } else if (resultSort.value === "price_desc") {
    list.sort((a, b) => finalPriceOf(b) - finalPriceOf(a));
  }
  return list;
});
</script>

<template>
  <div class="quiz-page py-2 py-md-3">
    <!-- Hero Banner -->
    <section class="quiz-hero rounded-4 p-4 p-md-5 mb-4 text-white position-relative overflow-hidden">
      <div class="quiz-hero-glow"></div>
      <div class="row align-items-center g-3 position-relative">
        <div class="col-lg-8">
          <div class="small fw-bold text-uppercase tracking-wider text-warning mb-2">
            <i class="bi bi-stars me-1"></i> QUIZ GỢI Ý CHỌN GIÀY
          </div>
          <h1 class="fw-black text-white mb-2 quiz-hero-title">
            Tìm đôi giày đúng gu trong 30 giây
          </h1>
          <p class="text-white-50 mb-0 quiz-hero-sub">
            Trả lời nhanh 6 bước về mục đích sử dụng, phom dáng, chất liệu và ngân sách.
            Hệ thống sẽ lọc kho hàng thực tế để chọn ra những mẫu khớp nhất với bạn.
          </p>
        </div>
        <div class="col-lg-4 text-lg-end">
          <RouterLink
            to="/cua-hang"
            class="btn btn-outline-light btn-sm rounded-pill px-3 py-2 fw-semibold"
          >
            Xem toàn bộ cửa hàng <i class="bi bi-arrow-right ms-1"></i>
          </RouterLink>
        </div>
      </div>
    </section>

    <!-- GIAI ĐOẠN 1: QUIZ TỪNG BƯỚC -->
    <section v-if="!showResults" class="quiz-wizard mx-auto">
      <!-- Progress Header -->
      <div class="bg-white border rounded-4 p-3 p-md-4 mb-4 shadow-sm">
        <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-2">
          <span class="badge bg-danger-subtle text-danger rounded-pill px-3 py-2 fw-bold">
            Câu {{ currentStep + 1 }} / {{ QUIZ_STEPS.length }}
          </span>
          <span class="small fw-bold text-muted">
            Hoàn thành {{ progressPercent }}%
          </span>
        </div>
        <div class="progress quiz-progress mb-3">
          <div
            class="progress-bar bg-danger"
            role="progressbar"
            :style="{ width: `${progressPercent}%` }"
            :aria-valuenow="progressPercent"
            aria-valuemin="0"
            aria-valuemax="100"
          ></div>
        </div>
        <div class="d-flex flex-wrap gap-2">
          <button
            v-for="(step, idx) in QUIZ_STEPS"
            :key="step.key"
            type="button"
            class="btn btn-sm rounded-pill quiz-step-dot"
            :class="{
              'btn-danger fw-bold': idx === currentStep,
              'btn-outline-danger': idx !== currentStep && (idx < currentStep || (step.required && answers[step.key])),
              'btn-outline-secondary': idx !== currentStep && idx > currentStep && !(step.required && answers[step.key]),
            }"
            :disabled="idx > currentStep && step.required && !answers[step.key]"
            @click="jumpToStep(idx)"
          >
            Bước {{ idx + 1 }}
          </button>
        </div>
      </div>

      <!-- Active Question Card -->
      <div class="bg-white border rounded-4 p-4 p-md-5 shadow-sm">
        <div class="mb-4">
          <h2 class="fw-black text-dark h3 mb-2">{{ activeStepConfig.title }}</h2>
          <p class="text-muted mb-0">{{ activeStepConfig.subtitle }}</p>
        </div>

        <!-- Steps 1 - 5: Single Choice Grid -->
        <div v-if="activeStepConfig.options" class="row g-3">
          <div
            v-for="opt in activeStepConfig.options"
            :key="opt.value"
            class="col-12 col-md-6"
          >
            <button
              type="button"
              class="quiz-option-card w-100 h-100 text-start p-3 p-md-4 rounded-4"
              :class="{ 'is-selected': answers[activeStepConfig.key] === opt.value }"
              @click="selectSingleOption(activeStepConfig.key, opt.value)"
            >
              <div class="d-flex align-items-start gap-3">
                <div class="quiz-option-icon">
                  <i class="bi" :class="opt.icon"></i>
                </div>
                <div class="flex-grow-1">
                  <div class="d-flex justify-content-between align-items-center gap-2 mb-1">
                    <span class="fw-bold text-dark fs-6">{{ opt.label }}</span>
                    <i
                      class="bi fs-5"
                      :class="
                        answers[activeStepConfig.key] === opt.value
                          ? 'bi-check-circle-fill text-danger'
                          : 'bi-circle text-muted opacity-50'
                      "
                    ></i>
                  </div>
                  <div class="small text-muted">{{ opt.desc }}</div>
                </div>
              </div>
            </button>
          </div>
        </div>

        <!-- Step 6: Optional Brands & Size -->
        <div v-else class="d-flex flex-column gap-4">
          <div>
            <div class="d-flex justify-content-between align-items-center mb-2">
              <label class="fw-bold text-dark">
                <i class="bi bi-award text-danger me-1"></i> Thương hiệu yêu thích (chọn nhiều hoặc bỏ trống)
              </label>
              <button
                v-if="answers.brands.length"
                type="button"
                class="btn btn-link btn-sm text-danger text-decoration-none p-0"
                @click="clearBrands"
              >
                Bỏ chọn hãng
              </button>
            </div>
            <div v-if="availableOptions.brands.length" class="d-flex flex-wrap gap-2">
              <button
                type="button"
                class="btn btn-sm rounded-pill px-3 py-2"
                :class="answers.brands.length === 0 ? 'btn-dark fw-bold' : 'btn-outline-secondary'"
                @click="clearBrands"
              >
                Tất cả thương hiệu
              </button>
              <button
                v-for="b in availableOptions.brands"
                :key="b"
                type="button"
                class="btn btn-sm rounded-pill px-3 py-2"
                :class="answers.brands.includes(b) ? 'btn-danger fw-bold' : 'btn-outline-secondary'"
                @click="toggleBrand(b)"
              >
                {{ b }}
              </button>
            </div>
            <div v-else class="small text-muted">
              {{ loading ? "Đang tải danh sách thương hiệu từ kho..." : "Không giới hạn thương hiệu." }}
            </div>
          </div>

          <div class="pt-3 border-top">
            <div class="d-flex justify-content-between align-items-center mb-2">
              <label class="fw-bold text-dark">
                <i class="bi bi-rulers text-danger me-1"></i> Size giày bạn thường mang (chỉ hiện size còn hàng)
              </label>
              <button
                v-if="answers.size"
                type="button"
                class="btn btn-link btn-sm text-danger text-decoration-none p-0"
                @click="answers.size = ''"
              >
                Bỏ chọn size
              </button>
            </div>
            <div v-if="availableOptions.sizes.length" class="d-flex flex-wrap gap-2">
              <button
                type="button"
                class="btn btn-sm rounded-pill px-3 py-2"
                :class="!answers.size ? 'btn-dark fw-bold' : 'btn-outline-secondary'"
                @click="answers.size = ''"
              >
                Mọi size
              </button>
              <button
                v-for="sz in availableOptions.sizes"
                :key="sz"
                type="button"
                class="btn btn-sm rounded-pill px-3 py-2"
                :class="answers.size === sz ? 'btn-danger fw-bold' : 'btn-outline-secondary'"
                @click="toggleSize(sz)"
              >
                Size {{ sz }}
              </button>
            </div>
            <div v-else class="small text-muted">
              {{ loading ? "Đang kiểm tra tồn kho theo size..." : "Không giới hạn size." }}
            </div>
          </div>
        </div>

        <!-- Wizard Navigation Buttons -->
        <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mt-4 pt-4 border-top">
          <button
            type="button"
            class="btn btn-outline-secondary rounded-pill px-4 fw-semibold"
            :disabled="currentStep === 0"
            @click="goPrev"
          >
            <i class="bi bi-arrow-left me-1"></i> Quay lại
          </button>

          <div class="d-flex flex-wrap gap-2 ms-auto">
            <button
              v-if="isLastStep"
              type="button"
              class="btn btn-outline-dark rounded-pill px-4 fw-semibold"
              @click="submitPreferences(true)"
            >
              Bỏ qua bước này
            </button>
            <button
              type="button"
              class="btn btn-danger rounded-pill px-4 fw-bold"
              :disabled="!canGoNext"
              @click="isLastStep ? submitPreferences(false) : goNext()"
            >
              {{ isLastStep ? "Xem gợi ý phù hợp" : "Tiếp tục" }}
              <i class="bi bi-arrow-right ms-1"></i>
            </button>
          </div>
        </div>
      </div>
    </section>

    <!-- GIAI ĐOẠN 2: KẾT QUẢ GỢI Ý THEO QUIZ -->
    <section v-else>
      <!-- Summary Bar -->
      <div class="bg-white border rounded-4 p-3 p-md-4 mb-4 shadow-sm">
        <div class="d-flex flex-wrap justify-content-between align-items-center gap-3">
          <div>
            <div class="small fw-bold text-danger text-uppercase mb-1">
              <i class="bi bi-clipboard2-check me-1"></i> Hồ sơ nhu cầu của bạn
            </div>
            <div class="d-flex flex-wrap gap-2 mt-2">
              <span
                v-for="tag in summaryTags"
                :key="tag.key"
                class="badge bg-light text-dark border rounded-pill px-3 py-2 fw-semibold"
              >
                {{ tag.label }}
              </span>
            </div>
          </div>
          <div class="d-flex flex-wrap gap-2">
            <button
              type="button"
              class="btn btn-outline-secondary btn-sm rounded-pill px-3 fw-semibold"
              @click="editAnswers"
            >
              <i class="bi bi-pencil-square me-1"></i> Chỉnh sửa câu trả lời
            </button>
            <button
              type="button"
              class="btn btn-outline-danger btn-sm rounded-pill px-3 fw-semibold"
              @click="restartQuiz"
            >
              <i class="bi bi-arrow-counterclockwise me-1"></i> Làm lại quiz
            </button>
          </div>
        </div>
      </div>

      <!-- Loading / Error -->
      <div v-if="loading" class="text-center py-5 bg-white rounded-4 border text-muted">
        <div class="spinner-border text-danger mb-2" role="status"></div>
        <div>Đang đối chiếu dữ liệu sản phẩm và tồn kho...</div>
      </div>

      <div v-else-if="loadError && !products.length" class="text-center py-5 bg-white rounded-4 border">
        <p class="text-danger fw-semibold mb-3">{{ loadError }}</p>
        <button type="button" class="btn btn-danger btn-sm rounded-pill px-4" @click="loadCatalog">
          Thử tải lại
        </button>
      </div>

      <template v-else>
        <div
          v-if="quizResult.isFallback"
          class="alert alert-warning rounded-4 border-warning-subtle d-flex align-items-center gap-2 mb-4"
        >
          <i class="bi bi-info-circle-fill fs-5"></i>
          <div>
            Chưa có mẫu nào đạt mức khớp tuyệt đối theo toàn bộ tiêu chí bạn chọn.
            Dưới đây là những gợi ý gần nhất đang có trong cửa hàng — bạn có thể bấm
            <strong>Chỉnh sửa câu trả lời</strong> để nới rộng ngân sách hoặc kiểu dáng.
          </div>
        </div>

        <!-- Top 3 Matches -->
        <div v-if="quizResult.topMatches.length" class="mb-5">
          <div class="d-flex flex-wrap justify-content-between align-items-end gap-2 mb-3">
            <div>
              <span class="badge bg-danger rounded-pill px-3 py-2 mb-2">
                <i class="bi bi-trophy-fill me-1"></i> TOP 3 GỢI Ý PHÙ HỢP NHẤT
              </span>
              <h3 class="fw-black text-dark mb-0">
                Lựa chọn hàng đầu dành cho bạn
              </h3>
            </div>
            <span class="small text-muted">
              Chấm điểm từ {{ products.length }} sản phẩm đang kinh doanh
            </span>
          </div>

          <div class="row g-3 g-md-4">
            <div
              v-for="(sp, idx) in quizResult.topMatches"
              :key="sp.id"
              class="col-12 col-md-4"
            >
              <div class="quiz-match-shell h-100 d-flex flex-column rounded-4 bg-white border p-2 shadow-sm">
                <div class="d-flex justify-content-between align-items-center px-2 py-2">
                  <span class="badge bg-dark text-warning rounded-pill px-2 py-1 fw-bold">
                    #{{ idx + 1 }} {{ idx === 0 ? "Phù hợp nhất" : "Đề xuất cao" }}
                  </span>
                  <span class="badge bg-danger-subtle text-danger border border-danger-subtle rounded-pill px-2 py-1 fw-bold">
                    Khớp {{ sp.matchPercent }}%
                  </span>
                </div>

                <div class="flex-grow-1">
                  <ProductCard :product="sp" />
                </div>

                <div class="px-2 pt-2 pb-1 d-flex flex-wrap gap-1">
                  <span
                    v-for="reason in sp.matchReasons"
                    :key="reason"
                    class="badge bg-light text-secondary border rounded-pill fw-normal quiz-reason-pill"
                  >
                    <i class="bi bi-check2 text-success me-1"></i>{{ reason }}
                  </span>
                  <span
                    v-if="!sp.inStock"
                    class="badge bg-secondary-subtle text-secondary rounded-pill fw-normal quiz-reason-pill"
                  >
                    Tạm hết hàng
                  </span>
                </div>
              </div>
            </div>
          </div>
        </div>

        <!-- More Matches -->
        <div>
          <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
            <div>
              <h4 class="fw-black text-dark mb-0">Các mẫu phù hợp khác</h4>
              <div class="small text-muted">
                Sắp xếp hoặc lọc nhanh các lựa chọn thay thế phù hợp với hồ sơ quiz của bạn
              </div>
            </div>

            <div class="d-flex flex-wrap gap-2">
              <button
                v-for="s in [
                  { id: 'match', label: 'Phù hợp nhất' },
                  { id: 'discount', label: 'Đang giảm giá' },
                  { id: 'price_asc', label: 'Giá thấp → cao' },
                  { id: 'price_desc', label: 'Giá cao → thấp' },
                ]"
                :key="s.id"
                type="button"
                class="btn btn-sm rounded-pill px-3"
                :class="resultSort === s.id ? 'btn-danger fw-bold' : 'btn-outline-secondary'"
                @click="resultSort = s.id"
              >
                {{ s.label }}
              </button>
            </div>
          </div>

          <div v-if="sortedMoreMatches.length" class="row g-3 g-md-4">
            <div
              v-for="sp in sortedMoreMatches"
              :key="sp.id"
              class="col-6 col-md-4 col-lg-3"
            >
              <div class="quiz-match-shell h-100 d-flex flex-column rounded-4 bg-white border p-2">
                <div class="d-flex justify-content-between align-items-center px-2 py-1">
                  <span class="small fw-bold text-danger">Khớp {{ sp.matchPercent }}%</span>
                  <span v-if="sp.availableSizes.length" class="small text-muted" style="font-size: 0.72rem;">
                    {{ sp.availableSizes.length }} size sẵn
                  </span>
                </div>
                <div class="flex-grow-1">
                  <ProductCard :product="sp" />
                </div>
                <div v-if="sp.matchReasons.length" class="px-2 pt-2 pb-1 d-flex flex-wrap gap-1">
                  <span
                    v-for="reason in sp.matchReasons.slice(0, 2)"
                    :key="reason"
                    class="badge bg-light text-secondary border rounded-pill fw-normal quiz-reason-pill"
                  >
                    {{ reason }}
                  </span>
                </div>
              </div>
            </div>
          </div>
          <div v-else class="text-center py-4 bg-white rounded-4 border text-muted">
            Không có thêm sản phẩm nào khớp bộ lọc sắp xếp hiện tại.
          </div>
        </div>
      </template>
    </section>
  </div>
</template>

<style scoped>
.quiz-hero {
  background: linear-gradient(115deg, #0f172a 0%, #1e293b 45%, #7f1d1d 100%);
  box-shadow: 0 12px 30px rgba(15, 23, 42, 0.14);
}

.quiz-hero-glow {
  position: absolute;
  right: -60px;
  top: -80px;
  width: 280px;
  height: 280px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(239, 68, 68, 0.35) 0%, transparent 70%);
  pointer-events: none;
}

.quiz-hero-title {
  font-size: clamp(1.5rem, 3vw, 2.2rem);
}

.quiz-hero-sub {
  max-width: 640px;
  line-height: 1.55;
}

.quiz-wizard {
  max-width: 920px;
}

.quiz-progress {
  height: 8px;
  border-radius: 999px;
  background: #f1f5f9;
}

.quiz-step-dot {
  font-size: 0.78rem;
  padding: 0.28rem 0.75rem;
}

.quiz-option-card {
  border: 2px solid #e2e8f0;
  background: #ffffff;
  transition: all 0.2s ease;
  cursor: pointer;
}

.quiz-option-card:hover {
  border-color: #fca5a5;
  transform: translateY(-2px);
  box-shadow: 0 8px 20px rgba(15, 23, 42, 0.06);
}

.quiz-option-card.is-selected {
  border-color: #dc2626;
  background: #fef2f2;
  box-shadow: 0 8px 20px rgba(220, 38, 38, 0.12);
}

.quiz-option-icon {
  width: 44px;
  height: 44px;
  flex-shrink: 0;
  border-radius: 12px;
  background: #fee2e2;
  color: #dc2626;
  display: grid;
  place-items: center;
  font-size: 1.25rem;
}

.quiz-option-card.is-selected .quiz-option-icon {
  background: #dc2626;
  color: #ffffff;
}

.quiz-match-shell {
  transition: transform 0.2s ease, box-shadow 0.2s ease;
}

.quiz-match-shell:hover {
  transform: translateY(-3px);
  box-shadow: 0 12px 26px rgba(15, 23, 42, 0.08) !important;
}

.quiz-reason-pill {
  font-size: 0.72rem;
}
</style>
