package com.example.datn.service.impl;



import com.example.datn.dto.DotGiamGia.GiaKhuyenMai;

import com.example.datn.dto.SanPham.SanPhamChiTietRequest;

import com.example.datn.dto.SanPham.SanPhamChiTietResponse;

import com.example.datn.entity.*;

import com.example.datn.repository.*;

import com.example.datn.service.SanPhamChiTietService;

import com.example.datn.service.impls.GiaService;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Page;

import org.springframework.data.domain.PageRequest;

import org.springframework.data.domain.Pageable;

import org.springframework.data.domain.Sort;

import org.springframework.stereotype.Service;

import org.springframework.transaction.annotation.Transactional;



import java.math.BigDecimal;

import java.time.LocalDateTime;

import java.util.ArrayList;

import java.util.List;

import java.util.Map;

import java.util.stream.Collectors;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Objects;
import java.util.Set;



@Service

@RequiredArgsConstructor

public class SanPhamChiTietServiceImpl implements SanPhamChiTietService {



    private final SanPhamChiTietRepository sanPhamChiTietRepository;

    private final SanPhamRepository sanPhamRepository;

    private final MauSacRepository mauSacRepository;

    private final KichCoRepository kichCoRepository;

    private final ChiTietHoaDonRepository chiTietHoaDonRepository;

    private final HinhAnhSanPhamRepository hinhAnhSanPhamRepository;

    private final com.example.datn.service.HinhAnhCacheService hinhAnhCacheService;

    private final GiaService giaService;

    private final com.example.datn.service.GeminiService geminiService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.datn.service.PosStockHoldService posStockHoldService;

    @Override
    public Page<SanPhamChiTietResponse> getAll(int page, int size, String search, Long idSanPham, Long idMauSac, Long idKichCo, Boolean trangThai) {
        return getAll(page, size, search, idSanPham, idMauSac, idKichCo, trangThai, null);
    }

    @Override
    public Page<SanPhamChiTietResponse> getAll(int page, int size, String search, Long idSanPham, Long idMauSac, Long idKichCo, Boolean trangThai, String excludePosClientId) {
        long t0 = System.currentTimeMillis();
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id"));

        String keyword = search != null && !search.trim().isEmpty() ? search.trim() : null;

        long t1 = System.currentTimeMillis();
        Page<SanPhamChiTiet> result = sanPhamChiTietRepository.filterChiTiet(keyword, idSanPham, idMauSac, idKichCo, trangThai, pageable);
        long t2 = System.currentTimeMillis();

        Map<Long, GiaKhuyenMai> giaMap = giaService.tinhGia(result.getContent());
        long t3 = System.currentTimeMillis();

        java.util.Set<Long> spIds = result.getContent().stream()
                .map(s -> s.getSanPham() != null ? s.getSanPham().getId() : null)
                .filter(java.util.Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, List<HinhAnhSanPham>> imagesMap = spIds.isEmpty() ? Collections.emptyMap()
                : hinhAnhCacheService.getImagesBySanPhamIdIn(spIds);
        long t4 = System.currentTimeMillis();

        Map<Long, Integer> heldMap = posStockHoldService != null
                ? posStockHoldService.getAllHeldQtyMap(excludePosClientId)
                : Collections.emptyMap();

        Page<SanPhamChiTietResponse> response = result.map(spct -> {
            Long spId = spct.getSanPham() != null ? spct.getSanPham().getId() : null;
            return mapToResponse(spct, giaMap.get(spct.getId()), imagesMap.get(spId), heldMap.getOrDefault(spct.getId(), 0));
        });
        long t5 = System.currentTimeMillis();

        System.out.printf("[SPCT-BENCH] filterChiTiet=%dms, tinhGia=%dms, images=%dms, map=%dms, total=%dms%n",
                (t2 - t1), (t3 - t2), (t4 - t3), (t5 - t4), (t5 - t0));

        return response;
    }

    @Override
    public List<SanPhamChiTietResponse> getBySanPhamId(Long idSanPham) {
        return getBySanPhamId(idSanPham, null);
    }

    @Override
    public List<SanPhamChiTietResponse> getBySanPhamId(Long idSanPham, String excludePosClientId) {
        List<SanPhamChiTiet> list = sanPhamChiTietRepository.findBySanPhamId(idSanPham);
        Map<Long, GiaKhuyenMai> giaMap = giaService.tinhGia(list);
        List<HinhAnhSanPham> images = idSanPham != null ? hinhAnhCacheService.getImagesBySanPhamId(idSanPham) : Collections.emptyList();
        Map<Long, Integer> heldMap = posStockHoldService != null
                ? posStockHoldService.getAllHeldQtyMap(excludePosClientId)
                : Collections.emptyMap();
        return list.stream()
                .map(spct -> mapToResponse(spct, giaMap.get(spct.getId()), images, heldMap.getOrDefault(spct.getId(), 0)))
                .collect(Collectors.toList());
    }

    @Override
    public SanPhamChiTietResponse getById(Long id) {
        return getById(id, null);
    }

    @Override
    public SanPhamChiTietResponse getById(Long id, String excludePosClientId) {
        SanPhamChiTiet item = sanPhamChiTietRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy biến thể với ID: " + id));
        Map<Long, GiaKhuyenMai> giaMap = giaService.tinhGia(List.of(item));
        List<HinhAnhSanPham> images = (item.getSanPham() != null && item.getSanPham().getId() != null)
                ? hinhAnhCacheService.getImagesBySanPhamId(item.getSanPham().getId())
                : null;
        int heldQty = posStockHoldService != null
                ? posStockHoldService.getHeldQtyExcludingClient(item.getId(), excludePosClientId)
                : 0;
        return mapToResponse(item, giaMap.get(item.getId()), images, heldQty);
    }



    @Override

    @Transactional

    public List<SanPhamChiTietResponse> createBatch(List<SanPhamChiTietRequest> requests) {

        if (requests == null || requests.isEmpty()) {

            throw new IllegalArgumentException("Danh sách biến thể không được để trống");

        }



        List<SanPhamChiTiet> list = new ArrayList<>();

        java.util.Set<String> savedImages = new java.util.HashSet<>();

        java.util.Set<String> batchCombinations = new java.util.HashSet<>();



        for (SanPhamChiTietRequest req : requests) {

            if (req.getIdSanPham() == null) {

                throw new IllegalArgumentException("Vui lòng chọn sản phẩm cho biến thể");

            }

            if (req.getIdMauSac() == null) {

                throw new IllegalArgumentException("Vui lòng chọn màu sắc cho biến thể");

            }

            if (req.getIdKichCo() == null) {

                throw new IllegalArgumentException("Vui lòng chọn kích cỡ cho biến thể");

            }

            if (req.getSoLuong() == null || req.getSoLuong() < 0 || req.getSoLuong() > 100000) {

                throw new IllegalArgumentException("Số lượng biến thể phải từ 0 đến 100,000 sản phẩm");

            }

            if (req.getGiaBan() == null || req.getGiaBan().compareTo(new BigDecimal("1000")) < 0 || req.getGiaBan().compareTo(new BigDecimal("1000000000")) > 0) {

                throw new IllegalArgumentException("Giá bán biến thể phải từ 1,000 VNĐ đến 1,000,000,000 VNĐ");

            }

            if (req.getGiaBan().stripTrailingZeros().scale() > 0) {

                throw new IllegalArgumentException("Giá bán biến thể phải là số nguyên hợp lệ");

            }

            if (req.getTrongLuong() != null && (req.getTrongLuong().compareTo(BigDecimal.ZERO) < 0 || req.getTrongLuong().compareTo(new BigDecimal("10000")) > 0)) {

                throw new IllegalArgumentException("Trọng lượng phải từ 0 đến 10,000 gram");

            }



            String comboKey = req.getIdSanPham() + "_" + req.getIdMauSac() + "_" + req.getIdKichCo();

            if (!batchCombinations.add(comboKey)) {

                throw new IllegalArgumentException("Có biến thể bị trùng lặp Màu sắc và Kích cỡ trong danh sách thêm!");

            }



            if (sanPhamChiTietRepository.existsBySanPhamIdAndMauSacIdAndKichCoId(req.getIdSanPham(), req.getIdMauSac(), req.getIdKichCo())) {

                MauSac ms = mauSacRepository.findById(req.getIdMauSac()).orElse(null);

                KichCo kc = kichCoRepository.findById(req.getIdKichCo()).orElse(null);

                String msName = ms != null && ms.getTenMau() != null ? ms.getTenMau() : "ID " + req.getIdMauSac();

                String kcName = kc != null && kc.getTenKichCo() != null ? kc.getTenKichCo() : "ID " + req.getIdKichCo();

                throw new IllegalArgumentException("Biến thể [Màu: " + msName + ", Kích cỡ: " + kcName + "] đã tồn tại trong sản phẩm!");

            }



            SanPham sp = sanPhamRepository.findById(req.getIdSanPham())

                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy sản phẩm với ID: " + req.getIdSanPham()));



            MauSac ms = mauSacRepository.findById(req.getIdMauSac())

                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy màu sắc với ID: " + req.getIdMauSac()));



            KichCo kc = kichCoRepository.findById(req.getIdKichCo())

                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy kích cỡ với ID: " + req.getIdKichCo()));



            SanPhamChiTiet spct = new SanPhamChiTiet();

            spct.setSanPham(sp);

            spct.setKichCo(kc);

            spct.setMauSac(ms);



            String maCode = req.getMaChiTietSanPham();

            if (maCode == null || maCode.trim().isEmpty()) {

                String colorCode = ms.getMaMau() != null && !ms.getMaMau().trim().isEmpty() ? ms.getMaMau() : ("MS" + ms.getId());

                String sizeCode = kc.getTenKichCo() != null && !kc.getTenKichCo().trim().isEmpty() ? kc.getTenKichCo() : ("KC" + kc.getId());

                maCode = sp.getMaSanPham() + "-" + colorCode + "-" + sizeCode;

            }

            String finalMaCode = maCode;

            int counter = 1;

            while (sanPhamChiTietRepository.existsByMaChiTietSanPham(finalMaCode)) {

                finalMaCode = maCode + "-" + counter++;

            }

            spct.setMaChiTietSanPham(finalMaCode);

            spct.setSoLuong(req.getSoLuong());

            spct.setGiaBan(req.getGiaBan());

            spct.setTrongLuong(req.getTrongLuong());

            spct.setTrangThai(req.getTrangThai() != null ? req.getTrangThai() : true);



            if (req.getHinhAnh() != null && !req.getHinhAnh().trim().isEmpty()) {

                String cleanImg = req.getHinhAnh().trim();

                com.example.datn.util.ImageValidator.validateBase64Image(cleanImg);

                String imgKey = sp.getId() + "_" + ms.getId();

                if (!savedImages.contains(imgKey)) {

                    savedImages.add(imgKey);

                    String colorName = ms.getTenMau() != null ? ms.getTenMau().trim() : "";

                    List<HinhAnhSanPham> existingImages = hinhAnhSanPhamRepository.findBySanPhamId(sp.getId());

                    HinhAnhSanPham existingColorImg = (existingImages != null) ? existingImages.stream()

                            .filter(img -> img.getTenAnh() != null && (

                                    img.getTenAnh().contains("COLOR_" + ms.getId()) ||

                                    (!colorName.isEmpty() && img.getTenAnh().toLowerCase().contains(colorName.toLowerCase()))

                            ))

                            .findFirst()

                            .orElse(null) : null;



                    if (existingColorImg != null) {

                        existingColorImg.setTenAnh("COLOR_" + ms.getId() + " - " + colorName);

                        existingColorImg.setDuongDan(cleanImg);

                        hinhAnhSanPhamRepository.save(existingColorImg);
                        hinhAnhCacheService.invalidate(sp.getId());

                    } else {

                        HinhAnhSanPham hasp = new HinhAnhSanPham();

                        hasp.setSanPham(sp);

                        hasp.setTenAnh("COLOR_" + ms.getId() + " - " + colorName);

                        hasp.setDuongDan(cleanImg);

                        hinhAnhSanPhamRepository.save(hasp);
                        hinhAnhCacheService.invalidate(sp.getId());

                    }

                }

            }



            list.add(spct);

        }

        List<SanPhamChiTiet> saved = sanPhamChiTietRepository.saveAll(list);

        return saved.stream().map(spct -> mapToResponse(spct)).collect(Collectors.toList());

    }



    @Override

    @Transactional

    public SanPhamChiTietResponse update(Long id, SanPhamChiTietRequest req) {

        SanPhamChiTiet spct = sanPhamChiTietRepository.findById(id)

                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy biến thể với ID: " + id));



        if (req.getSoLuong() != null) {

            if (req.getSoLuong() < 0 || req.getSoLuong() > 100000) {

                throw new IllegalArgumentException("Số lượng tồn phải từ 0 đến 100,000");

            }

            spct.setSoLuong(req.getSoLuong());

        }



        if (req.getGiaBan() != null) {

            if (req.getGiaBan().compareTo(new BigDecimal("1000")) < 0 || req.getGiaBan().compareTo(new BigDecimal("1000000000")) > 0) {

                throw new IllegalArgumentException("Giá bán phải từ 1,000 VNĐ đến 1,000,000,000 VNĐ");

            }

            if (req.getGiaBan().stripTrailingZeros().scale() > 0) {

                throw new IllegalArgumentException("Giá bán biến thể phải là số nguyên hợp lệ");

            }

            spct.setGiaBan(req.getGiaBan());

        }



        Long targetMauSacId = req.getIdMauSac() != null ? req.getIdMauSac() : (spct.getMauSac() != null ? spct.getMauSac().getId() : null);

        Long targetKichCoId = req.getIdKichCo() != null ? req.getIdKichCo() : (spct.getKichCo() != null ? spct.getKichCo().getId() : null);



        if (spct.getSanPham() != null && targetMauSacId != null && targetKichCoId != null) {

            boolean isDuplicate = sanPhamChiTietRepository.existsBySanPhamIdAndMauSacIdAndKichCoIdAndIdNot(

                    spct.getSanPham().getId(), targetMauSacId, targetKichCoId, id

            );

            if (isDuplicate) {

                MauSac ms = mauSacRepository.findById(targetMauSacId).orElse(null);

                KichCo kc = kichCoRepository.findById(targetKichCoId).orElse(null);

                String msName = ms != null && ms.getTenMau() != null ? ms.getTenMau() : "ID " + targetMauSacId;

                String kcName = kc != null && kc.getTenKichCo() != null ? kc.getTenKichCo() : "ID " + targetKichCoId;

                throw new IllegalArgumentException("Biến thể [Màu: " + msName + ", Kích cỡ: " + kcName + "] đã tồn tại cho sản phẩm này!");

            }

        }



        if (req.getIdKichCo() != null) {

            KichCo kc = kichCoRepository.findById(req.getIdKichCo())

                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy kích cỡ hợp lệ"));

            spct.setKichCo(kc);

        }

        if (req.getIdMauSac() != null) {

            MauSac ms = mauSacRepository.findById(req.getIdMauSac())

                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy màu sắc hợp lệ"));

            spct.setMauSac(ms);

        }

        if (req.getTrangThai() != null) {

            spct.setTrangThai(req.getTrangThai());

        }

        if (req.getTrongLuong() != null) {

            if (req.getTrongLuong().compareTo(BigDecimal.ZERO) < 0 || req.getTrongLuong().compareTo(new BigDecimal("10000")) > 0) {

                throw new IllegalArgumentException("Trọng lượng phải từ 0 đến 10,000 gram");

            }

            spct.setTrongLuong(req.getTrongLuong());

        }

        if (req.getMaChiTietSanPham() != null && !req.getMaChiTietSanPham().trim().isEmpty()) {
            String maMoi = req.getMaChiTietSanPham().trim();
            if (maMoi.length() > 50) {
                throw new IllegalArgumentException("Mã biến thể không được vượt quá 50 ký tự");
            }
            if (sanPhamChiTietRepository.existsByMaChiTietSanPhamAndIdNot(maMoi, id)) {
                throw new IllegalArgumentException("Mã biến thể '" + maMoi + "' đã tồn tại trong hệ thống");
            }
            spct.setMaChiTietSanPham(maMoi);
        }



        if (req.getHinhAnh() != null && !req.getHinhAnh().trim().isEmpty() && spct.getSanPham() != null) {

            String cleanImg = req.getHinhAnh().trim();

            com.example.datn.util.ImageValidator.validateBase64Image(cleanImg);

            MauSac currentMs = spct.getMauSac();

            Long colorId = currentMs != null ? currentMs.getId() : null;

            String colorName = currentMs != null && currentMs.getTenMau() != null ? currentMs.getTenMau().trim() : "";



            List<HinhAnhSanPham> existingImages = hinhAnhSanPhamRepository.findBySanPhamId(spct.getSanPham().getId());

            HinhAnhSanPham existingColorImg = (existingImages != null) ? existingImages.stream()

                    .filter(img -> img.getTenAnh() != null && colorId != null && (

                            img.getTenAnh().contains("COLOR_" + colorId) ||

                            (!colorName.isEmpty() && img.getTenAnh().toLowerCase().contains(colorName.toLowerCase()))

                    ))

                    .findFirst()

                    .orElse(null) : null;



            if (existingColorImg != null) {

                existingColorImg.setTenAnh("COLOR_" + colorId + " - " + colorName);

                existingColorImg.setDuongDan(cleanImg);

                hinhAnhSanPhamRepository.save(existingColorImg);
                hinhAnhCacheService.invalidate(spct.getSanPham().getId());

            } else {

                HinhAnhSanPham hasp = new HinhAnhSanPham();

                hasp.setSanPham(spct.getSanPham());

                hasp.setTenAnh(colorId != null ? ("COLOR_" + colorId + " - " + colorName) : ("DEFAULT_" + spct.getSanPham().getId()));

                hasp.setDuongDan(cleanImg);

                hinhAnhSanPhamRepository.save(hasp);
                hinhAnhCacheService.invalidate(spct.getSanPham().getId());

            }

        }



        SanPhamChiTiet saved = sanPhamChiTietRepository.save(spct);

        return mapToResponse(saved);

    }



    @Override

    @Transactional

    public SanPhamChiTietResponse toggleStatus(Long id) {

        SanPhamChiTiet item = sanPhamChiTietRepository.findById(id)

                .orElseThrow(() -> new RuntimeException("Không tìm thấy biến thể với ID: " + id));

        item.setTrangThai(item.getTrangThai() == null || !item.getTrangThai());

        SanPhamChiTiet saved = sanPhamChiTietRepository.save(item);

        return mapToResponse(saved);

    }



    @Override

    @Transactional

    public void delete(Long id) {

        SanPhamChiTiet item = sanPhamChiTietRepository.findById(id)

                .orElseThrow(() -> new RuntimeException("Không tìm thấy biến thể với ID: " + id));



        if (chiTietHoaDonRepository.existsBySanPhamChiTietId(id)) {

            throw new IllegalArgumentException("Không thể xóa biến thể đã có lịch sử hóa đơn bán hàng!");

        }



        sanPhamChiTietRepository.delete(item);

    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> aiVisualSearch(String imageBase64, String mimeType) {
        if (imageBase64 == null || imageBase64.isBlank()) {
            throw new IllegalArgumentException("Vui lòng chọn hình ảnh để tìm kiếm biến thể!");
        }

        Map<String, Object> aiRaw = geminiService.nhanDienGiayQuaHinhAnh(imageBase64, mimeType);
        Map<String, Object> ai = aiRaw != null ? aiRaw : Collections.emptyMap();

        String aiTenGoiY = safeTrim(ai.get("tenGoiY"));
        String aiThuongHieu = safeTrim(ai.get("thuongHieu"));
        String aiMauSac = safeTrim(ai.get("mauSac"));
        String aiKieuDang = safeTrim(ai.get("kieuDang"));
        String aiLoaiGiay = safeTrim(ai.get("loaiGiay"));
        String aiTuKhoa = safeTrim(ai.get("tuKhoa"));

        List<SanPhamChiTiet> allVariants = sanPhamChiTietRepository.findAllWithDetails();
        List<ScoredVariant> scored = new ArrayList<>();

        if (allVariants != null) {
            for (SanPhamChiTiet v : allVariants) {
                if (v == null || !Boolean.TRUE.equals(v.getTrangThai())) {
                    continue;
                }
                int score = 55;
                List<String> reasons = new ArrayList<>();
                SanPham sp = v.getSanPham();

                String spName = sp != null ? safeTrim(sp.getTenSanPham()) : "";
                if (!spName.isEmpty() && (containsIgnoreCase(spName, aiTenGoiY) || containsIgnoreCase(aiTenGoiY, spName)
                        || (!aiTuKhoa.isEmpty() && containsIgnoreCase(spName, aiTuKhoa)))) {
                    score += 15;
                    reasons.add("Dòng " + spName);
                }

                String colorName = v.getMauSac() != null ? safeTrim(v.getMauSac().getTenMau()) : "";
                if (!colorName.isEmpty() && (containsIgnoreCase(colorName, aiMauSac) || containsIgnoreCase(aiMauSac, colorName))) {
                    score += 15;
                    reasons.add("Màu " + colorName);
                }

                String brandName = (sp != null && sp.getThuongHieu() != null) ? safeTrim(sp.getThuongHieu().getTenThuongHieu()) : "";
                if (!brandName.isEmpty() && (containsIgnoreCase(brandName, aiThuongHieu) || containsIgnoreCase(aiThuongHieu, brandName))) {
                    score += 6;
                    reasons.add("Hãng " + brandName);
                }

                String styleName = (sp != null && sp.getKieuDang() != null) ? safeTrim(sp.getKieuDang().getTenKieuDang()) : "";
                if (!styleName.isEmpty() && (containsIgnoreCase(styleName, aiKieuDang) || containsIgnoreCase(aiKieuDang, styleName))) {
                    score += 4;
                    reasons.add("Dáng " + styleName);
                }

                String typeName = (sp != null && sp.getLoaiGiay() != null) ? safeTrim(sp.getLoaiGiay().getTenLoaiGiay()) : "";
                if (!typeName.isEmpty() && (containsIgnoreCase(typeName, aiLoaiGiay) || containsIgnoreCase(aiLoaiGiay, typeName))) {
                    score += 3;
                    reasons.add("Loại " + typeName);
                }

                scored.add(new ScoredVariant(v, Math.min(98, score), reasons.isEmpty() ? "Gợi ý tương đồng từ AI Vision" : String.join(" • ", reasons)));
            }
        }

        scored.sort(Comparator.comparingInt(ScoredVariant::score).reversed()
                .thenComparing(sv -> (sv.variant().getSoLuong() != null && sv.variant().getSoLuong() > 0) ? 0 : 1)
                .thenComparing(sv -> sv.variant().getId() != null ? sv.variant().getId() : Long.MAX_VALUE));

        List<Map<String, Object>> matchingVariants = new ArrayList<>();
        for (ScoredVariant sv : scored.stream().limit(8).toList()) {
            SanPhamChiTietResponse dto = mapToResponse(sv.variant());
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", dto.getId());
            item.put("idSanPham", dto.getIdSanPham());
            item.put("maSp", dto.getMaSp());
            item.put("tenSp", dto.getTenSp());
            item.put("maCtsp", dto.getMaCtsp());
            item.put("color", dto.getColor());
            item.put("size", dto.getSize());
            item.put("price", dto.getPrice());
            item.put("stock", dto.getStock());
            item.put("img", dto.getImg());
            item.put("matchScore", sv.score());
            item.put("matchReason", sv.reason());
            matchingVariants.add(item);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("tenGoiY", aiTenGoiY.isEmpty() ? "Sneaker" : aiTenGoiY);
        result.put("thuongHieu", aiThuongHieu.isEmpty() ? "PolyShoes" : aiThuongHieu);
        result.put("mauSac", aiMauSac.isEmpty() ? "Đa màu" : aiMauSac);
        result.put("kieuDang", aiKieuDang.isEmpty() ? "Cổ thấp" : aiKieuDang);
        result.put("loaiGiay", aiLoaiGiay.isEmpty() ? "Sneaker" : aiLoaiGiay);
        result.put("doiTuong", safeTrim(ai.get("doiTuong")).isEmpty() ? "Unisex" : safeTrim(ai.get("doiTuong")));
        result.put("tomTat", safeTrim(ai.get("tomTat")));
        result.put("tuKhoa", aiTuKhoa.isEmpty() ? aiTenGoiY : aiTuKhoa);
        result.put("matchingVariants", matchingVariants);
        return result;
    }

    private static String safeTrim(Object val) {
        return val == null ? "" : String.valueOf(val).trim();
    }

    private static boolean containsIgnoreCase(String source, String candidate) {
        if (source == null || source.isEmpty() || candidate == null || candidate.isEmpty()) {
            return false;
        }
        return source.toLowerCase().contains(candidate.toLowerCase());
    }

    private record ScoredVariant(SanPhamChiTiet variant, int score, String reason) {
    }



    private SanPhamChiTietResponse mapToResponse(SanPhamChiTiet spct) {

        Map<Long, GiaKhuyenMai> giaMap = giaService.tinhGia(List.of(spct));

        return mapToResponse(spct, giaMap.get(spct.getId()));

    }



    private SanPhamChiTietResponse mapToResponse(SanPhamChiTiet spct, GiaKhuyenMai gkm) {

        List<HinhAnhSanPham> images = null;

        if (spct != null && spct.getSanPham() != null && spct.getSanPham().getId() != null) {

            images = hinhAnhCacheService.getImagesBySanPhamId(spct.getSanPham().getId());

        }

        return mapToResponse(spct, gkm, images);

    }



    private SanPhamChiTietResponse mapToResponse(SanPhamChiTiet spct, GiaKhuyenMai gkm, List<HinhAnhSanPham> images) {
        int heldQty = (spct != null && spct.getId() != null && posStockHoldService != null)
                ? posStockHoldService.getHeldQty(spct.getId())
                : 0;
        return mapToResponse(spct, gkm, images, heldQty);
    }

    private SanPhamChiTietResponse mapToResponse(SanPhamChiTiet spct, GiaKhuyenMai gkm, List<HinhAnhSanPham> images, int heldQty) {

        String colorHex = "#64748b";

        String colorName = "Mặc định";

        if (spct.getMauSac() != null) {

            colorName = spct.getMauSac().getTenMau() != null ? spct.getMauSac().getTenMau() : "Mặc định";

            if (spct.getMauSac().getMoTa() != null && spct.getMauSac().getMoTa().startsWith("#")) {

                colorHex = spct.getMauSac().getMoTa();

            }

        }



        String sizeName = "Standard";

        if (spct.getKichCo() != null) {

            sizeName = spct.getKichCo().getTenKichCo() != null ? spct.getKichCo().getTenKichCo() : "Standard";

        }



        String imgUrl = null;

        if (spct.getSanPham() != null) {

            if (images != null && !images.isEmpty()) {

                if (spct.getMauSac() != null) {

                    Long colorId = spct.getMauSac().getId();

                    String cName = spct.getMauSac().getTenMau();



                    imgUrl = images.stream()

                            .filter(img -> img.getTenAnh() != null && (

                                    (colorId != null && img.getTenAnh().contains("COLOR_" + colorId)) ||

                                    (cName != null && img.getTenAnh().toLowerCase().contains(cName.toLowerCase()))

                            ))

                            .map(HinhAnhSanPham::getDuongDan)

                            .findFirst()

                            .orElse(null);

                }



                if (imgUrl == null) {

                    imgUrl = images.get(0).getDuongDan();

                }

            }

        }



        int rawStock = spct.getSoLuong() != null ? spct.getSoLuong() : 0;
        int stockVal = Math.max(0, rawStock - Math.max(0, heldQty));

        String trangThaiTonKho;

        if (spct.getTrangThai() != null && !spct.getTrangThai()) {

            trangThaiTonKho = "Ngừng bán";

        } else if (stockVal == 0) {

            trangThaiTonKho = "Hết hàng";

        } else if (stockVal < 5) {

            trangThaiTonKho = "Sắp hết hàng";

        } else {

            trangThaiTonKho = "Đang bán";

        }



        String discountStr = "-";

        BigDecimal giaSauGiam = spct.getGiaBan();

        BigDecimal phanTram = null;

        if (gkm != null && gkm.phanTramGiam() != null && gkm.phanTramGiam().compareTo(BigDecimal.ZERO) > 0) {

            phanTram = gkm.phanTramGiam();

            discountStr = "-" + phanTram.stripTrailingZeros().toPlainString() + "%";

            giaSauGiam = gkm.giaSauGiam();

        }



        com.example.datn.entity.SanPham sp = spct.getSanPham();



        return SanPhamChiTietResponse.builder()

                .id(spct.getId())

                .idSanPham(sp != null ? sp.getId() : null)

                .maSp(sp != null ? sp.getMaSanPham() : "SP001")

                .tenSp(sp != null ? sp.getTenSanPham() : "Sản phẩm")

                .maCtsp(spct.getMaChiTietSanPham() != null ? spct.getMaChiTietSanPham() : ("CTSP" + spct.getId()))

                .idMauSac(spct.getMauSac() != null ? spct.getMauSac().getId() : null)

                .color(colorName)

                .colorHex(colorHex)

                .idKichCo(spct.getKichCo() != null ? spct.getKichCo().getId() : null)

                .size(sizeName)

                .stock(stockVal)

                .dbStock(rawStock)

                .price(spct.getGiaBan())

                .discount(discountStr)

                .giaSauGiam(giaSauGiam)

                .phanTramGiam(phanTram)

                .trangThai(spct.getTrangThai() != null ? spct.getTrangThai() : true)

                .trangThaiTonKho(trangThaiTonKho)

                .img(imgUrl)

                .ngayTao(spct.getNgayTao())

                .trongLuong(spct.getTrongLuong())

                .tenThuongHieu(sp != null && sp.getThuongHieu() != null ? sp.getThuongHieu().getTenThuongHieu() : null)

                .tenLoaiGiay(sp != null && sp.getLoaiGiay() != null ? sp.getLoaiGiay().getTenLoaiGiay() : null)

                .chatLieu(sp != null && sp.getChatLieu() != null ? sp.getChatLieu().getTenChatLieu() : null)

                .kieuDang(sp != null && sp.getKieuDang() != null ? sp.getKieuDang().getTenKieuDang() : null)

                .xuatXu(sp != null && sp.getXuatXu() != null ? sp.getXuatXu().getTenXuatXu() : null)

                .doiTuong(sp != null ? sp.getDoiTuong() : null)

                .tinhNang(sp != null ? sp.getTinhNang() : null)

                .moTa(sp != null ? sp.getMoTa() : null)

                .build();

    }

}

