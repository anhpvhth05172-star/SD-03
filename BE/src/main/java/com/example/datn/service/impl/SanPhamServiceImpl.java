package com.example.datn.service.impl;

import com.example.datn.dto.SanPham.SanPhamRequest;
import com.example.datn.dto.SanPham.SanPhamResponse;
import com.example.datn.dto.SanPham.SmartProductSaveRequest;
import com.example.datn.dto.SanPham.SmartProductSaveResponse;
import com.example.datn.dto.SanPham.SmartProductSaveRequest.BienTheItem;
import com.example.datn.dto.SanPham.SmartProductSaveResponse.MergePreviewItem;
import com.example.datn.entity.ChatLieu;
import com.example.datn.entity.KieuDang;
import com.example.datn.entity.LoaiGiay;
import com.example.datn.entity.SanPham;
import com.example.datn.entity.ThuongHieu;
import com.example.datn.entity.XuatXu;
import com.example.datn.entity.MauSac;
import com.example.datn.entity.KichCo;
import com.example.datn.repository.ChatLieuRepository;
import com.example.datn.repository.KieuDangRepository;
import com.example.datn.repository.LoaiGiayRepository;
import com.example.datn.dto.SanPham.SanPhamLuaChonDTO;
import com.example.datn.repository.SanPhamRepository;
import com.example.datn.dto.DotGiamGia.GiaKhuyenMai;
import com.example.datn.repository.*;
import com.example.datn.service.SanPhamService;
import com.example.datn.service.impls.GiaService;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SanPhamServiceImpl implements SanPhamService {

    private final SanPhamRepository sanPhamRepository;
    private final SanPhamChiTietRepository sanPhamChiTietRepository;
    private final ChiTietHoaDonRepository chiTietHoaDonRepository;
    private final XuatXuRepository xuatXuRepository;
    private final ThuongHieuRepository thuongHieuRepository;
    private final ChatLieuRepository chatLieuRepository;
    private final KieuDangRepository kieuDangRepository;
    private final LoaiGiayRepository loaiGiayRepository;
    private final HinhAnhSanPhamRepository hinhAnhSanPhamRepository;
    private final com.example.datn.service.HinhAnhCacheService hinhAnhCacheService;
    private final MauSacRepository mauSacRepository;
    private final KichCoRepository kichCoRepository;
    private final GiaService giaService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.datn.service.PosStockHoldService posStockHoldService;

    @org.springframework.context.event.EventListener(org.springframework.boot.context.event.ApplicationReadyEvent.class)
    public void ensureHinhAnhColumnCapacity() {
        if (jdbcTemplate == null) return;
        try {
            jdbcTemplate.execute("""
                IF COL_LENGTH('dbo.hinh_anh_san_pham', 'duong_dan') IS NOT NULL
                    ALTER TABLE dbo.hinh_anh_san_pham ALTER COLUMN duong_dan NVARCHAR(MAX) NULL;
                IF COL_LENGTH('dbo.hinh_anh_san_pham', 'ten_anh') IS NOT NULL
                    ALTER TABLE dbo.hinh_anh_san_pham ALTER COLUMN ten_anh NVARCHAR(255) NULL;
                IF COL_LENGTH('dbo.hinh_anh_san_pham', 'id_san_pham_chi_tiet') IS NOT NULL
                    ALTER TABLE dbo.hinh_anh_san_pham ALTER COLUMN id_san_pham_chi_tiet BIGINT NULL;
                """);
        } catch (Exception ignored) {
        }
    }

    private void saveOrUpdateProductImage(SanPham sp, String rawImg) {
        if (sp == null || rawImg == null || rawImg.trim().isEmpty()) {
            return;
        }
        String cleanImg = rawImg.trim();
        com.example.datn.util.ImageValidator.validateBase64Image(cleanImg);
        List<com.example.datn.entity.HinhAnhSanPham> existing = hinhAnhCacheService.getImagesBySanPhamId(sp.getId());
        com.example.datn.entity.HinhAnhSanPham defaultImg = (existing != null) ? existing.stream()
                .filter(img -> img.getTenAnh() == null || !img.getTenAnh().startsWith("COLOR_"))
                .findFirst()
                .orElse(existing.isEmpty() ? null : existing.get(0)) : null;
        if (defaultImg != null) {
            defaultImg.setDuongDan(cleanImg);
            if (defaultImg.getTenAnh() == null || defaultImg.getTenAnh().isBlank()) {
                defaultImg.setTenAnh("DEFAULT_" + sp.getId());
            }
            hinhAnhSanPhamRepository.save(defaultImg);
        } else {
            com.example.datn.entity.HinhAnhSanPham hasp = new com.example.datn.entity.HinhAnhSanPham();
            hasp.setSanPham(sp);
            hasp.setTenAnh("DEFAULT_" + sp.getId());
            hasp.setDuongDan(cleanImg);
            hinhAnhSanPhamRepository.save(hasp);
        }
        hinhAnhCacheService.invalidate(sp.getId());
    }

    /** Tiêu đề mẫu của tệp import sản phẩm (14 cột, đọc theo đúng thứ tự). */
    private static final String[] TIEU_DE_MAU_SANPHAM = {
        "STT", "Tên sản phẩm (*)", "Thương hiệu (*)", "Loại giày (*)",
        "Chất liệu (*)", "Kiểu dáng (*)", "Xuất xứ (*)", "Đối tượng",
        "Màu sắc (*)", "Kích cỡ (*)", "Số lượng (*)", "Giá bán (VNĐ) (*)",
        "Tính năng", "Mô tả"
    };

    /** Chuỗi chuẩn hóa (không dấu, viết thường) mà mỗi cột tiêu đề phải bắt đầu bằng. */
    private static final String[] KY_MON_TIEU_DE_SANPHAM = {
        "stt", "ten san pham", "thuong hieu", "loai giay", "chat lieu",
        "kieu dang", "xuat xu", "doi tuong", "mau sac", "kich co",
        "so luong", "gia ban", "tinh nang", "mo ta"
    };

    @Override
    public List<SanPhamLuaChonDTO> getDanhSachLuaChon() {
        return sanPhamRepository.findAllForDropdown();
    }

    @Override
    public Page<SanPhamResponse> getAll(int page, int size, String keyword, Long idThuongHieu, Long idLoaiGiay, Long idChatLieu, Long idKieuDang, Long idXuatXu, String doiTuong, Boolean trangThai) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id"));
        Page<SanPham> sanPhamPage = sanPhamRepository.filterSanPhams(
                keyword != null && !keyword.trim().isEmpty() ? keyword.trim() : null,
                idThuongHieu,
                idLoaiGiay,
                idChatLieu,
                idKieuDang,
                idXuatXu,
                doiTuong != null && !doiTuong.trim().isEmpty() ? doiTuong.trim() : null,
                trangThai,
                pageable
        );

        List<SanPham> content = sanPhamPage.getContent();
        if (content.isEmpty()) {
            return Page.empty(pageable);
        }

        List<Long> spIds = content.stream().map(SanPham::getId).filter(Objects::nonNull).toList();
        List<com.example.datn.entity.SanPhamChiTiet> allVariants = sanPhamChiTietRepository.findBySanPhamIdIn(spIds);
        Map<Long, List<com.example.datn.entity.SanPhamChiTiet>> variantsBySpId = allVariants.stream()
                .filter(v -> v.getSanPham() != null && v.getSanPham().getId() != null)
                .collect(Collectors.groupingBy(v -> v.getSanPham().getId()));

        Map<Long, GiaKhuyenMai> allGiaMap = giaService.tinhGia(allVariants);

        Map<Long, List<com.example.datn.entity.HinhAnhSanPham>> imagesBySpId = hinhAnhCacheService.getImagesBySanPhamIdIn(spIds);
        Map<Long, Integer> heldMap = posStockHoldService != null
                ? posStockHoldService.getAllHeldQtyMap(null)
                : Collections.emptyMap();

        return sanPhamPage.map(sp -> mapToResponseBatch(
                sp,
                variantsBySpId.getOrDefault(sp.getId(), Collections.emptyList()),
                allGiaMap,
                imagesBySpId.getOrDefault(sp.getId(), Collections.emptyList()),
                heldMap
        ));
    }

    @Override
    @Transactional(readOnly = true)
    public List<SanPhamResponse> getBanChay(int limit) {
        int safeLimit = Math.min(Math.max(limit, 1), 20);
        Map<Long, Long> soldMap = new LinkedHashMap<>();
        List<Object[]> topRows = chiTietHoaDonRepository.findTopSellingSanPhamIds(PageRequest.of(0, safeLimit));
        for (Object[] row : topRows) {
            if (row[0] != null) {
                Long spId = ((Number) row[0]).longValue();
                Long soldQty = row[1] != null ? ((Number) row[1]).longValue() : 0L;
                soldMap.put(spId, soldQty);
            }
        }
        if (soldMap.size() < safeLimit) {
            List<SanPham> newest = sanPhamRepository
                    .filterSanPhams(null, null, null, null, null, null, null, true,
                            PageRequest.of(0, safeLimit, Sort.by(Sort.Direction.DESC, "id")))
                    .getContent();
            for (SanPham sp : newest) {
                if (sp.getId() != null && !soldMap.containsKey(sp.getId())) {
                    soldMap.put(sp.getId(), 0L);
                    if (soldMap.size() >= safeLimit) {
                        break;
                    }
                }
            }
        }
        if (soldMap.isEmpty()) {
            return List.of();
        }
        List<Long> orderedIds = new ArrayList<>(soldMap.keySet());
        Map<Long, SanPham> spMap = sanPhamRepository.findAllById(orderedIds).stream()
                .filter(sp -> sp.getId() != null && Boolean.TRUE.equals(sp.getTrangThai()))
                .collect(Collectors.toMap(SanPham::getId, sp -> sp, (a, b) -> a));

        List<Long> validIds = orderedIds.stream().filter(spMap::containsKey).toList();
        if (validIds.isEmpty()) {
            return List.of();
        }

        List<com.example.datn.entity.SanPhamChiTiet> allVariants = sanPhamChiTietRepository.findBySanPhamIdIn(validIds);
        Map<Long, List<com.example.datn.entity.SanPhamChiTiet>> variantsBySpId = allVariants.stream()
                .filter(v -> v.getSanPham() != null && v.getSanPham().getId() != null)
                .collect(Collectors.groupingBy(v -> v.getSanPham().getId()));
        Map<Long, GiaKhuyenMai> allGiaMap = giaService.tinhGia(allVariants);
        Map<Long, List<com.example.datn.entity.HinhAnhSanPham>> imagesBySpId = hinhAnhCacheService.getImagesBySanPhamIdIn(validIds);
        Map<Long, Integer> heldMap = posStockHoldService != null
                ? posStockHoldService.getAllHeldQtyMap(null)
                : Collections.emptyMap();

        List<SanPhamResponse> responses = new ArrayList<>(validIds.size());
        for (Long id : validIds) {
            SanPham sp = spMap.get(id);
            SanPhamResponse dto = mapToResponseBatch(
                    sp,
                    variantsBySpId.getOrDefault(id, Collections.emptyList()),
                    allGiaMap,
                    imagesBySpId.getOrDefault(id, Collections.emptyList()),
                    heldMap
            );
            dto.setTongDaBan(soldMap.getOrDefault(id, 0L));
            responses.add(dto);
        }
        return responses;
    }

    @Override
    public SanPhamResponse getById(Long id) {
        SanPham sanPham = sanPhamRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy sản phẩm với ID: " + id));
        return mapToResponse(sanPham);
    }

    @Override
    @Transactional
    public SanPhamResponse create(SanPhamRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Thông tin sản phẩm không được để trống");
        }
        String name = chuanHoaTenSanPham(request.getTenSanPham());
        validateThongTinBoSungSanPham(request.getDoiTuong(), request.getTinhNang());
        if (sanPhamRepository.existsByTenSanPhamIgnoreCase(name)) {
            throw new IllegalArgumentException("Tên sản phẩm đã tồn tại trong hệ thống");
        }

        XuatXu xuatXu = xuatXuRepository.findById(request.getIdXuatXu())
                .orElseThrow(() -> new IllegalArgumentException("Vui lòng chọn Xuất xứ hợp lệ"));
        ThuongHieu thuongHieu = thuongHieuRepository.findById(request.getIdThuongHieu())
                .orElseThrow(() -> new IllegalArgumentException("Vui lòng chọn Thương hiệu hợp lệ"));
        ChatLieu chatLieu = chatLieuRepository.findById(request.getIdChatLieu())
                .orElseThrow(() -> new IllegalArgumentException("Vui lòng chọn Chất liệu hợp lệ"));
        KieuDang kieuDang = kieuDangRepository.findById(request.getIdKieuDang())
                .orElseThrow(() -> new IllegalArgumentException("Vui lòng chọn Kiểu dáng hợp lệ"));
        LoaiGiay loaiGiay = loaiGiayRepository.findById(request.getIdLoaiGiay())
                .orElseThrow(() -> new IllegalArgumentException("Vui lòng chọn Loại giày hợp lệ"));

        SanPham sanPham = new SanPham();
        sanPham.setTenSanPham(name);
        sanPham.setMaSanPham(generateProductCode());
        sanPham.setXuatXu(xuatXu);
        sanPham.setThuongHieu(thuongHieu);
        sanPham.setChatLieu(chatLieu);
        sanPham.setKieuDang(kieuDang);
        sanPham.setLoaiGiay(loaiGiay);
        sanPham.setDoiTuong(request.getDoiTuong() != null ? request.getDoiTuong().trim() : null);
        sanPham.setTinhNang(request.getTinhNang() != null ? request.getTinhNang().trim() : null);
        sanPham.setMoTa(request.getMoTa());
        sanPham.setTrangThai(request.getTrangThai() != null ? request.getTrangThai() : true);
        sanPham.setNgayTao(LocalDateTime.now());
        sanPham.setNgayCapNhat(LocalDateTime.now());

        SanPham saved = sanPhamRepository.save(sanPham);
        String reqImg = (request.getHinhAnh() != null && !request.getHinhAnh().trim().isEmpty())
                ? request.getHinhAnh()
                : request.getHinhAnhDaiDien();
        saveOrUpdateProductImage(saved, reqImg);
        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public SanPhamResponse update(Long id, SanPhamRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Thông tin sản phẩm không được để trống");
        }
        SanPham sanPham = sanPhamRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy sản phẩm với ID: " + id));

        String name = chuanHoaTenSanPham(request.getTenSanPham());
        validateThongTinBoSungSanPham(request.getDoiTuong(), request.getTinhNang());
        if (sanPhamRepository.existsByTenSanPhamIgnoreCaseAndIdNot(name, id)) {
            throw new IllegalArgumentException("Tên sản phẩm đã tồn tại trong hệ thống");
        }

        XuatXu xuatXu = xuatXuRepository.findById(request.getIdXuatXu())
                .orElseThrow(() -> new IllegalArgumentException("Vui lòng chọn Xuất xứ hợp lệ"));
        ThuongHieu thuongHieu = thuongHieuRepository.findById(request.getIdThuongHieu())
                .orElseThrow(() -> new IllegalArgumentException("Vui lòng chọn Thương hiệu hợp lệ"));
        ChatLieu chatLieu = chatLieuRepository.findById(request.getIdChatLieu())
                .orElseThrow(() -> new IllegalArgumentException("Vui lòng chọn Chất liệu hợp lệ"));
        KieuDang kieuDang = kieuDangRepository.findById(request.getIdKieuDang())
                .orElseThrow(() -> new IllegalArgumentException("Vui lòng chọn Kiểu dáng hợp lệ"));
        LoaiGiay loaiGiay = loaiGiayRepository.findById(request.getIdLoaiGiay())
                .orElseThrow(() -> new IllegalArgumentException("Vui lòng chọn Loại giày hợp lệ"));

        sanPham.setTenSanPham(name);
        sanPham.setXuatXu(xuatXu);
        sanPham.setThuongHieu(thuongHieu);
        sanPham.setChatLieu(chatLieu);
        sanPham.setKieuDang(kieuDang);
        sanPham.setLoaiGiay(loaiGiay);
        sanPham.setDoiTuong(request.getDoiTuong() != null ? request.getDoiTuong().trim() : null);
        sanPham.setTinhNang(request.getTinhNang() != null ? request.getTinhNang().trim() : null);
        sanPham.setMoTa(request.getMoTa());
        if (request.getTrangThai() != null) {
            sanPham.setTrangThai(request.getTrangThai());
        }
        sanPham.setNgayCapNhat(LocalDateTime.now());

        SanPham updated = sanPhamRepository.save(sanPham);
        String reqImg = (request.getHinhAnh() != null && !request.getHinhAnh().trim().isEmpty())
                ? request.getHinhAnh()
                : request.getHinhAnhDaiDien();
        saveOrUpdateProductImage(updated, reqImg);
        return mapToResponse(updated);
    }

    private String chuanHoaTenSanPham(String rawTen) {
        String name = rawTen != null ? rawTen.trim().replaceAll("\\s+", " ") : "";
        if (name.isEmpty()) {
            throw new IllegalArgumentException("Tên sản phẩm không được để trống");
        }
        if (name.length() > 200) {
            throw new IllegalArgumentException("Tên sản phẩm tối đa 200 ký tự");
        }
        return name;
    }

    private void validateThongTinBoSungSanPham(String doiTuong, String tinhNang) {
        if (doiTuong != null && doiTuong.trim().length() > 100) {
            throw new IllegalArgumentException("Đối tượng sử dụng tối đa 100 ký tự");
        }
        if (tinhNang != null && tinhNang.trim().length() > 1000) {
            throw new IllegalArgumentException("Tính năng nổi bật tối đa 1000 ký tự");
        }
    }

    @Override
    @Transactional
    public SanPhamResponse toggleStatus(Long id) {
        SanPham sanPham = sanPhamRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy sản phẩm với ID: " + id));
        sanPham.setTrangThai(!sanPham.getTrangThai());
        sanPham.setNgayCapNhat(LocalDateTime.now());
        SanPham updated = sanPhamRepository.save(sanPham);
        return mapToResponse(updated);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        SanPham sanPham = sanPhamRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy sản phẩm với ID: " + id));

        if (chiTietHoaDonRepository.existsBySanPhamChiTiet_SanPham_Id(id)) {
            throw new IllegalArgumentException("Không thể xóa sản phẩm đã có lịch sử hóa đơn hoặc giao dịch bán hàng!");
        }

        hinhAnhSanPhamRepository.deleteBySanPhamId(id);
        hinhAnhCacheService.invalidate(id);

        sanPhamChiTietRepository.deleteBySanPhamId(id);

        sanPhamRepository.delete(sanPham);
    }

    private String generateProductCode() {
        Optional<SanPham> latestOpt = sanPhamRepository.findFirstByOrderByIdDesc();
        long nextId = latestOpt.map(sp -> sp.getId() + 1).orElse(1L);
        String code = String.format("SP%03d", nextId);
        int count = 1;
        while (sanPhamRepository.existsByMaSanPhamIgnoreCase(code)) {
            code = String.format("SP%03d", nextId + count);
            count++;
        }
        return code;
    }

    private SanPhamResponse mapToResponse(SanPham sp) {
        List<com.example.datn.entity.SanPhamChiTiet> variants = sanPhamChiTietRepository.findBySanPhamId(sp.getId());
        Map<Long, GiaKhuyenMai> giaMap = giaService.tinhGia(variants);
        List<com.example.datn.entity.HinhAnhSanPham> images = hinhAnhCacheService.getImagesBySanPhamId(sp.getId());
        return mapToResponseBatch(sp, variants, giaMap, images);
    }

    private SanPhamResponse mapToResponseBatch(
            SanPham sp,
            List<com.example.datn.entity.SanPhamChiTiet> variants,
            Map<Long, GiaKhuyenMai> giaMap,
            List<com.example.datn.entity.HinhAnhSanPham> images) {
        Map<Long, Integer> heldMap = posStockHoldService != null
                ? posStockHoldService.getAllHeldQtyMap(null)
                : Collections.emptyMap();
        return mapToResponseBatch(sp, variants, giaMap, images, heldMap);
    }

    private SanPhamResponse mapToResponseBatch(
            SanPham sp,
            List<com.example.datn.entity.SanPhamChiTiet> variants,
            Map<Long, GiaKhuyenMai> giaMap,
            List<com.example.datn.entity.HinhAnhSanPham> images,
            Map<Long, Integer> heldMap) {

        int totalQty = variants.stream()
                .mapToInt(v -> {
                    int raw = v.getSoLuong() != null ? v.getSoLuong() : 0;
                    int held = v.getId() != null && heldMap != null ? heldMap.getOrDefault(v.getId(), 0) : 0;
                    return Math.max(0, raw - Math.max(0, held));
                })
                .sum();
        java.math.BigDecimal minPrice = variants.stream()
                .map(com.example.datn.entity.SanPhamChiTiet::getGiaBan)
                .filter(java.util.Objects::nonNull)
                .min(java.math.BigDecimal::compareTo)
                .orElse(java.math.BigDecimal.ZERO);
        java.math.BigDecimal maxPrice = variants.stream()
                .map(com.example.datn.entity.SanPhamChiTiet::getGiaBan)
                .filter(java.util.Objects::nonNull)
                .max(java.math.BigDecimal::compareTo)
                .orElse(java.math.BigDecimal.ZERO);

        java.math.BigDecimal maxPhanTram = null;
        java.math.BigDecimal minGiaSauGiam = null;
        java.math.BigDecimal maxGiaSauGiam = null;

        for (com.example.datn.entity.SanPhamChiTiet v : variants) {
            GiaKhuyenMai gkm = giaMap.get(v.getId());
            if (gkm != null) {
                if (gkm.phanTramGiam() != null) {
                    if (maxPhanTram == null || gkm.phanTramGiam().compareTo(maxPhanTram) > 0) {
                        maxPhanTram = gkm.phanTramGiam();
                    }
                }
                if (gkm.giaSauGiam() != null) {
                    if (minGiaSauGiam == null || gkm.giaSauGiam().compareTo(minGiaSauGiam) < 0) {
                        minGiaSauGiam = gkm.giaSauGiam();
                    }
                    if (maxGiaSauGiam == null || gkm.giaSauGiam().compareTo(maxGiaSauGiam) > 0) {
                        maxGiaSauGiam = gkm.giaSauGiam();
                    }
                }
            }
        }

        if (minGiaSauGiam == null) minGiaSauGiam = minPrice;
        if (maxGiaSauGiam == null) maxGiaSauGiam = maxPrice;

        String discountStr = "-";
        if (maxPhanTram != null && maxPhanTram.compareTo(java.math.BigDecimal.ZERO) > 0) {
            discountStr = "-" + maxPhanTram.stripTrailingZeros().toPlainString() + "%";
        }

        String hinhAnhDaiDien = null;
        if (images != null && !images.isEmpty()) {
            hinhAnhDaiDien = images.stream()
                    .filter(img -> img.getTenAnh() != null && img.getTenAnh().startsWith("DEFAULT_"))
                    .map(com.example.datn.entity.HinhAnhSanPham::getDuongDan)
                    .findFirst()
                    .orElse(images.get(0).getDuongDan());
        }

        return SanPhamResponse.builder()
                .id(sp.getId())
                .maSanPham(sp.getMaSanPham())
                .tenSanPham(sp.getTenSanPham())
                .idXuatXu(sp.getXuatXu() != null ? sp.getXuatXu().getId() : null)
                .tenXuatXu(sp.getXuatXu() != null ? sp.getXuatXu().getTenXuatXu() : null)
                .idThuongHieu(sp.getThuongHieu() != null ? sp.getThuongHieu().getId() : null)
                .tenThuongHieu(sp.getThuongHieu() != null ? sp.getThuongHieu().getTenThuongHieu() : null)
                .idChatLieu(sp.getChatLieu() != null ? sp.getChatLieu().getId() : null)
                .tenChatLieu(sp.getChatLieu() != null ? sp.getChatLieu().getTenChatLieu() : null)
                .idKieuDang(sp.getKieuDang() != null ? sp.getKieuDang().getId() : null)
                .tenKieuDang(sp.getKieuDang() != null ? sp.getKieuDang().getTenKieuDang() : null)
                .idLoaiGiay(sp.getLoaiGiay() != null ? sp.getLoaiGiay().getId() : null)
                .tenLoaiGiay(sp.getLoaiGiay() != null ? sp.getLoaiGiay().getTenLoaiGiay() : null)
                .doiTuong(sp.getDoiTuong())
                .tinhNang(sp.getTinhNang())
                .moTa(sp.getMoTa())
                .soLuong(totalQty)
                .giaBan(minPrice)
                .giaBanMin(minPrice)
                .giaBanMax(maxPrice)
                .discount(discountStr)
                .giaSauGiamMin(minGiaSauGiam)
                .giaSauGiamMax(maxGiaSauGiam)
                .hinhAnhDaiDien(hinhAnhDaiDien)
                .trangThai(sp.getTrangThai())
                .ngayTao(sp.getNgayTao())
                .ngayCapNhat(sp.getNgayCapNhat())
                .build();
    }

    @Override
    @Transactional
    public SmartProductSaveResponse smartSave(SmartProductSaveRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Thông tin sản phẩm không được để trống");
        }
        String normalizedName = chuanHoaTenSanPham(request.getTenSanPham());
        validateThongTinBoSungSanPham(request.getDoiTuong(), request.getTinhNang());

        XuatXu xuatXu = xuatXuRepository.findById(request.getIdXuatXu())
                .orElseThrow(() -> new IllegalArgumentException("Vui lòng chọn Xuất xứ hợp lệ"));
        ThuongHieu thuongHieu = thuongHieuRepository.findById(request.getIdThuongHieu())
                .orElseThrow(() -> new IllegalArgumentException("Vui lòng chọn Thương hiệu hợp lệ"));
        ChatLieu chatLieu = chatLieuRepository.findById(request.getIdChatLieu())
                .orElseThrow(() -> new IllegalArgumentException("Vui lòng chọn Chất liệu hợp lệ"));
        KieuDang kieuDang = kieuDangRepository.findById(request.getIdKieuDang())
                .orElseThrow(() -> new IllegalArgumentException("Vui lòng chọn Kiểu dáng hợp lệ"));
        LoaiGiay loaiGiay = loaiGiayRepository.findById(request.getIdLoaiGiay())
                .orElseThrow(() -> new IllegalArgumentException("Vui lòng chọn Loại giày hợp lệ"));

        String productImg = (request.getHinhAnh() != null && !request.getHinhAnh().trim().isEmpty())
                ? request.getHinhAnh().trim()
                : (request.getHinhAnhDaiDien() != null && !request.getHinhAnhDaiDien().trim().isEmpty() ? request.getHinhAnhDaiDien().trim() : null);
        if (productImg != null) {
            com.example.datn.util.ImageValidator.validateBase64Image(productImg);
        }

        validateBienTheItems(request.getBienThes());

        Optional<SanPham> existingSpOpt = sanPhamRepository.findByTenSanPhamIgnoreCase(normalizedName);

        // Case 1: Sản phẩm đã tồn tại trong hệ thống
        if (existingSpOpt.isPresent()) {
            SanPham existingSp = existingSpOpt.get();

            // Nếu chưa xác nhận merge (confirmMerge == false) -> Trả về danh sách so sánh đối chiếu để FE hiện popup Confirm
            if (!Boolean.TRUE.equals(request.getConfirmMerge())) {
                List<MergePreviewItem> previewItems = new java.util.ArrayList<>();
                
                if (request.getBienThes() != null) {
                    for (BienTheItem item : request.getBienThes()) {
                        com.example.datn.entity.MauSac ms = mauSacRepository.findById(item.getIdMauSac()).orElse(null);
                        com.example.datn.entity.KichCo kc = kichCoRepository.findById(item.getIdKichCo()).orElse(null);

                        Optional<com.example.datn.entity.SanPhamChiTiet> spctOpt = 
                                sanPhamChiTietRepository.findBySanPhamIdAndMauSacIdAndKichCoId(existingSp.getId(), item.getIdMauSac(), item.getIdKichCo());

                        boolean isExisting = spctOpt.isPresent();
                        int currentStock = isExisting && spctOpt.get().getSoLuong() != null ? spctOpt.get().getSoLuong() : 0;
                        int addedStock = item.getSoLuong() != null ? item.getSoLuong() : 0;
                        int totalStock = currentStock + addedStock;
                        java.math.BigDecimal oldPrice = isExisting ? spctOpt.get().getGiaBan() : null;
                        java.math.BigDecimal newPrice = item.getGiaBan();

                        previewItems.add(MergePreviewItem.builder()
                                .idMauSac(item.getIdMauSac())
                                .tenMau(ms != null ? ms.getTenMau() : "Màu #" + item.getIdMauSac())
                                .maMau(ms != null ? ms.getMaMau() : null)
                                .idKichCo(item.getIdKichCo())
                                .tenKichCo(kc != null ? kc.getTenKichCo() : "Size #" + item.getIdKichCo())
                                .isExisting(isExisting)
                                .currentStock(currentStock)
                                .addedStock(addedStock)
                                .totalStock(totalStock)
                                .oldPrice(oldPrice)
                                .newPrice(newPrice)
                                .build());
                    }
                }

                return SmartProductSaveResponse.builder()
                        .status("NEED_CONFIRMATION")
                        .message("Sản phẩm '" + existingSp.getTenSanPham() + "' (Mã: " + existingSp.getMaSanPham() + ") đã tồn tại trong hệ thống. Bạn có muốn cập nhật thông tin và cộng dồn số lượng kho cho các biến thể không?")
                        .idSanPham(existingSp.getId())
                        .maSanPham(existingSp.getMaSanPham())
                        .tenSanPham(existingSp.getTenSanPham())
                        .previewItems(previewItems)
                        .build();
            }

            // Người dùng đã Confirm -> Thực hiện cập nhật thuộc tính cha & cộng dồn / thêm mới biến thể
            existingSp.setXuatXu(xuatXu);
            existingSp.setThuongHieu(thuongHieu);
            existingSp.setChatLieu(chatLieu);
            existingSp.setKieuDang(kieuDang);
            existingSp.setLoaiGiay(loaiGiay);
            existingSp.setDoiTuong(request.getDoiTuong() != null ? request.getDoiTuong().trim() : null);
            existingSp.setTinhNang(request.getTinhNang() != null ? request.getTinhNang().trim() : null);
            existingSp.setMoTa(request.getMoTa());
            if (request.getTrangThai() != null) {
                existingSp.setTrangThai(request.getTrangThai());
            }
            existingSp.setNgayCapNhat(LocalDateTime.now());
            sanPhamRepository.save(existingSp);

            saveOrUpdateProductImage(existingSp, productImg);
            processSaveVariants(existingSp, request.getBienThes());

            return SmartProductSaveResponse.builder()
                    .status("SUCCESS")
                    .message("Đã cập nhật thông tin và cộng dồn số lượng kho thành công cho sản phẩm '" + existingSp.getTenSanPham() + "'")
                    .idSanPham(existingSp.getId())
                    .maSanPham(existingSp.getMaSanPham())
                    .tenSanPham(existingSp.getTenSanPham())
                    .build();
        }

        // Case 2: Sản phẩm hoàn toàn mới -> Tạo mới Sản phẩm cha & bắt buộc có ít nhất 1 biến thể
        if (request.getBienThes() == null || request.getBienThes().isEmpty()) {
            throw new IllegalArgumentException("Sản phẩm mới phải có ít nhất 1 biến thể (màu sắc, kích cỡ)");
        }

        SanPham newSp = new SanPham();
        newSp.setTenSanPham(normalizedName);
        newSp.setMaSanPham(generateProductCode());
        newSp.setXuatXu(xuatXu);
        newSp.setThuongHieu(thuongHieu);
        newSp.setChatLieu(chatLieu);
        newSp.setKieuDang(kieuDang);
        newSp.setLoaiGiay(loaiGiay);
        newSp.setDoiTuong(request.getDoiTuong() != null ? request.getDoiTuong().trim() : null);
        newSp.setTinhNang(request.getTinhNang() != null ? request.getTinhNang().trim() : null);
        newSp.setMoTa(request.getMoTa());
        newSp.setTrangThai(request.getTrangThai() != null ? request.getTrangThai() : true);
        newSp.setNgayTao(LocalDateTime.now());
        newSp.setNgayCapNhat(LocalDateTime.now());

        SanPham savedSp = sanPhamRepository.save(newSp);
        saveOrUpdateProductImage(savedSp, productImg);
        processSaveVariants(savedSp, request.getBienThes());

        return SmartProductSaveResponse.builder()
                .status("SUCCESS")
                .message("Thêm mới sản phẩm '" + savedSp.getTenSanPham() + "' thành công!")
                .idSanPham(savedSp.getId())
                .maSanPham(savedSp.getMaSanPham())
                .tenSanPham(savedSp.getTenSanPham())
                .build();
    }

    private void validateBienTheItems(List<BienTheItem> bienThes) {
        if (bienThes == null || bienThes.isEmpty()) {
            return;
        }
        java.util.Set<String> seenPairs = new java.util.HashSet<>();
        java.math.BigDecimal giaMin = new java.math.BigDecimal("1000");
        java.math.BigDecimal giaMax = new java.math.BigDecimal("1000000000");
        for (BienTheItem item : bienThes) {
            if (item == null || item.getIdMauSac() == null || item.getIdKichCo() == null) {
                throw new IllegalArgumentException("Biến thể phải chọn đầy đủ màu sắc và kích cỡ");
            }
            String pairKey = item.getIdMauSac() + "_" + item.getIdKichCo();
            if (!seenPairs.add(pairKey)) {
                throw new IllegalArgumentException("Danh sách biến thể chứa cặp màu sắc và kích cỡ bị trùng");
            }
            if (item.getSoLuong() == null || item.getSoLuong() < 0 || item.getSoLuong() > 100000) {
                throw new IllegalArgumentException("Số lượng biến thể phải từ 0 đến 100.000");
            }
            if (item.getGiaBan() == null || item.getGiaBan().compareTo(giaMin) < 0 || item.getGiaBan().compareTo(giaMax) > 0) {
                throw new IllegalArgumentException("Giá bán biến thể phải từ 1.000 VNĐ đến 1.000.000.000 VNĐ");
            }
            if (item.getGiaBan().stripTrailingZeros().scale() > 0) {
                throw new IllegalArgumentException("Giá bán biến thể phải là số nguyên hợp lệ");
            }
            if (item.getHinhAnh() != null && !item.getHinhAnh().trim().isEmpty()) {
                com.example.datn.util.ImageValidator.validateBase64Image(item.getHinhAnh());
            }
        }
    }

    private void processSaveVariants(SanPham sp, List<BienTheItem> bienThes) {
        if (bienThes == null || bienThes.isEmpty()) return;

        java.util.Set<String> savedImages = new java.util.HashSet<>();

        for (BienTheItem item : bienThes) {
            com.example.datn.entity.MauSac ms = mauSacRepository.findById(item.getIdMauSac())
                    .orElseThrow(() -> new IllegalArgumentException("Màu sắc ID " + item.getIdMauSac() + " không tồn tại"));
            com.example.datn.entity.KichCo kc = kichCoRepository.findById(item.getIdKichCo())
                    .orElseThrow(() -> new IllegalArgumentException("Kích cỡ ID " + item.getIdKichCo() + " không tồn tại"));

            Optional<com.example.datn.entity.SanPhamChiTiet> spctOpt = 
                    sanPhamChiTietRepository.findBySanPhamIdAndMauSacIdAndKichCoId(sp.getId(), item.getIdMauSac(), item.getIdKichCo());

            if (spctOpt.isPresent()) {
                // Biến thể đã tồn tại -> Cộng dồn số lượng & cập nhật giá mới
                com.example.datn.entity.SanPhamChiTiet spct = spctOpt.get();
                int currentQty = spct.getSoLuong() != null ? spct.getSoLuong() : 0;
                int addedQty = item.getSoLuong() != null ? item.getSoLuong() : 0;
                int updatedQty = currentQty + addedQty;
                spct.setSoLuong(updatedQty);
                if (item.getGiaBan() != null) {
                    spct.setGiaBan(item.getGiaBan());
                }
                if (updatedQty > 0) {
                    spct.setTrangThai(true);
                }
                sanPhamChiTietRepository.save(spct);
            } else {
                // Biến thể mới -> Tạo mới SanPhamChiTiet
                com.example.datn.entity.SanPhamChiTiet spct = new com.example.datn.entity.SanPhamChiTiet();
                spct.setSanPham(sp);
                spct.setMauSac(ms);
                spct.setKichCo(kc);

                String colorCode = ms.getMaMau() != null && !ms.getMaMau().trim().isEmpty() ? ms.getMaMau() : ("MS" + ms.getId());
                String sizeCode = kc.getTenKichCo() != null && !kc.getTenKichCo().trim().isEmpty() ? kc.getTenKichCo() : ("KC" + kc.getId());
                String maCode = sp.getMaSanPham() + "-" + colorCode + "-" + sizeCode;
                String finalMaCode = maCode;
                int counter = 1;
                while (sanPhamChiTietRepository.existsByMaChiTietSanPham(finalMaCode)) {
                    finalMaCode = maCode + "-" + counter++;
                }
                spct.setMaChiTietSanPham(finalMaCode);
                spct.setSoLuong(item.getSoLuong() != null ? item.getSoLuong() : 0);
                spct.setGiaBan(item.getGiaBan() != null ? item.getGiaBan() : java.math.BigDecimal.ZERO);
                spct.setTrangThai(item.getTrangThai() != null ? item.getTrangThai() : true);

                sanPhamChiTietRepository.save(spct);
            }

            // Lưu ảnh nếu có
            if (item.getHinhAnh() != null && !item.getHinhAnh().trim().isEmpty()) {
                String imgKey = sp.getId() + "_" + ms.getId();
                if (!savedImages.contains(imgKey)) {
                    savedImages.add(imgKey);
                    String cleanImg = item.getHinhAnh().trim();
                    String colorName = ms.getTenMau() != null ? ms.getTenMau().trim() : "";
                    List<com.example.datn.entity.HinhAnhSanPham> existingImages = hinhAnhSanPhamRepository.findBySanPhamId(sp.getId());
                    com.example.datn.entity.HinhAnhSanPham existingColorImg = (existingImages != null) ? existingImages.stream()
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
                    } else {
                        com.example.datn.entity.HinhAnhSanPham hasp = new com.example.datn.entity.HinhAnhSanPham();
                        hasp.setSanPham(sp);
                        hasp.setTenAnh("COLOR_" + ms.getId() + " - " + colorName);
                        hasp.setDuongDan(cleanImg);
                        hinhAnhSanPhamRepository.save(hasp);
                    }
                    hinhAnhCacheService.invalidate(sp.getId());
                }
            }
        }

    }

    private void saveHinhAnhDaiDien(SanPham sp, String hinhAnhDaiDien) {
        if (hinhAnhDaiDien == null || hinhAnhDaiDien.trim().isEmpty()) return;
        try {
            List<com.example.datn.entity.HinhAnhSanPham> existingImages = hinhAnhSanPhamRepository.findBySanPhamId(sp.getId());
            boolean imgExists = existingImages != null && existingImages.stream()
                    .anyMatch(img -> hinhAnhDaiDien.equals(img.getDuongDan()));
            if (!imgExists) {
                com.example.datn.entity.HinhAnhSanPham hasp = new com.example.datn.entity.HinhAnhSanPham();
                hasp.setSanPham(sp);
                hasp.setDuongDan(hinhAnhDaiDien.trim());
                hasp.setTenAnh(sp.getTenSanPham() + " - Đại diện");
                hinhAnhSanPhamRepository.save(hasp);
                hinhAnhCacheService.invalidate(sp.getId());
            }
        } catch (Exception ignored) {}
    }

    @Override
    public byte[] downloadExcelTemplate() {
        try (org.apache.poi.xssf.usermodel.XSSFWorkbook workbook = new org.apache.poi.xssf.usermodel.XSSFWorkbook();
             java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream()) {

            org.apache.poi.ss.usermodel.Sheet sheet = workbook.createSheet("ImportSanPham");

            // Header Style
            org.apache.poi.ss.usermodel.CellStyle headerStyle = workbook.createCellStyle();
            org.apache.poi.ss.usermodel.Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerFont.setColor(org.apache.poi.ss.usermodel.IndexedColors.WHITE.getIndex());
            headerFont.setFontHeightInPoints((short) 11);
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(org.apache.poi.ss.usermodel.IndexedColors.SEA_GREEN.getIndex());
            headerStyle.setFillPattern(org.apache.poi.ss.usermodel.FillPatternType.SOLID_FOREGROUND);
            headerStyle.setAlignment(org.apache.poi.ss.usermodel.HorizontalAlignment.CENTER);
            headerStyle.setVerticalAlignment(org.apache.poi.ss.usermodel.VerticalAlignment.CENTER);
            headerStyle.setBorderBottom(org.apache.poi.ss.usermodel.BorderStyle.THIN);
            headerStyle.setBorderTop(org.apache.poi.ss.usermodel.BorderStyle.THIN);
            headerStyle.setBorderLeft(org.apache.poi.ss.usermodel.BorderStyle.THIN);
            headerStyle.setBorderRight(org.apache.poi.ss.usermodel.BorderStyle.THIN);

            // Data Style
            org.apache.poi.ss.usermodel.CellStyle dataStyle = workbook.createCellStyle();
            dataStyle.setBorderBottom(org.apache.poi.ss.usermodel.BorderStyle.THIN);
            dataStyle.setBorderTop(org.apache.poi.ss.usermodel.BorderStyle.THIN);
            dataStyle.setBorderLeft(org.apache.poi.ss.usermodel.BorderStyle.THIN);
            dataStyle.setBorderRight(org.apache.poi.ss.usermodel.BorderStyle.THIN);

            String[] headers = {
                "STT", "Tên sản phẩm (*)", "Thương hiệu (*)", "Loại giày (*)",
                "Chất liệu (*)", "Kiểu dáng (*)", "Xuất xứ (*)", "Đối tượng",
                "Màu sắc (*)", "Kích cỡ (*)", "Số lượng (*)", "Giá bán (VNĐ) (*)",
                "Tính năng", "Mô tả"
            };

            org.apache.poi.ss.usermodel.Row headerRow = sheet.createRow(0);
            headerRow.setHeightInPoints(28);
            for (int i = 0; i < headers.length; i++) {
                org.apache.poi.ss.usermodel.Cell cell = headerRow.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(headerStyle);
            }

            // Dữ liệu mẫu
            String[][] sampleData = {
                {"1", "Giày Nike Air Force 1 07", "Nike", "Sneaker", "Da", "Cổ thấp", "Việt Nam", "Nam", "Trắng", "40", "50", "2600000", "Đệm Air êm ái", "Giày thể thao kinh điển phù hợp mọi phong cách"},
                {"2", "Giày Nike Air Force 1 07", "Nike", "Sneaker", "Da", "Cổ thấp", "Việt Nam", "Nam", "Trắng", "41", "40", "2600000", "Đệm Air êm ái", "Giày thể thao kinh điển phù hợp mọi phong cách"},
                {"3", "Giày Nike Air Force 1 07", "Nike", "Sneaker", "Da", "Cổ thấp", "Việt Nam", "Nam", "Đen", "40", "30", "2600000", "Đệm Air êm ái", "Giày thể thao kinh điển màu đen mạnh mẽ"},
                {"4", "Giày Adidas Ultraboost Light", "Adidas", "Giày chạy bộ", "Vải dệt", "Cổ thấp", "Việt Nam", "Unisex", "Trắng", "42", "25", "3500000", "Đế đệm Boost siêu nhẹ", "Giày chạy bộ chuyên nghiệp siêu êm ái"},
                {"5", "Giày Puma Suede Classic", "Puma", "Giày thời trang", "Da lộn", "Cổ thấp", "Việt Nam", "Nam", "Đỏ", "41", "20", "1900000", "Phong cách retro", "Chất liệu da lộn cao cấp"}
            };

            for (int r = 0; r < sampleData.length; r++) {
                org.apache.poi.ss.usermodel.Row row = sheet.createRow(r + 1);
                row.setHeightInPoints(22);
                for (int c = 0; c < sampleData[r].length; c++) {
                    org.apache.poi.ss.usermodel.Cell cell = row.createCell(c);
                    cell.setCellValue(sampleData[r][c]);
                    cell.setCellStyle(dataStyle);
                }
            }

            for (int i = 0; i < headers.length; i++) {
                sheet.autoSizeColumn(i);
                sheet.setColumnWidth(i, Math.max(sheet.getColumnWidth(i) + 1200, 3500));
            }

            workbook.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Không thể tạo file mẫu Excel: " + e.getMessage(), e);
        }
    }

    @Override
    @Transactional
    public com.example.datn.dto.SanPham.ProductExcelImportResult importFromExcel(org.springframework.web.multipart.MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Vui lòng tải lên tệp Excel hợp lệ");
        }
        String fileName = file.getOriginalFilename() != null ? file.getOriginalFilename().toLowerCase() : "";
        if (!fileName.endsWith(".xlsx") && !fileName.endsWith(".xls")) {
            throw new IllegalArgumentException("Hệ thống chỉ chấp nhận định dạng Excel (.xlsx, .xls)");
        }

        com.example.datn.dto.SanPham.ProductExcelImportResult result = com.example.datn.dto.SanPham.ProductExcelImportResult.builder().build();

        try (org.apache.poi.ss.usermodel.Workbook workbook = org.apache.poi.ss.usermodel.WorkbookFactory.create(file.getInputStream())) {
            org.apache.poi.ss.usermodel.Sheet sheet = workbook.getSheetAt(0);
            int lastRowNum = sheet.getLastRowNum();
            if (lastRowNum < 1) {
                throw new IllegalArgumentException("File Excel không có dữ liệu để import");
            }

            // Hàng tiêu đề phải đúng mẫu 14 cột theo đúng thứ tự — sai/thiếu thì báo rõ
            // thay vì đọc nhầm dữ liệu theo vị trí cột.
            com.example.datn.util.ExcelTieuDeUtil.kiemTraTieuDe(
                sheet, new org.apache.poi.ss.usermodel.DataFormatter(),
                KY_MON_TIEU_DE_SANPHAM, TIEU_DE_MAU_SANPHAM);

            // Group rows by Normalized Product Name
            java.util.Map<String, List<ExcelRowData>> groupedProducts = new java.util.LinkedHashMap<>();

            for (int r = 1; r <= lastRowNum; r++) {
                org.apache.poi.ss.usermodel.Row row = sheet.getRow(r);
                if (row == null) continue;

                result.setTongSoDong(result.getTongSoDong() + 1);

                String tenSp = getCellValueAsString(row.getCell(1));
                if (tenSp.isEmpty()) {
                    // Dòng trống bỏ qua
                    result.setTongSoDong(result.getTongSoDong() - 1);
                    continue;
                }
                tenSp = tenSp.trim().replaceAll("\\s+", " ");

                String thuongHieu = getCellValueAsString(row.getCell(2));
                String loaiGiay = getCellValueAsString(row.getCell(3));
                String chatLieu = getCellValueAsString(row.getCell(4));
                String kieuDang = getCellValueAsString(row.getCell(5));
                String xuatXu = getCellValueAsString(row.getCell(6));
                String doiTuong = getCellValueAsString(row.getCell(7));
                String mauSac = getCellValueAsString(row.getCell(8));
                String kichCo = getCellValueAsString(row.getCell(9));
                String soLuongStr = getCellValueAsString(row.getCell(10));
                String giaBanStr = getCellValueAsString(row.getCell(11));
                String tinhNang = getCellValueAsString(row.getCell(12));
                String moTa = getCellValueAsString(row.getCell(13));

                // Validate dòng
                int rowNumber = r + 1;
                if (tenSp.length() > 200) {
                    result.setSoDongThatBai(result.getSoDongThatBai() + 1);
                    result.getDanhSachLoi().add("Dòng " + rowNumber + ": Tên sản phẩm tối đa 200 ký tự");
                    continue;
                }
                if (thuongHieu.isEmpty() || loaiGiay.isEmpty() || chatLieu.isEmpty() || kieuDang.isEmpty() || xuatXu.isEmpty()) {
                    result.setSoDongThatBai(result.getSoDongThatBai() + 1);
                    result.getDanhSachLoi().add("Dòng " + rowNumber + ": Thương hiệu, Loại giày, Chất liệu, Kiểu dáng, Xuất xứ không được để trống");
                    continue;
                }
                if (doiTuong.length() > 100) {
                    result.setSoDongThatBai(result.getSoDongThatBai() + 1);
                    result.getDanhSachLoi().add("Dòng " + rowNumber + ": Đối tượng sử dụng tối đa 100 ký tự");
                    continue;
                }
                if (tinhNang.length() > 1000) {
                    result.setSoDongThatBai(result.getSoDongThatBai() + 1);
                    result.getDanhSachLoi().add("Dòng " + rowNumber + ": Tính năng nổi bật tối đa 1000 ký tự");
                    continue;
                }
                if (mauSac.isEmpty() || mauSac.length() > 100) {
                    result.setSoDongThatBai(result.getSoDongThatBai() + 1);
                    result.getDanhSachLoi().add("Dòng " + rowNumber + ": Màu sắc không được để trống và tối đa 100 ký tự");
                    continue;
                }
                String kichCoNorm = kichCo.trim().replace(",", ".");
                if (kichCoNorm.isEmpty() || !kichCoNorm.matches("^\\d+(\\.\\d+)?$")) {
                    result.setSoDongThatBai(result.getSoDongThatBai() + 1);
                    result.getDanhSachLoi().add("Dòng " + rowNumber + ": Kích cỡ '" + kichCo + "' phải là số dương trong khoảng 10 đến 60");
                    continue;
                }
                java.math.BigDecimal sizeVal = new java.math.BigDecimal(kichCoNorm);
                if (sizeVal.compareTo(java.math.BigDecimal.TEN) < 0 || sizeVal.compareTo(java.math.BigDecimal.valueOf(60)) > 0) {
                    result.setSoDongThatBai(result.getSoDongThatBai() + 1);
                    result.getDanhSachLoi().add("Dòng " + rowNumber + ": Kích cỡ '" + kichCo + "' phải nằm trong khoảng từ 10 đến 60");
                    continue;
                }
                kichCo = sizeVal.stripTrailingZeros().toPlainString();

                int soLuong;
                try {
                    String cleanQty = soLuongStr.trim().replaceAll("[,\\s]", "");
                    if (!cleanQty.matches("^\\d+$")) throw new NumberFormatException();
                    soLuong = Integer.parseInt(cleanQty);
                    if (soLuong < 0 || soLuong > 100000) throw new NumberFormatException();
                } catch (Exception ex) {
                    result.setSoDongThatBai(result.getSoDongThatBai() + 1);
                    result.getDanhSachLoi().add("Dòng " + rowNumber + ": Số lượng '" + soLuongStr + "' không hợp lệ (số nguyên từ 0 đến 100.000)");
                    continue;
                }

                java.math.BigDecimal giaBan;
                try {
                    giaBan = parseExcelGiaBan(giaBanStr);
                } catch (Exception ex) {
                    result.setSoDongThatBai(result.getSoDongThatBai() + 1);
                    result.getDanhSachLoi().add("Dòng " + rowNumber + ": Giá bán '" + giaBanStr + "' không hợp lệ (phải là số nguyên từ 1.000 đến 1.000.000.000 VNĐ)");
                    continue;
                }

                ExcelRowData rowData = new ExcelRowData();
                rowData.rowNumber = rowNumber;
                rowData.tenSp = tenSp;
                rowData.thuongHieu = thuongHieu;
                rowData.loaiGiay = loaiGiay;
                rowData.chatLieu = chatLieu;
                rowData.kieuDang = kieuDang;
                rowData.xuatXu = xuatXu;
                rowData.doiTuong = doiTuong.isEmpty() ? "Nam" : doiTuong;
                rowData.mauSac = mauSac;
                rowData.kichCo = kichCo;
                rowData.soLuong = soLuong;
                rowData.giaBan = giaBan;
                rowData.tinhNang = tinhNang;
                rowData.moTa = moTa;

                String groupKey = tenSp.toLowerCase();
                groupedProducts.computeIfAbsent(groupKey, k -> new java.util.ArrayList<>()).add(rowData);
            }

            // Xử lý lưu từng nhóm sản phẩm
            for (List<ExcelRowData> rows : groupedProducts.values()) {
                if (rows.isEmpty()) continue;
                ExcelRowData firstRow = rows.get(0);

                ThuongHieu th = findOrCreateThuongHieu(firstRow.thuongHieu);
                LoaiGiay lg = findOrCreateLoaiGiay(firstRow.loaiGiay);
                ChatLieu cl = findOrCreateChatLieu(firstRow.chatLieu);
                KieuDang kd = findOrCreateKieuDang(firstRow.kieuDang);
                XuatXu xx = findOrCreateXuatXu(firstRow.xuatXu);

                Optional<SanPham> existingSpOpt = sanPhamRepository.findByTenSanPhamIgnoreCase(firstRow.tenSp.trim());
                SanPham sp;
                if (existingSpOpt.isPresent()) {
                    sp = existingSpOpt.get();
                    sp.setThuongHieu(th);
                    sp.setLoaiGiay(lg);
                    sp.setChatLieu(cl);
                    sp.setKieuDang(kd);
                    sp.setXuatXu(xx);
                    if (firstRow.doiTuong != null) sp.setDoiTuong(firstRow.doiTuong);
                    if (firstRow.tinhNang != null && !firstRow.tinhNang.isEmpty()) sp.setTinhNang(firstRow.tinhNang);
                    if (firstRow.moTa != null && !firstRow.moTa.isEmpty()) sp.setMoTa(firstRow.moTa);
                    sp.setNgayCapNhat(LocalDateTime.now());
                    sanPhamRepository.save(sp);
                } else {
                    sp = new SanPham();
                    sp.setTenSanPham(firstRow.tenSp.trim());
                    sp.setMaSanPham(generateProductCode());
                    sp.setThuongHieu(th);
                    sp.setLoaiGiay(lg);
                    sp.setChatLieu(cl);
                    sp.setKieuDang(kd);
                    sp.setXuatXu(xx);
                    sp.setDoiTuong(firstRow.doiTuong);
                    sp.setTinhNang(firstRow.tinhNang);
                    sp.setMoTa(firstRow.moTa);
                    sp.setTrangThai(true);
                    sp.setNgayTao(LocalDateTime.now());
                    sp.setNgayCapNhat(LocalDateTime.now());
                    sp = sanPhamRepository.save(sp);
                    result.setSoSanPhamMoi(result.getSoSanPhamMoi() + 1);
                }

                // Lưu các biến thể
                for (ExcelRowData rData : rows) {
                    MauSac ms = findOrCreateMauSac(rData.mauSac);
                    KichCo kc = findOrCreateKichCo(rData.kichCo);

                    Optional<com.example.datn.entity.SanPhamChiTiet> spctOpt =
                            sanPhamChiTietRepository.findBySanPhamIdAndMauSacIdAndKichCoId(sp.getId(), ms.getId(), kc.getId());

                    if (spctOpt.isPresent()) {
                        com.example.datn.entity.SanPhamChiTiet spct = spctOpt.get();
                        int curQty = spct.getSoLuong() != null ? spct.getSoLuong() : 0;
                        int newQty = curQty + rData.soLuong;
                        spct.setSoLuong(newQty);
                        spct.setGiaBan(rData.giaBan);
                        if (newQty > 0) spct.setTrangThai(true);
                        sanPhamChiTietRepository.save(spct);
                        result.setSoBienTheCapNhat(result.getSoBienTheCapNhat() + 1);
                    } else {
                        com.example.datn.entity.SanPhamChiTiet spct = new com.example.datn.entity.SanPhamChiTiet();
                        spct.setSanPham(sp);
                        spct.setMauSac(ms);
                        spct.setKichCo(kc);

                        String colorCode = ms.getMaMau() != null && !ms.getMaMau().trim().isEmpty() ? ms.getMaMau() : ("MS" + ms.getId());
                        String sizeCode = kc.getTenKichCo() != null && !kc.getTenKichCo().trim().isEmpty() ? kc.getTenKichCo() : ("KC" + kc.getId());
                        String maCode = sp.getMaSanPham() + "-" + colorCode + "-" + sizeCode;
                        String finalMaCode = maCode;
                        int counter = 1;
                        while (sanPhamChiTietRepository.existsByMaChiTietSanPham(finalMaCode)) {
                            finalMaCode = maCode + "-" + counter++;
                        }
                        spct.setMaChiTietSanPham(finalMaCode);
                        spct.setSoLuong(rData.soLuong);
                        spct.setGiaBan(rData.giaBan);
                        spct.setTrangThai(true);

                        sanPhamChiTietRepository.save(spct);
                        result.setSoBienTheMoi(result.getSoBienTheMoi() + 1);
                    }

                    result.setSoDongThanhCong(result.getSoDongThanhCong() + 1);
                }
            }

            return result;
        } catch (IllegalArgumentException ex) {
            // Giữ nguyên thông báo lỗi cấu trúc/validate cụ thể cho người dùng
            throw ex;
        } catch (Exception e) {
            throw new RuntimeException("Lỗi xử lý file Excel: " + e.getMessage(), e);
        }
    }

    private static class ExcelRowData {
        int rowNumber;
        String tenSp;
        String thuongHieu;
        String loaiGiay;
        String chatLieu;
        String kieuDang;
        String xuatXu;
        String doiTuong;
        String mauSac;
        String kichCo;
        int soLuong;
        java.math.BigDecimal giaBan;
        String tinhNang;
        String moTa;
    }

    /**
     * Chuẩn hóa và kiểm tra giá bán từ ô Excel (hỗ trợ 500000, 500.000, 1.500.000 VNĐ, 500,000 ₫),
     * từ chối số thập phân lẻ và ngoài khoảng 1.000 – 1.000.000.000 VNĐ.
     */
    public static java.math.BigDecimal parseExcelGiaBan(String giaBanStr) {
        if (giaBanStr == null || giaBanStr.isBlank()) {
            throw new IllegalArgumentException("Giá bán không được để trống");
        }
        String cleanPrice = giaBanStr.trim()
                .replaceAll("(?i)[\\s\\u00A0₫đĐ]|VNĐ|VND", "");
        String integerDigits;
        if (cleanPrice.matches("^\\d{1,3}(\\.\\d{3})+$")) {
            integerDigits = cleanPrice.replace(".", "");
        } else if (cleanPrice.matches("^\\d{1,3}(,\\d{3})+$")) {
            integerDigits = cleanPrice.replace(",", "");
        } else if (cleanPrice.matches("^\\d+(\\.0+)?$")) {
            int dotIdx = cleanPrice.indexOf('.');
            integerDigits = dotIdx >= 0 ? cleanPrice.substring(0, dotIdx) : cleanPrice;
        } else {
            throw new IllegalArgumentException("Giá bán phải là số nguyên hợp lệ");
        }
        java.math.BigDecimal giaBan = new java.math.BigDecimal(integerDigits);
        if (giaBan.compareTo(new java.math.BigDecimal("1000")) < 0
                || giaBan.compareTo(new java.math.BigDecimal("1000000000")) > 0) {
            throw new IllegalArgumentException("Giá bán phải từ 1.000 đến 1.000.000.000 VNĐ");
        }
        return giaBan;
    }

    private String getCellValueAsString(org.apache.poi.ss.usermodel.Cell cell) {
        if (cell == null) return "";
        return switch (cell.getCellType()) {
            case STRING -> cell.getStringCellValue().trim();
            case NUMERIC -> {
                double val = cell.getNumericCellValue();
                if (val == Math.floor(val)) {
                    yield String.valueOf((long) val);
                } else {
                    yield String.valueOf(val);
                }
            }
            case BOOLEAN -> String.valueOf(cell.getBooleanCellValue());
            case FORMULA -> {
                try {
                    yield cell.getStringCellValue().trim();
                } catch (Exception ex) {
                    try {
                        yield String.valueOf((long) cell.getNumericCellValue());
                    } catch (Exception e2) {
                        yield "";
                    }
                }
            }
            default -> "";
        };
    }

    private ThuongHieu findOrCreateThuongHieu(String name) {
        String clean = (name != null && !name.trim().isEmpty()) ? name.trim() : "Khác";
        return thuongHieuRepository.findAll().stream()
                .filter(t -> clean.equalsIgnoreCase(t.getTenThuongHieu()))
                .findFirst()
                .orElseGet(() -> {
                    ThuongHieu th = new ThuongHieu();
                    th.setTenThuongHieu(clean);
                    th.setMaThuongHieu("TH" + (System.currentTimeMillis() % 1000000));
                    th.setTrangThai(true);
                    return thuongHieuRepository.save(th);
                });
    }

    private LoaiGiay findOrCreateLoaiGiay(String name) {
        String clean = (name != null && !name.trim().isEmpty()) ? name.trim() : "Giày thể thao";
        return loaiGiayRepository.findAll().stream()
                .filter(l -> clean.equalsIgnoreCase(l.getTenLoaiGiay()))
                .findFirst()
                .orElseGet(() -> {
                    LoaiGiay lg = new LoaiGiay();
                    lg.setTenLoaiGiay(clean);
                    lg.setMaLoaiGiay("LG" + (System.currentTimeMillis() % 1000000));
                    lg.setTrangThai(true);
                    return loaiGiayRepository.save(lg);
                });
    }

    private ChatLieu findOrCreateChatLieu(String name) {
        String clean = (name != null && !name.trim().isEmpty()) ? name.trim() : "Vải dệt";
        return chatLieuRepository.findAll().stream()
                .filter(c -> clean.equalsIgnoreCase(c.getTenChatLieu()))
                .findFirst()
                .orElseGet(() -> {
                    ChatLieu cl = new ChatLieu();
                    cl.setTenChatLieu(clean);
                    cl.setMaChatLieu("CL" + (System.currentTimeMillis() % 1000000));
                    cl.setTrangThai(true);
                    return chatLieuRepository.save(cl);
                });
    }

    private KieuDang findOrCreateKieuDang(String name) {
        String clean = (name != null && !name.trim().isEmpty()) ? name.trim() : "Cổ thấp";
        return kieuDangRepository.findAll().stream()
                .filter(k -> clean.equalsIgnoreCase(k.getTenKieuDang()))
                .findFirst()
                .orElseGet(() -> {
                    KieuDang kd = new KieuDang();
                    kd.setTenKieuDang(clean);
                    kd.setMaKieuDang("KD" + (System.currentTimeMillis() % 1000000));
                    kd.setTrangThai(true);
                    return kieuDangRepository.save(kd);
                });
    }

    private XuatXu findOrCreateXuatXu(String name) {
        String clean = (name != null && !name.trim().isEmpty()) ? name.trim() : "Việt Nam";
        return xuatXuRepository.findAll().stream()
                .filter(x -> clean.equalsIgnoreCase(x.getTenXuatXu()))
                .findFirst()
                .orElseGet(() -> {
                    XuatXu xx = new XuatXu();
                    xx.setTenXuatXu(clean);
                    xx.setMaXuatXu("XX" + (System.currentTimeMillis() % 1000000));
                    xx.setTrangThai(true);
                    return xuatXuRepository.save(xx);
                });
    }

    private MauSac findOrCreateMauSac(String name) {
        String clean = (name != null && !name.trim().isEmpty()) ? name.trim() : "Trắng";
        return mauSacRepository.findAll().stream()
                .filter(m -> clean.equalsIgnoreCase(m.getTenMau()))
                .findFirst()
                .orElseGet(() -> {
                    MauSac ms = new MauSac();
                    ms.setTenMau(clean);
                    ms.setMaMau("MS" + (System.currentTimeMillis() % 1000000));
                    ms.setTrangThai(true);
                    return mauSacRepository.save(ms);
                });
    }

    private KichCo findOrCreateKichCo(String name) {
        String clean = (name != null && !name.trim().isEmpty()) ? name.trim() : "40";
        return kichCoRepository.findAll().stream()
                .filter(k -> clean.equalsIgnoreCase(k.getTenKichCo()))
                .findFirst()
                .orElseGet(() -> {
                    KichCo kc = new KichCo();
                    kc.setTenKichCo(clean);
                    kc.setMaKichCo("KC" + (System.currentTimeMillis() % 1000000));
                    kc.setTrangThai(true);
                    return kichCoRepository.save(kc);
                });
    }
}
