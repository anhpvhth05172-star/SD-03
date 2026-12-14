package com.example.datn.controller;

import com.example.datn.dto.SanPham.SanPhamChiTietRequest;
import com.example.datn.dto.SanPham.SanPhamChiTietResponse;
import com.example.datn.service.SanPhamChiTietService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/san-pham-chi-tiet")
@RequiredArgsConstructor
@Validated
public class SanPhamChiTietController {

    private final SanPhamChiTietService sanPhamChiTietService;

    @GetMapping
    public ResponseEntity<com.example.datn.dto.Common.PageResponse<SanPhamChiTietResponse>> getAll(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Long idSanPham,
            @RequestParam(required = false) Long idMauSac,
            @RequestParam(required = false) Long idKichCo,
            @RequestParam(required = false) Boolean trangThai,
            @RequestParam(required = false) String excludePosClientId
    ) {
        Page<SanPhamChiTietResponse> result = sanPhamChiTietService.getAll(page, size, search, idSanPham, idMauSac, idKichCo, trangThai, excludePosClientId);
        return ResponseEntity.ok(com.example.datn.dto.Common.PageResponse.from(result));
    }

    @GetMapping("/by-san-pham/{idSanPham}")
    public ResponseEntity<List<SanPhamChiTietResponse>> getBySanPhamId(
            @PathVariable Long idSanPham,
            @RequestParam(required = false) String excludePosClientId) {
        return ResponseEntity.ok(sanPhamChiTietService.getBySanPhamId(idSanPham, excludePosClientId));
    }

    @GetMapping("/{id}")
    public ResponseEntity<SanPhamChiTietResponse> getById(
            @PathVariable Long id,
            @RequestParam(required = false) String excludePosClientId) {
        return ResponseEntity.ok(sanPhamChiTietService.getById(id, excludePosClientId));
    }

    @PostMapping("/batch")
    public ResponseEntity<List<SanPhamChiTietResponse>> createBatch(@RequestBody List<@Valid SanPhamChiTietRequest> requests) {
        return ResponseEntity.status(org.springframework.http.HttpStatus.CREATED).body(sanPhamChiTietService.createBatch(requests));
    }

    @PutMapping("/{id}")
    public ResponseEntity<SanPhamChiTietResponse> update(
            @PathVariable Long id,
            @RequestBody @Valid SanPhamChiTietRequest request) {
        return ResponseEntity.ok(sanPhamChiTietService.update(id, request));
    }

    @PatchMapping("/{id}/toggle-status")
    public ResponseEntity<SanPhamChiTietResponse> toggleStatus(@PathVariable Long id) {
        return ResponseEntity.ok(sanPhamChiTietService.toggleStatus(id));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        sanPhamChiTietService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/ai-visual-search")
    public ResponseEntity<Map<String, Object>> aiVisualSearch(@RequestBody Map<String, String> body) {
        String imageBase64 = body != null ? body.get("imageBase64") : null;
        String mimeType = body != null ? body.get("mimeType") : "image/jpeg";
        return ResponseEntity.ok(sanPhamChiTietService.aiVisualSearch(imageBase64, mimeType));
    }
}

