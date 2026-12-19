package com.example.datn.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.datn.dto.Chat.HoiThoaiDTO;
import com.example.datn.dto.Chat.TinNhanDTO;
import com.example.datn.entity.HoiThoai;
import com.example.datn.entity.KhachHang;
import com.example.datn.entity.NhanVien;
import com.example.datn.entity.TinNhan;
import com.example.datn.entity.VaiTro;
import com.example.datn.repository.HoiThoaiRepository;
import com.example.datn.repository.KhachHangRepository;
import com.example.datn.repository.NhanVienRepository;
import com.example.datn.repository.TinNhanRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ChatHopSinhChungTest {

    private final HoiThoaiRepository hoiThoaiRepository = mock(HoiThoaiRepository.class);
    private final TinNhanRepository tinNhanRepository = mock(TinNhanRepository.class);
    private final KhachHangRepository khachHangRepository = mock(KhachHangRepository.class);
    private final NhanVienRepository nhanVienRepository = mock(NhanVienRepository.class);

    private final ChatService service = new ChatService(
        hoiThoaiRepository,
        tinNhanRepository,
        khachHangRepository,
        nhanVienRepository
    );

    private NhanVien nhanVien(long id, String tenTk) {
        NhanVien nv = new NhanVien();
        nv.setId(id);
        nv.setTenTaiKhoan(tenTk);
        VaiTro vt = new VaiTro();
        vt.setId(3L);
        vt.setMaVaiTro("STAFF");
        nv.setVaiTro(vt);
        nv.setTrangThai(true);
        return nv;
    }

    private HoiThoai hoiThoaiDangMo(NhanVien phuTrach) {
        HoiThoai h = new HoiThoai();
        h.setId(10L);
        h.setLoai(HoiThoai.LOAI_NHAN_VIEN);
        h.setTrangThai(HoiThoai.TRANG_THAI_DANG_MO);
        h.setNhanVienPhuTrach(phuTrach);
        h.setTongTinKhach(1);
        h.setTongTinNhanVien(1);
        return h;
    }

    private void chuanBiGuiTin(HoiThoai h) {
        when(hoiThoaiRepository.findByIdAndLoai(10L, HoiThoai.LOAI_NHAN_VIEN)).thenReturn(Optional.of(h));
        when(tinNhanRepository.save(any(TinNhan.class))).thenAnswer(inv -> inv.getArgument(0));
        when(hoiThoaiRepository.save(any(HoiThoai.class))).thenAnswer(inv -> inv.getArgument(0));
        when(nhanVienRepository.findById(4L)).thenReturn(Optional.of(nhanVien(4L, "duc")));
        when(nhanVienRepository.findById(5L)).thenReturn(Optional.of(nhanVien(5L, "linh")));
    }

    @Test
    void guiTinNhanVien_NVKhacVoiNguoiPhuTrach_VanGuiDuoc() {
        HoiThoai h = hoiThoaiDangMo(nhanVien(4L, "duc"));
        chuanBiGuiTin(h);

        assertThatCode(() -> service.guiTinNhanVien(10L, 5L, "Minh tra loi ban nhe"))
            .doesNotThrowAnyException();
    }

    @Test
    void tinNhanVien_HienTenTaiKhoanNguoiTraLoi() {
        HoiThoai h = hoiThoaiDangMo(nhanVien(4L, "duc"));
        chuanBiGuiTin(h);

        TinNhanDTO dto = service.guiTinNhanVien(10L, 4L, "Tra loi tu duc");

        assertThat(dto.getTenNguoiGui()).isEqualTo("duc");
    }

    @Test
    void layHoiThoaiKhachDangNhap_DatTenTaiKhoanLamTenKhach() {
        KhachHang kh = new KhachHang();
        kh.setId(2L);
        kh.setTenTaiKhoan("smokekh01");
        kh.setTenKhachHang("Nguyen Van A");
        when(khachHangRepository.findById(2L)).thenReturn(Optional.of(kh));
        when(hoiThoaiRepository.save(any(HoiThoai.class))).thenAnswer(inv -> inv.getArgument(0));

        HoiThoaiDTO dto = service.layHoiThoaiNhanVien(2L, null);

        assertThat(dto.getTenKhach()).isEqualTo("smokekh01");
    }

    @Test
    void layTinNhanVien_NVKhacPhuTrach_VanXemDuoc() {
        HoiThoai h = hoiThoaiDangMo(nhanVien(4L, "duc"));
        when(hoiThoaiRepository.findByIdAndLoai(10L, HoiThoai.LOAI_NHAN_VIEN)).thenReturn(Optional.of(h));
        TinNhan t = new TinNhan();
        t.setId(1L);
        t.setHoiThoai(h);
        t.setLoaiNguoiGui(TinNhan.GUI_KHACH);
        t.setNoiDung("Can mua giay");
        when(tinNhanRepository.timMoiHon(10L, 0L)).thenReturn(java.util.List.of(t));

        assertThat(service.layTinNhanVien(10L, 5L, 0L)).hasSize(1);
    }

    @Test
    void chiTietHoiThoaiKhach_TraVeTrangThaiDong_KhongTaoMoi() {
        HoiThoai h = new HoiThoai();
        h.setId(22L);
        h.setLoai(HoiThoai.LOAI_NHAN_VIEN);
        h.setTrangThai(HoiThoai.TRANG_THAI_DONG);
        KhachHang kh = new KhachHang();
        kh.setId(2L);
        h.setKhachHang(kh);

        when(hoiThoaiRepository.findByIdAndLoai(22L, HoiThoai.LOAI_NHAN_VIEN)).thenReturn(Optional.of(h));

        HoiThoaiDTO dto = service.chiTietHoiThoaiKhach(22L, 2L, null);
        assertThat(dto.getId()).isEqualTo(22L);
        assertThat(dto.getTrangThai()).isEqualTo(HoiThoai.TRANG_THAI_DONG);
    }

    @Test
    void xoaLichSuAI_XoaTinNhanVaResetDem() {
        HoiThoai ai = new HoiThoai();
        ai.setId(99L);
        ai.setLoai(HoiThoai.LOAI_AI);
        ai.setTrangThai(HoiThoai.TRANG_THAI_DANG_MO);
        ai.setTongTinKhach(3);
        ai.setTongTinNhanVien(3);

        when(hoiThoaiRepository.findByLoaiAndKhachHangIdAndTrangThai(
            HoiThoai.LOAI_AI, 2L, HoiThoai.TRANG_THAI_DANG_MO
        )).thenReturn(List.of(ai));

        service.xoaLichSuAI(2L, null);

        verify(tinNhanRepository).xoaTheoHoiThoai(99L);
        assertThat(ai.getTongTinKhach()).isZero();
        assertThat(ai.getTongTinNhanVien()).isZero();
    }

    @Test
    void chiTietHoiThoaiKhach_Qua10PhutKhongHoatDong_TuDongDong() {
        HoiThoai h = hoiThoaiDangMo(nhanVien(4L, "duc"));
        KhachHang kh = new KhachHang();
        kh.setId(2L);
        h.setKhachHang(kh);
        h.setNgayCapNhat(LocalDateTime.now().minusMinutes(11));

        when(hoiThoaiRepository.findByIdAndLoai(10L, HoiThoai.LOAI_NHAN_VIEN)).thenReturn(Optional.of(h));
        when(hoiThoaiRepository.save(any(HoiThoai.class))).thenAnswer(inv -> inv.getArgument(0));

        HoiThoaiDTO dto = service.chiTietHoiThoaiKhach(10L, 2L, null);

        assertThat(dto.getTrangThai()).isEqualTo(HoiThoai.TRANG_THAI_DONG);
    }

    @Test
    void guiTinKhach_Qua10PhutKhongHoatDong_TuDongDongVaBaoLoi() {
        HoiThoai h = hoiThoaiDangMo(nhanVien(4L, "duc"));
        KhachHang kh = new KhachHang();
        kh.setId(2L);
        h.setKhachHang(kh);
        h.setNgayCapNhat(LocalDateTime.now().minusMinutes(11));

        when(hoiThoaiRepository.findByIdAndLoai(10L, HoiThoai.LOAI_NHAN_VIEN)).thenReturn(Optional.of(h));
        when(hoiThoaiRepository.save(any(HoiThoai.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThatThrownBy(() -> service.guiTinKhach(10L, 2L, null, "Alo"))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("2 phút");
        assertThat(h.getTrangThai()).isEqualTo(HoiThoai.TRANG_THAI_DONG);
    }

    @Test
    void guiTinNhanVien_Qua10PhutKhongHoatDong_TuDongDongVaBaoLoi() {
        HoiThoai h = hoiThoaiDangMo(nhanVien(4L, "duc"));
        h.setNgayCapNhat(LocalDateTime.now().minusMinutes(11));

        when(hoiThoaiRepository.findByIdAndLoai(10L, HoiThoai.LOAI_NHAN_VIEN)).thenReturn(Optional.of(h));
        when(hoiThoaiRepository.save(any(HoiThoai.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThatThrownBy(() -> service.guiTinNhanVien(10L, 4L, "Chào bạn"))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("2 phút");
        assertThat(h.getTrangThai()).isEqualTo(HoiThoai.TRANG_THAI_DONG);
    }

    @Test
    void layHoiThoaiNhanVien_PhienCuQua10Phut_DongPhienCuVaTaoPhienMoi() {
        HoiThoai cu = new HoiThoai();
        cu.setId(77L);
        cu.setLoai(HoiThoai.LOAI_NHAN_VIEN);
        cu.setTrangThai(HoiThoai.TRANG_THAI_DANG_MO);
        cu.setNgayCapNhat(LocalDateTime.now().minusMinutes(12));

        KhachHang kh = new KhachHang();
        kh.setId(2L);
        kh.setTenTaiKhoan("kh02");

        when(hoiThoaiRepository.findFirstByLoaiAndKhachHangIdAndTrangThaiInOrderByNgayCapNhatDesc(
            eq(HoiThoai.LOAI_NHAN_VIEN), eq(2L), any()
        )).thenReturn(Optional.of(cu));
        when(khachHangRepository.findById(2L)).thenReturn(Optional.of(kh));
        when(hoiThoaiRepository.save(any(HoiThoai.class))).thenAnswer(inv -> {
            HoiThoai saved = inv.getArgument(0);
            if (saved.getId() == null) saved.setId(78L);
            return saved;
        });

        HoiThoaiDTO moi = service.layHoiThoaiNhanVien(2L, null);

        assertThat(cu.getTrangThai()).isEqualTo(HoiThoai.TRANG_THAI_DONG);
        assertThat(moi.getId()).isEqualTo(78L);
        assertThat(moi.getTrangThai()).isEqualTo(HoiThoai.TRANG_THAI_CHO_TIEP_NHAN);
    }

    @Test
    void dongCacPhienNhanVienHetHan_DongTatCaPhienQua10Phut() {
        HoiThoai h1 = hoiThoaiDangMo(nhanVien(4L, "duc"));
        h1.setNgayCapNhat(LocalDateTime.now().minusMinutes(15));
        HoiThoai h2 = new HoiThoai();
        h2.setId(11L);
        h2.setLoai(HoiThoai.LOAI_NHAN_VIEN);
        h2.setTrangThai(HoiThoai.TRANG_THAI_CHO_TIEP_NHAN);
        h2.setNgayCapNhat(LocalDateTime.now().minusMinutes(20));

        when(hoiThoaiRepository.findByLoaiAndTrangThaiInAndNgayCapNhatBefore(
            eq(HoiThoai.LOAI_NHAN_VIEN), any(), any(LocalDateTime.class)
        )).thenReturn(List.of(h1, h2));

        int count = service.dongCacPhienNhanVienHetHan();

        assertThat(count).isEqualTo(2);
        assertThat(h1.getTrangThai()).isEqualTo(HoiThoai.TRANG_THAI_DONG);
        assertThat(h2.getTrangThai()).isEqualTo(HoiThoai.TRANG_THAI_DONG);
    }

    @Test
    void layHoiThoaiNhanVienDangMo_KhongCoPhien_TraVeNullKhongTaoMoi() {
        when(hoiThoaiRepository.findFirstByLoaiAndKhachHangIdAndTrangThaiInOrderByNgayCapNhatDesc(
            eq(HoiThoai.LOAI_NHAN_VIEN), eq(2L), any()
        )).thenReturn(Optional.empty());

        HoiThoaiDTO dto = service.layHoiThoaiNhanVienDangMo(2L, null);

        assertThat(dto).isNull();
        verify(hoiThoaiRepository, never()).save(any(HoiThoai.class));
    }

    @Test
    void layHoiThoaiNhanVienDangMo_PhienCuQua10Phut_TuDongDongVaTraVeNull() {
        HoiThoai cu = hoiThoaiDangMo(nhanVien(4L, "duc"));
        cu.setNgayCapNhat(LocalDateTime.now().minusMinutes(12));
        when(hoiThoaiRepository.findFirstByLoaiAndKhachHangIdAndTrangThaiInOrderByNgayCapNhatDesc(
            eq(HoiThoai.LOAI_NHAN_VIEN), eq(2L), any()
        )).thenReturn(Optional.of(cu));
        when(hoiThoaiRepository.save(any(HoiThoai.class))).thenAnswer(inv -> inv.getArgument(0));

        HoiThoaiDTO dto = service.layHoiThoaiNhanVienDangMo(2L, null);

        assertThat(dto).isNull();
        assertThat(cu.getTrangThai()).isEqualTo(HoiThoai.TRANG_THAI_DONG);
    }

    @Test
    void lienKetVaDangNhap_ChuaCoHoiThoaiNao_TraVeNullKhongTaoMoi() {
        KhachHang kh = new KhachHang();
        kh.setId(2L);
        kh.setTenTaiKhoan("kh02");
        kh.setTenKhachHang("Khach Demo");
        when(khachHangRepository.findById(2L)).thenReturn(Optional.of(kh));
        when(hoiThoaiRepository.findFirstByLoaiAndMaAnDanhAndTrangThaiInOrderByNgayCapNhatDesc(
            eq(HoiThoai.LOAI_NHAN_VIEN), any(), any()
        )).thenReturn(Optional.empty());
        when(hoiThoaiRepository.findFirstByLoaiAndKhachHangIdAndTrangThaiInOrderByNgayCapNhatDesc(
            eq(HoiThoai.LOAI_NHAN_VIEN), eq(2L), any()
        )).thenReturn(Optional.empty());

        HoiThoaiDTO dto = service.lienKetVaDangNhap(2L, "anon-uuid");

        assertThat(dto).isNull();
        verify(hoiThoaiRepository, never()).save(any(HoiThoai.class));
    }

    @Test
    void chiTietHoiThoaiKhach_Qua10Phut_GhiTinNhanHeThongTuDongDong() {
        HoiThoai h = hoiThoaiDangMo(nhanVien(4L, "duc"));
        KhachHang kh = new KhachHang();
        kh.setId(2L);
        h.setKhachHang(kh);
        h.setNgayCapNhat(LocalDateTime.now().minusMinutes(11));

        when(hoiThoaiRepository.findByIdAndLoai(10L, HoiThoai.LOAI_NHAN_VIEN)).thenReturn(Optional.of(h));
        when(hoiThoaiRepository.save(any(HoiThoai.class))).thenAnswer(inv -> inv.getArgument(0));

        service.chiTietHoiThoaiKhach(10L, 2L, null);

        verify(tinNhanRepository).save(any(TinNhan.class));
    }

    @Test
    void danhGiaHoiThoai_PhienDaDongHopLe_LuuSoSaoVaNhanXet() {
        HoiThoai h = new HoiThoai();
        h.setId(55L);
        h.setLoai(HoiThoai.LOAI_NHAN_VIEN);
        h.setTrangThai(HoiThoai.TRANG_THAI_DONG);
        KhachHang kh = new KhachHang();
        kh.setId(2L);
        kh.setTenKhachHang("Nguyen Minh Thuan");
        kh.setSoDienThoai("0966580403");
        h.setKhachHang(kh);

        when(hoiThoaiRepository.findByIdAndLoai(55L, HoiThoai.LOAI_NHAN_VIEN)).thenReturn(Optional.of(h));
        when(hoiThoaiRepository.save(any(HoiThoai.class))).thenAnswer(inv -> inv.getArgument(0));

        HoiThoaiDTO dto = service.danhGiaHoiThoai(55L, 2L, null, 4, "  Tư vấn nhiệt tình  ");

        assertThat(dto.getSoSao()).isEqualTo(4);
        assertThat(dto.getNhanXetDanhGia()).isEqualTo("Tư vấn nhiệt tình");
        assertThat(dto.getHoTenKhach()).isEqualTo("Nguyen Minh Thuan");
        assertThat(dto.getSoDienThoaiKhach()).isEqualTo("0966580403");
        assertThat(dto.getDaXuLyDanhGia()).isFalse();
    }

    @Test
    void danhGiaHoiThoai_PhienDangMoHoacSoSaoSai_BiTuChoi() {
        HoiThoai h = hoiThoaiDangMo(nhanVien(4L, "duc"));
        KhachHang kh = new KhachHang();
        kh.setId(2L);
        h.setKhachHang(kh);
        h.setNgayCapNhat(LocalDateTime.now());
        when(hoiThoaiRepository.findByIdAndLoai(10L, HoiThoai.LOAI_NHAN_VIEN)).thenReturn(Optional.of(h));

        assertThatThrownBy(() -> service.danhGiaHoiThoai(10L, 2L, null, 5, null))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("kết thúc");

        h.setTrangThai(HoiThoai.TRANG_THAI_DONG);
        assertThatThrownBy(() -> service.danhGiaHoiThoai(10L, 2L, null, 6, null))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void danhDauDaXuLyDanhGia_CapNhatCoDaXuLy() {
        HoiThoai h = new HoiThoai();
        h.setId(55L);
        h.setLoai(HoiThoai.LOAI_NHAN_VIEN);
        h.setTrangThai(HoiThoai.TRANG_THAI_DONG);
        h.setSoSao(2);
        h.setDaXuLyDanhGia(false);
        when(hoiThoaiRepository.findByIdAndLoai(55L, HoiThoai.LOAI_NHAN_VIEN)).thenReturn(Optional.of(h));
        when(hoiThoaiRepository.save(any(HoiThoai.class))).thenAnswer(inv -> inv.getArgument(0));

        HoiThoaiDTO dto = service.danhDauDaXuLyDanhGia(55L, 4L);

        assertThat(dto.getDaXuLyDanhGia()).isTrue();
    }

    @Test
    void daHetHanPhienNhanVien_Moc2Phut_ChinhXacBien() {
        LocalDateTime now = LocalDateTime.now();
        HoiThoai h = hoiThoaiDangMo(nhanVien(4L, "duc"));

        h.setNgayCapNhat(now.minusSeconds(30));
        assertThat(ChatService.daHetHanPhienNhanVien(h, now)).isFalse();
        assertThat(ChatService.tinhThoiGianConLaiGiay(h, now)).isEqualTo(90L);

        h.setNgayCapNhat(now.minusSeconds(125));
        assertThat(ChatService.daHetHanPhienNhanVien(h, now)).isTrue();
        assertThat(ChatService.tinhThoiGianConLaiGiay(h, now)).isZero();
    }
}
