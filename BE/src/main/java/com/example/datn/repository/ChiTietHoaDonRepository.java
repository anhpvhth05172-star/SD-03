package com.example.datn.repository;

import com.example.datn.entity.ChiTietHoaDon;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChiTietHoaDonRepository extends JpaRepository<ChiTietHoaDon, Long> {

    List<ChiTietHoaDon> findByHoaDonId(Long idHoaDon);

    @Query("""
        SELECT c FROM ChiTietHoaDon c
        LEFT JOIN FETCH c.sanPhamChiTiet spct
        LEFT JOIN FETCH spct.sanPham sp
        LEFT JOIN FETCH spct.kichCo kc
        LEFT JOIN FETCH spct.mauSac ms
        WHERE c.hoaDon.id IN :hoaDonIds
        """)
    List<ChiTietHoaDon> findWithDetailsByHoaDonIdIn(@Param("hoaDonIds") List<Long> hoaDonIds);

    @Modifying
    @Query("DELETE FROM ChiTietHoaDon c WHERE c.hoaDon.id = :idHoaDon")
    void deleteByHoaDonId(@Param("idHoaDon") Long idHoaDon);

    boolean existsBySanPhamChiTietId(Long idSanPhamChiTiet);

    boolean existsBySanPhamChiTiet_SanPham_Id(Long idSanPham);

    @Query(value = """
        SELECT id_hoa_don, SUM(so_luong)
        FROM chi_tiet_hoa_don
        WHERE id_hoa_don IN (:ids)
        GROUP BY id_hoa_don
        """, nativeQuery = true)
    List<Object[]> tongSoLuongTheoHoaDon(@Param("ids") List<Long> ids);

    List<ChiTietHoaDon> findByHoaDon_Id(Long hoaDonId);

    @Query("""
        SELECT sp.id, SUM(ct.soLuong)
        FROM ChiTietHoaDon ct
        JOIN ct.hoaDon hd
        JOIN ct.sanPhamChiTiet spct
        JOIN spct.sanPham sp
        WHERE hd.daXoa = false
          AND hd.trangThai NOT IN ('DA_HUY', 'DA_HOAN_TIEN', 'CHO_THANH_TOAN')
          AND sp.trangThai = true
        GROUP BY sp.id
        ORDER BY SUM(ct.soLuong) DESC, sp.id DESC
        """)
    List<Object[]> findTopSellingSanPhamIds(org.springframework.data.domain.Pageable pageable);
}

