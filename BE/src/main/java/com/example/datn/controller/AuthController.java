package com.example.datn.controller;

import com.example.datn.dto.Auth.AuthResponse;
import com.example.datn.dto.Auth.CapNhatThongTinKhachRequest;
import com.example.datn.dto.Auth.DangKyRequest;
import com.example.datn.dto.Auth.DangNhapRequest;
import com.example.datn.dto.Auth.DangXuatRequest;
import com.example.datn.dto.Auth.RefreshRequest;
import com.example.datn.dto.Auth.ThongTinResponse;
import com.example.datn.dto.KhachHang.DiaChiKhachHangRequest;
import com.example.datn.dto.KhachHang.KhachHangDTO;
import com.example.datn.entity.KhachHang;
import com.example.datn.exception.DangNhapThatBaiException;
import com.example.datn.repository.KhachHangRepository;
import com.example.datn.repository.NhanVienRepository;
import com.example.datn.service.AuthService;
import com.example.datn.service.KhachHangService;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final KhachHangRepository khachHangRepository;
    private final NhanVienRepository nhanVienRepository;
    private final KhachHangService khachHangService;

    @PostMapping("/dang-ky")
    public ResponseEntity<Map<String, Object>> dangKy(@RequestBody DangKyRequest req) {
        KhachHang khachHang = authService.dangKy(req);
        Map<String, Object> body = new HashMap<>();
        body.put("message", "Đăng ký thành công");
        body.put("id", khachHang.getId());
        body.put("tenTaiKhoan", khachHang.getTenTaiKhoan());
        body.put("email", khachHang.getEmail());
        return ResponseEntity.status(HttpStatus.CREATED).body(body);
    }

    @PostMapping("/dang-nhap")
    public AuthResponse dangNhap(@RequestBody DangNhapRequest req) {
        return authService.dangNhap(req);
    }

    @PostMapping("/nhan-vien/dang-nhap")
    public AuthResponse dangNhapNhanVien(@RequestBody DangNhapRequest req) {
        return authService.dangNhapNhanVien(req);
    }

    @PostMapping("/nhan-vien/gui-ma-quen-mat-khau")
    public ResponseEntity<Map<String, String>> guiMaQuenMatKhau(@RequestBody Map<String, String> req) {
        authService.guiMaQuenMatKhau(req == null ? null : req.get("email"));
        return ResponseEntity.ok(Map.of("message", "Đã gửi mã xác nhận đến email của bạn"));
    }

    @PostMapping("/nhan-vien/dat-lai-mat-khau")
    public ResponseEntity<Map<String, String>> datLaiMatKhau(
        @RequestBody com.example.datn.dto.Auth.DatLaiMatKhauRequest req
    ) {
        if (req == null) {
            throw new IllegalArgumentException("Thiếu thông tin đặt lại mật khẩu");
        }
        authService.datLaiMatKhau(req.getEmail(), req.getMaOTP(), req.getMatKhauMoi(), req.getXacNhan());
        return ResponseEntity.ok(Map.of("message", "Đặt lại mật khẩu thành công, vui lòng đăng nhập"));
    }

    @PostMapping("/quen-mat-khau/gui-ma")
    public ResponseEntity<Map<String, String>> guiMaQuenMatKhauChung(@RequestBody Map<String, String> req) {
        authService.guiMaQuenMatKhauChung(req == null ? null : req.get("email"));
        return ResponseEntity.ok(Map.of("message", "Đã gửi mã xác nhận đến email của bạn"));
    }

    @PostMapping("/quen-mat-khau/dat-lai")
    public ResponseEntity<Map<String, String>> datLaiMatKhauChung(
        @RequestBody com.example.datn.dto.Auth.DatLaiMatKhauRequest req
    ) {
        if (req == null) {
            throw new IllegalArgumentException("Thiếu thông tin đặt lại mật khẩu");
        }
        authService.datLaiMatKhauChung(req.getEmail(), req.getMaOTP(), req.getMatKhauMoi(), req.getXacNhan());
        return ResponseEntity.ok(Map.of("message", "Đặt lại mật khẩu thành công, vui lòng đăng nhập"));
    }

    @PostMapping("/refresh")
    public AuthResponse refresh(@RequestBody RefreshRequest req) {
        return authService.refresh(req == null ? null : req.refreshToken());
    }

    @PostMapping("/dang-xuat")
    public ResponseEntity<Map<String, String>> dangXuat(@RequestBody(required = false) DangXuatRequest req) {
        authService.dangXuat(req == null ? null : req.refreshToken());
        Map<String, String> body = new HashMap<>();
        body.put("message", "Đăng xuất thành công");
        return ResponseEntity.ok(body);
    }

    @GetMapping("/thong-tin")
    public ThongTinResponse thongTin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof Long idNguoiDung)) {
            throw new DangNhapThatBaiException("Chưa đăng nhập");
        }
        boolean laNhanVien = auth.getAuthorities().stream()
            .anyMatch(a -> "ROLE_NHAN_VIEN".equals(a.getAuthority()));
        if (laNhanVien) {
            var nhanVien = nhanVienRepository.findById(idNguoiDung)
                .orElseThrow(() -> new DangNhapThatBaiException("Không tìm thấy tài khoản"));
            if (Boolean.FALSE.equals(nhanVien.getTrangThai())) {
                throw new DangNhapThatBaiException("Tài khoản đã bị khóa");
            }
            String vaiTro = nhanVien.getVaiTro() != null ? nhanVien.getVaiTro().getMaVaiTro() : "STAFF";
            return new ThongTinResponse(
                nhanVien.getId(),
                nhanVien.getTenTaiKhoan(),
                nhanVien.getTenTaiKhoan(),
                nhanVien.getEmail(),
                nhanVien.getSoDienThoai(),
                vaiTro
            );
        }
        KhachHang khachHang = khachHangRepository.findById(idNguoiDung)
            .orElseThrow(() -> new DangNhapThatBaiException("Không tìm thấy tài khoản"));
        ThongTinResponse res = new ThongTinResponse(
            khachHang.getId(),
            khachHang.getTenTaiKhoan(),
            khachHang.getTenKhachHang(),
            khachHang.getEmail(),
            khachHang.getSoDienThoai(),
            khachHang.getVaiTro()
        );
        if (khachHangService != null) {
            KhachHangDTO dto = khachHangService.get(idNguoiDung);
            if (dto != null) {
                res.setMaKhachHang(dto.getMaKhachHang());
                res.setNgaySinh(dto.getNgaySinh());
                res.setGioiTinh(dto.getGioiTinh());
                res.setSoCccd(dto.getSoCccd());
                res.setHangThanhVien(dto.getHangThanhVien());
                res.setMaHangThanhVien(dto.getMaHangThanhVien());
                res.setSoDon(dto.getSoDon());
                res.setTongChiTieu(dto.getTongChiTieu());
                res.setDiaChiMacDinh(dto.getDiaChiMacDinh());
                res.setDanhSachDiaChi(dto.getDanhSachDiaChi());
                res.setNgayTao(dto.getNgayTao());
            }
        }
        return res;
    }

    @PutMapping("/thong-tin")
    public ThongTinResponse capNhatThongTin(@RequestBody CapNhatThongTinKhachRequest req) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof Long idNguoiDung)) {
            throw new DangNhapThatBaiException("Chưa đăng nhập");
        }
        boolean laNhanVien = auth.getAuthorities().stream()
            .anyMatch(a -> "ROLE_NHAN_VIEN".equals(a.getAuthority()));
        if (!laNhanVien) {
            KhachHang khachHang = khachHangRepository.findById(idNguoiDung)
                .orElseThrow(() -> new DangNhapThatBaiException("Không tìm thấy tài khoản"));
            if (req != null) {
                if (req.getTenKhachHang() != null) {
                    String tenMoi = req.getTenKhachHang().trim().replaceAll("\\s+", " ");
                    if (tenMoi.isEmpty()) {
                        throw new IllegalArgumentException("Họ và tên không được để trống");
                    }
                    if (tenMoi.length() < 2) {
                        throw new IllegalArgumentException("Họ và tên phải có ít nhất 2 ký tự");
                    }
                    if (tenMoi.length() > 150) {
                        throw new IllegalArgumentException("Họ và tên không được vượt quá 150 ký tự");
                    }
                    khachHang.setTenKhachHang(tenMoi);
                }
                if (req.getEmail() != null) {
                    String emailMoi = req.getEmail().trim();
                    if (emailMoi.isEmpty()) {
                        throw new IllegalArgumentException("Email không được để trống");
                    }
                    if (emailMoi.length() > 150) {
                        throw new IllegalArgumentException("Email không được vượt quá 150 ký tự");
                    }
                    if (!emailMoi.matches("^[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+$")) {
                        throw new IllegalArgumentException("Địa chỉ email không đúng định dạng");
                    }
                    if (khachHangRepository.existsByEmailAndIdNot(emailMoi, idNguoiDung)) {
                        throw new IllegalArgumentException("Email này đã được sử dụng bởi tài khoản khác");
                    }
                    khachHang.setEmail(emailMoi);
                }
                if (req.getSoDienThoai() != null) {
                    String sdtMoi = req.getSoDienThoai().trim();
                    if (!sdtMoi.isEmpty()) {
                        if (!sdtMoi.matches("^0[35789]\\d{8}$")) {
                            throw new IllegalArgumentException(
                                "Số điện thoại phải bắt đầu bằng số 0 (03, 05, 07, 08, 09) và gồm đúng 10 chữ số");
                        }
                        if (khachHangRepository.existsBySoDienThoaiAndIdNot(sdtMoi, idNguoiDung)) {
                            throw new IllegalArgumentException("Số điện thoại này đã được sử dụng bởi tài khoản khác");
                        }
                        khachHang.setSoDienThoai(sdtMoi);
                    }
                }
                if (req.getNgaySinh() != null) {
                    String loiTuoi = com.example.datn.util.DoTuoi.kiemTra(
                        req.getNgaySinh(),
                        KhachHangService.TUOI_TOI_THIEU,
                        85,
                        KhachHangService.THONG_BAO_TUOI,
                        "Khách hàng không được quá 85 tuổi."
                    );
                    if (loiTuoi != null) {
                        throw new IllegalArgumentException(loiTuoi);
                    }
                    khachHang.setNgaySinh(req.getNgaySinh());
                }
                if (req.getGioiTinh() != null && !req.getGioiTinh().isBlank()) {
                    String gt = req.getGioiTinh().trim();
                    String maGt;
                    if ("NAM".equalsIgnoreCase(gt) || "Nam".equalsIgnoreCase(gt)) {
                        maGt = "NAM";
                    } else if ("NU".equalsIgnoreCase(gt) || "Nữ".equalsIgnoreCase(gt)) {
                        maGt = "NU";
                    } else if ("KHAC".equalsIgnoreCase(gt) || "Khác".equalsIgnoreCase(gt)) {
                        maGt = "KHAC";
                    } else {
                        throw new IllegalArgumentException("Giới tính không hợp lệ (Nam / Nữ / Khác)");
                    }
                    khachHang.setGioiTinh(maGt);
                }
                khachHang.setNgayCapNhat(LocalDateTime.now());
                khachHang.setNguoiCapNhat(khachHang.getTenTaiKhoan());
                khachHangRepository.save(khachHang);

                if (req.getIdDiaChiMacDinh() != null && khachHangService != null) {
                    khachHangService.datMacDinh(idNguoiDung, req.getIdDiaChiMacDinh());
                } else if (req.getDiaChiCuThe() != null && !req.getDiaChiCuThe().trim().isEmpty() && khachHangService != null) {
                    DiaChiKhachHangRequest dcReq = new DiaChiKhachHangRequest();
                    String tenDiaChi = req.getTenDiaChi() != null && !req.getTenDiaChi().trim().isEmpty()
                        ? req.getTenDiaChi().trim()
                        : khachHang.getTenKhachHang();
                    dcReq.setTenDiaChi(tenDiaChi);
                    dcReq.setTinhThanhPho(req.getTinhThanhPho());
                    dcReq.setPhuong(req.getPhuong());
                    dcReq.setDiaChiCuThe(req.getDiaChiCuThe().trim());
                    dcReq.setMacDinh(req.getMacDinh() != null ? req.getMacDinh() : Boolean.TRUE);
                    dcReq.setTrangThai(Boolean.TRUE);
                    if (req.getIdDiaChi() != null) {
                        khachHangService.capNhatDiaChi(idNguoiDung, req.getIdDiaChi(), dcReq);
                    } else {
                        khachHangService.themDiaChi(idNguoiDung, dcReq);
                    }
                }
            }
        }
        return thongTin();
    }

    @DeleteMapping("/thong-tin")
    public ThongTinResponse xoaDiaChiCuaToi(@RequestParam("idDiaChi") Long idDiaChi) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof Long idNguoiDung)) {
            throw new DangNhapThatBaiException("Chưa đăng nhập");
        }
        boolean laNhanVien = auth.getAuthorities().stream()
            .anyMatch(a -> "ROLE_NHAN_VIEN".equals(a.getAuthority()));
        if (laNhanVien) {
            throw new IllegalArgumentException("Chỉ tài khoản khách hàng mới hỗ trợ xóa địa chỉ");
        }
        if (idDiaChi == null) {
            throw new IllegalArgumentException("Thiếu mã địa chỉ cần xóa");
        }
        if (khachHangService != null) {
            khachHangService.xoaDiaChi(idNguoiDung, idDiaChi);
        }
        return thongTin();
    }
}
