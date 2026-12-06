package com.example.datn.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.datn.dto.DotGiamGia.GiaKhuyenMai;
import com.example.datn.dto.HoaDon.ChiTietHoaDonRequest;
import com.example.datn.dto.HoaDon.HoaDonDTO;
import com.example.datn.dto.HoaDon.HoaDonRequest;
import com.example.datn.dto.HoaDon.PosHoldSyncRequest;
import com.example.datn.entity.ChiTietHoaDon;
import com.example.datn.entity.HoaDon;
import com.example.datn.entity.NhanVien;
import com.example.datn.entity.PhuongThucThanhToan;
import com.example.datn.entity.SanPham;
import com.example.datn.entity.SanPhamChiTiet;
import com.example.datn.repository.CaLamViecRepository;
import com.example.datn.repository.ChiTietHoaDonRepository;
import com.example.datn.repository.DiaChiKhachHangRepository;
import com.example.datn.repository.HoaDonRepository;
import com.example.datn.repository.KhachHangRepository;
import com.example.datn.repository.LichSuHoaDonRepository;
import com.example.datn.repository.LichSuSuDungPhieuGiamGiaRepository;
import com.example.datn.repository.NhanVienRepository;
import com.example.datn.repository.PhieuGiamGiaRepository;
import com.example.datn.repository.PhuongThucThanhToanRepository;
import com.example.datn.repository.SanPhamChiTietRepository;
import com.example.datn.service.impls.GiaService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

class PosStockHoldServiceTest {

    @Test
    void syncAndConsumeClientHolds_RespectsMultiClientAndLimits() {
        PosStockHoldService holdService = new PosStockHoldService();

        Map<Long, Integer> dbStock = Map.of(10L, 100);
        Map<Long, String> sku = Map.of(10L, "SP168-MS01-40");

        holdService.syncClientHolds("pos-tab-1", Map.of(10L, 53), dbStock, sku);
        assertThat(holdService.getHeldQty(10L)).isEqualTo(53);
        assertThat(holdService.getHeldQtyExcludingClient(10L, "pos-tab-1")).isZero();
        assertThat(holdService.getHeldQtyExcludingClient(10L, "pos-tab-2")).isEqualTo(53);

        assertThatThrownBy(() -> holdService.syncClientHolds("pos-tab-2", Map.of(10L, 48), dbStock, sku))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("chỉ còn 47 khả dụng");

        holdService.consumeFromClient("pos-tab-1", Map.of(10L, 53));
        assertThat(holdService.getHeldQty(10L)).isZero();
    }

    @Test
    void posHold53FromStock100_BlocksConfirmOnline50_AllowsPosCheckout53() {
        HoaDonRepository hoaDonRepository = mock(HoaDonRepository.class);
        ChiTietHoaDonRepository chiTietHoaDonRepository = mock(ChiTietHoaDonRepository.class);
        KhachHangRepository khachHangRepository = mock(KhachHangRepository.class);
        NhanVienRepository nhanVienRepository = mock(NhanVienRepository.class);
        PhuongThucThanhToanRepository phuongThucThanhToanRepository = mock(PhuongThucThanhToanRepository.class);
        PhieuGiamGiaRepository phieuGiamGiaRepository = mock(PhieuGiamGiaRepository.class);
        SanPhamChiTietRepository sanPhamChiTietRepository = mock(SanPhamChiTietRepository.class);
        LichSuHoaDonRepository lichSuHoaDonRepository = mock(LichSuHoaDonRepository.class);
        LichSuSuDungPhieuGiamGiaRepository lichSuSuDungRepository = mock(LichSuSuDungPhieuGiamGiaRepository.class);
        DiaChiKhachHangRepository diaChiKhachHangRepository = mock(DiaChiKhachHangRepository.class);
        GHNService ghnService = mock(GHNService.class);
        GiaService giaService = mock(GiaService.class);
        GiaoCaService giaoCaService = mock(GiaoCaService.class);
        CaLamViecRepository caLamViecRepository = mock(CaLamViecRepository.class);

        HoaDonService service = new HoaDonService(
                hoaDonRepository,
                chiTietHoaDonRepository,
                khachHangRepository,
                nhanVienRepository,
                phuongThucThanhToanRepository,
                phieuGiamGiaRepository,
                sanPhamChiTietRepository,
                lichSuHoaDonRepository,
                lichSuSuDungRepository,
                diaChiKhachHangRepository,
                ghnService
        );
        PosStockHoldService holdService = new PosStockHoldService();
        ReflectionTestUtils.setField(service, "posStockHoldService", holdService);
        ReflectionTestUtils.setField(service, "giaService", giaService);
        ReflectionTestUtils.setField(service, "giaoCaService", giaoCaService);
        ReflectionTestUtils.setField(service, "caLamViecRepository", caLamViecRepository);

        SanPham sp = new SanPham();
        sp.setId(168L);
        sp.setTenSanPham("Giày Demo Luồng 100");
        sp.setTrangThai(true);

        SanPhamChiTiet spct = new SanPhamChiTiet();
        spct.setId(10567L);
        spct.setMaChiTietSanPham("SP168-MS01-40");
        spct.setSoLuong(100);
        spct.setGiaBan(new BigDecimal("500000"));
        spct.setTrangThai(true);
        spct.setSanPham(sp);

        when(sanPhamChiTietRepository.findAllById(any())).thenReturn(List.of(spct));
        when(sanPhamChiTietRepository.findAllByIdForUpdate(any())).thenReturn(List.of(spct));
        when(giaService.tinhGia(any())).thenReturn(
                Map.of(10567L, new GiaKhuyenMai(new BigDecimal("500000"), null, null)));

        // POS giữ 53 sản phẩm qua cache localStorage sync
        PosHoldSyncRequest holdReq = new PosHoldSyncRequest(
                "browser-pos-1",
                List.of(new PosHoldSyncRequest.Item(10567L, 53))
        );
        service.syncPosStockHold(holdReq);
        assertThat(holdService.getHeldQty(10567L)).isEqualTo(53);

        // Xác nhận đơn Online 50 sản phẩm phải bị chặn do kho chỉ còn 47 khả dụng
        HoaDon onlineOrder = new HoaDon();
        onlineOrder.setId(20752L);
        onlineOrder.setMaHoaDon("HD75596773");
        onlineOrder.setLoaiDon("ONLINE");
        onlineOrder.setTrangThai("CHO_XAC_NHAN");
        onlineOrder.setDiaChiNhanHang("123 Le Loi");
        onlineOrder.setToDistrictId(1442);
        onlineOrder.setToWardCode("20107");
        onlineOrder.setPhiVanChuyen(BigDecimal.ZERO);

        ChiTietHoaDon ct = new ChiTietHoaDon();
        ct.setId(1L);
        ct.setHoaDon(onlineOrder);
        ct.setSanPhamChiTiet(spct);
        ct.setSoLuong(50);
        ct.setDonGia(new BigDecimal("500000"));
        ct.setThanhTien(new BigDecimal("25000000"));

        when(hoaDonRepository.findByIdForUpdate(20752L)).thenReturn(Optional.of(onlineOrder));
        when(chiTietHoaDonRepository.findByHoaDonId(20752L)).thenReturn(List.of(ct));

        assertThatThrownBy(() -> service.doiTrangThai(20752L, "DA_XAC_NHAN", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("chỉ còn 47 khả dụng trong kho");

        // Đặt mới đơn Online 50 sản phẩm cũng phải bị chặn
        PhuongThucThanhToan cod = new PhuongThucThanhToan();
        cod.setId(11L);
        cod.setTenPhuongThuc("COD");
        when(phuongThucThanhToanRepository.findById(11L)).thenReturn(Optional.of(cod));
        when(hoaDonRepository.findMaHoaDonBatDauBangHD()).thenReturn(List.of());
        when(hoaDonRepository.existsByMaHoaDon(any())).thenReturn(false);

        ChiTietHoaDonRequest onlineLine = new ChiTietHoaDonRequest();
        onlineLine.setIdSanPhamChiTiet(10567L);
        onlineLine.setSoLuong(50);
        onlineLine.setDonGia(new BigDecimal("500000"));

        HoaDonRequest onlineReq = new HoaDonRequest();
        onlineReq.setLoaiDon("ONLINE");
        onlineReq.setTrangThai("CHO_XAC_NHAN");
        onlineReq.setTenKhachHang("Khach Demo");
        onlineReq.setSoDienThoaiKhachHang("0912345678");
        onlineReq.setDiaChiNhanHang("123 Le Loi");
        onlineReq.setToProvinceId(201);
        onlineReq.setToDistrictId(1442);
        onlineReq.setToWardCode("20107");
        onlineReq.setPhiVanChuyen(BigDecimal.ZERO);
        onlineReq.setIdPhuongThucThanhToan(11L);
        onlineReq.setChiTiet(List.of(onlineLine));

        assertThatThrownBy(() -> service.create(onlineReq))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("chỉ còn 47 khả dụng trong kho");

        // POS thanh toán đúng 53 sản phẩm đang giữ từ browser-pos-1 thành công, trừ DB còn 47 và xóa hold
        when(hoaDonRepository.save(any(HoaDon.class))).thenAnswer(inv -> {
            HoaDon saved = inv.getArgument(0);
            if (saved.getId() == null) saved.setId(999L);
            return saved;
        });
        when(chiTietHoaDonRepository.saveAllAndFlush(anyList())).thenAnswer(inv -> inv.getArgument(0));
        when(chiTietHoaDonRepository.findByHoaDonId(999L)).thenReturn(List.of());

        ChiTietHoaDonRequest posLine = new ChiTietHoaDonRequest();
        posLine.setIdSanPhamChiTiet(10567L);
        posLine.setSoLuong(53);
        posLine.setDonGia(new BigDecimal("500000"));

        HoaDonRequest posReq = new HoaDonRequest();
        posReq.setLoaiDon("TAI_QUAY");
        posReq.setTrangThai("DA_HOAN_THANH");
        posReq.setTenKhachHang("Khách lẻ");
        posReq.setIdPhuongThucThanhToan(11L);
        posReq.setPosClientId("browser-pos-1");
        posReq.setChiTiet(List.of(posLine));

        NhanVien nv = new NhanVien();
        nv.setId(1L);
        nv.setTenTaiKhoan("admin");
        nv.setTrangThai(true);
        when(nhanVienRepository.findById(1L)).thenReturn(Optional.of(nv));

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(1L, null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
        try {
            HoaDonDTO created = service.create(posReq);
            assertThat(created).isNotNull();
            assertThat(spct.getSoLuong()).isEqualTo(47);
            assertThat(holdService.getHeldQty(10567L)).isZero();
            verify(sanPhamChiTietRepository).save(spct);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
