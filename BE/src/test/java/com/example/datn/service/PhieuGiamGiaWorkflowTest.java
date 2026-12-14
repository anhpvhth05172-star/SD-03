package com.example.datn.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.datn.controller.PhieuGiamGiaController;
import com.example.datn.dto.PhieuGiamGia.PhieuGiamGiaDTO;
import com.example.datn.dto.PhieuGiamGia.PhieuGiamGiaRequest;
import com.example.datn.dto.PhieuGiamGia.PhieuSuDungCuaToiDTO;
import com.example.datn.entity.KhachHang;
import com.example.datn.entity.KhachHangPhieuGiamGia;
import com.example.datn.entity.PhieuGiamGia;
import com.example.datn.repository.KhachHangPhieuGiamGiaRepository;
import com.example.datn.repository.KhachHangRepository;
import com.example.datn.repository.LichSuSuDungPhieuGiamGiaRepository;
import com.example.datn.repository.PhieuGiamGiaRepository;
import com.example.datn.service.impls.PhieuGiamGiaServiceImpl;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;

class PhieuGiamGiaWorkflowTest {

    private final PhieuGiamGiaRepository phieuRepo = mock(PhieuGiamGiaRepository.class);
    private final KhachHangRepository khachHangRepo = mock(KhachHangRepository.class);
    private final KhachHangPhieuGiamGiaRepository khPhieuRepo = mock(KhachHangPhieuGiamGiaRepository.class);
    private final LichSuSuDungPhieuGiamGiaRepository lichSuRepo = mock(LichSuSuDungPhieuGiamGiaRepository.class);
    private final EmailService emailService = mock(EmailService.class);

    private final PhieuGiamGiaServiceImpl service = new PhieuGiamGiaServiceImpl(
        phieuRepo,
        khachHangRepo,
        khPhieuRepo,
        emailService
    );

    private final PhieuGiamGiaController controller = new PhieuGiamGiaController(
        phieuRepo,
        lichSuRepo,
        khPhieuRepo
    );

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private PhieuGiamGia phieu(Long id, String ma, String phamVi, boolean trangThai,
                               int soLuong, int daDung, int gioiHan,
                               LocalDateTime batDau, LocalDateTime ketThuc) {
        PhieuGiamGia p = new PhieuGiamGia();
        p.setId(id);
        p.setMaPhieuGiamGia(ma);
        p.setTenPhieuGiamGia("Phieu " + ma);
        p.setLoaiGiamGia("AMOUNT");
        p.setGiaTriGiam(new BigDecimal("20000"));
        p.setHoaDonToiThieu(new BigDecimal("100000"));
        p.setPhamVi(phamVi);
        p.setTrangThai(trangThai);
        p.setSoLuong(soLuong);
        p.setSoLuongDaSuDung(daDung);
        p.setGioiHanMoiTaiKhoan(gioiHan);
        p.setNgayBatDau(batDau);
        p.setNgayKetThuc(ketThuc);
        return p;
    }

    private PhieuGiamGiaRequest validCreateRequest(String ma) {
        PhieuGiamGiaRequest req = new PhieuGiamGiaRequest();
        req.setMaPhieuGiamGia(ma);
        req.setTenPhieuGiamGia("Giam 10% mua he");
        req.setLoaiGiamGia("PERCENT");
        req.setGiaTriGiam(new BigDecimal("10"));
        req.setGiamToiDa(new BigDecimal("50000"));
        req.setHoaDonToiThieu(new BigDecimal("200000"));
        req.setNgayBatDau(LocalDateTime.now().plusMinutes(5));
        req.setNgayKetThuc(LocalDateTime.now().plusDays(7));
        req.setSoLuong(100);
        req.setGioiHanMoiTaiKhoan(2);
        req.setTrangThai(true);
        req.setPhamVi("CONG_KHAI");
        return req;
    }

    @Test
    void listCongKhai_BoQuaPhieuHetLuotHetHanVaDangTat() {
        LocalDateTime now = LocalDateTime.now();
        PhieuGiamGia valid = phieu(1L, "VALID", "CONG_KHAI", true, 10, 3, 1, now.minusDays(1), now.plusDays(5));
        PhieuGiamGia exhausted = phieu(2L, "FULL", "CONG_KHAI", true, 5, 5, 1, now.minusDays(1), now.plusDays(5));
        PhieuGiamGia expired = phieu(3L, "OLD", "CONG_KHAI", true, 10, 0, 1, now.minusDays(5), now.minusMinutes(1));
        PhieuGiamGia inactive = phieu(4L, "OFF", "CONG_KHAI", false, 10, 0, 1, now.minusDays(1), now.plusDays(5));

        when(phieuRepo.findAll()).thenReturn(List.of(valid, exhausted, expired, inactive));
        when(khPhieuRepo.findAll()).thenReturn(List.of());
        when(lichSuRepo.findAll()).thenReturn(List.of());

        List<PhieuGiamGiaDTO> result = controller.list();

        assertThat(result).extracting(PhieuGiamGiaDTO::getMaPhieuGiamGia).containsExactly("VALID");
    }

    @Test
    void cuaToi_ChiTraPhieuConHieuLucThuocKhachVaConLuot() {
        LocalDateTime now = LocalDateTime.now();
        Long khId = 55L;
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken(khId, null));

        KhachHang kh = new KhachHang();
        kh.setId(khId);
        KhachHang otherKh = new KhachHang();
        otherKh.setId(99L);

        PhieuGiamGia validPublic = phieu(1L, "PUB1", "CONG_KHAI", true, 20, 1, 2, now.minusDays(1), now.plusDays(3));
        PhieuGiamGia usedUpByMe = phieu(2L, "USED", "CONG_KHAI", true, 20, 1, 1, now.minusDays(1), now.plusDays(3));
        PhieuGiamGia exhausted = phieu(3L, "FULL", "CONG_KHAI", true, 5, 5, 2, now.minusDays(1), now.plusDays(3));
        PhieuGiamGia expired = phieu(4L, "EXP", "CONG_KHAI", true, 20, 0, 1, now.minusDays(10), now.minusHours(1));
        PhieuGiamGia inactive = phieu(5L, "OFF", "CONG_KHAI", false, 20, 0, 1, now.minusDays(1), now.plusDays(3));
        PhieuGiamGia upcoming = phieu(6L, "SOON", "CONG_KHAI", true, 20, 0, 1, now.plusDays(1), now.plusDays(5));
        PhieuGiamGia myPrivate = phieu(7L, "MYPRIV", "CA_NHAN", true, 1, 0, 1, now.minusDays(1), now.plusDays(3));
        PhieuGiamGia otherPrivate = phieu(8L, "OTHERPRIV", "CA_NHAN", true, 1, 0, 1, now.minusDays(1), now.plusDays(3));

        KhachHangPhieuGiamGia rowMine = new KhachHangPhieuGiamGia();
        rowMine.setKhachHang(kh);
        rowMine.setPhieuGiamGia(myPrivate);
        rowMine.setTrangThai(true);
        rowMine.setNgaySuDung(null);

        KhachHangPhieuGiamGia rowOther = new KhachHangPhieuGiamGia();
        rowOther.setKhachHang(otherKh);
        rowOther.setPhieuGiamGia(otherPrivate);
        rowOther.setTrangThai(true);
        rowOther.setNgaySuDung(null);

        when(phieuRepo.findAll()).thenReturn(List.of(
            validPublic, usedUpByMe, exhausted, expired, inactive, upcoming, myPrivate, otherPrivate
        ));
        when(khPhieuRepo.findAll()).thenReturn(List.of(rowMine, rowOther));
        when(lichSuRepo.demTheoPhieuCuaKhachHang(khId)).thenReturn(List.<Object[]>of(
            new Object[]{1L, 1L},
            new Object[]{2L, 1L}
        ));

        List<PhieuSuDungCuaToiDTO> res = controller.cuaToi();

        assertThat(res).extracting(PhieuSuDungCuaToiDTO::ma).containsExactly("PUB1", "MYPRIV");
    }

    @Test
    void taoVaCapNhatPhieu_LuuGioiHanMoiTaiKhoanVaChuanHoaMa() {
        PhieuGiamGiaRequest createReq = validCreateRequest("  sale_he_2026 ");
        when(phieuRepo.existsByMaPhieuGiamGia("SALE_HE_2026")).thenReturn(false);
        when(phieuRepo.save(any(PhieuGiamGia.class))).thenAnswer(inv -> {
            PhieuGiamGia p = inv.getArgument(0);
            p.setId(10L);
            return p;
        });

        Long createdId = service.themPhieuGiamGia(createReq);
        assertThat(createdId).isEqualTo(10L);

        verify(phieuRepo).save(org.mockito.ArgumentMatchers.argThat(p ->
            "SALE_HE_2026".equals(p.getMaPhieuGiamGia())
                && Integer.valueOf(2).equals(p.getGioiHanMoiTaiKhoan())
        ));

        PhieuGiamGia existing = phieu(10L, "SALE_HE_2026", "CONG_KHAI", true, 100, 0, 2,
            createReq.getNgayBatDau(), createReq.getNgayKetThuc());
        when(phieuRepo.findById(10L)).thenReturn(Optional.of(existing));
        when(phieuRepo.existsByMaPhieuGiamGiaAndIdNot("SALE_HE_2026", 10L)).thenReturn(false);

        PhieuGiamGiaRequest updateReq = validCreateRequest("SALE_HE_2026");
        updateReq.setGioiHanMoiTaiKhoan(5);
        service.capNhatPhieuGiamGia(10L, updateReq);
        assertThat(existing.getGioiHanMoiTaiKhoan()).isEqualTo(5);

        PhieuGiamGiaRequest invalidLimit = validCreateRequest("SALE_BAD");
        invalidLimit.setSoLuong(3);
        invalidLimit.setGioiHanMoiTaiKhoan(4);
        assertThatThrownBy(() -> service.themPhieuGiamGia(invalidLimit))
            .isInstanceOf(ResponseStatusException.class)
            .hasMessageContaining("Giới hạn mỗi tài khoản không được lớn hơn tổng số lượng");
    }

    @Test
    void capNhatTrangThai_ChanBatPhieuHetHanHetLuot_ChoPhepTatPhieuHetHan() {
        LocalDateTime now = LocalDateTime.now();
        PhieuGiamGia expiredInactive = phieu(1L, "EXP_OFF", "CONG_KHAI", false, 10, 0, 1, now.minusDays(5), now.minusMinutes(1));
        when(phieuRepo.findById(1L)).thenReturn(Optional.of(expiredInactive));

        assertThatThrownBy(() -> service.capNhatTrangThai(1L, true))
            .isInstanceOf(ResponseStatusException.class)
            .hasMessageContaining("đã hết hạn");

        PhieuGiamGia exhaustedInactive = phieu(2L, "FULL_OFF", "CONG_KHAI", false, 5, 5, 1, now.minusDays(1), now.plusDays(5));
        when(phieuRepo.findById(2L)).thenReturn(Optional.of(exhaustedInactive));

        assertThatThrownBy(() -> service.capNhatTrangThai(2L, true))
            .isInstanceOf(ResponseStatusException.class)
            .hasMessageContaining("đã hết lượt sử dụng");

        PhieuGiamGia expiredStillOn = phieu(3L, "EXP_ON", "CONG_KHAI", true, 10, 0, 1, now.minusDays(5), now.minusMinutes(1));
        when(phieuRepo.findById(3L)).thenReturn(Optional.of(expiredStillOn));
        when(phieuRepo.save(any(PhieuGiamGia.class))).thenAnswer(inv -> inv.getArgument(0));

        Boolean resultOff = service.capNhatTrangThai(3L, false);
        assertThat(resultOff).isFalse();
        assertThat(expiredStillOn.getTrangThai()).isFalse();

        // Idempotent when setting the same state again
        Boolean idempotent = service.capNhatTrangThai(3L, false);
        assertThat(idempotent).isFalse();
        verify(phieuRepo).save(expiredStillOn);
        verify(phieuRepo, never()).save(expiredInactive);
    }
}
