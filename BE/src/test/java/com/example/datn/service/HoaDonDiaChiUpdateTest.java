package com.example.datn.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.datn.dto.HoaDon.HoaDonDTO;
import com.example.datn.dto.HoaDon.HoaDonRequest;
import com.example.datn.dto.HoaDon.LichSuHoaDonDTO;
import com.example.datn.entity.HoaDon;
import com.example.datn.entity.KhachHang;
import com.example.datn.entity.LichSuHoaDon;
import com.example.datn.entity.NhanVien;
import com.example.datn.entity.PhieuGiamGia;
import com.example.datn.entity.PhuongThucThanhToan;
import com.example.datn.repository.ChiTietHoaDonRepository;
import com.example.datn.repository.DiaChiKhachHangRepository;
import com.example.datn.repository.HoaDonRepository;
import com.example.datn.repository.KhachHangRepository;
import com.example.datn.repository.LichSuHoaDonRepository;
import com.example.datn.repository.LichSuSuDungPhieuGiamGiaRepository;
import com.example.datn.repository.NhanVienRepository;
import com.example.datn.repository.PhieuGiamGiaRepository;
import com.example.datn.repository.PhuongThucThanhToanRepository;
import com.example.datn.repository.SanPhamChiTietRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;

class HoaDonDiaChiUpdateTest {

    private static final Long HD_ID = 500L;
    private static final Long KH_ID = 100L;
    private static final Long NV_ID = 20L;
    private static final Long PTTT_ID = 1L;
    private static final Long VOUCHER_ID = 10L;

    private final HoaDonRepository hoaDonRepository = mock(HoaDonRepository.class);
    private final ChiTietHoaDonRepository chiTietHoaDonRepository = mock(ChiTietHoaDonRepository.class);
    private final KhachHangRepository khachHangRepository = mock(KhachHangRepository.class);
    private final NhanVienRepository nhanVienRepository = mock(NhanVienRepository.class);
    private final PhuongThucThanhToanRepository phuongThucThanhToanRepository =
        mock(PhuongThucThanhToanRepository.class);
    private final PhieuGiamGiaRepository phieuGiamGiaRepository = mock(PhieuGiamGiaRepository.class);
    private final SanPhamChiTietRepository sanPhamChiTietRepository = mock(SanPhamChiTietRepository.class);
    private final LichSuHoaDonRepository lichSuHoaDonRepository = mock(LichSuHoaDonRepository.class);
    private final LichSuSuDungPhieuGiamGiaRepository lichSuSuDungRepository =
        mock(LichSuSuDungPhieuGiamGiaRepository.class);
    private final DiaChiKhachHangRepository diaChiKhachHangRepository =
        mock(DiaChiKhachHangRepository.class);
    private final GHNService ghnService = mock(GHNService.class);

    private final HoaDonService service = new HoaDonService(
        hoaDonRepository,
        chiTietHoaDonRepository,
        khachHangRepository,
        nhanVienRepository,
        phuongThucThanhToanRepository,
        phieuGiamGiaRepository,
        sanPhamChiTietRepository,
        lichSuHoaDonRepository,
        lichSuSuDungRepository,
        diaChiKhachHangRepository,
        ghnService
    );

    @BeforeEach
    void setUp() {
        when(hoaDonRepository.save(any(HoaDon.class))).thenAnswer(inv -> inv.getArgument(0));
        when(chiTietHoaDonRepository.findByHoaDonId(HD_ID)).thenReturn(List.of());
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private HoaDon onlineOrder(String trangThai) {
        HoaDon hd = new HoaDon();
        hd.setId(HD_ID);
        hd.setMaHoaDon("HD500");
        hd.setLoaiDon("ONLINE");
        hd.setTrangThai(trangThai);
        hd.setDaXoa(false);

        PhuongThucThanhToan pttt = new PhuongThucThanhToan();
        pttt.setId(PTTT_ID);
        pttt.setMaPhuongThuc("COD");
        pttt.setTenPhuongThuc("COD");
        hd.setPhuongThucThanhToan(pttt);

        KhachHang kh = new KhachHang();
        kh.setId(KH_ID);
        kh.setTenKhachHang("Nguyen Van A");
        hd.setKhachHang(kh);

        PhieuGiamGia pgg = new PhieuGiamGia();
        pgg.setId(VOUCHER_ID);
        pgg.setMaPhieuGiamGia("GIAM10");
        hd.setPhieuGiamGia(pgg);

        hd.setTenKhachHang("Nguyen Van A");
        hd.setSoDienThoaiKhachHang("0912345678");
        hd.setDiaChiNhanHang("12 Le Loi, Phuong Ben Nghe, Quan 1");
        hd.setGhiChu("Ghi chu cu [EMAIL:khach@example.com]");
        hd.setPhiVanChuyen(new BigDecimal("35000"));
        hd.setTongTien(new BigDecimal("500000"));
        hd.setTienGiam(new BigDecimal("50000"));
        hd.setTienSauGiamGia(new BigDecimal("485000"));
        return hd;
    }

    private HoaDonRequest matchingRequest() {
        HoaDonRequest req = new HoaDonRequest();
        req.setMaHoaDon("HD500");
        req.setLoaiDon("Online");
        req.setTrangThai("Chờ xác nhận");
        req.setIdPhuongThucThanhToan(PTTT_ID);
        req.setIdKhachHang(KH_ID);
        req.setIdPhieuGiamGia(VOUCHER_ID);
        req.setTenKhachHang("Nguyen Van A");
        req.setSoDienThoaiKhachHang("0912345678");
        req.setDiaChiNhanHang("12 Le Loi, Phuong Ben Nghe, Quan 1");
        req.setGhiChu("Ghi chu cu");
        req.setPhiVanChuyen(new BigDecimal("35000"));
        return req;
    }

    @Test
    void nhanVienSuaDiaChiVaGhiChuKhiChoXacNhan_GiuNguyenPhiVaEmailTagVaLuuLichSu() {
        HoaDon hd = onlineOrder("CHO_XAC_NHAN");
        when(hoaDonRepository.findByIdForUpdate(HD_ID)).thenReturn(Optional.of(hd));

        HoaDonRequest req = matchingRequest();
        req.setDiaChiNhanHang("  99 Nguyen Hue, Phuong Ben Nghe, Quan 1  ");
        req.setGhiChu("Giao buoi chieu");

        HoaDonDTO dto = service.update(HD_ID, req);

        assertThat(dto.getDiaChiNhanHang()).isEqualTo("99 Nguyen Hue, Phuong Ben Nghe, Quan 1");
        assertThat(dto.getGhiChu()).isEqualTo("Giao buoi chieu [EMAIL:khach@example.com]");
        assertThat(dto.getPhiVanChuyen()).isEqualByComparingTo("35000");
        assertThat(dto.getTienSauGiamGia()).isEqualByComparingTo("485000");

        ArgumentCaptor<LichSuHoaDon> lsCaptor = ArgumentCaptor.forClass(LichSuHoaDon.class);
        verify(lichSuHoaDonRepository).save(lsCaptor.capture());
        assertThat(lsCaptor.getValue().getHanhDong()).isEqualTo("CAP_NHAT_DIA_CHI");
        assertThat(lsCaptor.getValue().getGhiChu()).contains("99 Nguyen Hue, Phuong Ben Nghe, Quan 1");
    }

    @Test
    void nhanVienKhongDuocDoiCacTruongDaKhoaTrongThongTinHoaDon() {
        HoaDon hd = onlineOrder("CHO_XAC_NHAN");
        when(hoaDonRepository.findByIdForUpdate(HD_ID)).thenReturn(Optional.of(hd));

        HoaDonRequest reqLoaiDon = matchingRequest();
        reqLoaiDon.setLoaiDon("Tại quầy");
        assertThatThrownBy(() -> service.update(HD_ID, reqLoaiDon))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("loại đơn");

        HoaDonRequest reqPttt = matchingRequest();
        reqPttt.setIdPhuongThucThanhToan(99L);
        assertThatThrownBy(() -> service.update(HD_ID, reqPttt))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("phương thức thanh toán");

        HoaDonRequest reqKh = matchingRequest();
        reqKh.setIdKhachHang(999L);
        assertThatThrownBy(() -> service.update(HD_ID, reqKh))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("tài khoản khách hàng");

        HoaDonRequest reqTen = matchingRequest();
        reqTen.setTenKhachHang("Nguoi Khac");
        assertThatThrownBy(() -> service.update(HD_ID, reqTen))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("tên người nhận hàng");

        HoaDonRequest reqSdt = matchingRequest();
        reqSdt.setSoDienThoaiKhachHang("0988888888");
        assertThatThrownBy(() -> service.update(HD_ID, reqSdt))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("số điện thoại nhận hàng");

        HoaDonRequest reqShip = matchingRequest();
        reqShip.setPhiVanChuyen(new BigDecimal("15000"));
        assertThatThrownBy(() -> service.update(HD_ID, reqShip))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("phí vận chuyển");

        HoaDonRequest reqVoucher = matchingRequest();
        reqVoucher.setIdPhieuGiamGia(88L);
        assertThatThrownBy(() -> service.update(HD_ID, reqVoucher))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("phiếu giảm giá");

        HoaDon posHd = onlineOrder("CHO_XAC_NHAN");
        posHd.setLoaiDon("TAI_QUAY");
        NhanVien nv = new NhanVien();
        nv.setId(NV_ID);
        posHd.setNhanVien(nv);
        when(hoaDonRepository.findByIdForUpdate(HD_ID)).thenReturn(Optional.of(posHd));
        HoaDonRequest reqNv = matchingRequest();
        reqNv.setLoaiDon("Tại quầy");
        reqNv.setIdNhanVien(NV_ID + 1);
        assertThatThrownBy(() -> service.update(HD_ID, reqNv))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("nhân viên phụ trách");

        verify(hoaDonRepository, never()).save(any(HoaDon.class));
    }

    @Test
    void nhanVienSuaDiaChiOnlineRongHoacKyTuLa_BiTuChoi() {
        HoaDon hd = onlineOrder("CHO_XAC_NHAN");
        when(hoaDonRepository.findByIdForUpdate(HD_ID)).thenReturn(Optional.of(hd));

        HoaDonRequest reqBlank = matchingRequest();
        reqBlank.setDiaChiNhanHang("   ");
        assertThatThrownBy(() -> service.update(HD_ID, reqBlank))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("không được để trống");

        HoaDonRequest reqInvalid = matchingRequest();
        reqInvalid.setDiaChiNhanHang("123 <script>");
        assertThatThrownBy(() -> service.update(HD_ID, reqInvalid))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("ký tự không hợp lệ");
    }

    @Test
    void khachHangSuaDiaChiKhiChoXacNhan_ThanhCongVaLuuLichSu() {
        SecurityContextHolder.getContext().setAuthentication(
            new TestingAuthenticationToken(KH_ID, null, List.of(new SimpleGrantedAuthority("ROLE_KHACH_HANG")))
        );
        HoaDon hd = onlineOrder("CHO_XAC_NHAN");
        when(hoaDonRepository.findByIdForUpdate(HD_ID)).thenReturn(Optional.of(hd));

        HoaDonDTO dto = service.capNhatDiaChiCuaToi(HD_ID, "  88 Tran Hung Dao, Quan 5  ");

        assertThat(dto.getDiaChiNhanHang()).isEqualTo("88 Tran Hung Dao, Quan 5");
        assertThat(dto.getPhiVanChuyen()).isEqualByComparingTo("35000");
        assertThat(dto.getTienSauGiamGia()).isEqualByComparingTo("485000");

        ArgumentCaptor<LichSuHoaDon> lsCaptor = ArgumentCaptor.forClass(LichSuHoaDon.class);
        verify(lichSuHoaDonRepository).save(lsCaptor.capture());
        LichSuHoaDon savedHistory = lsCaptor.getValue();
        assertThat(savedHistory.getHanhDong()).isEqualTo("CAP_NHAT_DIA_CHI");
        assertThat(savedHistory.getGhiChu()).contains("88 Tran Hung Dao, Quan 5");

        when(hoaDonRepository.existsById(HD_ID)).thenReturn(true);
        when(lichSuHoaDonRepository.findByIdHoaDonOrderByThoiGianDescIdDesc(HD_ID)).thenReturn(List.of(savedHistory));
        List<LichSuHoaDonDTO> dtos = service.lichSuHoaDon(HD_ID);
        assertThat(dtos).hasSize(1);
        assertThat(dtos.get(0).getHanhDong()).isEqualTo("CAP_NHAT_DIA_CHI");
        assertThat(dtos.get(0).getGhiChu()).isEqualTo(savedHistory.getGhiChu());
    }

    @Test
    void khachHangSuaDiaChiKhiDaXacNhan_BiTuChoi() {
        SecurityContextHolder.getContext().setAuthentication(
            new TestingAuthenticationToken(KH_ID, null, List.of(new SimpleGrantedAuthority("ROLE_KHACH_HANG")))
        );
        HoaDon hd = onlineOrder("DA_XAC_NHAN");
        when(hoaDonRepository.findByIdForUpdate(HD_ID)).thenReturn(Optional.of(hd));

        assertThatThrownBy(() -> service.capNhatDiaChiCuaToi(HD_ID, "88 Tran Hung Dao, Quan 5"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Chờ xác nhận");

        verify(hoaDonRepository, never()).save(any(HoaDon.class));
    }

    @Test
    void khachHangKhacHoacChuaDangNhapSuaDiaChi_BiChan() {
        HoaDon hd = onlineOrder("CHO_XAC_NHAN");
        when(hoaDonRepository.findByIdForUpdate(HD_ID)).thenReturn(Optional.of(hd));

        assertThatThrownBy(() -> service.capNhatDiaChiCuaToi(HD_ID, "88 Tran Hung Dao"))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));

        SecurityContextHolder.getContext().setAuthentication(
            new TestingAuthenticationToken(KH_ID + 1, null, List.of(new SimpleGrantedAuthority("ROLE_KHACH_HANG")))
        );
        assertThatThrownBy(() -> service.capNhatDiaChiCuaToi(HD_ID, "88 Tran Hung Dao"))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));

        SecurityContextHolder.getContext().setAuthentication(
            new TestingAuthenticationToken(KH_ID, null, List.of(new SimpleGrantedAuthority("ROLE_NHAN_VIEN")))
        );
        assertThatThrownBy(() -> service.capNhatDiaChiCuaToi(HD_ID, "88 Tran Hung Dao"))
            .isInstanceOf(ResponseStatusException.class)
            .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));

        verify(hoaDonRepository, never()).save(any(HoaDon.class));
    }

    @Test
    void khachHangSuaDiaChiKhongHopLe_BiTuChoi() {
        SecurityContextHolder.getContext().setAuthentication(
            new TestingAuthenticationToken(KH_ID, null, List.of(new SimpleGrantedAuthority("ROLE_KHACH_HANG")))
        );
        HoaDon hd = onlineOrder("CHO_XAC_NHAN");
        when(hoaDonRepository.findByIdForUpdate(HD_ID)).thenReturn(Optional.of(hd));

        assertThatThrownBy(() -> service.capNhatDiaChiCuaToi(HD_ID, " "))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("không được để trống");

        assertThatThrownBy(() -> service.capNhatDiaChiCuaToi(HD_ID, "A"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("ít nhất 2 ký tự");

        assertThatThrownBy(() -> service.capNhatDiaChiCuaToi(HD_ID, "So 1 <script>"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("ký tự không hợp lệ");
    }
}
