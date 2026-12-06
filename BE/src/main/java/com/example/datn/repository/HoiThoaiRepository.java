package com.example.datn.repository;

import com.example.datn.entity.HoiThoai;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface HoiThoaiRepository extends JpaRepository<HoiThoai, Long> {

    Optional<HoiThoai> findFirstByLoaiAndMaAnDanhAndTrangThaiOrderByNgayCapNhatDesc(
        String loai,
        String maAnDanh,
        String trangThai
    );

    Optional<HoiThoai> findFirstByLoaiAndKhachHangIdAndTrangThaiOrderByNgayCapNhatDesc(
        String loai,
        Long idKhachHang,
        String trangThai
    );

    List<HoiThoai> findByLoaiAndKhachHangIdAndTrangThai(String loai, Long idKhachHang, String trangThai);

    List<HoiThoai> findByLoaiAndMaAnDanhAndTrangThai(String loai, String maAnDanh, String trangThai);

    List<HoiThoai> findByLoaiAndTrangThaiInAndNgayCapNhatBefore(
        String loai,
        List<String> trangThai,
        LocalDateTime mocHetHan
    );

    Optional<HoiThoai> findFirstByLoaiAndMaAnDanhAndTrangThaiInOrderByNgayCapNhatDesc(
        String loai, String maAnDanh, List<String> trangThai
    );

    Optional<HoiThoai> findFirstByLoaiAndKhachHangIdAndTrangThaiInOrderByNgayCapNhatDesc(
        String loai, Long idKhachHang, List<String> trangThai
    );

    List<HoiThoai> findByLoaiOrderByNgayCapNhatDesc(String loai);

    @Query(
        """
        SELECT h FROM HoiThoai h
        LEFT JOIN FETCH h.khachHang
        WHERE h.loai = :loai
        ORDER BY h.ngayCapNhat DESC
        """
    )
    List<HoiThoai> timHoiThoaiChoNhanVien(@Param("loai") String loai);

    Optional<HoiThoai> findByIdAndLoai(Long id, String loai);

    boolean existsByMaAnDanh(String maAnDanh);
}
