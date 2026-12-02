package com.example.datn.service.impl;

import com.example.datn.exception.DuplicateRecordException;
import java.util.function.Predicate;
import java.util.regex.Pattern;

final class ThuocTinhValidator {

    private static final Pattern CO_CHU_HOAC_SO = Pattern.compile(".*[\\p{L}\\p{N}].*");
    private static final Pattern KY_TU_CAM = Pattern.compile("[<>\\u0000-\\u001F\\u007F]");

    private ThuocTinhValidator() {
    }

    static String normalizeName(String raw, int maxLen, String label) {
        if (raw == null || raw.trim().isEmpty()) {
            throw new IllegalArgumentException(label + " không được để trống!");
        }
        String normalized = raw.trim().replaceAll("\\s+", " ");
        if (normalized.length() > maxLen) {
            throw new IllegalArgumentException(label + " không được vượt quá " + maxLen + " ký tự!");
        }
        if (KY_TU_CAM.matcher(normalized).find() || !CO_CHU_HOAC_SO.matcher(normalized).matches()) {
            throw new IllegalArgumentException(label + " không hợp lệ!");
        }
        return normalized;
    }

    static String normalizeDescription(String raw) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.trim();
        if (trimmed.length() > 500) {
            throw new IllegalArgumentException("Mô tả không được vượt quá 500 ký tự!");
        }
        return trimmed;
    }

    static String resolveCode(
        String rawMa,
        String prefix,
        long initialSeq,
        Predicate<String> existsByMa,
        String label
    ) {
        if (rawMa == null || rawMa.trim().isEmpty()) {
            long seq = Math.max(1L, initialSeq);
            String code = String.format("%s%03d", prefix, seq);
            while (existsByMa.test(code)) {
                code = String.format("%s%03d", prefix, ++seq);
            }
            return code;
        }
        String code = rawMa.trim().toUpperCase();
        if (code.length() > 50) {
            throw new IllegalArgumentException("Mã " + label + " không được vượt quá 50 ký tự!");
        }
        if (existsByMa.test(code)) {
            throw new DuplicateRecordException(
                "Mã " + label + " '" + code + "' đã tồn tại trong hệ thống!"
            );
        }
        return code;
    }
}
