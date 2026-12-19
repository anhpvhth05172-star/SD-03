package com.example.datn.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.datn.dto.CaLamViecDto;
import com.example.datn.dto.DotGiamGia.GiaKhuyenMai;
import com.example.datn.dto.HoaDon.ChiTietHoaDonRequest;
import com.example.datn.dto.HoaDon.HoaDonDTO;
import com.example.datn.dto.HoaDon.HoaDonRequest;
import com.example.datn.entity.ChiTietHoaDon;
import com.example.datn.entity.HoaDon;
import com.example.datn.entity.KhachHang;
import com.example.datn.entity.NhanVien;
import com.example.datn.entity.PhuongThucThanhToan;
import com.example.datn.entity.SanPham;
import com.example.datn.entity.SanPhamChiTiet;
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
import com.example.datn.service.impls.GiaService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

class HoaDonValidationTest {

    private static final Long SPCT_ID = 9L;
    private static final Long KH_ID = 100L;
    private static final Long HD_ID = 500L;
    private static final Long PTTT_ID = 1L;
    private static final Long NV_ID = 1L;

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
    private final GiaoCaService giaoCaService = mock(GiaoCaService.class);
    private final GiaService giaService = mock(GiaService.class);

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

        private PhuongThucThanhToan phuongThucThanhToan() {
            PhuongThucThanhToan p = new PhuongThucThanhToan();
            p.setId(PTTT_ID);
            p.setMaPhuongThuc("TIEN_MAT");
            p.setTenPhuongThuc("Tiền mặt tại quầy");
            p.setTrangThai(true);
            return p;
        }

    @BeforeEach
    void datPhuongThucThanhToan() {
        when(phuongThucThanhToanRepository.findById(PTTT_ID))
            .thenReturn(Optional.of(phuongThucThanhToan()));
        when(nhanVienRepository.findById(NV_ID)).thenReturn(Optional.of(nhanVien()));
        // Nhan vien dang nhap tai quay: kiemTraNguoiTaoHoaDon yeu cau principal Long + ROLE_NHAN_VIEN
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken(
            NV_ID, "n/a", List.of(new SimpleGrantedAuthority("ROLE_NHAN_VIEN"))));
        // giaoCaService/giaService la field @Autowired, khong truyen qua constructor
        ReflectionTestUtils.setField(service, "giaoCaService", giaoCaService);
        ReflectionTestUtils.setField(service, "giaService", giaService);
        when(giaoCaService.getDangMoOf(NV_ID)).thenReturn(
            CaLamViecDto.builder().id(1L).trangThai("DANG_MO").build());
    }

    @AfterEach
    void xoaSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private NhanVien nhanVien() {
        NhanVien nv = new NhanVien();
        nv.setId(NV_ID);
        nv.setTenTaiKhoan("admin");
        nv.setTrangThai(true);
        return nv;
    }

    private SanPhamChiTiet spct(boolean trangThaiSpct, boolean trangThaiSanPham) {
        SanPhamChiTiet spct = new SanPhamChiTiet();
        spct.setId(SPCT_ID);
        spct.setMaChiTietSanPham("SPCT01");
        spct.setGiaBan(new BigDecimal("500000"));
        spct.setSoLuong(10);
        spct.setTrangThai(trangThaiSpct);
        SanPham sp = new SanPham();
        sp.setId(1L);
        sp.setMaSanPham("SP001");
        sp.setTenSanPham("Giay test");
        sp.setTrangThai(trangThaiSanPham);
        spct.setSanPham(sp);
        return spct;
    }

    private void chuanBi(SanPhamChiTiet spct) {
        when(hoaDonRepository.existsByMaHoaDon(anyString())).thenReturn(false);
        when(sanPhamChiTietRepository.findById(SPCT_ID)).thenReturn(Optional.of(spct));
        when(sanPhamChiTietRepository.findAllByIdForUpdate(anyCollection())).thenReturn(List.of(spct));
        when(giaService.tinhGia(anyCollection())).thenReturn(
            Map.of(SPCT_ID, new GiaKhuyenMai(new BigDecimal("500000"), null, new BigDecimal("500000"))));
        when(hoaDonRepository.save(any(HoaDon.class))).thenAnswer(inv -> {
            HoaDon h = inv.getArgument(0);
            h.setId(HD_ID);
            return h;
        });
        when(chiTietHoaDonRepository.findByHoaDonId(anyLong())).thenReturn(List.of());
    }

    private HoaDonRequest yeuCau(BigDecimal donGia) {
        HoaDonRequest req = new HoaDonRequest();
        req.setMaHoaDon("HDVAL001");
        req.setLoaiDon("Tại quầy");
        req.setTrangThai("Chờ xác nhận");
        req.setIdPhuongThucThanhToan(PTTT_ID);
        req.setIdNhanVien(NV_ID);
        req.setPhiVanChuyen(new BigDecimal("50000"));
        req.setTenKhachHang("Nguyen Van A");
        req.setSoDienThoaiKhachHang("0912345678");
        ChiTietHoaDonRequest dong = new ChiTietHoaDonRequest();
        dong.setIdSanPhamChiTiet(SPCT_ID);
        dong.setSoLuong(1);
        dong.setDonGia(donGia);
        req.setChiTiet(List.of(dong));
        return req;
    }

    private HoaDon hoaDon(String trangThai) {
        HoaDon h = new HoaDon();
        h.setId(HD_ID);
        h.setMaHoaDon("HD001");
        h.setLoaiDon("ONLINE");
        h.setTrangThai(trangThai);
        h.setDaXoa(false);
        return h;
    }


    @Test
    void giaBanBienTheBang0_BiTuChoi() {
        chuanBi(spct(true, true));
        when(giaService.tinhGia(anyCollection()))
            .thenReturn(Map.of(SPCT_ID, new GiaKhuyenMai(BigDecimal.ZERO, null, BigDecimal.ZERO)));

        assertThatThrownBy(() -> service.create(yeuCau(BigDecimal.ZERO)))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Giá bán của biến thể không hợp lệ");
    }

    @Test
    void giaBanBienTheNull_BiTuChoi() {
        chuanBi(spct(true, true));
        when(giaService.tinhGia(anyCollection()))
            .thenReturn(Map.of(SPCT_ID, new GiaKhuyenMai(null, null, null)));

        assertThatThrownBy(() -> service.create(yeuCau(null)))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Giá bán của biến thể không hợp lệ");
    }

    @Test
    void sanPhamChiTietNgungBan_BiTuChoi() {
        chuanBi(spct(false, true));

        assertThatThrownBy(() -> service.create(yeuCau(new BigDecimal("500000"))))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("đã ngừng bán");
    }

    @Test
    void sanPhamChaNgungBan_BiTuChoi() {
        chuanBi(spct(true, false));

        assertThatThrownBy(() -> service.create(yeuCau(new BigDecimal("500000"))))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("đã ngừng bán");
    }


    @Test
    void khachHangVoHieuHoa_BiTuChoi() {
        chuanBi(spct(true, true));
        KhachHang kh = new KhachHang();
        kh.setId(KH_ID);
        kh.setTenKhachHang("Khách test");
        kh.setTrangThai(false);
        when(khachHangRepository.findById(KH_ID)).thenReturn(Optional.of(kh));
        HoaDonRequest req = yeuCau(new BigDecimal("500000"));
        req.setIdKhachHang(KH_ID);

        assertThatThrownBy(() -> service.create(req))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Khách hàng đã bị vô hiệu hóa");
    }

    @Test
    void tenKhachHangChiKhoangTrang_BiTuChoi() {
        chuanBi(spct(true, true));
        HoaDonRequest req = yeuCau(new BigDecimal("500000"));
        req.setTenKhachHang("     ");
        req.setGhiChu("   ");

        assertThatThrownBy(() -> service.create(req))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Tên khách hàng không được để trống");
    }

    @Test
    void tenKhachHangRong_BiTuChoi() {
        chuanBi(spct(true, true));
        HoaDonRequest req = yeuCau(new BigDecimal("500000"));
        req.setTenKhachHang("");

        assertThatThrownBy(() -> service.create(req))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Tên khách hàng không được để trống");
    }

    @Test
    void ghiChuChiKhoangTrang_VanTaoDuoc() {
        chuanBi(spct(true, true));
        HoaDonRequest req = yeuCau(new BigDecimal("500000"));
        req.setGhiChu("   ");

        HoaDonDTO dto = service.create(req);

        assertThat(dto.getId()).isEqualTo(HD_ID);
        ArgumentCaptor<HoaDon> cap = ArgumentCaptor.forClass(HoaDon.class);
        verify(hoaDonRepository).save(cap.capture());
        assertThat(cap.getValue().getGhiChu()).isNull();
    }


    @Test
    void tenKhachHangKyTuCam_BiTuChoi() {
        chuanBi(spct(true, true));
        HoaDonRequest req = yeuCau(new BigDecimal("500000"));
        req.setTenKhachHang("Nguyen Van A@#$");

        assertThatThrownBy(() -> service.create(req))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Tên khách hàng chứa ký tự không hợp lệ");
    }

    @Test
    void tenKhachHangChuaSo_BiTuChoi() {
        chuanBi(spct(true, true));
        HoaDonRequest req = yeuCau(new BigDecimal("500000"));
        req.setTenKhachHang("Nguyen Van A1");

        assertThatThrownBy(() -> service.create(req))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Tên khách hàng chứa ký tự không hợp lệ");
    }

    @Test
    void tenKhachHangChuaSoVaKyTuDacBiet_BiTuChoi() {
        chuanBi(spct(true, true));
        HoaDonRequest req = yeuCau(new BigDecimal("500000"));
        req.setTenKhachHang("Nguyen Van 2@");

        assertThatThrownBy(() -> service.create(req))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Tên khách hàng chứa ký tự không hợp lệ");
    }

    @Test
    void tenKhachHangQuaDai_BiTuChoi() {
        chuanBi(spct(true, true));
        HoaDonRequest req = yeuCau(new BigDecimal("500000"));
        req.setTenKhachHang("Nguyen Van A ".repeat(20));

        assertThatThrownBy(() -> service.create(req))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Tên khách hàng quá độ dài tối đa");
    }

    @Test
    void soDienThoaiCoChu_BiTuChoi() {
        chuanBi(spct(true, true));
        HoaDonRequest req = yeuCau(new BigDecimal("500000"));
        req.setSoDienThoaiKhachHang("090abc1234");

        assertThatThrownBy(() -> service.create(req))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Số điện thoại phải gồm 10 hoặc 11 chữ số");
    }

    @Test
    void soDienThoaiCong84_BiTuChoi() {
        chuanBi(spct(true, true));
        HoaDonRequest req = yeuCau(new BigDecimal("500000"));
        req.setSoDienThoaiKhachHang("+84901234567");

        assertThatThrownBy(() -> service.create(req))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Số điện thoại phải gồm 10 hoặc 11 chữ số");
    }

    @Test
    void soDienThoaiRong_BiTuChoi() {
        chuanBi(spct(true, true));
        HoaDonRequest req = yeuCau(new BigDecimal("500000"));
        req.setLoaiDon("Online");
        req.setDiaChiNhanHang("123 Duong ABC, Quan 1, TP HCM");
        req.setSoDienThoaiKhachHang("  ");

        assertThatThrownBy(() -> service.create(req))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Số điện thoại không được để trống");
    }

    @Test
    void soDienThoai9So_BiTuChoi() {
        chuanBi(spct(true, true));
        HoaDonRequest req = yeuCau(new BigDecimal("500000"));
        req.setSoDienThoaiKhachHang("091234567");

        assertThatThrownBy(() -> service.create(req))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Số điện thoại phải gồm 10 hoặc 11 chữ số");
    }

    @Test
    void soDienThoai12So_BiTuChoi() {
        chuanBi(spct(true, true));
        HoaDonRequest req = yeuCau(new BigDecimal("500000"));
        req.setSoDienThoaiKhachHang("091234567890");

        assertThatThrownBy(() -> service.create(req))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Số điện thoại phải gồm 10 hoặc 11 chữ số");
    }

    @Test
    void soDienThoai11So_TaoDuoc() {
        chuanBi(spct(true, true));
        HoaDonRequest req = yeuCau(new BigDecimal("500000"));
        req.setSoDienThoaiKhachHang("09123456789");

        HoaDonDTO dto = service.create(req);

        assertThat(dto.getId()).isEqualTo(HD_ID);
    }

    @Test
    void diaChiKyTuCam_BiTuChoi() {
        chuanBi(spct(true, true));
        HoaDonRequest req = yeuCau(new BigDecimal("500000"));
        req.setDiaChiNhanHang("123 Le Loi # Q1");

        assertThatThrownBy(() -> service.create(req))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Địa chỉ nhận hàng chứa ký tự không hợp lệ");
    }

    @Test
    void ghiChuQuaDai_BiTuChoi() {
        chuanBi(spct(true, true));
        HoaDonRequest req = yeuCau(new BigDecimal("500000"));
        req.setGhiChu("a".repeat(1001));

        assertThatThrownBy(() -> service.create(req))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Ghi chú quá độ dài tối đa");
    }

    @Test
    void maQuaDai_BiTuChoi() {
        chuanBi(spct(true, true));
        HoaDonRequest req = yeuCau(new BigDecimal("500000"));
        req.setMaHoaDon("X".repeat(51));

        assertThatThrownBy(() -> service.create(req))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Mã hóa đơn quá độ dài tối đa");
    }

    @Test
    void textHopLe_TaoThanhCong() {
        chuanBi(spct(true, true));
        HoaDonRequest req = yeuCau(new BigDecimal("500000"));
        req.setTenKhachHang("Nguyễn Văn A");
        req.setSoDienThoaiKhachHang("0912345678");
        req.setDiaChiNhanHang("123/45 Lê Lợi, Q.1 - TP.HCM");
        req.setGhiChu("Ghi chú dòng chính ok.");

        HoaDonDTO dto = service.create(req);

        assertThat(dto.getId()).isEqualTo(HD_ID);
        ArgumentCaptor<HoaDon> cap = ArgumentCaptor.forClass(HoaDon.class);
        verify(hoaDonRepository).save(cap.capture());
        assertThat(cap.getValue().getTenKhachHang()).isEqualTo("Nguyễn Văn A");
        assertThat(cap.getValue().getDiaChiNhanHang()).isEqualTo("123/45 Lê Lợi, Q.1 - TP.HCM");
    }


    @Test
    void phuongThucThanhToanRong_BiTuChoi() {
        chuanBi(spct(true, true));
        HoaDonRequest req = yeuCau(new BigDecimal("500000"));
        req.setIdPhuongThucThanhToan(null);

        assertThatThrownBy(() -> service.create(req))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Phương thức thanh toán không được để trống");
    }

    @Test
    void phuongThucThanhToanKhongTonTai_BiTuChoi() {
        chuanBi(spct(true, true));
        HoaDonRequest req = yeuCau(new BigDecimal("500000"));
        req.setIdPhuongThucThanhToan(999L);

        assertThatThrownBy(() -> service.create(req))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Phương thức thanh toán không tồn tại");
    }


    @Test
    void doiNhanVien_TaiQuay_KhiSua_BiTuChoi() {
        chuanBi(spct(true, true));
        HoaDon hd = hoaDon("CHO_XAC_NHAN");
        hd.setLoaiDon("TAI_QUAY");
        hd.setPhiVanChuyen(new BigDecimal("50000"));
        NhanVien nv = new NhanVien();
        nv.setId(NV_ID);
        hd.setNhanVien(nv);
        when(hoaDonRepository.findByIdForUpdate(HD_ID)).thenReturn(Optional.of(hd));
        HoaDonRequest req = yeuCau(new BigDecimal("500000"));
        req.setMaHoaDon("HD001");
        req.setIdNhanVien(999L);

        assertThatThrownBy(() -> service.update(HD_ID, req))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Không được thay đổi nhân viên phụ trách");
    }

    @Test
    void doiLoaiDon_KhiSua_BiTuChoi() {
        chuanBi(spct(true, true));
        HoaDon hd = hoaDon("CHO_XAC_NHAN");
        hd.setPhiVanChuyen(new BigDecimal("50000"));
        when(hoaDonRepository.findByIdForUpdate(HD_ID)).thenReturn(Optional.of(hd));
        HoaDonRequest req = yeuCau(new BigDecimal("500000"));
        req.setMaHoaDon("HD001");
        req.setLoaiDon("Tại quầy");

        assertThatThrownBy(() -> service.update(HD_ID, req))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Không được thay đổi loại đơn");
    }

    @Test
    void phiVanChuyenNull_MacDinhBang0_TaoDuoc() {
        chuanBi(spct(true, true));
        HoaDonRequest req = yeuCau(new BigDecimal("500000"));
        req.setPhiVanChuyen(null);

        HoaDonDTO dto = service.create(req);
        assertThat(dto.getId()).isEqualTo(HD_ID);
    }

    @Test
    void phiVanChuyenAm_BiTuChoi() {
        chuanBi(spct(true, true));
        HoaDonRequest req = yeuCau(new BigDecimal("500000"));
        req.setPhiVanChuyen(new BigDecimal("-1000"));

        assertThatThrownBy(() -> service.create(req))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Phí vận chuyển không được âm");
    }

    @Test
    void phiVanChuyenBang0_TaoDuoc() {
        chuanBi(spct(true, true));
        HoaDonRequest req = yeuCau(new BigDecimal("500000"));
        req.setPhiVanChuyen(BigDecimal.ZERO);

        HoaDonDTO dto = service.create(req);
        assertThat(dto.getId()).isEqualTo(HD_ID);
    }

    @Test
    void phiVanChuyenTaiQuay500_VanTaoDuocPhiBiDongBang0() {
        chuanBi(spct(true, true));
        HoaDonRequest req = yeuCau(new BigDecimal("500000"));
        req.setPhiVanChuyen(new BigDecimal("500"));

        HoaDonDTO dto = service.create(req);

        assertThat(dto.getId()).isEqualTo(HD_ID);
        assertThat(dto.getPhiVanChuyen()).isEqualByComparingTo("0");
    }

    @Test
    void phiVanChuyenTaiQuay50000_BiDongBang0() {
        chuanBi(spct(true, true));
        HoaDonRequest req = yeuCau(new BigDecimal("500000"));

        HoaDonDTO dto = service.create(req);

        assertThat(dto.getPhiVanChuyen()).isEqualByComparingTo("0");
    }

    @Test
    void phiVanChuyenBang1000_TaiQuayBiDongBang0() {
        chuanBi(spct(true, true));
        HoaDonRequest req = yeuCau(new BigDecimal("500000"));
        req.setPhiVanChuyen(new BigDecimal("1000"));

        HoaDonDTO dto = service.create(req);

        assertThat(dto.getId()).isEqualTo(HD_ID);
        assertThat(dto.getPhiVanChuyen()).isEqualByComparingTo("0");
    }

    @Test
    void phiVanChuyen1001_TaiQuayBiDongBang0() {
        chuanBi(spct(true, true));
        HoaDonRequest req = yeuCau(new BigDecimal("500000"));
        req.setPhiVanChuyen(new BigDecimal("1001"));

        HoaDonDTO dto = service.create(req);

        assertThat(dto.getId()).isEqualTo(HD_ID);
        assertThat(dto.getPhiVanChuyen()).isEqualByComparingTo("0");
    }

    @Test
    void trangThaiRong_BiTuChoi() {
        chuanBi(spct(true, true));
        HoaDonRequest req = yeuCau(new BigDecimal("500000"));
        req.setTrangThai("  ");

        assertThatThrownBy(() -> service.create(req))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Trạng thái không được để trống");
    }

    @Test
    void trangThaiNgoaiDanhSach_BiTuChoi() {
        chuanBi(spct(true, true));
        HoaDonRequest req = yeuCau(new BigDecimal("500000"));
        req.setTrangThai("Dang giao");

        assertThatThrownBy(() -> service.create(req))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Trạng thái không hợp lệ");
    }

    @Test
    void onlineKhongDiaChi_BiTuChoi() {
        chuanBi(spct(true, true));
        HoaDonRequest req = yeuCau(new BigDecimal("500000"));
        req.setLoaiDon("Online");

        assertThatThrownBy(() -> service.create(req))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Đơn online phải có địa chỉ nhận hàng");
    }

    @Test
    void taoDonTrangThaiGiaoHangThatBai_BiTuChoi() {
        chuanBi(spct(true, true));
        HoaDonRequest req = yeuCau(new BigDecimal("500000"));
        req.setTrangThai("Giao hàng thất bại");

        assertThatThrownBy(() -> service.create(req))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Trạng thái không hợp lệ");

        verify(hoaDonRepository, never()).save(any(HoaDon.class));
    }

    @Test
    void taoDonTrangThaiDangGiaoHang_BiTuChoi() {
        chuanBi(spct(true, true));
        HoaDonRequest req = yeuCau(new BigDecimal("500000"));
        req.setTrangThai("Đang giao hàng");

        assertThatThrownBy(() -> service.create(req))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Trạng thái khởi tạo không hợp lệ");
    }

    @Test
    void taoDonTrangThaiDaHoanThanh_VanTaoDuoc() {
        chuanBi(spct(true, true));
        HoaDonRequest req = yeuCau(new BigDecimal("500000"));
        req.setTrangThai("Đã hoàn thành");

        HoaDonDTO dto = service.create(req);

        assertThat(dto.getId()).isEqualTo(HD_ID);
    }

    @Test
    void taiQuayKhongDiaChi_TaoDuoc() {
        chuanBi(spct(true, true));
        HoaDonRequest req = yeuCau(new BigDecimal("500000"));
        req.setLoaiDon("Tại quầy");

        HoaDonDTO dto = service.create(req);

        assertThat(dto.getId()).isEqualTo(HD_ID);
    }


    @Test
    void khongChoSuaHoaDonDaXacNhan() {
        when(hoaDonRepository.findByIdForUpdate(HD_ID)).thenReturn(Optional.of(hoaDon("DA_XAC_NHAN")));

        assertThatThrownBy(() -> service.update(HD_ID, yeuCau(new BigDecimal("500000"))))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Chỉ hóa đơn Chờ xác nhận mới được sửa");
    }

    @Test
    void suaHoaDonChoXacNhan_GiuMaVaTrangThaiCapNhatTruong() {
        chuanBi(spct(true, true));
        HoaDon hd = hoaDon("CHO_XAC_NHAN");
        hd.setLoaiDon("TAI_QUAY");
        hd.setTenKhachHang("Nguyen Van A");
        hd.setSoDienThoaiKhachHang("0912345678");
        hd.setPhiVanChuyen(new BigDecimal("50000"));
        hd.setDiaChiNhanHang("10 Le Loi");
        when(hoaDonRepository.findByIdForUpdate(HD_ID)).thenReturn(Optional.of(hd));
        HoaDonRequest req = yeuCau(new BigDecimal("500000"));
        req.setMaHoaDon("HD001");
        req.setDiaChiNhanHang("123 Nguyen Trai, Quan 1");
        req.setGhiChu("Giao gio hanh chinh");

        HoaDonDTO dto = service.update(HD_ID, req);

        assertThat(dto.getId()).isEqualTo(HD_ID);
        assertThat(dto.getMaHoaDon()).isEqualTo("HD001");
        assertThat(dto.getTrangThai()).isEqualTo("Chờ xác nhận");
        assertThat(dto.getTenKhachHang()).isEqualTo("Nguyen Van A");
        assertThat(dto.getDiaChiNhanHang()).isEqualTo("123 Nguyen Trai, Quan 1");
        assertThat(dto.getGhiChu()).isEqualTo("Giao gio hanh chinh");
    }

    @Test
    void khongChoDoiMaHoaDon_KhiSua() {
        when(hoaDonRepository.findByIdForUpdate(HD_ID)).thenReturn(Optional.of(hoaDon("CHO_XAC_NHAN")));
        HoaDonRequest req = yeuCau(new BigDecimal("500000"));
        req.setMaHoaDon("HDKHAC001");

        assertThatThrownBy(() -> service.update(HD_ID, req))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Không được thay đổi mã hóa đơn");
    }

    @Test
    void khongChoSuaHoaDonDaXacNhan_KhongTaoMoi() {
        when(hoaDonRepository.findByIdForUpdate(HD_ID)).thenReturn(Optional.of(hoaDon("DA_XAC_NHAN")));

        assertThatThrownBy(() -> service.update(HD_ID, yeuCau(new BigDecimal("500000"))))
            .isInstanceOf(IllegalArgumentException.class);

        verify(hoaDonRepository, never()).save(any(HoaDon.class));
    }

    @Test
    void khongChoXoaHoaDonDaHoanThanh() {
        when(hoaDonRepository.findById(HD_ID)).thenReturn(Optional.of(hoaDon("DA_HOAN_THANH")));

        assertThatThrownBy(() -> service.delete(HD_ID))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Chỉ hóa đơn Chờ xác nhận hoặc Đã hủy mới được xóa");
    }

    @Test
    void chuyenTrangThaiSai_BiTuChoi() {
        when(hoaDonRepository.findByIdForUpdate(HD_ID)).thenReturn(Optional.of(hoaDon("CHO_XAC_NHAN")));

        assertThatThrownBy(() -> service.doiTrangThai(HD_ID, "Đã giao hàng"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Không được chuyển từ Chờ xác nhận sang Đã giao hàng");
    }

    @Test
    void chuyenTrangThaiHopLe_ThanhCongVaGhiLichSu() {
        HoaDon hd = hoaDon("CHO_XAC_NHAN");
        hd.setDiaChiNhanHang("12 Le Loi, Phuong Ben Nghe, Quan 1");
        hd.setToProvinceId(202);
        hd.setToDistrictId(1442);
        hd.setToWardCode("20107");
        hd.setPhiVanChuyen(new BigDecimal("36300"));
        when(hoaDonRepository.findByIdForUpdate(HD_ID)).thenReturn(Optional.of(hd));
        when(hoaDonRepository.save(any(HoaDon.class))).thenAnswer(inv -> inv.getArgument(0));

        HoaDonDTO dto = service.doiTrangThai(HD_ID, "Đã xác nhận");

        assertThat(dto.getTrangThai()).isEqualTo("Đã xác nhận");
        verify(lichSuHoaDonRepository).save(any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void trungBienTheTrongChiTiet_GopThanhMotDongDeKhongViPhamUnique() {
        chuanBi(spct(true, true));
        when(hoaDonRepository.existsById(HD_ID)).thenReturn(true);
        HoaDonRequest req = yeuCau(new BigDecimal("500000"));
        ChiTietHoaDonRequest d1 = new ChiTietHoaDonRequest();
        d1.setIdSanPhamChiTiet(SPCT_ID);
        d1.setSoLuong(2);
        d1.setDonGia(new BigDecimal("500000"));
        ChiTietHoaDonRequest d2 = new ChiTietHoaDonRequest();
        d2.setIdSanPhamChiTiet(SPCT_ID);
        d2.setSoLuong(1);
        d2.setDonGia(new BigDecimal("500000"));
        req.setChiTiet(List.of(d1, d2));

        service.create(req);

        ArgumentCaptor<List<ChiTietHoaDon>> captor = ArgumentCaptor.forClass(List.class);
        verify(chiTietHoaDonRepository).saveAllAndFlush(captor.capture());
        List<ChiTietHoaDon> saved = captor.getValue();
        assertThat(saved).hasSize(1);
        assertThat(saved.get(0).getSoLuong()).isEqualTo(3);
        assertThat(saved.get(0).getThanhTien()).isEqualByComparingTo("1500000");
    }

    @Test
    void khachHangDaTonTaiCoSoTrongTen_DuocChapNhanKhiTaoHoaDon() {
        chuanBi(spct(true, true));
        when(hoaDonRepository.existsById(HD_ID)).thenReturn(true);
        KhachHang kh = new KhachHang();
        kh.setId(KH_ID);
        kh.setTenKhachHang("pickersmoke1791617480");
        kh.setTrangThai(true);
        when(khachHangRepository.findById(KH_ID)).thenReturn(Optional.of(kh));

        HoaDonRequest req = yeuCau(new BigDecimal("500000"));
        req.setIdKhachHang(KH_ID);
        req.setTenKhachHang("pickersmoke1791617480");

        HoaDonDTO dto = service.create(req);

        assertThat(dto).isNotNull();
    }

    @Test
    @SuppressWarnings("unchecked")
    void taoHoaDonKhongCoDotGiamGia_KhongLuuSnapshotGiamGia() {
        SanPhamChiTiet variant = spct(true, true);
        variant.setGiaBan(new BigDecimal("1000000"));
        chuanBi(variant);
        when(hoaDonRepository.existsById(HD_ID)).thenReturn(true);
        when(giaService.tinhGia(anyCollection())).thenReturn(
            Map.of(SPCT_ID, new GiaKhuyenMai(new BigDecimal("1000000"), BigDecimal.ZERO, new BigDecimal("1000000"))));

        HoaDonRequest req = yeuCau(new BigDecimal("100000"));
        service.create(req);

        ArgumentCaptor<List<ChiTietHoaDon>> captor = ArgumentCaptor.forClass(List.class);
        verify(chiTietHoaDonRepository).saveAllAndFlush(captor.capture());
        ChiTietHoaDon saved = captor.getValue().get(0);
        assertThat(saved.getDonGia()).isEqualByComparingTo("100000");
        assertThat(saved.getGiaGoc()).isNull();
        assertThat(saved.getPhanTramGiam()).isNull();
    }

    @Test
    @SuppressWarnings("unchecked")
    void taoHoaDonCoDotGiamGiaLucMua_LuuSnapshotGiaGocVaPhanTramGiam() {
        SanPhamChiTiet variant = spct(true, true);
        variant.setGiaBan(new BigDecimal("1000000"));
        chuanBi(variant);
        when(hoaDonRepository.existsById(HD_ID)).thenReturn(true);
        when(giaService.tinhGia(anyCollection())).thenReturn(
            Map.of(SPCT_ID, new GiaKhuyenMai(new BigDecimal("1000000"), new BigDecimal("15"), new BigDecimal("850000"))));

        HoaDonRequest req = yeuCau(new BigDecimal("850000"));
        service.create(req);

        ArgumentCaptor<List<ChiTietHoaDon>> captor = ArgumentCaptor.forClass(List.class);
        verify(chiTietHoaDonRepository).saveAllAndFlush(captor.capture());
        ChiTietHoaDon saved = captor.getValue().get(0);
        assertThat(saved.getDonGia()).isEqualByComparingTo("850000");
        assertThat(saved.getGiaGoc()).isEqualByComparingTo("1000000");
        assertThat(saved.getPhanTramGiam()).isEqualByComparingTo("15");
    }

    @Test
    @SuppressWarnings("unchecked")
    void taoHoaDonMuaGiaGocKhiBienTheCoDotGiamGia_KhongLuuBadgeGiamGia() {
        SanPhamChiTiet variant = spct(true, true);
        variant.setGiaBan(new BigDecimal("1000000"));
        chuanBi(variant);
        when(hoaDonRepository.existsById(HD_ID)).thenReturn(true);
        when(giaService.tinhGia(anyCollection())).thenReturn(
            Map.of(SPCT_ID, new GiaKhuyenMai(new BigDecimal("1000000"), new BigDecimal("15"), new BigDecimal("850000"))));

        HoaDonRequest req = yeuCau(new BigDecimal("1000000"));
        service.create(req);

        ArgumentCaptor<List<ChiTietHoaDon>> captor = ArgumentCaptor.forClass(List.class);
        verify(chiTietHoaDonRepository).saveAllAndFlush(captor.capture());
        ChiTietHoaDon saved = captor.getValue().get(0);
        assertThat(saved.getDonGia()).isEqualByComparingTo("1000000");
        assertThat(saved.getGiaGoc()).isNull();
        assertThat(saved.getPhanTramGiam()).isNull();
    }

    @Test
    void donTaiQuayKhachLeKhongCoSdt_LuuNullKhongDienSdtGia() {
        chuanBi(spct(true, true));
        when(hoaDonRepository.existsById(HD_ID)).thenReturn(true);
        HoaDonRequest req = yeuCau(new BigDecimal("500000"));
        req.setTenKhachHang("Khách lẻ");
        req.setSoDienThoaiKhachHang("   ");

        HoaDonDTO dto = service.create(req);

        assertThat(dto.getSoDienThoaiKhachHang()).isNull();
    }
}
