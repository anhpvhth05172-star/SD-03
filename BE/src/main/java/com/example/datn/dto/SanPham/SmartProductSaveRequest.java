package com.example.datn.dto.SanPham;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class SmartProductSaveRequest {

    @NotBlank(message = "Tên sản phẩm không được để trống")
    @Size(max = 200, message = "Tên sản phẩm tối đa 200 ký tự")
    private String tenSanPham;

    @NotNull(message = "Xuất xứ không được để trống")
    private Long idXuatXu;

    @NotNull(message = "Thương hiệu không được để trống")
    private Long idThuongHieu;

    @NotNull(message = "Chất liệu không được để trống")
    private Long idChatLieu;

    @NotNull(message = "Kiểu dáng không được để trống")
    private Long idKieuDang;

    @NotNull(message = "Loại giày không được để trống")
    private Long idLoaiGiay;

    @Size(max = 100, message = "Đối tượng sử dụng tối đa 100 ký tự")
    private String doiTuong;

    @Size(max = 1000, message = "Tính năng nổi bật tối đa 1000 ký tự")
    private String tinhNang;
    private String moTa;
    private String hinhAnh;
    private String hinhAnhDaiDien;
    private Boolean trangThai = true;

    private Boolean confirmMerge = false;

    @Valid
    private List<BienTheItem> bienThes;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BienTheItem {
        @NotNull(message = "Màu sắc không được để trống")
        private Long idMauSac;

        @NotNull(message = "Kích cỡ không được để trống")
        private Long idKichCo;

        @NotNull(message = "Số lượng không được để trống")
        @jakarta.validation.constraints.Min(value = 0, message = "Số lượng phải lớn hơn hoặc bằng 0")
        @jakarta.validation.constraints.Max(value = 100000, message = "Số lượng tối đa 100.000")
        private Integer soLuong;

        @NotNull(message = "Giá bán không được để trống")
        @jakarta.validation.constraints.DecimalMin(value = "1000.0", message = "Giá bán tối thiểu 1.000 VNĐ")
        @jakarta.validation.constraints.DecimalMax(value = "1000000000.0", message = "Giá bán tối đa 1.000.000.000 VNĐ")
        private BigDecimal giaBan;
        private String hinhAnh;
        private Boolean trangThai = true;
    }
}
