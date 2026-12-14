package com.example.datn.service;

import com.example.datn.dto.SanPham.SanPhamChiTietRequest;
import com.example.datn.dto.SanPham.SanPhamChiTietResponse;
import com.example.datn.entity.KichCo;
import com.example.datn.entity.LoaiGiay;
import com.example.datn.entity.KieuDang;
import com.example.datn.entity.MauSac;
import com.example.datn.entity.SanPham;
import com.example.datn.entity.SanPhamChiTiet;
import com.example.datn.entity.ThuongHieu;
import com.example.datn.repository.ChiTietHoaDonRepository;
import com.example.datn.repository.HinhAnhSanPhamRepository;
import com.example.datn.repository.KichCoRepository;
import com.example.datn.repository.MauSacRepository;
import com.example.datn.repository.SanPhamChiTietRepository;
import com.example.datn.repository.SanPhamRepository;
import com.example.datn.service.impl.SanPhamChiTietServiceImpl;
import com.example.datn.service.impls.GiaService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SanPhamChiTietVisualAndWeightTest {

    private SanPhamChiTietRepository sanPhamChiTietRepository;
    private SanPhamRepository sanPhamRepository;
    private MauSacRepository mauSacRepository;
    private KichCoRepository kichCoRepository;
    private ChiTietHoaDonRepository chiTietHoaDonRepository;
    private HinhAnhSanPhamRepository hinhAnhSanPhamRepository;
    private HinhAnhCacheService hinhAnhCacheService;
    private GiaService giaService;
    private GeminiService geminiService;
    private SanPhamChiTietServiceImpl service;

    @BeforeEach
    void setUp() {
        sanPhamChiTietRepository = mock(SanPhamChiTietRepository.class);
        sanPhamRepository = mock(SanPhamRepository.class);
        mauSacRepository = mock(MauSacRepository.class);
        kichCoRepository = mock(KichCoRepository.class);
        chiTietHoaDonRepository = mock(ChiTietHoaDonRepository.class);
        hinhAnhSanPhamRepository = mock(HinhAnhSanPhamRepository.class);
        hinhAnhCacheService = mock(HinhAnhCacheService.class);
        giaService = mock(GiaService.class);
        geminiService = mock(GeminiService.class);

        service = new SanPhamChiTietServiceImpl(
                sanPhamChiTietRepository,
                sanPhamRepository,
                mauSacRepository,
                kichCoRepository,
                chiTietHoaDonRepository,
                hinhAnhSanPhamRepository,
                hinhAnhCacheService,
                giaService,
                geminiService
        );

        when(giaService.tinhGia(anyList())).thenReturn(Collections.emptyMap());
        when(hinhAnhCacheService.getImagesBySanPhamId(anyLong())).thenReturn(Collections.emptyList());
    }

    @Test
    void createBatchAndUpdatePersistTrongLuongAndExposeInResponse() {
        SanPham sp = new SanPham();
        sp.setId(1L);
        sp.setMaSanPham("SP001");
        sp.setTenSanPham("Nike Air Force 1");

        MauSac ms = new MauSac();
        ms.setId(2L);
        ms.setMaMau("#000000");
        ms.setTenMau("Đen");

        KichCo kc = new KichCo();
        kc.setId(3L);
        kc.setTenKichCo("41");

        when(sanPhamRepository.findById(1L)).thenReturn(Optional.of(sp));
        when(mauSacRepository.findById(2L)).thenReturn(Optional.of(ms));
        when(kichCoRepository.findById(3L)).thenReturn(Optional.of(kc));
        when(sanPhamChiTietRepository.existsBySanPhamIdAndMauSacIdAndKichCoId(1L, 2L, 3L)).thenReturn(false);
        when(sanPhamChiTietRepository.existsByMaChiTietSanPham(any())).thenReturn(false);
        when(sanPhamChiTietRepository.saveAll(anyList())).thenAnswer(inv -> {
            List<SanPhamChiTiet> items = inv.getArgument(0);
            items.get(0).setId(99L);
            return items;
        });

        SanPhamChiTietRequest req = new SanPhamChiTietRequest();
        req.setIdSanPham(1L);
        req.setIdMauSac(2L);
        req.setIdKichCo(3L);
        req.setSoLuong(15);
        req.setGiaBan(new BigDecimal("500000"));
        req.setTrongLuong(new BigDecimal("450"));

        List<SanPhamChiTietResponse> created = service.createBatch(List.of(req));
        assertThat(created).hasSize(1);
        assertThat(created.get(0).getTrongLuong()).isEqualByComparingTo("450");

        SanPhamChiTiet existing = new SanPhamChiTiet();
        existing.setId(99L);
        existing.setSanPham(sp);
        existing.setMauSac(ms);
        existing.setKichCo(kc);
        existing.setSoLuong(15);
        existing.setGiaBan(new BigDecimal("500000"));
        existing.setTrangThai(true);
        existing.setTrongLuong(new BigDecimal("450"));

        when(sanPhamChiTietRepository.findById(99L)).thenReturn(Optional.of(existing));
        when(sanPhamChiTietRepository.existsBySanPhamIdAndMauSacIdAndKichCoIdAndIdNot(1L, 2L, 3L, 99L)).thenReturn(false);
        when(sanPhamChiTietRepository.save(any(SanPhamChiTiet.class))).thenAnswer(inv -> inv.getArgument(0));

        SanPhamChiTietRequest updateReq = new SanPhamChiTietRequest();
        updateReq.setIdMauSac(2L);
        updateReq.setIdKichCo(3L);
        updateReq.setSoLuong(20);
        updateReq.setGiaBan(new BigDecimal("550000"));
        updateReq.setTrongLuong(new BigDecimal("600"));

        SanPhamChiTietResponse updated = service.update(99L, updateReq);
        assertThat(updated.getTrongLuong()).isEqualByComparingTo("600");
    }

    @Test
    void createBatchRejectsOutOfRangeTrongLuong() {
        SanPhamChiTietRequest req = new SanPhamChiTietRequest();
        req.setIdSanPham(1L);
        req.setIdMauSac(2L);
        req.setIdKichCo(3L);
        req.setSoLuong(10);
        req.setGiaBan(new BigDecimal("300000"));
        req.setTrongLuong(new BigDecimal("10001"));

        assertThatThrownBy(() -> service.createBatch(List.of(req)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("10,000");
    }

    @Test
    void aiVisualSearchScoresAndRanksMatchingActiveVariants() {
        ThuongHieu nikeBrand = new ThuongHieu();
        nikeBrand.setTenThuongHieu("Nike");
        KieuDang lowStyle = new KieuDang();
        lowStyle.setTenKieuDang("Cổ thấp");
        LoaiGiay sneakerType = new LoaiGiay();
        sneakerType.setTenLoaiGiay("Sneaker");

        SanPham spMatch = new SanPham();
        spMatch.setId(10L);
        spMatch.setMaSanPham("SP010");
        spMatch.setTenSanPham("Court Vision Low");
        spMatch.setThuongHieu(nikeBrand);
        spMatch.setKieuDang(lowStyle);
        spMatch.setLoaiGiay(sneakerType);

        MauSac white = new MauSac();
        white.setId(1L);
        white.setTenMau("Trắng");
        white.setMaMau("#FFFFFF");
        KichCo size40 = new KichCo();
        size40.setId(1L);
        size40.setTenKichCo("40");

        SanPhamChiTiet best = new SanPhamChiTiet();
        best.setId(101L);
        best.setMaChiTietSanPham("SP010-TRANG-40");
        best.setSanPham(spMatch);
        best.setMauSac(white);
        best.setKichCo(size40);
        best.setSoLuong(12);
        best.setGiaBan(new BigDecimal("1200000"));
        best.setTrangThai(true);

        SanPham spOther = new SanPham();
        spOther.setId(20L);
        spOther.setMaSanPham("SP020");
        spOther.setTenSanPham("Boots Cao");
        MauSac black = new MauSac();
        black.setId(2L);
        black.setTenMau("Đen");
        SanPhamChiTiet weaker = new SanPhamChiTiet();
        weaker.setId(202L);
        weaker.setMaChiTietSanPham("SP020-DEN-40");
        weaker.setSanPham(spOther);
        weaker.setMauSac(black);
        weaker.setKichCo(size40);
        weaker.setSoLuong(5);
        weaker.setGiaBan(new BigDecimal("900000"));
        weaker.setTrangThai(true);

        SanPhamChiTiet inactive = new SanPhamChiTiet();
        inactive.setId(303L);
        inactive.setSanPham(spMatch);
        inactive.setMauSac(white);
        inactive.setKichCo(size40);
        inactive.setSoLuong(10);
        inactive.setGiaBan(new BigDecimal("1200000"));
        inactive.setTrangThai(false);

        when(geminiService.nhanDienGiayQuaHinhAnh("abc", "image/jpeg")).thenReturn(Map.of(
                "tenGoiY", "Court Vision Low",
                "thuongHieu", "Nike",
                "mauSac", "Trắng",
                "kieuDang", "Cổ thấp",
                "loaiGiay", "Sneaker",
                "doiTuong", "Unisex",
                "tomTat", "Sneaker trắng cổ thấp",
                "tuKhoa", "Court Vision"
        ));
        when(sanPhamChiTietRepository.findAllWithDetails()).thenReturn(List.of(weaker, inactive, best));

        Map<String, Object> result = service.aiVisualSearch("abc", "image/jpeg");

        assertThat(result.get("tenGoiY")).isEqualTo("Court Vision Low");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> matches = (List<Map<String, Object>>) result.get("matchingVariants");
        assertThat(matches).hasSize(2);
        assertThat(matches.get(0).get("maCtsp")).isEqualTo("SP010-TRANG-40");
        assertThat((Integer) matches.get(0).get("matchScore")).isGreaterThan((Integer) matches.get(1).get("matchScore"));
        assertThat(matches).noneMatch(m -> Long.valueOf(303L).equals(m.get("id")));
    }

    @Test
    void aiVisualSearchRejectsBlankImage() {
        assertThatThrownBy(() -> service.aiVisualSearch("   ", "image/jpeg"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
