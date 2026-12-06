package com.example.datn.dto.Chat;

import java.time.LocalDateTime;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class HoiThoaiDTO {

    private Long id;
    private String loai;
    private String trangThai;
    private Long idKhachHang;
    private Long idNhanVienPhuTrach;
    private String tenKhach;
    private int tongTinKhach;
    private int tongTinNhanVien;
    private long tinChuaDoc;
    private LocalDateTime ngayTao;
    private LocalDateTime ngayCapNhat;
    private List<TinNhanDTO> tinNhanList;
    private String hoTenKhach;
    private String soDienThoaiKhach;
    private String tinNhanCuoi;
    private LocalDateTime thoiGianTinCuoi;
    private Long thoiGianConLaiGiay;
    private Integer soSao;
    private String nhanXetDanhGia;
    private LocalDateTime ngayDanhGia;
    private Boolean daXuLyDanhGia;

    public HoiThoaiDTO(
        Long id,
        String loai,
        String trangThai,
        Long idKhachHang,
        Long idNhanVienPhuTrach,
        String tenKhach,
        int tongTinKhach,
        int tongTinNhanVien,
        long tinChuaDoc,
        LocalDateTime ngayTao,
        LocalDateTime ngayCapNhat,
        List<TinNhanDTO> tinNhanList
    ) {
        this.id = id;
        this.loai = loai;
        this.trangThai = trangThai;
        this.idKhachHang = idKhachHang;
        this.idNhanVienPhuTrach = idNhanVienPhuTrach;
        this.tenKhach = tenKhach;
        this.tongTinKhach = tongTinKhach;
        this.tongTinNhanVien = tongTinNhanVien;
        this.tinChuaDoc = tinChuaDoc;
        this.ngayTao = ngayTao;
        this.ngayCapNhat = ngayCapNhat;
        this.tinNhanList = tinNhanList;
    }
}
