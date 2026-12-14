<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { dangKy } from '@/api/auth'
import { batBuoc, chuanHoaKhoangTrang, toiDa, emailHopLe, soDienThoaiHopLe } from '@/utils/validate'

const router = useRouter()

const form = ref({
  tenTaiKhoan: '',
  email: '',
  soDienThoai: '',
  matKhau: '',
  xacNhanMatKhau: '',
})
const error = ref('')
const loading = ref(false)
const hienMatKhau = ref(false)
const hienXacNhan = ref(false)

const submit = async () => {
  error.value = ''
  const f = form.value
  const tenTaiKhoan = (f.tenTaiKhoan || '').trim()
  // Validate như trang thêm khách hàng (utils/validate)
  const loi = [
    batBuoc(tenTaiKhoan, 'Tên tài khoản'),
    toiDa(tenTaiKhoan, 100, 'Tên tài khoản'),
    tenTaiKhoan && (tenTaiKhoan.includes('@') || /[<>\u0000-\u001F\u007F]/.test(tenTaiKhoan))
      ? 'Tên tài khoản không được chứa @ hoặc ký tự đặc biệt'
      : '',
    batBuoc(f.email, 'Email'),
    toiDa(f.email, 150, 'Email'),
    emailHopLe(f.email),
    batBuoc(f.soDienThoai, 'Số điện thoại'),
    soDienThoaiHopLe(f.soDienThoai),
    batBuoc(f.matKhau, 'Mật khẩu'),
    f.matKhau && (f.matKhau.length < 6 || f.matKhau.length > 127)
      ? 'Mật khẩu phải có từ 6 đến 127 ký tự'
      : '',
    !f.xacNhanMatKhau || !f.xacNhanMatKhau.trim()
      ? 'Vui lòng nhập xác nhận mật khẩu'
      : '',
  ].find((l) => l)
  if (loi) {
    error.value = loi
    return
  }
  if (f.matKhau !== f.xacNhanMatKhau) {
    error.value = 'Mật khẩu xác nhận không khớp'
    return
  }
  loading.value = true
  try {
    await dangKy({
      tenTaiKhoan: chuanHoaKhoangTrang(f.tenTaiKhoan),
      email: f.email.trim(),
      soDienThoai: f.soDienThoai.trim(),
      matKhau: f.matKhau,
      xacNhanMatKhau: f.xacNhanMatKhau,
    })
    router.push('/khach-hang')
  } catch (e) {
    error.value = e.message || 'Đăng ký thất bại'
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="auth-screen">
    <div class="auth-card">
      <router-link to="/trang-chu" class="auth-back-link">
        <i class="bi bi-arrow-left me-1"></i>Quay lại cửa hàng
      </router-link>
      <div class="auth-brand">
        <img src="/images/logo_polyshoes_final.png" alt="PolyShoes" />
      </div>
      <h1 class="auth-title">Đăng ký</h1>
      <p class="auth-sub">Tạo tài khoản khách hàng để theo dõi đơn và phiếu giảm giá</p>

      <form novalidate class="auth-form" @submit.prevent="submit">
        <div class="field">
          <label>Tài khoản</label>
          <input v-model="form.tenTaiKhoan" type="text" maxlength="100" placeholder="Tên tài khoản" />
        </div>
        <div class="field">
          <label>Email</label>
          <input v-model="form.email" type="email" maxlength="150" placeholder="user@example.com" />
        </div>
        <div class="field">
          <label>Số điện thoại</label>
          <input v-model="form.soDienThoai" type="tel" maxlength="10" placeholder="09xxxxxxxx" />
        </div>
        <div class="field">
          <label>Mật khẩu</label>
          <div class="password-wrap">
            <input v-model="form.matKhau" :type="hienMatKhau ? 'text' : 'password'" placeholder="Tối thiểu 6 ký tự" />
            <button
              class="password-toggle"
              type="button"
              tabindex="-1"
              :aria-label="hienMatKhau ? 'Ẩn mật khẩu' : 'Hiện mật khẩu'"
              @click="hienMatKhau = !hienMatKhau"
            >
              <i :class="hienMatKhau ? 'bi bi-eye-slash' : 'bi bi-eye'" aria-hidden="true"></i>
            </button>
          </div>
        </div>
        <div class="field">
          <label>Xác nhận mật khẩu</label>
          <div class="password-wrap">
            <input v-model="form.xacNhanMatKhau" :type="hienXacNhan ? 'text' : 'password'" placeholder="Nhập lại mật khẩu" />
            <button
              class="password-toggle"
              type="button"
              tabindex="-1"
              :aria-label="hienXacNhan ? 'Ẩn mật khẩu xác nhận' : 'Hiện mật khẩu xác nhận'"
              @click="hienXacNhan = !hienXacNhan"
            >
              <i :class="hienXacNhan ? 'bi bi-eye-slash' : 'bi bi-eye'" aria-hidden="true"></i>
            </button>
          </div>
        </div>

        <p v-if="error" class="auth-error">{{ error }}</p>

        <button class="auth-btn" type="submit" :disabled="loading">
          {{ loading ? 'Đang đăng ký...' : 'Đăng ký' }}
        </button>
      </form>

      <p class="auth-switch">
        Đã có tài khoản?
        <router-link to="/khach-hang">Đăng nhập</router-link>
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
  background: linear-gradient(135deg, #1e293b 0%, #0f172a 100%);
  padding: 24px;
}
.auth-card {
  width: 100%;
  max-width: 420px;
  background: #fff;
  border-radius: 16px;
  padding: 32px;
  box-shadow: 0 20px 50px rgba(0, 0, 0, 0.35);
}
.auth-brand {
  text-align: center;
  margin-bottom: 12px;
}
.auth-back-link {
  display: inline-block;
  margin-bottom: 14px;
  color: #b91c1c;
  font-size: 13px;
  text-decoration: none;
}
.auth-brand img {
  height: 48px;
}
.auth-title {
  text-align: center;
  margin: 0 0 4px;
  font-size: 24px;
  color: #0f172a;
}
.auth-sub {
  text-align: center;
  color: #64748b;
  font-size: 14px;
  margin: 0 0 20px;
}
.field {
  margin-bottom: 14px;
}
.field label {
  display: block;
  font-size: 13px;
  font-weight: 600;
  color: #334155;
  margin-bottom: 6px;
}
.field input {
  width: 100%;
  padding: 11px 12px;
  border: 1px solid #cbd5e1;
  border-radius: 8px;
  font-size: 14px;
  box-sizing: border-box;
}
.password-wrap {
  position: relative;
  display: flex;
  align-items: center;
}
.password-wrap input {
  padding-right: 40px;
}
.password-toggle {
  position: absolute;
  right: 8px;
  display: grid;
  place-items: center;
  border: 0;
  padding: 4px;
  background: transparent;
  color: #64748b;
  cursor: pointer;
}
.password-toggle i {
  font-size: 17px;
}
.auth-error {
  color: #dc2626;
  font-size: 13px;
  margin: 0 0 12px;
}
.auth-btn {
  width: 100%;
  padding: 12px;
  border: none;
  border-radius: 8px;
  background: #2563eb;
  color: #fff;
  font-weight: 700;
  font-size: 15px;
  cursor: pointer;
}
.auth-btn:disabled {
  opacity: 0.6;
}
.auth-switch {
  text-align: center;
  font-size: 13px;
  color: #64748b;
  margin: 16px 0 0;
}
.auth-switch a {
  color: #2563eb;
  font-weight: 600;
}
</style>
