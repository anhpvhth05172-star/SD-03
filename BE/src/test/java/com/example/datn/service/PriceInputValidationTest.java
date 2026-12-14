package com.example.datn.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.example.datn.dto.CaLamViecDto;
import com.example.datn.dto.DotGiamGia.GiaKhuyenMai;
import com.example.datn.dto.HoaDon.ChiTietHoaDonRequest;
import com.example.datn.dto.HoaDon.HoaDonRequest;
import com.example.datn.dto.MoCaRequest;
import com.example.datn.dto.PhieuGiamGia.PhieuGiamGiaRequest;
import com.example.datn.dto.SanPham.SanPhamChiTietRequest;
import com.example.datn.dto.SanPham.SmartProductSaveRequest;
import com.example.datn.dto.SanPham.SmartProductSaveRequest.BienTheItem;
import com.example.datn.entity.CaLam;
import com.example.datn.entity.CaLamViec;
import com.example.datn.entity.ChatLieu;
import com.example.datn.entity.KichCo;
import com.example.datn.entity.KieuDang;
import com.example.datn.entity.LoaiGiay;
import com.example.datn.entity.NhanVien;
import com.example.datn.entity.PhieuGiamGia;
import com.example.datn.entity.PhuongThucThanhToan;
import com.example.datn.entity.SanPham;
import com.example.datn.entity.SanPhamChiTiet;
import com.example.datn.entity.ThuongHieu;
import com.example.datn.entity.XuatXu;
import com.example.datn.repository.CaLamRepository;
import com.example.datn.repository.CaLamViecRepository;
import com.example.datn.repository.ChatLieuRepository;
import com.example.datn.repository.ChiTietHoaDonRepository;
import com.example.datn.repository.DiaChiKhachHangRepository;
import com.example.datn.repository.HinhAnhSanPhamRepository;
import com.example.datn.repository.HoaDonRepository;
import com.example.datn.repository.KhachHangPhieuGiamGiaRepository;
import com.example.datn.repository.KhachHangRepository;
import com.example.datn.repository.KichCoRepository;
import com.example.datn.repository.KieuDangRepository;
import com.example.datn.repository.LichLamViecRepository;
import com.example.datn.repository.LichSuCaRepository;
import com.example.datn.repository.LichSuHoaDonRepository;
import com.example.datn.repository.LichSuSuDungPhieuGiamGiaRepository;
import com.example.datn.repository.LoaiGiayRepository;
import com.example.datn.repository.MauSacRepository;
import com.example.datn.repository.NhanVienRepository;
import com.example.datn.repository.PhieuGiamGiaRepository;
import com.example.datn.repository.PhuongThucThanhToanRepository;
import com.example.datn.repository.SanPhamChiTietRepository;
import com.example.datn.repository.SanPhamRepository;
import com.example.datn.repository.ThuongHieuRepository;
import com.example.datn.repository.XuatXuRepository;
import com.example.datn.service.impl.SanPhamChiTietServiceImpl;
import com.example.datn.service.impl.SanPhamServiceImpl;
import com.example.datn.service.impls.GiaService;
import com.example.datn.service.impls.PhieuGiamGiaServiceImpl;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

class PriceInputValidationTest {

    @AfterEach
    void clearSecurity() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void excelGiaBan_hoTroDinhDangVnVaChanThapPhanHoacVuotBien() {
        assertThat(SanPhamServiceImpl.parseExcelGiaBan("500000"))
            .isEqualByComparingTo("500000");
        assertThat(SanPhamServiceImpl.parseExcelGiaBan("500.000"))
            .isEqualByComparingTo("500000");
        assertThat(SanPhamServiceImpl.parseExcelGiaBan("1.500.000 VNĐ"))
            .isEqualByComparingTo("1500000");
        assertThat(SanPhamServiceImpl.parseExcelGiaBan("500,000 ₫"))
            .isEqualByComparingTo("500000");
        assertThat(SanPhamServiceImpl.parseExcelGiaBan("250000.0"))
            .isEqualByComparingTo("250000");

        assertThatThrownBy(() -> SanPhamServiceImpl.parseExcelGiaBan("500000.5"))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> SanPhamServiceImpl.parseExcelGiaBan("100.00"))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> SanPhamServiceImpl.parseExcelGiaBan("999"))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> SanPhamServiceImpl.parseExcelGiaBan("1000000001"))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> SanPhamServiceImpl.parseExcelGiaBan("   "))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void sanPham_smartSave_chanGiaBanThapPhan() {
        SanPhamRepository spRepo = mock(SanPhamRepository.class);
        XuatXuRepository xxRepo = mock(XuatXuRepository.class);
        ThuongHieuRepository thRepo = mock(ThuongHieuRepository.class);
        ChatLieuRepository clRepo = mock(ChatLieuRepository.class);
        KieuDangRepository kdRepo = mock(KieuDangRepository.class);
        LoaiGiayRepository lgRepo = mock(LoaiGiayRepository.class);

        when(xxRepo.findById(1L)).thenReturn(Optional.of(new XuatXu()));
        when(thRepo.findById(1L)).thenReturn(Optional.of(new ThuongHieu()));
        when(clRepo.findById(1L)).thenReturn(Optional.of(new ChatLieu()));
        when(kdRepo.findById(1L)).thenReturn(Optional.of(new KieuDang()));
        when(lgRepo.findById(1L)).thenReturn(Optional.of(new LoaiGiay()));
        when(spRepo.findByTenSanPhamIgnoreCase(any())).thenReturn(Optional.empty());

        SanPhamServiceImpl service = new SanPhamServiceImpl(
            spRepo,
            mock(SanPhamChiTietRepository.class),
            mock(ChiTietHoaDonRepository.class),
            xxRepo,
            thRepo,
            clRepo,
            kdRepo,
            lgRepo,
            mock(HinhAnhSanPhamRepository.class),
            mock(HinhAnhCacheService.class),
            mock(MauSacRepository.class),
            mock(KichCoRepository.class),
            mock(GiaService.class)
        );

        SmartProductSaveRequest req = new SmartProductSaveRequest();
        req.setTenSanPham("Giày chạy bộ test");
        req.setIdXuatXu(1L);
        req.setIdThuongHieu(1L);
        req.setIdChatLieu(1L);
        req.setIdKieuDang(1L);
        req.setIdLoaiGiay(1L);
        req.setBienThes(List.of(new BienTheItem(1L, 2L, 5, new BigDecimal("250000.5"), null, true)));

        assertThatThrownBy(() -> service.smartSave(req))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("số nguyên");
    }

    @Test
    void sanPhamChiTiet_createBatchVaUpdate_chanGiaBanThapPhan() {
        SanPhamChiTietRepository spctRepo = mock(SanPhamChiTietRepository.class);
        SanPhamChiTiet existing = new SanPhamChiTiet();
        existing.setId(10L);
        when(spctRepo.findById(10L)).thenReturn(Optional.of(existing));

        SanPhamChiTietServiceImpl service = new SanPhamChiTietServiceImpl(
            spctRepo,
            mock(SanPhamRepository.class),
            mock(MauSacRepository.class),
            mock(KichCoRepository.class),
            mock(ChiTietHoaDonRepository.class),
            mock(HinhAnhSanPhamRepository.class),
            mock(HinhAnhCacheService.class),
            mock(GiaService.class),
            mock(GeminiService.class)
        );

        SanPhamChiTietRequest batchReq = new SanPhamChiTietRequest();
        batchReq.setIdSanPham(1L);
        batchReq.setIdMauSac(1L);
        batchReq.setIdKichCo(1L);
        batchReq.setSoLuong(5);
        batchReq.setGiaBan(new BigDecimal("199000.25"));

        assertThatThrownBy(() -> service.createBatch(List.of(batchReq)))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("số nguyên");

        SanPhamChiTietRequest updateReq = new SanPhamChiTietRequest();
        updateReq.setGiaBan(new BigDecimal("299000.5"));

        assertThatThrownBy(() -> service.update(10L, updateReq))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("số nguyên");
    }

    @Test
    void phieuGiamGia_amount_chanSoThapPhanVaVuot1TyCaAddVaUpdate() {
        PhieuGiamGiaRepository phieuRepo = mock(PhieuGiamGiaRepository.class);
        PhieuGiamGiaServiceImpl service = new PhieuGiamGiaServiceImpl(
            phieuRepo,
            mock(KhachHangRepository.class),
            mock(KhachHangPhieuGiamGiaRepository.class),
            mock(EmailService.class)
        );

        PhieuGiamGiaRequest decReq = new PhieuGiamGiaRequest();
        decReq.setMaPhieuGiamGia("PGG_DEC_01");
        decReq.setTenPhieuGiamGia("Giảm giá tiền lẻ");
        decReq.setLoaiGiamGia("AMOUNT");
        decReq.setGiaTriGiam(new BigDecimal("50000.5"));
        decReq.setHoaDonToiThieu(BigDecimal.ZERO);
        decReq.setNgayBatDau(LocalDateTime.now().plusHours(1));
        decReq.setNgayKetThuc(LocalDateTime.now().plusDays(3));
        decReq.setSoLuong(10);
        decReq.setTrangThai(true);
        decReq.setPhamVi("CONG_KHAI");

        assertThatThrownBy(() -> service.themPhieuGiamGia(decReq))
            .isInstanceOf(ResponseStatusException.class);

        PhieuGiamGiaRequest overReq = new PhieuGiamGiaRequest();
        overReq.setMaPhieuGiamGia("PGG_OVER_01");
        overReq.setTenPhieuGiamGia("Giảm giá vượt trần");
        overReq.setLoaiGiamGia("AMOUNT");
        overReq.setGiaTriGiam(BigDecimal.valueOf(1_000_000_001L));
        overReq.setHoaDonToiThieu(BigDecimal.ZERO);
        overReq.setNgayBatDau(LocalDateTime.now().plusHours(1));
        overReq.setNgayKetThuc(LocalDateTime.now().plusDays(3));
        overReq.setSoLuong(10);
        overReq.setTrangThai(true);
        overReq.setPhamVi("CONG_KHAI");

        assertThatThrownBy(() -> service.themPhieuGiamGia(overReq))
            .isInstanceOf(ResponseStatusException.class);

        PhieuGiamGia db = new PhieuGiamGia();
        db.setId(5L);
        db.setSoLuongDaSuDung(0);
        when(phieuRepo.findById(5L)).thenReturn(Optional.of(db));
        when(phieuRepo.existsByMaPhieuGiamGiaAndIdNot(anyString(), any())).thenReturn(false);

        PhieuGiamGia updateEntity = new PhieuGiamGia();
        updateEntity.setId(5L);
        updateEntity.setMaPhieuGiamGia("PGG_UPD_01");
        updateEntity.setTenPhieuGiamGia("Phiếu cập nhật");
        updateEntity.setLoaiGiamGia("AMOUNT");
        updateEntity.setGiaTriGiam(BigDecimal.valueOf(1_000_000_001L));
        updateEntity.setHoaDonToiThieu(BigDecimal.ZERO);
        updateEntity.setSoLuong(10);
        updateEntity.setNgayBatDau(LocalDateTime.now().plusHours(1));
        updateEntity.setNgayKetThuc(LocalDateTime.now().plusDays(3));
        updateEntity.setTrangThai(true);

        assertThatThrownBy(() -> service.update(updateEntity))
            .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void freeshipThreshold_chanSoThapPhan() {
        CauHinhPhiShipService service = new CauHinhPhiShipService(mock(JdbcTemplate.class));
        assertThatThrownBy(() -> service.updateFreeshipThreshold(new BigDecimal("500000.5"), "admin"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("số nguyên");
    }

    @Test
    void giaoCa_moCaVaKetCa_chanVuot1Ty() {
        SecurityContextHolder.getContext().setAuthentication(
            new TestingAuthenticationToken(1L, "n/a", List.of(new SimpleGrantedAuthority("ROLE_NHAN_VIEN")))
        );
        CaLamViecRepository caRepo = mock(CaLamViecRepository.class);
        GiaoCaService service = new GiaoCaService(
            caRepo,
            mock(LichSuCaRepository.class),
            mock(NhanVienRepository.class),
            mock(LichLamViecRepository.class),
            mock(CaLamRepository.class)
        );

        assertThatThrownBy(() -> service.moCa(new MoCaRequest(1_000_000_001L, null)))
            .isInstanceOf(ResponseStatusException.class)
            .hasMessageContaining("TIEN_DAU_CA_VUOT_TRAN");

        CaLamViec ca = new CaLamViec();
        ca.setId(20L);
        NhanVien nv = new NhanVien();
        nv.setId(1L);
        nv.setTenTaiKhoan("nv01");
        ca.setNhanVien(nv);
        ca.setTienDauCa(BigDecimal.valueOf(100_000L));
        CaLam lich = new CaLam();
        lich.setId(3L);
        lich.setTenCa("Ca sáng");
        ca.setCaTheoLich(lich);

        when(caRepo.findByIdAndDaXoaFalse(20L)).thenReturn(Optional.of(ca));
        when(caRepo.demHoaDonTaiQuayHoanThanh(20L)).thenReturn(0);
        when(caRepo.tongDoanhThuHieuLuc(20L)).thenReturn(BigDecimal.ZERO);
        when(caRepo.tongTienMatHieuLuc(20L, GiaoCaService.TEN_TIEN_MAT)).thenReturn(BigDecimal.ZERO);
        when(caRepo.tongTienKhongMatHieuLuc(20L, GiaoCaService.TEN_TIEN_MAT)).thenReturn(BigDecimal.ZERO);
        when(caRepo.tongTienHoanMat(20L, GiaoCaService.TEN_TIEN_MAT)).thenReturn(BigDecimal.ZERO);
        when(caRepo.hoaDonGanDay(any(), any())).thenReturn(List.of());
        when(caRepo.hoaDonDangXuLy(20L)).thenReturn(List.of());

        assertThatThrownBy(() -> service.ketCa(20L, 1_000_000_001L, 0L, null, null))
            .isInstanceOf(ResponseStatusException.class)
            .hasMessageContaining("TIEN_THUC_TE_VUOT_TRAN");

        assertThatThrownBy(() -> service.ketCa(20L, 100_000L, 1_000_000_001L, null, null))
            .isInstanceOf(ResponseStatusException.class)
            .hasMessageContaining("TIEN_CHI_VUOT_TRAN");
    }

    @Test
    void hoaDon_chanPhiShipVaDonGiaThapPhanHoacVuotTran() {
        SecurityContextHolder.getContext().setAuthentication(
            new TestingAuthenticationToken(1L, "n/a", List.of(new SimpleGrantedAuthority("ROLE_NHAN_VIEN")))
        );

        HoaDonRepository hdRepo = mock(HoaDonRepository.class);
        ChiTietHoaDonRepository cthdRepo = mock(ChiTietHoaDonRepository.class);
        NhanVienRepository nvRepo = mock(NhanVienRepository.class);
        PhuongThucThanhToanRepository ptttRepo = mock(PhuongThucThanhToanRepository.class);
        SanPhamChiTietRepository spctRepo = mock(SanPhamChiTietRepository.class);
        GiaService giaService = mock(GiaService.class);
        GiaoCaService giaoCaService = mock(GiaoCaService.class);

        HoaDonService service = new HoaDonService(
            hdRepo,
            cthdRepo,
            mock(KhachHangRepository.class),
            nvRepo,
            ptttRepo,
            mock(PhieuGiamGiaRepository.class),
            spctRepo,
            mock(LichSuHoaDonRepository.class),
            mock(LichSuSuDungPhieuGiamGiaRepository.class),
            mock(DiaChiKhachHangRepository.class),
            mock(GHNService.class)
        );
        ReflectionTestUtils.setField(service, "giaService", giaService);
        ReflectionTestUtils.setField(service, "giaoCaService", giaoCaService);

        PhuongThucThanhToan pttt = new PhuongThucThanhToan();
        pttt.setId(1L);
        pttt.setMaPhuongThuc("TIEN_MAT");
        pttt.setTrangThai(true);
        when(ptttRepo.findById(1L)).thenReturn(Optional.of(pttt));

        NhanVien nv = new NhanVien();
        nv.setId(1L);
        nv.setTrangThai(true);
        when(nvRepo.findById(1L)).thenReturn(Optional.of(nv));
        when(giaoCaService.getDangMoOf(1L)).thenReturn(
            CaLamViecDto.builder().id(1L).trangThai("DANG_MO").build()
        );

        SanPham sp = new SanPham();
        sp.setId(1L);
        sp.setTrangThai(true);
        SanPhamChiTiet spct = new SanPhamChiTiet();
        spct.setId(9L);
        spct.setMaChiTietSanPham("SPCT09");
        spct.setGiaBan(BigDecimal.valueOf(500_000));
        spct.setSoLuong(10);
        spct.setTrangThai(true);
        spct.setSanPham(sp);

        when(hdRepo.existsByMaHoaDon(anyString())).thenReturn(false);
        when(spctRepo.findById(9L)).thenReturn(Optional.of(spct));
        when(spctRepo.findAllByIdForUpdate(anyCollection())).thenReturn(List.of(spct));
        when(giaService.tinhGia(anyCollection())).thenReturn(
            Map.of(9L, new GiaKhuyenMai(BigDecimal.valueOf(500_000), null, BigDecimal.valueOf(500_000)))
        );

        HoaDonRequest shipDecReq = hoaDonReq(new BigDecimal("30000.5"), BigDecimal.valueOf(500_000));
        assertThatThrownBy(() -> service.create(shipDecReq))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Phí vận chuyển phải là số nguyên");

        HoaDonRequest shipOverReq = hoaDonReq(BigDecimal.valueOf(100_000_001L), BigDecimal.valueOf(500_000));
        assertThatThrownBy(() -> service.create(shipOverReq))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("100.000.000");

        HoaDonRequest priceDecReq = hoaDonReq(BigDecimal.ZERO, new BigDecimal("500000.5"));
        assertThatThrownBy(() -> service.create(priceDecReq))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Đơn giá sản phẩm phải là số nguyên");

        HoaDonRequest priceOverReq = hoaDonReq(BigDecimal.ZERO, BigDecimal.valueOf(1_000_000_001L));
        assertThatThrownBy(() -> service.create(priceOverReq))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("1.000.000.000");
    }

    private static HoaDonRequest hoaDonReq(BigDecimal phiShip, BigDecimal donGia) {
        HoaDonRequest req = new HoaDonRequest();
        req.setMaHoaDon("HDPRICE01");
        req.setLoaiDon("Tại quầy");
        req.setTrangThai("Chờ xác nhận");
        req.setIdPhuongThucThanhToan(1L);
        req.setIdNhanVien(1L);
        req.setPhiVanChuyen(phiShip);
        req.setTenKhachHang("Nguyen Van A");
        req.setSoDienThoaiKhachHang("0912345678");
        ChiTietHoaDonRequest ct = new ChiTietHoaDonRequest();
        ct.setIdSanPhamChiTiet(9L);
        ct.setSoLuong(1);
        ct.setDonGia(donGia);
        req.setChiTiet(List.of(ct));
        return req;
    }
}
