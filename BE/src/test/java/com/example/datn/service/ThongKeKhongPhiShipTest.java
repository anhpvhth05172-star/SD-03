package com.example.datn.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.example.datn.dto.ThongKe.ChiTietThongKeRow;
import com.example.datn.dto.ThongKe.DonHangThongKeDTO;
import com.example.datn.dto.ThongKe.HoaDonChiTietThongKeRow;
import com.example.datn.dto.ThongKe.HoaDonThongKeRow;
import com.example.datn.dto.ThongKe.KySoSanhDTO;
import com.example.datn.dto.ThongKe.TongQuanDTO;
import com.example.datn.repository.ThongKeRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class ThongKeKhongPhiShipTest {

    private final ThongKeRepository repo = mock(ThongKeRepository.class);
    private final ThongKeService service = new ThongKeService(repo);

    @Test
    void tongQuan_khongTinhPhiShipVaoDoanhThuVaAov() {
        when(repo.findHoaDonTrongKhoang(any(), any())).thenReturn(List.of(
            // Tiền hàng 1.000.000 + ship 30.000 = 1.030.000 (TM, đã hoàn thành)
            new HoaDonThongKeRow(1L, "DA_HOAN_THANH", new BigDecimal("1030000"), false, "TM", "ONLINE", new BigDecimal("30000")),
            // Tiền hàng 2.000.000 + ship 40.000 = 2.040.000 (BANK, đã xác nhận -> đã thanh toán)
            new HoaDonThongKeRow(2L, "DA_XAC_NHAN", new BigDecimal("2040000"), false, "BANK", "ONLINE", new BigDecimal("40000")),
            // Đơn chưa thanh toán: tiền hàng 500.000 + ship 25.000 = 525.000 (COD, chờ xác nhận)
            new HoaDonThongKeRow(3L, "CHO_XAC_NHAN", new BigDecimal("525000"), false, "COD", "ONLINE", new BigDecimal("25000")),
            // Trường hợp phiVanChuyen null -> coi như 0
            new HoaDonThongKeRow(4L, "DA_HOAN_THANH", new BigDecimal("300000"), false, "TM", "TAI_QUAY", null),
            // Trường hợp phiVanChuyen lớn hơn tiền sau giảm -> clamp về 0
            new HoaDonThongKeRow(5L, "DA_HOAN_THANH", new BigDecimal("10000"), false, "TM", "ONLINE", new BigDecimal("30000"))
        ));
        when(repo.findChiTietTrongKhoang(any(), any())).thenReturn(List.of());
        when(repo.countKhachMoi(any(), any())).thenReturn(2L);

        TongQuanDTO kq = service.tongQuan(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 11), null);

        // Doanh thu thực tế = 1.000.000 + 2.000.000 + 300.000 + 0 = 3.300.000
        assertEquals(3_300_000L, kq.doanhThu());
        // Tiền mặt = 1.000.000 + 300.000 + 0 = 1.300.000
        assertEquals(1_300_000L, kq.tienMat());
        // Chuyển khoản = 2.000.000
        assertEquals(2_000_000L, kq.tienChuyenKhoan());
        // Doanh thu dự kiến = 3.300.000 + 500.000 = 3.800.000
        assertEquals(3_800_000L, kq.doanhThuDuKien());
        // 4 đơn đã trả -> AOV = 3.300.000 / 4 = 825.000
        assertEquals(825_000L, kq.aov());
        assertEquals(5L, kq.soDon());
    }

    @Test
    void tongQuanLocThuongHieu_phanBoTienMatKhongTinhPhiShip() {
        // HD1 TM: tiền hàng Nike 600k + Adidas 400k + ship 30k = 1.030.000
        when(repo.findHoaDonTrongKhoang(any(), any())).thenReturn(List.of(
            new HoaDonThongKeRow(1L, "DA_HOAN_THANH", new BigDecimal("1030000"), false, "TM", "ONLINE", new BigDecimal("30000")),
            new HoaDonThongKeRow(2L, "DA_HOAN_THANH", new BigDecimal("2050000"), false, "BANK", "ONLINE", new BigDecimal("50000"))
        ));
        when(repo.findChiTietTrongKhoang(any(), any())).thenReturn(List.of(
            new ChiTietThongKeRow(1L, "DA_HOAN_THANH", false, "Nike", new BigDecimal("600000"), 1),
            new ChiTietThongKeRow(1L, "DA_HOAN_THANH", false, "Adidas", new BigDecimal("400000"), 1),
            new ChiTietThongKeRow(2L, "DA_HOAN_THANH", false, "Nike", new BigDecimal("2000000"), 2)
        ));
        when(repo.countKhachMoi(any(), any())).thenReturn(0L);

        TongQuanDTO kq = service.tongQuan(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 11), "Nike");

        assertEquals(2_600_000L, kq.doanhThu());
        assertEquals(600_000L, kq.tienMat());
        assertEquals(2_000_000L, kq.tienChuyenKhoan());
    }

    @Test
    void tinhKySoSanh_doanhThuKyTruPhiShip() {
        when(repo.findHoaDonTrongKhoang(any(), any())).thenReturn(List.of());
        when(repo.findChiTietTrongKhoang(any(), any())).thenReturn(List.of());
        when(repo.findHoaDonTrongKhoang(
            LocalDate.of(2026, 12, 1).atStartOfDay(),
            LocalDate.of(2027, 1, 1).atStartOfDay()
        )).thenReturn(List.of(
            new HoaDonThongKeRow(10L, "DA_HOAN_THANH", new BigDecimal("1535000"), false, "BANK", "ONLINE", new BigDecimal("35000"))
        ));

        List<KySoSanhDTO> ky = service.tinhKySoSanh("thang", 2026, null, null, null, null, null);
        KySoSanhDTO thang12 = ky.get(11);
        assertEquals(1_500_000L, thang12.doanhThu());
        assertEquals(0L, thang12.tienMat());
        assertEquals(1_500_000L, thang12.tienChuyenKhoan());
        assertEquals(1_500_000L, thang12.aov());
    }

    @Test
    void donHangChiTiet_thanhTienKhongBaoGomPhiShip() {
        when(repo.findHoaDonChiTietTrongKhoang(any(), any())).thenReturn(List.of(
            new HoaDonChiTietThongKeRow(
                100L,
                "HD100",
                LocalDateTime.of(2026, 12, 11, 10, 0),
                "Nguyễn Văn A",
                "0912345678",
                null,
                "ONLINE",
                "Chuyển khoản",
                "BANK",
                "DA_HOAN_THANH",
                new BigDecimal("1035000"),
                false,
                new BigDecimal("35000")
            )
        ));

        List<DonHangThongKeDTO> ds = service.donHangChiTiet(
            LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 11),
            "DOANH_THU_THUC_TE", "ALL", "ALL", null, null, null
        );

        assertEquals(1, ds.size());
        assertEquals(new BigDecimal("1000000"), ds.get(0).thanhTien());
    }
}
