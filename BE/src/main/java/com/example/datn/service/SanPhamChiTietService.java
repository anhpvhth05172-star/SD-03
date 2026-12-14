package com.example.datn.service;

import com.example.datn.dto.SanPham.SanPhamChiTietRequest;
import com.example.datn.dto.SanPham.SanPhamChiTietResponse;
import org.springframework.data.domain.Page;

import java.util.List;
import java.util.Map;

public interface SanPhamChiTietService {
    Page<SanPhamChiTietResponse> getAll(int page, int size, String search, Long idSanPham, Long idMauSac, Long idKichCo, Boolean trangThai);
    default Page<SanPhamChiTietResponse> getAll(int page, int size, String search, Long idSanPham, Long idMauSac, Long idKichCo, Boolean trangThai, String excludePosClientId) {
        return getAll(page, size, search, idSanPham, idMauSac, idKichCo, trangThai);
    }
    List<SanPhamChiTietResponse> getBySanPhamId(Long idSanPham);
    default List<SanPhamChiTietResponse> getBySanPhamId(Long idSanPham, String excludePosClientId) {
        return getBySanPhamId(idSanPham);
    }
    SanPhamChiTietResponse getById(Long id);
    default SanPhamChiTietResponse getById(Long id, String excludePosClientId) {
        return getById(id);
    }
    List<SanPhamChiTietResponse> createBatch(List<SanPhamChiTietRequest> requests);
    SanPhamChiTietResponse update(Long id, SanPhamChiTietRequest request);
    SanPhamChiTietResponse toggleStatus(Long id);
    void delete(Long id);
    Map<String, Object> aiVisualSearch(String imageBase64, String mimeType);
}
