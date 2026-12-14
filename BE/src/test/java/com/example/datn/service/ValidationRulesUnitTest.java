package com.example.datn.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.example.datn.dto.DotGiamGia.DotGiamGiaRequest;
import com.example.datn.dto.HoaDon.HoaDonRequest;
import com.example.datn.dto.LichLamViec.CaLamRequest;
import com.example.datn.dto.PhieuGiamGia.PhieuGiamGiaRequest;
import com.example.datn.dto.SanPham.SmartProductSaveRequest;
import com.example.datn.dto.SanPham.SmartProductSaveRequest.BienTheItem;
import com.example.datn.dto.ThuocTinh.AttributeRequest;
import com.example.datn.dto.ThuocTinh.AttributeResponse;
import com.example.datn.entity.CaLam;
import com.example.datn.entity.ChatLieu;
import com.example.datn.entity.DotGiamGia;
import com.example.datn.entity.KichCo;
import com.example.datn.entity.KieuDang;
import com.example.datn.entity.LoaiGiay;
import com.example.datn.entity.PhieuGiamGia;
import com.example.datn.entity.SanPhamChiTiet;
import com.example.datn.entity.ThuongHieu;
import com.example.datn.entity.XuatXu;
import com.example.datn.exception.DuplicateRecordException;
import com.example.datn.repository.CaLamRepository;
import com.example.datn.repository.ChatLieuRepository;
import com.example.datn.repository.ChiTietHoaDonRepository;
import com.example.datn.repository.DiaChiKhachHangRepository;
import com.example.datn.repository.DotGiamGiaChiTietRepository;
import com.example.datn.repository.DotGiamGiaRepository;
import com.example.datn.repository.HinhAnhSanPhamRepository;
import com.example.datn.repository.HoaDonRepository;
import com.example.datn.repository.KhachHangPhieuGiamGiaRepository;
import com.example.datn.repository.KhachHangRepository;
import com.example.datn.repository.KichCoRepository;
import com.example.datn.repository.KieuDangRepository;
import com.example.datn.repository.LichSuHoaDonRepository;
import com.example.datn.repository.LichSuSuDungPhieuGiamGiaRepository;
import com.example.datn.repository.LoaiGiayRepository;
import com.example.datn.repository.MauSacRepository;
import com.example.datn.repository.NhanVienRepository;
import com.example.datn.repository.PhieuGiamGiaRepository;
import com.example.datn.repository.PhuongThucThanhToanRepository;
import com.example.datn.repository.SanPhamChiTietRepository;
import com.example.datn.repository.SanPhamRepository;
import com.example.datn.repository.ThongKeRepository;
import com.example.datn.repository.ThuongHieuRepository;
import com.example.datn.repository.XuatXuRepository;
import com.example.datn.service.impl.KichCoServiceImpl;
import com.example.datn.service.impl.SanPhamServiceImpl;
import com.example.datn.service.impls.DotGiamGiaServiceFinal;
import com.example.datn.service.impls.GiaService;
import com.example.datn.service.impls.PhieuGiamGiaServiceImpl;
import com.example.datn.util.DoTuoi;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class ValidationRulesUnitTest {

    @Test
    void doTuoi_khachHangVaNhanVien_kiemTraBienTuoiVaTuongLai() {
        LocalDate today = LocalDate.now();
        assertThat(DoTuoi.kiemTra(today.minusYears(16), 16, 85, "Min 16", "Max 85")).isNull();
        assertThat(DoTuoi.kiemTra(today.minusYears(85), 16, 85, "Min 16", "Max 85")).isNull();
        assertThat(DoTuoi.kiemTra(today.minusYears(15), 16, 85, "Min 16", "Max 85")).isEqualTo("Min 16");
        assertThat(DoTuoi.kiemTra(today.minusYears(86), 16, 85, "Min 16", "Max 85")).isEqualTo("Max 85");
        assertThat(DoTuoi.kiemTra(today.plusDays(1), 16, 85, "Min 16", "Max 85"))
            .isEqualTo("Ngày sinh không được ở tương lai");

        assertThat(DoTuoi.kiemTra(today.minusYears(18), 18, 65, "Min 18", "Max 65")).isNull();
        assertThat(DoTuoi.kiemTra(today.minusYears(65), 18, 65, "Min 18", "Max 65")).isNull();
        assertThat(DoTuoi.kiemTra(today.minusYears(17), 18, 65, "Min 18", "Max 65")).isEqualTo("Min 18");
        assertThat(DoTuoi.kiemTra(today.minusYears(66), 18, 65, "Min 18", "Max 65")).isEqualTo("Max 65");
    }

    @Test
    void caLamService_kiemTraTenThoiLuongVaToggleTrungKhungGio() {
        CaLamRepository repo = mock(CaLamRepository.class);
        CaLamService service = new CaLamService(repo);

        assertThatThrownBy(() -> service.create(new CaLamRequest("Ca", LocalTime.of(8, 0), LocalTime.of(12, 0))))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.create(new CaLamRequest("---", LocalTime.of(8, 0), LocalTime.of(12, 0))))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.create(new CaLamRequest("Ca ngắn", LocalTime.of(8, 0), LocalTime.of(8, 20))))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.create(new CaLamRequest("Ca quá dài", LocalTime.of(6, 0), LocalTime.of(20, 0))))
            .isInstanceOf(IllegalArgumentException.class);

        CaLam inactiveShift = new CaLam();
        inactiveShift.setId(2L);
        inactiveShift.setTenCa("Ca trưa");
        inactiveShift.setBatDau(LocalTime.of(9, 0));
        inactiveShift.setKetThuc(LocalTime.of(13, 0));
        inactiveShift.setDangBat(false);

        CaLam activeShift = new CaLam();
        activeShift.setId(1L);
        activeShift.setTenCa("Ca sáng");
        activeShift.setBatDau(LocalTime.of(7, 0));
        activeShift.setKetThuc(LocalTime.of(12, 0));
        activeShift.setDangBat(true);

        when(repo.findById(2L)).thenReturn(Optional.of(inactiveShift));
        when(repo.findAll()).thenReturn(List.of(activeShift, inactiveShift));

        assertThatThrownBy(() -> service.toggle(2L))
            .isInstanceOf(DuplicateRecordException.class);
    }

    @Test
    void phieuGiamGia_chanDuLieuSaiVaChanBatLaiPhieuHetHan() {
        PhieuGiamGiaRepository phieuRepo = mock(PhieuGiamGiaRepository.class);
        KhachHangRepository khRepo = mock(KhachHangRepository.class);
        KhachHangPhieuGiamGiaRepository khPhieuRepo = mock(KhachHangPhieuGiamGiaRepository.class);
        EmailService emailService = mock(EmailService.class);
        PhieuGiamGiaServiceImpl service = new PhieuGiamGiaServiceImpl(phieuRepo, khRepo, khPhieuRepo, emailService);

        PhieuGiamGiaRequest req = validPggRequest();
        req.setMaPhieuGiamGia("BAD CODE!");
        assertThatThrownBy(() -> service.themPhieuGiamGia(req))
            .isInstanceOf(ResponseStatusException.class);

        PhieuGiamGiaRequest overPercent = validPggRequest();
        overPercent.setGiaTriGiam(BigDecimal.valueOf(101));
        assertThatThrownBy(() -> service.themPhieuGiamGia(overPercent))
            .isInstanceOf(ResponseStatusException.class);

        PhieuGiamGiaRequest lowAmount = validPggRequest();
        lowAmount.setLoaiGiamGia("AMOUNT");
        lowAmount.setGiaTriGiam(BigDecimal.valueOf(999));
        assertThatThrownBy(() -> service.themPhieuGiamGia(lowAmount))
            .isInstanceOf(ResponseStatusException.class);

        PhieuGiamGiaRequest zeroMaxDiscount = validPggRequest();
        zeroMaxDiscount.setGiamToiDa(BigDecimal.ZERO);
        assertThatThrownBy(() -> service.themPhieuGiamGia(zeroMaxDiscount))
            .isInstanceOf(ResponseStatusException.class);

        PhieuGiamGiaRequest personalLowQty = validPggRequest();
        personalLowQty.setPhamVi("CA_NHAN");
        personalLowQty.setSoLuong(1);
        personalLowQty.setDanhSachKhachHangId(List.of(10L, 11L));
        when(phieuRepo.existsByMaPhieuGiamGia(any())).thenReturn(false);
        assertThatThrownBy(() -> service.themPhieuGiamGia(personalLowQty))
            .isInstanceOf(ResponseStatusException.class);

        PhieuGiamGiaRequest pastStart = validPggRequest();
        pastStart.setNgayBatDau(LocalDateTime.now().minusDays(2));
        assertThatThrownBy(() -> service.themPhieuGiamGia(pastStart))
            .isInstanceOf(ResponseStatusException.class);

        PhieuGiamGia expired = new PhieuGiamGia();
        expired.setId(9L);
        expired.setMaPhieuGiamGia("PGG_OLD");
        expired.setTenPhieuGiamGia("Expired");
        expired.setTrangThai(false);
        expired.setNgayKetThuc(LocalDateTime.now().minusHours(2));
        when(phieuRepo.findById(9L)).thenReturn(Optional.of(expired));

        assertThatThrownBy(() -> service.toggleTrangThai(9L))
            .isInstanceOf(ResponseStatusException.class);

        when(phieuRepo.save(any(PhieuGiamGia.class))).thenAnswer(inv -> {
            PhieuGiamGia saved = inv.getArgument(0);
            saved.setId(77L);
            return saved;
        });

        PhieuGiamGiaRequest oneCharName = validPggRequest();
        oneCharName.setTenPhieuGiamGia("A");
        assertThat(service.themPhieuGiamGia(oneCharName)).isEqualTo(77L);

        PhieuGiamGiaRequest overMaxQty = validPggRequest();
        overMaxQty.setSoLuong(100001);
        assertThatThrownBy(() -> service.themPhieuGiamGia(overMaxQty))
            .isInstanceOf(ResponseStatusException.class);

        PhieuGiamGiaRequest decimalPercent = validPggRequest();
        decimalPercent.setGiaTriGiam(new BigDecimal("12.5"));
        assertThatThrownBy(() -> service.themPhieuGiamGia(decimalPercent))
            .isInstanceOf(ResponseStatusException.class);

        PhieuGiamGiaRequest overMaxMinOrder = validPggRequest();
        overMaxMinOrder.setHoaDonToiThieu(BigDecimal.valueOf(1_000_000_001L));
        assertThatThrownBy(() -> service.themPhieuGiamGia(overMaxMinOrder))
            .isInstanceOf(ResponseStatusException.class);

        PhieuGiamGiaRequest decimalMinOrder = validPggRequest();
        decimalMinOrder.setHoaDonToiThieu(new BigDecimal("10000.5"));
        assertThatThrownBy(() -> service.themPhieuGiamGia(decimalMinOrder))
            .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void dotGiamGia_chanDuLieuSaiBienTheNgungBanVaDotDaKetThuc() {
        DotGiamGiaRepository dotRepo = mock(DotGiamGiaRepository.class);
        DotGiamGiaChiTietRepository ctRepo = mock(DotGiamGiaChiTietRepository.class);
        SanPhamChiTietRepository spctRepo = mock(SanPhamChiTietRepository.class);
        DotGiamGiaServiceFinal service = new DotGiamGiaServiceFinal(dotRepo, ctRepo, spctRepo);

        DotGiamGiaRequest badCode = validDggRequest();
        badCode.setMaDotGiamGia("BAD CODE!");
        assertThatThrownBy(() -> service.them(badCode))
            .isInstanceOf(ResponseStatusException.class);

        DotGiamGiaRequest overPercent = validDggRequest();
        overPercent.setPhanTramGiam(BigDecimal.valueOf(101));
        assertThatThrownBy(() -> service.them(overPercent))
            .isInstanceOf(ResponseStatusException.class);

        DotGiamGiaRequest zeroPercent = validDggRequest();
        zeroPercent.setPhanTramGiam(BigDecimal.ZERO);
        assertThatThrownBy(() -> service.them(zeroPercent))
            .isInstanceOf(ResponseStatusException.class);

        DotGiamGiaRequest badIds = validDggRequest();
        badIds.setDanhSachSanPhamChiTietId(Arrays.asList(1L, null));
        assertThatThrownBy(() -> service.them(badIds))
            .isInstanceOf(ResponseStatusException.class);

        DotGiamGiaRequest nonPositiveId = validDggRequest();
        nonPositiveId.setDanhSachSanPhamChiTietId(List.of(0L));
        assertThatThrownBy(() -> service.them(nonPositiveId))
            .isInstanceOf(ResponseStatusException.class);

        SanPhamChiTiet inactiveSpct = new SanPhamChiTiet();
        inactiveSpct.setId(5L);
        inactiveSpct.setTrangThai(false);
        DotGiamGiaRequest inactiveVariantReq = validDggRequest();
        inactiveVariantReq.setDanhSachSanPhamChiTietId(List.of(5L));
        when(dotRepo.existsByMaDotGiamGia(any())).thenReturn(false);
        when(spctRepo.findAllById(any())).thenReturn(List.of(inactiveSpct));
        assertThatThrownBy(() -> service.them(inactiveVariantReq))
            .isInstanceOf(ResponseStatusException.class);

        DotGiamGia ended = new DotGiamGia();
        ended.setId(3L);
        ended.setNgayBatDau(LocalDateTime.now().minusDays(5));
        ended.setNgayKetThuc(LocalDateTime.now().minusHours(1));
        ended.setTrangThai(false);
        when(dotRepo.findById(3L)).thenReturn(Optional.of(ended));

        DotGiamGiaRequest reactivate = validDggRequest();
        reactivate.setNgayBatDau(ended.getNgayBatDau());
        reactivate.setNgayKetThuc(ended.getNgayKetThuc());
        reactivate.setTrangThai(true);
        assertThatThrownBy(() -> service.capNhat(3L, reactivate))
            .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void dotGiamGia_choPhepTen1KyTuVaChanPhanTramThapPhan() {
        DotGiamGiaRepository dotRepo = mock(DotGiamGiaRepository.class);
        DotGiamGiaChiTietRepository ctRepo = mock(DotGiamGiaChiTietRepository.class);
        SanPhamChiTietRepository spctRepo = mock(SanPhamChiTietRepository.class);
        DotGiamGiaServiceFinal service = new DotGiamGiaServiceFinal(dotRepo, ctRepo, spctRepo);

        DotGiamGiaRequest decimalPct = validDggRequest();
        decimalPct.setPhanTramGiam(new BigDecimal("12.5"));
        assertThatThrownBy(() -> service.them(decimalPct))
            .isInstanceOf(ResponseStatusException.class);

        SanPhamChiTiet spct = new SanPhamChiTiet();
        spct.setId(1L);
        spct.setTrangThai(true);
        when(dotRepo.existsByMaDotGiamGia(any())).thenReturn(false);
        when(spctRepo.findAllById(any())).thenReturn(List.of(spct));
        when(dotRepo.save(any(DotGiamGia.class))).thenAnswer(inv -> {
            DotGiamGia saved = inv.getArgument(0);
            saved.setId(99L);
            return saved;
        });

        DotGiamGiaRequest oneCharName = validDggRequest();
        oneCharName.setTenDotGiamGia("A");
        oneCharName.setDanhSachSanPhamChiTietId(List.of(1L));
        org.assertj.core.api.Assertions.assertThat(service.them(oneCharName)).isEqualTo(99L);
    }

    @Test
    void kichCo_kiemTraGioiHanSizeGiayVaThapPhan() {
        KichCoRepository repo = mock(KichCoRepository.class);
        KichCoServiceImpl service = new KichCoServiceImpl(repo);

        assertThatThrownBy(() -> service.create(new AttributeRequest(null, "9", null, true)))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.create(new AttributeRequest(null, "61", null, true)))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.create(new AttributeRequest(null, "XL", null, true)))
            .isInstanceOf(IllegalArgumentException.class);

        when(repo.existsByTenKichCoIgnoreCase("42.5")).thenReturn(false);
        when(repo.existsByMaKichCoIgnoreCase(any())).thenReturn(false);
        when(repo.save(any())).thenAnswer(inv -> {
            KichCo k = inv.getArgument(0);
            k.setId(7L);
            return k;
        });

        AttributeResponse created = service.create(new AttributeRequest(null, "42.5", null, true));
        assertThat(created.getTen()).isEqualTo("42.5");
    }

    @Test
    void thongKe_chanKhoangNgayThieuHoacNghichDao() {
        ThongKeRepository repo = mock(ThongKeRepository.class);
        ThongKeService service = new ThongKeService(repo);
        LocalDate d1 = LocalDate.of(2026, 5, 10);
        LocalDate d2 = LocalDate.of(2026, 5, 1);

        assertThatThrownBy(() -> service.tongQuan(null, d1, null))
            .isInstanceOf(ResponseStatusException.class)
            .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
            .isEqualTo(HttpStatus.BAD_REQUEST);
        assertThatThrownBy(() -> service.tongQuan(d1, null, null))
            .isInstanceOf(ResponseStatusException.class)
            .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
            .isEqualTo(HttpStatus.BAD_REQUEST);
        assertThatThrownBy(() -> service.tongQuan(d1, d2, null))
            .isInstanceOf(ResponseStatusException.class)
            .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
            .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void sanPham_smartSave_chanTenQuaDaiThuocTinhTrungBienTheVaGiaBanThap() {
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

        SmartProductSaveRequest blankName = validSmartSaveRequest();
        blankName.setTenSanPham("   ");
        assertThatThrownBy(() -> service.smartSave(blankName)).isInstanceOf(IllegalArgumentException.class);

        SmartProductSaveRequest longName = validSmartSaveRequest();
        longName.setTenSanPham("A".repeat(201));
        assertThatThrownBy(() -> service.smartSave(longName)).isInstanceOf(IllegalArgumentException.class);

        SmartProductSaveRequest longDoiTuong = validSmartSaveRequest();
        longDoiTuong.setDoiTuong("D".repeat(101));
        assertThatThrownBy(() -> service.smartSave(longDoiTuong)).isInstanceOf(IllegalArgumentException.class);

        SmartProductSaveRequest longTinhNang = validSmartSaveRequest();
        longTinhNang.setTinhNang("T".repeat(1001));
        assertThatThrownBy(() -> service.smartSave(longTinhNang)).isInstanceOf(IllegalArgumentException.class);

        SmartProductSaveRequest dupPair = validSmartSaveRequest();
        dupPair.setBienThes(List.of(
            new BienTheItem(1L, 2L, 5, BigDecimal.valueOf(250000), null, true),
            new BienTheItem(1L, 2L, 3, BigDecimal.valueOf(250000), null, true)
        ));
        assertThatThrownBy(() -> service.smartSave(dupPair)).isInstanceOf(IllegalArgumentException.class);

        SmartProductSaveRequest lowPrice = validSmartSaveRequest();
        lowPrice.setBienThes(List.of(new BienTheItem(1L, 2L, 5, BigDecimal.valueOf(500), null, true)));
        assertThatThrownBy(() -> service.smartSave(lowPrice)).isInstanceOf(IllegalArgumentException.class);

        SmartProductSaveRequest emptyVariants = validSmartSaveRequest();
        emptyVariants.setBienThes(List.of());
        assertThatThrownBy(() -> service.smartSave(emptyVariants)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void hoaDon_thanhToanPosCho_yeuCauRequestVaPhuongThucThanhToan() {
        HoaDonService service = new HoaDonService(
            mock(HoaDonRepository.class),
            mock(ChiTietHoaDonRepository.class),
            mock(KhachHangRepository.class),
            mock(NhanVienRepository.class),
            mock(PhuongThucThanhToanRepository.class),
            mock(PhieuGiamGiaRepository.class),
            mock(SanPhamChiTietRepository.class),
            mock(LichSuHoaDonRepository.class),
            mock(LichSuSuDungPhieuGiamGiaRepository.class),
            mock(DiaChiKhachHangRepository.class),
            mock(GHNService.class)
        );

        assertThatThrownBy(() -> service.thanhToanPosCho(1L, null))
            .isInstanceOf(IllegalArgumentException.class);

        HoaDonRequest noPaymentMethod = new HoaDonRequest();
        noPaymentMethod.setIdPhuongThucThanhToan(null);
        assertThatThrownBy(() -> service.thanhToanPosCho(1L, noPaymentMethod))
            .isInstanceOf(IllegalArgumentException.class);
    }

    private static PhieuGiamGiaRequest validPggRequest() {
        PhieuGiamGiaRequest r = new PhieuGiamGiaRequest();
        r.setMaPhieuGiamGia("PGG_VALID_01");
        r.setTenPhieuGiamGia("Giảm giá khai trương");
        r.setLoaiGiamGia("PERCENT");
        r.setGiaTriGiam(BigDecimal.valueOf(15));
        r.setGiamToiDa(BigDecimal.valueOf(100000));
        r.setHoaDonToiThieu(BigDecimal.valueOf(500000));
        r.setNgayBatDau(LocalDateTime.now().plusHours(1));
        r.setNgayKetThuc(LocalDateTime.now().plusDays(7));
        r.setSoLuong(20);
        r.setTrangThai(true);
        r.setPhamVi("CONG_KHAI");
        return r;
    }

    private static DotGiamGiaRequest validDggRequest() {
        DotGiamGiaRequest r = new DotGiamGiaRequest();
        r.setMaDotGiamGia("DGG_VALID_01");
        r.setTenDotGiamGia("Đợt giảm giá mùa hè");
        r.setPhanTramGiam(BigDecimal.valueOf(20));
        r.setNgayBatDau(LocalDateTime.now().plusHours(1));
        r.setNgayKetThuc(LocalDateTime.now().plusDays(5));
        r.setTrangThai(true);
        r.setDanhSachSanPhamChiTietId(List.of(1L));
        return r;
    }

    private static SmartProductSaveRequest validSmartSaveRequest() {
        SmartProductSaveRequest r = new SmartProductSaveRequest();
        r.setTenSanPham("Giày chạy bộ PolyRun");
        r.setIdXuatXu(1L);
        r.setIdThuongHieu(1L);
        r.setIdChatLieu(1L);
        r.setIdKieuDang(1L);
        r.setIdLoaiGiay(1L);
        r.setBienThes(List.of(new BienTheItem(1L, 2L, 10, BigDecimal.valueOf(500000), null, true)));
        return r;
    }
}
