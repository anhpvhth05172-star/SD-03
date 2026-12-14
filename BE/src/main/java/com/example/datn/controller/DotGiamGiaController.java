package com.example.datn.controller;

import com.example.datn.dto.DotGiamGia.DotGiamGiaDTO;
import com.example.datn.entity.DotGiamGia;
import com.example.datn.repository.DotGiamGiaRepository;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dot-giam-gia")
@RequiredArgsConstructor
public class DotGiamGiaController {

    private final DotGiamGiaRepository dotGiamGiaRepository;

    @GetMapping
    public List<DotGiamGiaDTO> list() {
        LocalDateTime now = LocalDateTime.now();
        return dotGiamGiaRepository.findAll().stream()
            .filter(dot -> Boolean.TRUE.equals(dot.getTrangThai()))
            .filter(dot -> dot.getNgayBatDau() == null || !now.isBefore(dot.getNgayBatDau()))
            .filter(dot -> dot.getNgayKetThuc() == null || !now.isAfter(dot.getNgayKetThuc()))
            .map(this::toDTO)
            .toList();
    }

    private DotGiamGiaDTO toDTO(DotGiamGia dot) {
        return new DotGiamGiaDTO(
            dot.getId(),
            dot.getMaDotGiamGia(),
            dot.getTenDotGiamGia(),
            dot.getPhanTramGiam(),
            dot.getNgayBatDau(),
            dot.getNgayKetThuc(),
            dot.getTrangThai(),
            0L
        );
    }
}
