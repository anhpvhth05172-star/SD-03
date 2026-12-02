package com.example.datn.service.impl;

import com.example.datn.dto.ThuocTinh.AttributeRequest;
import com.example.datn.dto.ThuocTinh.AttributeResponse;
import com.example.datn.entity.MauSac;
import com.example.datn.exception.DuplicateRecordException;
import com.example.datn.exception.ResourceNotFoundException;
import com.example.datn.repository.MauSacRepository;
import com.example.datn.service.MauSacService;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MauSacServiceImpl implements MauSacService {

    private final MauSacRepository mauSacRepository;

    @Override
    @Transactional(readOnly = true)
    public List<AttributeResponse> getAll(String search, Boolean activeOnly) {
        return mauSacRepository.findAll().stream()
                .filter(item -> matchesSearch(search, item.getTenMau(), item.getMaMau(), item.getMoTa()))
                .filter(item -> activeOnly == null || item.getTrangThai().equals(activeOnly))
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public AttributeResponse getById(Long id) {
        MauSac item = findById(id);
        return toResponse(item);
    }

    @Override
    @Transactional
    public AttributeResponse create(AttributeRequest request) {
        String name = ThuocTinhValidator.normalizeName(request != null ? request.getTen() : null, 100, "Màu sắc");
        validateColorCode(request.getMoTa());
        if (mauSacRepository.existsByTenMauIgnoreCase(name)) {
            throw new DuplicateRecordException("Tên Màu sắc '" + name + "' đã tồn tại trong hệ thống!");
        }

        String ma = ThuocTinhValidator.resolveCode(
                request.getMa(),
                "MS",
                mauSacRepository.count() + 1,
                mauSacRepository::existsByMaMauIgnoreCase,
                "Màu sắc"
        );

        MauSac entity = new MauSac(null, ma, name, request.getMoTa() != null ? request.getMoTa().trim() : "", request.getTrangThai() != null ? request.getTrangThai() : true);
        MauSac saved = mauSacRepository.save(entity);
        return toResponse(saved);
    }

    @Override
    @Transactional
    public AttributeResponse update(Long id, AttributeRequest request) {
        MauSac entity = findById(id);
        String name = ThuocTinhValidator.normalizeName(request != null ? request.getTen() : null, 100, "Màu sắc");
        validateColorCode(request.getMoTa());

        if (mauSacRepository.existsByTenMauIgnoreCaseAndIdNot(name, id)) {
            throw new DuplicateRecordException("Tên Màu sắc '" + name + "' đã tồn tại ở bản ghi khác!");
        }
        if (request.getMa() != null && !request.getMa().trim().isEmpty()) {
            String maMoi = request.getMa().trim().toUpperCase();
            if (maMoi.length() > 50) {
                throw new IllegalArgumentException("Mã Màu sắc không được vượt quá 50 ký tự!");
            }
            if (mauSacRepository.existsByMaMauIgnoreCaseAndIdNot(maMoi, id)) {
                throw new DuplicateRecordException("Mã Màu sắc '" + maMoi + "' đã tồn tại ở bản ghi khác!");
            }
            entity.setMaMau(maMoi);
        }

        entity.setTenMau(name);
        if (request.getMoTa() != null) {
            entity.setMoTa(request.getMoTa().trim());
        }
        if (request.getTrangThai() != null) {
            entity.setTrangThai(request.getTrangThai());
        }

        MauSac saved = mauSacRepository.save(entity);
        return toResponse(saved);
    }

    @Override
    @Transactional
    public AttributeResponse toggleStatus(Long id) {
        MauSac entity = findById(id);
        entity.setTrangThai(!Boolean.TRUE.equals(entity.getTrangThai()));
        MauSac saved = mauSacRepository.save(entity);
        return toResponse(saved);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        if (!mauSacRepository.existsById(id)) {
            throw new ResourceNotFoundException("Không tìm thấy Màu sắc với ID: " + id);
        }
        mauSacRepository.deleteById(id);
    }

    private MauSac findById(Long id) {
        return mauSacRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy Màu sắc với ID: " + id));
    }

    private void validateColorCode(String value) {
        if (value != null && !value.isBlank()
            && !value.trim().matches("^#(?:[0-9a-fA-F]{3}|[0-9a-fA-F]{6})$")) {
            throw new IllegalArgumentException("Mã màu phải có định dạng HEX, ví dụ #d92d20");
        }
    }

    private boolean matchesSearch(String search, String name, String code, String desc) {
        if (search == null || search.trim().isEmpty()) return true;
        String q = search.trim().toLowerCase();
        boolean matchName = name != null && name.toLowerCase().contains(q);
        boolean matchCode = code != null && code.toLowerCase().contains(q);
        boolean matchDesc = desc != null && desc.toLowerCase().contains(q);
        return matchName || matchCode || matchDesc;
    }

    private AttributeResponse toResponse(MauSac item) {
        boolean active = Boolean.TRUE.equals(item.getTrangThai());
        return AttributeResponse.builder()
                .id(item.getId())
                .ma(item.getMaMau() != null ? item.getMaMau() : "")
                .ten(item.getTenMau())
                .moTa(item.getMoTa() != null ? item.getMoTa() : "")
                .trangThai(active ? "Hoạt động" : "Ngừng hoạt động")
                .status(active)
                .build();
    }
}
