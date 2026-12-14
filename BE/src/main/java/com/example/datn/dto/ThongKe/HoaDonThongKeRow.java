package com.example.datn.dto.ThongKe;

import java.math.BigDecimal;

public record HoaDonThongKeRow(
    Long id,
    String trangThai,
    BigDecimal tienSauGiamGia,
    boolean daXoa,
    String maHinhThuc,
    String loaiDon,
    BigDecimal phiVanChuyen
) {
    public HoaDonThongKeRow(Long id, String trangThai, BigDecimal tienSauGiamGia, boolean daXoa, String maHinhThuc) {
        this(id, trangThai, tienSauGiamGia, daXoa, maHinhThuc, null, BigDecimal.ZERO);
    }

    public HoaDonThongKeRow(
        Long id,
        String trangThai,
        BigDecimal tienSauGiamGia,
        boolean daXoa,
        String maHinhThuc,
        String loaiDon
    ) {
        this(id, trangThai, tienSauGiamGia, daXoa, maHinhThuc, loaiDon, BigDecimal.ZERO);
    }
}
