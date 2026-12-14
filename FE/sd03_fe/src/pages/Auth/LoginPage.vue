<script setup>
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { dangNhap, dangNhapNhanVien } from '@/api/auth'
import { lienKetSauDangNhap } from '@/api/chat'
import { luuPhien, getMaAnDanh } from '@/utils/auth'
import { datVaiTro, datNguoiDung } from '@/utils/session'
import { dongBoGioHangSauDangNhap } from '@/components/store'
import { batBuoc, toiDa, emailHopLe } from '@/utils/validate'

const router = useRouter()
const route = useRoute()

const cheDo = computed(() => route.meta.loginMode || 'nhan-vien')
const form = ref({ taiKhoan: '', matKhau: '', ghiNhoDangNhap: false })
const fieldErrors = ref({ taiKhoan: '', matKhau: '' })
const accountInputRef = ref(null)
const passwordInputRef = ref(null)
const error = ref('')
const loading = ref(false)
const hienMatKhau = ref(false)

const KY_TU_CAM_TAI_KHOAN = /[<>]|[\u0000-\u001F\u007F]/

const validateTaiKhoan = (val) => {
  const trimmed = String(val ?? '').trim()
  return (
    batBuoc(val, 'Tài khoản / Email') ||
    toiDa(val, 150, 'Tài khoản / Email') ||
    (KY_TU_CAM_TAI_KHOAN.test(trimmed) ? 'Tài khoản / Email chứa ký tự không hợp lệ' : '') ||
    (trimmed.includes('@') ? emailHopLe(val) : '')
  )
}

const validateMatKhau = (val) => {
  if (val === null || val === undefined || val === '') {
    return 'Mật khẩu không được để trống'
  }
  const raw = String(val)
  if (raw.trim() === '') {
    return 'Mật khẩu không được chỉ chứa khoảng trắng'
  }
  if (raw.length < 6) {
    return 'Mật khẩu phải có ít nhất 6 ký tự'
  }
  if (raw.length > 127) {
    return 'Mật khẩu không được vượt quá 127 ký tự'
  }
  return ''
}

const onAccountInput = () => {
  fieldErrors.value.taiKhoan = ''
  error.value = ''
}

const onPasswordInput = () => {
  fieldErrors.value.matKhau = ''
  error.value = ''
}

const submit = async () => {
  error.value = ''
  const errTk = validateTaiKhoan(form.value.taiKhoan)
  const errMk = validateMatKhau(form.value.matKhau)
  fieldErrors.value = { taiKhoan: errTk, matKhau: errMk }
  if (errTk || errMk) {
    if (errTk) accountInputRef.value?.focus()
    else passwordInputRef.value?.focus()
    return
  }
  loading.value = true
  try {
    const payload = {
      taiKhoan: form.value.taiKhoan.trim(),
      matKhau: form.value.matKhau,
      ghiNhoDangNhap: form.value.ghiNhoDangNhap,
    }
    const resp =
      cheDo.value === 'nhan-vien' ? await dangNhapNhanVien(payload) : await dangNhap(payload)
    luuPhien(resp)
    datVaiTro(resp.vaiTro)
    datNguoiDung(resp.tenTaiKhoan)
    const laTaiKhoanNhanVien = resp.loaiTaiKhoan === 'NHAN_VIEN' || resp.idNhanVien != null
    if (laTaiKhoanNhanVien) {
      // duc: admin -> thong-ke, nhan vien -> ban hang; hoang-anh: ton trong ?redirect=
      const macDinhNhanVien =
        String(resp.vaiTro || '').toUpperCase() === 'ADMIN' ? '/thong-ke' : '/ban-hang'
      router.push(duongDanSauDangNhap(macDinhNhanVien))
    } else {
      // Gắn cuộc trò chuyện ẩn danh (nếu có) vào tài khoản để không mất hội thoại cũ
      lienKetSauDangNhap(getMaAnDanh()).catch(() => {})
      // Đồng bộ giỏ hàng khách vừa chọn lúc chưa đăng nhập vào tài khoản
      await dongBoGioHangSauDangNhap().catch(() => {})
      router.push(duongDanSauDangNhap('/trang-chu'))
    }
  } catch (e) {
    error.value = e.message || 'Đăng nhập thất bại'
  } finally {
    loading.value = false
  }
}

const duongDanSauDangNhap = (macDinh) => {
  const redirect = route.query.redirect
  return typeof redirect === 'string' && redirect.startsWith('/') && !redirect.startsWith('//')
    ? redirect
    : macDinh
}
</script>

<template>
  <div class="auth-screen" :class="{ 'auth-screen-customer': cheDo === 'khach' }">
    <div class="auth-card" :class="{ 'auth-card-customer': cheDo === 'khach' }">
      <router-link v-if="cheDo === 'khach'" to="/trang-chu" class="auth-back-link">
        <i class="bi bi-arrow-left me-1"></i>Quay lại cửa hàng
      </router-link>
      <div class="auth-brand">
        <img src="/images/logo_polyshoes_final.png" alt="PolyShoes" />
      </div>
      <h1 class="auth-title">{{ cheDo === 'khach' ? 'ĐĂNG NHẬP KHÁCH HÀNG' : 'ĐĂNG NHẬP NHÂN VIÊN' }}</h1>

      <form class="auth-form" novalidate @submit.prevent="submit">
        <div class="field">
          <label for="login-account">Tài khoản / Email</label>
          <div class="input-wrap" :class="{ 'is-invalid': Boolean(fieldErrors.taiKhoan) }">
            <i class="bi bi-person" aria-hidden="true"></i>
            <input
              id="login-account"
              ref="accountInputRef"
              v-model="form.taiKhoan"
              type="text"
              placeholder="Nhập tài khoản hoặc email"
              autocomplete="username"
              :aria-invalid="Boolean(fieldErrors.taiKhoan)"
              :aria-describedby="fieldErrors.taiKhoan ? 'login-account-error' : undefined"
              @blur="fieldErrors.taiKhoan = validateTaiKhoan(form.taiKhoan)"
              @input="onAccountInput"
            />
          </div>
          <p v-if="fieldErrors.taiKhoan" id="login-account-error" class="field-error" role="alert">
            {{ fieldErrors.taiKhoan }}
          </p>
        </div>

        <div class="field">
          <label for="login-password">Mật khẩu</label>
          <div class="input-wrap" :class="{ 'is-invalid': Boolean(fieldErrors.matKhau) }">
            <i class="bi bi-lock" aria-hidden="true"></i>
            <input
              id="login-password"
              ref="passwordInputRef"
              v-model="form.matKhau"
              :type="hienMatKhau ? 'text' : 'password'"
              placeholder="Nhập mật khẩu"
              autocomplete="current-password"
              :aria-invalid="Boolean(fieldErrors.matKhau)"
              :aria-describedby="fieldErrors.matKhau ? 'login-password-error' : undefined"
              @blur="fieldErrors.matKhau = validateMatKhau(form.matKhau)"
              @input="onPasswordInput"
            />
            <button class="password-toggle" type="button" tabindex="-1" :aria-label="hienMatKhau ? 'Ẩn mật khẩu' : 'Hiện mật khẩu'"
              @click="hienMatKhau = !hienMatKhau">
              <i :class="hienMatKhau ? 'bi bi-eye-slash' : 'bi bi-eye'" aria-hidden="true"></i>
            </button>
          </div>
          <p v-if="fieldErrors.matKhau" id="login-password-error" class="field-error" role="alert">
            {{ fieldErrors.matKhau }}
          </p>
        </div>

        <div class="auth-options-row">
          <router-link :to="{ path: '/quen-mat-khau', query: { cheDo } }" class="auth-forgot">
            Quên mật khẩu?
          </router-link>
        </div>

        <p v-if="error" class="auth-error">{{ error }}</p>

        <button class="auth-btn" type="submit" :disabled="loading">
      {{ loading ? 'Đang đăng nhập...' : cheDo === 'khach' ? 'Đăng nhập khách hàng' : 'Đăng nhập nhân viên' }}
        </button>
      </form>

      <p class="auth-footer">© 2026 PolyShoes. Hệ thống quản lý bán hàng.</p>
      <p v-if="cheDo === 'khach'" class="auth-customer-links">
        Chưa có tài khoản? <router-link to="/dang-ky">Đăng ký</router-link>
      </p>
    </div>
  </div>
</template>

<style scoped>
.auth-screen {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  box-sizing: border-box;
  background: #f5f5f5;
  padding: 20px;
}
.auth-screen-customer {
  background: linear-gradient(135deg, #fff7f7, #f8fafc);
}
.auth-card-customer {
  border-color: #fecaca;
}
.auth-back-link {
  display: inline-block;
  margin-bottom: 14px;
  color: #b91c1c;
  font-size: 13px;
  text-decoration: none;
}
.auth-card {
  width: 100%;
  max-width: 440px;
  box-sizing: border-box;
  background: #ffffff;
  border: 1px solid #e5e5e5;
  border-radius: 16px;
  padding: 34px 40px 30px;
  box-shadow: 0 8px 28px rgba(0, 0, 0, 0.1);
}
.auth-brand {
  text-align: center;
  margin-bottom: 12px;
}
.auth-brand img {
  width: 140px;
  height: 72px;
  object-fit: contain;
}
.auth-title {
  text-align: center;
  margin: 0 0 24px;
  font-size: 21px;
  line-height: 1.4;
  font-weight: 800;
  letter-spacing: 0.5px;
  color: #141416;
}
.field {
  margin-bottom: 18px;
}
.field label {
  display: block;
  font-size: 14px;
  font-weight: 700;
  color: #333333;
  margin-bottom: 6px;
}
.field-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.field-heading label { margin-bottom: 6px; }
.input-wrap {
  display: flex;
  align-items: center;
  height: 46px;
  box-sizing: border-box;
  padding: 0 14px;
  border: 1px solid #d9d9d9;
  border-radius: 8px;
  background: #fff;
  color: #666666;
}
.input-wrap:focus-within {
  border-color: #dc2626;
  box-shadow: 0 0 0 3px rgba(220, 38, 38, 0.12);
}
.input-wrap.is-invalid {
  border-color: #dc2626;
  background: #fef2f2;
}
.input-wrap.is-invalid:focus-within {
  box-shadow: 0 0 0 3px rgba(220, 38, 38, 0.16);
}
.field-error {
  margin: 6px 0 0;
  font-size: 13px;
  font-weight: 500;
  color: #dc2626;
}
.input-wrap > i { font-size: 17px; }
.input-wrap input {
  width: 100%;
  min-width: 0;
  height: 100%;
  padding: 0 10px;
  border: 0;
  outline: 0;
  background: transparent;
  color: #0f172a;
  font: inherit;
  font-size: 15px;
  box-sizing: border-box;
}
.input-wrap input::placeholder { color: #888888; }
.password-toggle {
  display: grid;
  place-items: center;
  border: 0;
  padding: 4px;
  background: transparent;
  color: #666666;
  cursor: pointer;
}
.password-toggle i { font-size: 17px; }
.auth-options-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin: -4px 0 16px;
}
.remember-row {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  font-size: 13px;
  font-weight: 500;
  color: #475569;
  cursor: pointer;
  user-select: none;
}
.remember-row input[type='checkbox'] {
  width: 15px;
  height: 15px;
  accent-color: #dc2626;
  cursor: pointer;
}
.auth-forgot {
  margin: 0;
  font-size: 13px;
  font-weight: 600;
  color: #dc2626;
  text-decoration: none;
}
.auth-forgot:hover { text-decoration: underline; }
.auth-error {
  color: #dc2626;
  font-size: 14px;
  margin: 0 0 12px;
}
.auth-btn {
  width: 100%;
  min-height: 48px;
  margin-top: 2px;
  padding: 12px 16px;
  border: none;
  border-radius: 8px;
  background: #dc2626;
  color: #fff;
  font-weight: 700;
  font-size: 16px;
  cursor: pointer;
  box-shadow: 0 3px 8px rgba(220, 38, 38, 0.25);
}
.auth-btn:hover:not(:disabled) { background: #b91c1c; }
.auth-btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}
.auth-footer {
  text-align: center;
  font-size: 12px;
  color: #777777;
  line-height: 1.5;
  margin: 20px 0 0;
}
.auth-customer-links {
  text-align: center;
  font-size: 15px;
  color: #64748b;
  margin: 16px 0 0;
}
.auth-customer-links a { color: #dc2626; font-weight: 700; }
@media (max-width: 480px) { .auth-card { max-width: 100%; padding: 24px 20px 20px; } }
</style>
