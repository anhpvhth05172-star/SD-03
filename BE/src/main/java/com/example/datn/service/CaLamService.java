package com.example.datn.service;

import com.example.datn.dto.LichLamViec.CaLamDTO;
import com.example.datn.dto.LichLamViec.CaLamRequest;
import com.example.datn.entity.CaLam;
import com.example.datn.exception.BiChanException;
import com.example.datn.exception.DuplicateRecordException;
import com.example.datn.exception.ResourceNotFoundException;
import com.example.datn.repository.CaLamRepository;
import java.text.Normalizer;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CaLamService {

    private final CaLamRepository caLamRepository;

    private static final Pattern NON_ALNUM = Pattern.compile("[^a-z0-9]+");
    private static final Pattern TEN_CA_HOP_LE = Pattern.compile("^[\\p{L}\\p{N}\\s\\-_()]+$");
    private static final Pattern CO_CHU_HOAC_SO = Pattern.compile(".*[\\p{L}\\p{N}].*");

    @Transactional(readOnly = true)
    public List<CaLamDTO> list() {
        return caLamRepository.findAll().stream()
            .sorted(Comparator.comparing(CaLam::getBatDau))
            .map(CaLamService::toDTO)
            .toList();
    }

    @Transactional
    public CaLamDTO create(CaLamRequest req) {
        String tenChuan = chuanHoaVaKiemTra(req, null);
        if (caLamRepository.existsByTenCaIgnoreCase(tenChuan)) {
            throw new DuplicateRecordException("Tên ca làm đã tồn tại, vui lòng chọn tên khác");
        }
        CaLam ca = new CaLam();
        ca.setTenCa(tenChuan);
        ca.setBatDau(req.batDau());
        ca.setKetThuc(req.ketThuc());
        ca.setDangBat(true);
        ca.setMaCa(sinhMa(tenChuan));
        ca.setNgayTao(LocalDateTime.now());
        CaLam saved = caLamRepository.save(ca);
        return toDTO(saved);
    }

    @Transactional
    public CaLamDTO update(Long id, CaLamRequest req) {
        CaLam ca = caLamRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy ca làm"));
        String tenChuan = chuanHoaVaKiemTra(req, id);
        if (caLamRepository.existsByTenCaIgnoreCaseAndIdNot(tenChuan, id)) {
            throw new DuplicateRecordException("Tên ca làm đã tồn tại, vui lòng chọn tên khác");
        }
        ca.setTenCa(tenChuan);
        ca.setBatDau(req.batDau());
        ca.setKetThuc(req.ketThuc());
        ca.setNgayCapNhat(LocalDateTime.now());
        CaLam saved = caLamRepository.save(ca);
        return toDTO(saved);
    }

    @Transactional
    public CaLamDTO toggle(Long id) {
        CaLam ca = caLamRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy ca làm"));
        boolean trangThaiMoi = !Boolean.TRUE.equals(ca.getDangBat());
        if (trangThaiMoi) {
            kiemTraTrungKhungGioDangBat(ca.getBatDau(), ca.getKetThuc(), id);
        }
        ca.setDangBat(trangThaiMoi);
        ca.setNgayCapNhat(LocalDateTime.now());
        CaLam saved = caLamRepository.save(ca);
        return toDTO(saved);
    }

    @Transactional
    public void delete(Long id) {
        CaLam ca = caLamRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy ca làm"));
        long soLich = caLamRepository.demLichTheoCa(id);
        if (soLich > 0) {
            throw new BiChanException(
                "Còn " + soLich + " lịch làm việc đang gắn với ca \"" + ca.getTenCa() + "\" - hãy xóa hoặc đổi các lịch đó trước");
        }
        caLamRepository.deleteById(id);
    }

    private String chuanHoaVaKiemTra(CaLamRequest req, Long idHienTai) {
        if (req == null) {
            throw new IllegalArgumentException("Dữ liệu ca làm không được để trống");
        }
        String tenChuan = req.ten() == null ? "" : req.ten().trim().replaceAll("\\s+", " ");
        if (tenChuan.isEmpty()) {
            throw new IllegalArgumentException("Tên ca làm không được để trống");
        }
        if (tenChuan.length() < 3 || tenChuan.length() > 70) {
            throw new IllegalArgumentException("Tên ca làm phải từ 3 đến 70 ký tự");
        }
        if (!TEN_CA_HOP_LE.matcher(tenChuan).matches() || !CO_CHU_HOAC_SO.matcher(tenChuan).matches()) {
            throw new IllegalArgumentException("Tên ca làm chỉ được chứa chữ cái, chữ số, khoảng trắng và (- _ ())");
        }
        if (req.batDau() == null || req.ketThuc() == null) {
            throw new IllegalArgumentException("Thời gian bắt đầu và kết thúc không được để trống");
        }
        if (req.batDau().equals(req.ketThuc())) {
            throw new IllegalArgumentException("Thời gian bắt đầu và kết thúc không được trùng nhau");
        }
        int bdPhut = req.batDau().getHour() * 60 + req.batDau().getMinute();
        int ktPhut = req.ketThuc().getHour() * 60 + req.ketThuc().getMinute();
        int thoiLuongPhut = (ktPhut - bdPhut + 1440) % 1440;
        if (thoiLuongPhut < 30 || thoiLuongPhut > 720) {
            throw new IllegalArgumentException("Thời lượng ca làm phải từ 30 phút đến 12 giờ");
        }
        kiemTraTrungKhungGioDangBat(req.batDau(), req.ketThuc(), idHienTai);
        return tenChuan;
    }

    private void kiemTraTrungKhungGioDangBat(LocalTime batDau, LocalTime ketThuc, Long idHienTai) {
        List<CaLam> trungKhung = caLamRepository.findAll().stream()
            .filter(c -> !c.getId().equals(idHienTai))
            .filter(c -> Boolean.TRUE.equals(c.getDangBat()))
            .filter(c -> kiemTraTrungKhungGio(c.getBatDau(), c.getKetThuc(), batDau, ketThuc))
            .toList();
        if (!trungKhung.isEmpty()) {
            CaLam trung = trungKhung.get(0);
            throw new DuplicateRecordException(
                "Ca \"" + trung.getTenCa() + "\" đang tồn tại - hãy bỏ ca trước");
        }
    }

    public static boolean kiemTraTrungKhungGio(LocalTime bd1, LocalTime kt1, LocalTime bd2, LocalTime kt2) {
        if (bd1 == null || kt1 == null || bd2 == null || kt2 == null) return false;
        for (int m = 0; m < 1440; m++) {
            LocalTime t = LocalTime.of(m / 60, m % 60);
            if (thuocCa(t, bd1, kt1) && thuocCa(t, bd2, kt2)) {
                return true;
            }
        }
        return false;
    }

    public static boolean thuocCa(LocalTime t, LocalTime bd, LocalTime kt) {
        if (kt.isAfter(bd)) {
            return !t.isBefore(bd) && t.isBefore(kt);
        } else {
            // Ca qua đêm (ví dụ 22:00 - 08:00)
            return !t.isBefore(bd) || t.isBefore(kt);
        }
    }

    private String sinhMa(String ten) {
        String slug = slug(ten);
        if (slug.isEmpty()) slug = "ca";
        String ma = slug;
        int i = 2;
        while (caLamRepository.existsByMaCa(ma)) {
            ma = slug + "-" + i;
            i++;
        }
        return ma;
    }

    static String slug(String ten) {
        String normalized = Normalizer.normalize(ten.toLowerCase(Locale.ROOT), Normalizer.Form.NFD);
        String noMarks = NON_ALNUM.matcher(normalized.replaceAll("\\p{M}+", "")).replaceAll("-");
        return noMarks.replaceAll("(^-+|-+$)", "");
    }

    static CaLamDTO toDTO(CaLam ca) {
        return new CaLamDTO(ca.getId(), ca.getMaCa(), ca.getTenCa(), ca.getBatDau(), ca.getKetThuc(), ca.getDangBat());
    }
}
