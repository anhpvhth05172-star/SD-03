-- =============================================================================
-- POLYSHOES (SD-03) - SCRIPT DỌN SẠCH & CHUẨN BỊ DỮ LIỆU DEMO
-- =============================================================================
-- Mục đích:
--   1. Dọn toàn bộ dữ liệu test cũ (hóa đơn, giao ca, lịch làm, hội thoại,
--      phiên đăng nhập, giỏ hàng, phiếu/đợt giảm giá cũ, sản phẩm test SP022/220/221).
--   2. Chỉ giữ lại đúng 3 tài khoản chính (mật khẩu mặc định: jacksonks@0104):
--        - Admin      (nhan_vien - ADMIN): anhpvhth05172@gmail.com
--        - Nhân viên  (nhan_vien - STAFF): duc@gmail.com
--        - Khách hàng (khach_hang - USER): jacksonks2008@gmail.com
--   3. Giữ lại & chuẩn hóa danh mục 21 sản phẩm thật (SP001 - SP021), bật trạng
--      thái kinh doanh, tồn kho = 30, trọng lượng >= 500g (để test GHN).
--   4. Tạo bộ dữ liệu demo sạch theo ngày hiện tại (GETDATE()):
--        - Lịch làm việc cho duc@gmail.com đủ 3 ca từ hôm qua đến +6 ngày
--          (để mở ca POS bất kỳ lúc nào khi demo).
--        - 1 ca đã kết ca mẫu (CA_DEMO_01) khớp số liệu với 2 đơn tại quầy.
--        - 2 đợt giảm giá đang hoạt động + 4 phiếu giảm giá (3 công khai, 1 cá nhân).
--        - 10 hóa đơn mẫu đủ trạng thái (7 đã hoàn thành cho Thống kê + 3 đơn Online
--          Chờ xác nhận / Đã xác nhận / Đang giao hàng để demo xử lý đơn & sửa địa chỉ).
--
-- Lưu ý an toàn:
--   - File đặt ngoài thư mục db/migration/ nên Spring Boot KHÔNG tự chạy.
--   - Hãy BACKUP database trước khi chạy:
--       sqlcmd -S localhost -E -Q "BACKUP DATABASE PolyShoesDB TO DISK = N'C:\Temp\PolyShoesDB_before_demo.bak' WITH INIT"
--   - Chạy script (bắt buộc -f 65001 để giữ chuẩn tiếng Việt UTF-8):
--       sqlcmd -S localhost -E -d PolyShoesDB -f 65001 -i BE\src\main\resources\db\demo_clean_data.sql
-- =============================================================================

SET NOCOUNT ON;
SET XACT_ABORT ON;
SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
GO

BEGIN TRY
    BEGIN TRANSACTION;

    -- =========================================================================
    -- 1. XÓA DỮ LIỆU GIAO DỊCH / TEST CŨ THEO ĐÚNG THỨ TỰ KHÓA NGOẠI (CON -> CHA)
    -- =========================================================================
    DELETE FROM dbo.tin_nhan;
    DELETE FROM dbo.hoi_thoai;
    DELETE FROM dbo.phien_dang_nhap;
    DELETE FROM dbo.gio_hang_chi_tiet;
    DELETE FROM dbo.gio_hang;

    DELETE FROM dbo.lich_su_su_dung_phieu_giam_gia;
    DELETE FROM dbo.khach_hang_phieu_giam_gia;
    DELETE FROM dbo.lich_su_hoa_don;
    DELETE FROM dbo.chi_tiet_hoa_don;
    DELETE FROM dbo.hoa_don;

    DELETE FROM dbo.lich_su_ca;
    DELETE FROM dbo.ca_lam_viec;
    DELETE FROM dbo.lich_lam_viec;

    DELETE FROM dbo.dot_giam_gia_chi_tiet;
    DELETE FROM dbo.dot_giam_gia;
    DELETE FROM dbo.phieu_giam_gia;
    DELETE FROM dbo.dia_chi_khach_hang;

    -- Xóa các sản phẩm test tạo tay (SP022 sneacker, SP220 Giày Sneaker, SP221 poly...)
    DELETE FROM dbo.san_pham_chi_tiet
    WHERE id_san_pham IN (
        SELECT id FROM dbo.san_pham
        WHERE id > 21
           OR ma_san_pham IN ('SP022', 'SP220', 'SP221')
           OR ten_san_pham IN (N'sneacker', N'Giày Sneaker', N'poly')
    );

    DELETE FROM dbo.hinh_anh_san_pham
    WHERE id_san_pham IN (
        SELECT id FROM dbo.san_pham
        WHERE id > 21
           OR ma_san_pham IN ('SP022', 'SP220', 'SP221')
           OR ten_san_pham IN (N'sneacker', N'Giày Sneaker', N'poly')
    );

    DELETE FROM dbo.san_pham
    WHERE id > 21
       OR ma_san_pham IN ('SP022', 'SP220', 'SP221')
       OR ten_san_pham IN (N'sneacker', N'Giày Sneaker', N'poly');

    -- =========================================================================
    -- 2. GIỮ LẠI ĐÚNG 3 EMAIL CHÍNH & CHUẨN HÓA TÀI KHOẢN (MẬT KHẨU: jacksonks@0104)
    -- =========================================================================
    DECLARE @pwdDemo VARCHAR(255) = '$2a$10$edx4lY00AmExDPxkinWKh.MEU1a5dH3Yxx2wo8qngAgTXXS.3QoGq';

    -- Đảm bảo đủ 2 vai trò chuẩn ADMIN & STAFF
    DECLARE @idVaiTroAdmin BIGINT = (SELECT TOP 1 id FROM dbo.vai_tro WHERE ma_vai_tro = 'ADMIN');
    IF @idVaiTroAdmin IS NULL
    BEGIN
        INSERT INTO dbo.vai_tro (ma_vai_tro, ten_vai_tro, mo_ta, trang_thai)
        VALUES ('ADMIN', N'Quản trị viên', N'Toàn quyền quản trị hệ thống', 1);
        SET @idVaiTroAdmin = SCOPE_IDENTITY();
    END;

    DECLARE @idVaiTroStaff BIGINT = (SELECT TOP 1 id FROM dbo.vai_tro WHERE ma_vai_tro = 'STAFF');
    IF @idVaiTroStaff IS NULL
    BEGIN
        INSERT INTO dbo.vai_tro (ma_vai_tro, ten_vai_tro, mo_ta, trang_thai)
        VALUES ('STAFF', N'Nhân viên', N'Nhân viên bán hàng và xử lý đơn hàng', 1);
        SET @idVaiTroStaff = SCOPE_IDENTITY();
    END;

    -- 2.1. Dọn nhan_vien: chỉ giữ 1 bản ghi cho anhpvhth05172@gmail.com (ADMIN) và duc@gmail.com (STAFF)
    DECLARE @idAdmin BIGINT = (SELECT MIN(id) FROM dbo.nhan_vien WHERE LOWER(LTRIM(RTRIM(email))) = 'anhpvhth05172@gmail.com');
    DECLARE @idStaff BIGINT = (SELECT MIN(id) FROM dbo.nhan_vien WHERE LOWER(LTRIM(RTRIM(email))) = 'duc@gmail.com');

    DELETE FROM dbo.nhan_vien
    WHERE (@idAdmin IS NULL OR id <> @idAdmin)
      AND (@idStaff IS NULL OR id <> @idStaff);

    IF @idAdmin IS NOT NULL
    BEGIN
        UPDATE dbo.nhan_vien
        SET id_vai_tro    = @idVaiTroAdmin,
            ma_nhan_vien  = 'AnhPVH',
            ten_tai_khoan = N'Phạm Vũ Hoàng Anh',
            email         = 'anhpvhth05172@gmail.com',
            mat_khau      = @pwdDemo,
            so_dien_thoai = '0987654321',
            gioi_tinh     = N'NAM',
            que_quan      = N'Thành phố Hà Nội',
            phuong        = N'Phường Văn Miếu - Quốc Tử Giám',
            dia_chi_cu_the = N'242 Xã Đàn',
            ngay_sinh     = '2004-06-16',
            trang_thai    = 1,
            ngay_cap_nhat = SYSDATETIME(),
            nguoi_cap_nhat = N'demo-script'
        WHERE id = @idAdmin;
    END
    ELSE
    BEGIN
        INSERT INTO dbo.nhan_vien (
            id_vai_tro, ma_nhan_vien, ten_tai_khoan, mat_khau, email,
            so_dien_thoai, gioi_tinh, que_quan, phuong, dia_chi_cu_the,
            ngay_sinh, trang_thai, nguoi_tao
        )
        VALUES (
            @idVaiTroAdmin, 'AnhPVH', N'Phạm Vũ Hoàng Anh', @pwdDemo, 'anhpvhth05172@gmail.com',
            '0987654321', N'NAM', N'Thành phố Hà Nội', N'Phường Văn Miếu - Quốc Tử Giám', N'242 Xã Đàn',
            '2004-06-16', 1, N'demo-script'
        );
        SET @idAdmin = SCOPE_IDENTITY();
    END;

    IF @idStaff IS NOT NULL
    BEGIN
        UPDATE dbo.nhan_vien
        SET id_vai_tro    = @idVaiTroStaff,
            ma_nhan_vien  = 'DucLH',
            ten_tai_khoan = N'Lê Huỳnh Đức',
            email         = 'duc@gmail.com',
            mat_khau      = @pwdDemo,
            so_dien_thoai = '0987654322',
            gioi_tinh     = N'NAM',
            que_quan      = N'Thành phố Hà Nội',
            phuong        = N'Phường Dịch Vọng Hậu',
            dia_chi_cu_the = N'123 Cầu Giấy',
            ngay_sinh     = '2003-03-15',
            trang_thai    = 1,
            ngay_cap_nhat = SYSDATETIME(),
            nguoi_cap_nhat = N'demo-script'
        WHERE id = @idStaff;
    END
    ELSE
    BEGIN
        INSERT INTO dbo.nhan_vien (
            id_vai_tro, ma_nhan_vien, ten_tai_khoan, mat_khau, email,
            so_dien_thoai, gioi_tinh, que_quan, phuong, dia_chi_cu_the,
            ngay_sinh, trang_thai, nguoi_tao
        )
        VALUES (
            @idVaiTroStaff, 'DucLH', N'Lê Huỳnh Đức', @pwdDemo, 'duc@gmail.com',
            '0987654322', N'NAM', N'Thành phố Hà Nội', N'Phường Dịch Vọng Hậu', N'123 Cầu Giấy',
            '2003-03-15', 1, N'demo-script'
        );
        SET @idStaff = SCOPE_IDENTITY();
    END;

    -- 2.2. Dọn khach_hang: chỉ giữ 1 bản ghi cho jacksonks2008@gmail.com (USER)
    DECLARE @idKhachHang BIGINT = (SELECT MIN(id) FROM dbo.khach_hang WHERE LOWER(LTRIM(RTRIM(email))) = 'jacksonks2008@gmail.com');

    DELETE FROM dbo.khach_hang
    WHERE @idKhachHang IS NULL OR id <> @idKhachHang;

    IF @idKhachHang IS NOT NULL
    BEGIN
        UPDATE dbo.khach_hang
        SET ma_khach_hang = 'KH000001',
            ten_tai_khoan = N'hoanganh',
            ten_khach_hang = N'Phạm Vũ Hoàng Anh',
            email         = 'jacksonks2008@gmail.com',
            mat_khau      = @pwdDemo,
            so_dien_thoai = '0987654323',
            so_cccd       = '001204012345',
            ngay_sinh     = '2004-06-16',
            gioi_tinh     = N'NAM',
            trang_thai    = 1,
            vai_tro       = N'USER',
            ngay_cap_nhat = SYSDATETIME(),
            nguoi_cap_nhat = N'demo-script'
        WHERE id = @idKhachHang;
    END
    ELSE
    BEGIN
        INSERT INTO dbo.khach_hang (
            ma_khach_hang, ten_tai_khoan, ten_khach_hang, email, mat_khau,
            so_dien_thoai, so_cccd, ngay_sinh, gioi_tinh, trang_thai, vai_tro, nguoi_tao
        )
        VALUES (
            'KH000001', N'hoanganh', N'Phạm Vũ Hoàng Anh', 'jacksonks2008@gmail.com', @pwdDemo,
            '0987654323', '001204012345', '2004-06-16', N'NAM', 1, N'USER', N'demo-script'
        );
        SET @idKhachHang = SCOPE_IDENTITY();
    END;

    -- Thêm 2 địa chỉ giao hàng sạch cho khách hàng demo
    INSERT INTO dbo.dia_chi_khach_hang (
        id_khach_hang, ma_dia_chi, ten_chi_chi, thanh_pho, phuong, dia_chi_cu_the, mac_dinh, trang_thai
    )
    VALUES
        (@idKhachHang, 'DC001', N'Nhà riêng', N'Thành phố Hà Nội', N'Phường Văn Miếu - Quốc Tử Giám', N'242 Xã Đàn', 1, 1),
        (@idKhachHang, 'DC002', N'Văn phòng', N'Thành phố Hà Nội', N'Phường Cầu Giấy', N'99 Cầu Giấy', 0, 1);

    -- =========================================================================
    -- 3. CHUẨN HÓA DANH MỤC SẢN PHẨM, CA LÀM & CẤU HÌNH FREESHIP
    -- =========================================================================
    UPDATE dbo.san_pham
    SET trang_thai = 1,
        ngay_cap_nhat = SYSDATETIME();

    UPDATE dbo.san_pham_chi_tiet
    SET trang_thai = 1,
        so_luong = 30,
        trong_luong = CASE WHEN trong_luong IS NULL OR trong_luong <= 0 THEN 500 ELSE trong_luong END,
        gia_ban = CASE WHEN gia_ban IS NULL OR gia_ban < 1000 THEN 1250000 ELSE gia_ban END;

    -- Bật đủ 3 ca làm chuẩn
    UPDATE dbo.ca_lam SET dang_bat = 1;

    -- Mốc freeship demo: đơn từ 5.000.000đ miễn phí vận chuyển
    IF EXISTS (SELECT 1 FROM dbo.cau_hinh_he_thong WHERE ma_cau_hinh = 'FREESHIP_THRESHOLD')
    BEGIN
        UPDATE dbo.cau_hinh_he_thong
        SET gia_tri = N'5000000',
            ngay_cap_nhat = SYSDATETIME(),
            nguoi_cap_nhat = N'demo-script'
        WHERE ma_cau_hinh = 'FREESHIP_THRESHOLD';
    END
    ELSE
    BEGIN
        INSERT INTO dbo.cau_hinh_he_thong (ma_cau_hinh, gia_tri, nguoi_cap_nhat)
        VALUES ('FREESHIP_THRESHOLD', N'5000000', N'demo-script');
    END;

    -- =========================================================================
    -- 4. LỊCH LÀM VIỆC & 1 CA ĐÃ KẾT CA MẪU (KHÔNG ĐỂ CA ĐANG MỞ ĐỂ DEMO MỞ CA)
    -- =========================================================================
    DECLARE @today DATE = CAST(GETDATE() AS DATE);
    DECLARE @yesterday DATETIME2 = DATEADD(DAY, -1, CAST(@today AS DATETIME2));

    -- Xếp lịch đủ cả 3 ca cho nhân viên duc@gmail.com từ hôm qua đến +6 ngày
    -- (giúp mở ca bán hàng tại quầy ngay dù demo ở bất kỳ khung giờ nào trong ngày)
    DECLARE @d INT = -1;
    WHILE @d <= 6
    BEGIN
        INSERT INTO dbo.lich_lam_viec (id_nhan_vien, id_ca_lam, ngay_lam, nguoi_tao)
        SELECT @idStaff, cl.id, DATEADD(DAY, @d, @today), N'demo-script'
        FROM dbo.ca_lam cl
        WHERE cl.dang_bat = 1;

        SET @d += 1;
    END;

    DECLARE @idCaSang BIGINT = (SELECT TOP 1 id FROM dbo.ca_lam WHERE ma_ca = N'sang' ORDER BY id);
    IF @idCaSang IS NULL SET @idCaSang = (SELECT TOP 1 id FROM dbo.ca_lam ORDER BY id);

    DECLARE @idCaLamViec1 BIGINT;
    INSERT INTO dbo.ca_lam_viec (
        ma_ca, id_nhan_vien, id_ca_lam, ten_quy,
        thoi_gian_mo, thoi_gian_ket, tien_dau_ca, trang_thai,
        tong_hoa_don, tong_doanh_thu, tien_mat_thu, tien_khong_mat,
        tien_hoan_mat, tien_du_kien, tien_thuc_te, chenh_lech,
        ghi_chu_mo, da_xoa, ngay_tao
    )
    VALUES (
        'CA_DEMO_01', @idStaff, @idCaSang, N'Quầy tổng 01',
        DATEADD(HOUR, 8, @yesterday), DATEADD(HOUR, 15, @yesterday), 2000000, 'DA_KET_CA',
        0, 0, 0, 0,
        0, 2000000, 2000000, 0,
        N'Bàn giao két tiền đầu ngày chuẩn bị demo', 0, DATEADD(HOUR, 8, @yesterday)
    );
    SET @idCaLamViec1 = SCOPE_IDENTITY();

    INSERT INTO dbo.lich_su_ca (id_ca_lam_viec, hanh_dong, id_nhan_vien, thoi_gian, ghi_chu)
    VALUES
        (@idCaLamViec1, 'MO_CA',  @idStaff, DATEADD(HOUR, 8, @yesterday),  N'Nhân viên Lê Huỳnh Đức mở ca sáng'),
        (@idCaLamViec1, 'KET_CA', @idStaff, DATEADD(HOUR, 15, @yesterday), N'Kết ca đúng số tiền dự kiến, không chênh lệch');

    -- =========================================================================
    -- 5. ĐỢT GIẢM GIÁ & PHIẾU GIẢM GIÁ MẪU ĐANG HOẠT ĐỘNG
    -- =========================================================================
    DECLARE @now DATETIME2 = SYSDATETIME();
    DECLARE @idDgg1 BIGINT, @idDgg2 BIGINT;

    INSERT INTO dbo.dot_giam_gia (
        ma_dot_giam_gia, ten_dot_giam_gia, phan_tram_giam, ngay_bat_dau, ngay_ket_thuc, trang_thai, mo_ta, ngay_tao
    )
    VALUES (
        'DGG_DEMO_01', N'Ưu đãi Sneaker Mùa Lễ Hội', 15,
        DATEADD(DAY, -1, @now), DATEADD(DAY, 30, @now), 1,
        N'Giảm 15% cho các mẫu sneaker nổi bật Nike, Adidas, Puma', @now
    );
    SET @idDgg1 = SCOPE_IDENTITY();

    INSERT INTO dbo.dot_giam_gia_chi_tiet (id_dot_giam_gia, id_san_pham_chi_tiet, ngay_tao, trang_thai)
    SELECT @idDgg1, ct.id, @now, 1
    FROM dbo.san_pham_chi_tiet ct
    JOIN dbo.san_pham sp ON sp.id = ct.id_san_pham
    WHERE sp.ma_san_pham IN ('SP001', 'SP002', 'SP003');

    INSERT INTO dbo.dot_giam_gia (
        ma_dot_giam_gia, ten_dot_giam_gia, phan_tram_giam, ngay_bat_dau, ngay_ket_thuc, trang_thai, mo_ta, ngay_tao
    )
    VALUES (
        'DGG_DEMO_02', N'Flash Sale Giày Chạy Bộ', 20,
        DATEADD(DAY, -1, @now), DATEADD(DAY, 14, @now), 1,
        N'Giảm 20% dòng giày chạy bộ ASICS và On Cloud', @now
    );
    SET @idDgg2 = SCOPE_IDENTITY();

    INSERT INTO dbo.dot_giam_gia_chi_tiet (id_dot_giam_gia, id_san_pham_chi_tiet, ngay_tao, trang_thai)
    SELECT @idDgg2, ct.id, @now, 1
    FROM dbo.san_pham_chi_tiet ct
    JOIN dbo.san_pham sp ON sp.id = ct.id_san_pham
    WHERE sp.ma_san_pham IN ('SP008', 'SP014');

    -- 4 phiếu giảm giá sạch (3 công khai + 1 cá nhân riêng cho jacksonks2008@gmail.com)
    DECLARE @idPgg10 BIGINT, @idPgg20 BIGINT, @idPgg100k BIGINT, @idPggVip BIGINT;

    INSERT INTO dbo.phieu_giam_gia (
        ma_phieu_giam_gia, ten_phieu_giam_gia, loai_giam_gia, gia_tri_giam, giam_toi_da,
        hoa_don_toi_thieu, ngay_bat_dau, ngay_ket_thuc, so_luong, so_luong_da_su_dung,
        trang_thai, mo_ta, gioi_han_moi_tai_khoan, pham_vi
    )
    VALUES (
        'PGG_DEMO10', N'Giảm 10% đơn từ 500K', 'PERCENT', 10, 200000,
        500000, DATEADD(DAY, -15, @now), DATEADD(DAY, 30, @now), 100, 2,
        1, N'Áp dụng cho đơn từ 500.000đ, giảm tối đa 200.000đ', 5, N'CONG_KHAI'
    );
    SET @idPgg10 = SCOPE_IDENTITY();

    INSERT INTO dbo.phieu_giam_gia (
        ma_phieu_giam_gia, ten_phieu_giam_gia, loai_giam_gia, gia_tri_giam, giam_toi_da,
        hoa_don_toi_thieu, ngay_bat_dau, ngay_ket_thuc, so_luong, so_luong_da_su_dung,
        trang_thai, mo_ta, gioi_han_moi_tai_khoan, pham_vi
    )
    VALUES (
        'PGG_DEMO20', N'Giảm 20% đơn từ 2 triệu', 'PERCENT', 20, 500000,
        2000000, DATEADD(DAY, -15, @now), DATEADD(DAY, 30, @now), 50, 0,
        1, N'Ưu đãi đơn lớn từ 2.000.000đ, giảm tối đa 500.000đ', 3, N'CONG_KHAI'
    );
    SET @idPgg20 = SCOPE_IDENTITY();

    INSERT INTO dbo.phieu_giam_gia (
        ma_phieu_giam_gia, ten_phieu_giam_gia, loai_giam_gia, gia_tri_giam, giam_toi_da,
        hoa_don_toi_thieu, ngay_bat_dau, ngay_ket_thuc, so_luong, so_luong_da_su_dung,
        trang_thai, mo_ta, gioi_han_moi_tai_khoan, pham_vi
    )
    VALUES (
        'PGG_GIAM100K', N'Giảm thẳng 100K đơn từ 1 triệu', 'AMOUNT', 100000, 100000,
        1000000, DATEADD(DAY, -15, @now), DATEADD(DAY, 30, @now), 100, 0,
        1, N'Giảm trực tiếp 100.000đ cho đơn từ 1.000.000đ', 5, N'CONG_KHAI'
    );
    SET @idPgg100k = SCOPE_IDENTITY();

    INSERT INTO dbo.phieu_giam_gia (
        ma_phieu_giam_gia, ten_phieu_giam_gia, loai_giam_gia, gia_tri_giam, giam_toi_da,
        hoa_don_toi_thieu, ngay_bat_dau, ngay_ket_thuc, so_luong, so_luong_da_su_dung,
        trang_thai, mo_ta, gioi_han_moi_tai_khoan, pham_vi
    )
    VALUES (
        'PGG_VIP_KH', N'Tri ân khách hàng thân thiết 300K', 'AMOUNT', 300000, 300000,
        1500000, DATEADD(DAY, -1, @now), DATEADD(DAY, 30, @now), 1, 0,
        1, N'Phiếu ưu đãi dành riêng cho tài khoản khách hàng demo', 1, N'CA_NHAN'
    );
    SET @idPggVip = SCOPE_IDENTITY();

    INSERT INTO dbo.khach_hang_phieu_giam_gia (id_khach_hang, id_phieu_giam_gia, ngay_su_dung, trang_thai)
    VALUES (@idKhachHang, @idPggVip, NULL, 1);

    -- =========================================================================
    -- 6. 10 HÓA ĐƠN MẪU SẠCH (7 ĐÃ HOÀN THÀNH + 3 ONLINE ĐANG XỬ LÝ)
    -- =========================================================================
    DECLARE @ptTienMat BIGINT = (SELECT TOP 1 id FROM dbo.phuong_thuc_thanh_toan WHERE ma_phuong_thuc = 'PT01' ORDER BY id);
    DECLARE @ptChuyenKhoan BIGINT = (SELECT TOP 1 id FROM dbo.phuong_thuc_thanh_toan WHERE ma_phuong_thuc = 'PT02' ORDER BY id);
    DECLARE @ptCod BIGINT = (SELECT TOP 1 id FROM dbo.phuong_thuc_thanh_toan WHERE ma_phuong_thuc = 'PT11' ORDER BY id);

    IF @ptTienMat IS NULL SET @ptTienMat = (SELECT TOP 1 id FROM dbo.phuong_thuc_thanh_toan ORDER BY id);
    IF @ptChuyenKhoan IS NULL SET @ptChuyenKhoan = @ptTienMat;
    IF @ptCod IS NULL SET @ptCod = @ptTienMat;

    -- Lấy động 10 biến thể đang bán thật từ các sản phẩm đầu (tránh hardcode ID)
    DECLARE @spList TABLE (rn INT PRIMARY KEY, id_spct BIGINT, gia DECIMAL(18,2));
    INSERT INTO @spList (rn, id_spct, gia)
    SELECT TOP 10
        ROW_NUMBER() OVER (ORDER BY sp.id, ct.id) AS rn,
        ct.id,
        ct.gia_ban
    FROM dbo.san_pham_chi_tiet ct
    JOIN dbo.san_pham sp ON sp.id = ct.id_san_pham
    WHERE sp.trang_thai = 1 AND ct.trang_thai = 1
    ORDER BY sp.id, ct.id;

    DECLARE @sp1 BIGINT, @sp2 BIGINT, @sp3 BIGINT, @sp4 BIGINT, @sp5 BIGINT,
            @sp6 BIGINT, @sp7 BIGINT, @sp8 BIGINT, @sp9 BIGINT, @sp10 BIGINT;
    DECLARE @g1 DECIMAL(18,2), @g2 DECIMAL(18,2), @g3 DECIMAL(18,2), @g4 DECIMAL(18,2), @g5 DECIMAL(18,2),
            @g6 DECIMAL(18,2), @g7 DECIMAL(18,2), @g8 DECIMAL(18,2), @g9 DECIMAL(18,2), @g10 DECIMAL(18,2);

    SELECT @sp1 = id_spct, @g1 = gia FROM @spList WHERE rn = 1;
    SELECT @sp2 = COALESCE(MAX(CASE WHEN rn = 2 THEN id_spct END), @sp1), @g2 = COALESCE(MAX(CASE WHEN rn = 2 THEN gia END), @g1) FROM @spList;
    SELECT @sp3 = COALESCE(MAX(CASE WHEN rn = 3 THEN id_spct END), @sp1), @g3 = COALESCE(MAX(CASE WHEN rn = 3 THEN gia END), @g1) FROM @spList;
    SELECT @sp4 = COALESCE(MAX(CASE WHEN rn = 4 THEN id_spct END), @sp1), @g4 = COALESCE(MAX(CASE WHEN rn = 4 THEN gia END), @g1) FROM @spList;
    SELECT @sp5 = COALESCE(MAX(CASE WHEN rn = 5 THEN id_spct END), @sp1), @g5 = COALESCE(MAX(CASE WHEN rn = 5 THEN gia END), @g1) FROM @spList;
    SELECT @sp6 = COALESCE(MAX(CASE WHEN rn = 6 THEN id_spct END), @sp1), @g6 = COALESCE(MAX(CASE WHEN rn = 6 THEN gia END), @g1) FROM @spList;
    SELECT @sp7 = COALESCE(MAX(CASE WHEN rn = 7 THEN id_spct END), @sp1), @g7 = COALESCE(MAX(CASE WHEN rn = 7 THEN gia END), @g1) FROM @spList;
    SELECT @sp8 = COALESCE(MAX(CASE WHEN rn = 8 THEN id_spct END), @sp1), @g8 = COALESCE(MAX(CASE WHEN rn = 8 THEN gia END), @g1) FROM @spList;
    SELECT @sp9 = COALESCE(MAX(CASE WHEN rn = 9 THEN id_spct END), @sp1), @g9 = COALESCE(MAX(CASE WHEN rn = 9 THEN gia END), @g1) FROM @spList;
    SELECT @sp10 = COALESCE(MAX(CASE WHEN rn = 10 THEN id_spct END), @sp1), @g10 = COALESCE(MAX(CASE WHEN rn = 10 THEN gia END), @g1) FROM @spList;

    IF @sp1 IS NULL
    BEGIN
        RAISERROR(N'Không tìm thấy biến thể sản phẩm đang bán để tạo hóa đơn demo.', 16, 1);
    END;

    DECLARE @idHd BIGINT;
    DECLARE @tHang DECIMAL(18,2), @ship DECIMAL(18,2), @giam DECIMAL(18,2), @tong DECIMAL(18,2), @sauGiam DECIMAL(18,2);
    DECLARE @ngayHd DATETIME2;
    DECLARE @hd6SauGiam DECIMAL(18,2) = 0, @hd7SauGiam DECIMAL(18,2) = 0;

    -- HD 1 (-12 ngày): TAI_QUAY, DA_HOAN_THANH, Tiền mặt
    SET @ngayHd = DATEADD(DAY, -12, @now);
    SET @tHang = @g1 * 1 + @g2 * 1; SET @ship = 0; SET @giam = 0;
    SET @tong = @tHang + @ship; SET @sauGiam = @tong - @giam;
    INSERT INTO dbo.hoa_don (
        id_phuong_thuc_thanh_toan, id_khach_hang, id_nhan_vien, id_phieu_giam_gia, id_ca_lam_viec,
        ma_hoa_don, loai_don, phi_van_chuyen, tong_tien, tien_sau_giam_gia, tien_giam,
        ten_khach_hang, so_dien_thoai_khach_hang, dia_chi_nhan_hang,
        ngay_tao, ngay_cap_nhat, nguoi_cap_nhat, trang_thai, ghi_chu, da_xoa
    )
    VALUES (
        @ptTienMat, @idKhachHang, @idStaff, NULL, NULL,
        'HD_DEMO_01', 'TAI_QUAY', @ship, @tong, @sauGiam, @giam,
        N'Phạm Vũ Hoàng Anh', '0987654323', N'Mua trực tiếp tại cửa hàng',
        @ngayHd, @ngayHd, N'Lê Huỳnh Đức', 'DA_HOAN_THANH', N'Đơn mẫu tại quầy', 0
    );
    SET @idHd = SCOPE_IDENTITY();
    INSERT INTO dbo.chi_tiet_hoa_don (id_hoa_don, id_san_pham_chi_tiet, so_luong, don_gia, thanh_tien, trang_thai)
    VALUES (@idHd, @sp1, 1, @g1, @g1, 1), (@idHd, @sp2, 1, @g2, @g2, 1);
    INSERT INTO dbo.lich_su_hoa_don (id_hoa_don, trang_thai, thoi_gian, ghi_chu, hanh_dong, nguoi_thao_tac)
    VALUES (@idHd, 'DA_HOAN_THANH', @ngayHd, N'Thanh toán thành công tại quầy', N'CHUYEN_TRANG_THAI', N'Lê Huỳnh Đức');

    -- HD 2 (-9 ngày): ONLINE, DA_HOAN_THANH, COD + áp dụng PGG_DEMO10 (tối đa 200k)
    SET @ngayHd = DATEADD(DAY, -9, @now);
    SET @tHang = @g3 * 2; SET @ship = 30000;
    SET @giam = CASE WHEN (@tHang * 0.10) > 200000 THEN 200000 ELSE ROUND(@tHang * 0.10, 0) END;
    SET @tong = @tHang + @ship; SET @sauGiam = @tong - @giam;
    INSERT INTO dbo.hoa_don (
        id_phuong_thuc_thanh_toan, id_khach_hang, id_nhan_vien, id_phieu_giam_gia, id_ca_lam_viec,
        ma_hoa_don, loai_don, phi_van_chuyen, tong_tien, tien_sau_giam_gia, tien_giam, ten_giam_gia_ung_dung,
        ten_khach_hang, so_dien_thoai_khach_hang, dia_chi_nhan_hang,
        ngay_tao, ngay_cap_nhat, nguoi_cap_nhat, trang_thai, ghi_chu, da_xoa
    )
    VALUES (
        @ptCod, @idKhachHang, @idAdmin, @idPgg10, NULL,
        'HD_DEMO_02', 'ONLINE', @ship, @tong, @sauGiam, @giam, N'PGG_DEMO10 - Giảm 10% đơn từ 500K',
        N'Phạm Vũ Hoàng Anh', '0987654323', N'242 Xã Đàn, Phường Văn Miếu - Quốc Tử Giám, Thành phố Hà Nội',
        @ngayHd, DATEADD(HOUR, 36, @ngayHd), N'Phạm Vũ Hoàng Anh', 'DA_HOAN_THANH', N'Giao hàng giờ hành chính', 0
    );
    SET @idHd = SCOPE_IDENTITY();
    INSERT INTO dbo.chi_tiet_hoa_don (id_hoa_don, id_san_pham_chi_tiet, so_luong, don_gia, thanh_tien, trang_thai)
    VALUES (@idHd, @sp3, 2, @g3, @g3 * 2, 1);
    INSERT INTO dbo.lich_su_su_dung_phieu_giam_gia (id_khach_hang, id_phieu_giam_gia, id_hoa_don, so_tien_giam, thoi_gian)
    VALUES (@idKhachHang, @idPgg10, @idHd, @giam, @ngayHd);
    INSERT INTO dbo.lich_su_hoa_don (id_hoa_don, trang_thai, thoi_gian, ghi_chu, hanh_dong, nguoi_thao_tac)
    VALUES
        (@idHd, 'CHO_XAC_NHAN',  @ngayHd, N'Khách hàng đặt đơn Online', N'CHUYEN_TRANG_THAI', N'Phạm Vũ Hoàng Anh'),
        (@idHd, 'DA_HOAN_THANH', DATEADD(HOUR, 36, @ngayHd), N'Giao thành công & thu COD', N'CHUYEN_TRANG_THAI', N'Phạm Vũ Hoàng Anh');

    -- HD 3 (-6 ngày): TAI_QUAY, DA_HOAN_THANH, Chuyển khoản
    SET @ngayHd = DATEADD(DAY, -6, @now);
    SET @tHang = @g4 * 1; SET @ship = 0; SET @giam = 0;
    SET @tong = @tHang + @ship; SET @sauGiam = @tong - @giam;
    INSERT INTO dbo.hoa_don (
        id_phuong_thuc_thanh_toan, id_khach_hang, id_nhan_vien, id_phieu_giam_gia, id_ca_lam_viec,
        ma_hoa_don, loai_don, phi_van_chuyen, tong_tien, tien_sau_giam_gia, tien_giam,
        ten_khach_hang, so_dien_thoai_khach_hang, dia_chi_nhan_hang,
        ngay_tao, ngay_cap_nhat, nguoi_cap_nhat, trang_thai, ghi_chu, da_xoa
    )
    VALUES (
        @ptChuyenKhoan, @idKhachHang, @idStaff, NULL, NULL,
        'HD_DEMO_03', 'TAI_QUAY', @ship, @tong, @sauGiam, @giam,
        N'Phạm Vũ Hoàng Anh', '0987654323', N'Mua trực tiếp tại cửa hàng',
        @ngayHd, @ngayHd, N'Lê Huỳnh Đức', 'DA_HOAN_THANH', N'Thanh toán chuyển khoản quầy', 0
    );
    SET @idHd = SCOPE_IDENTITY();
    INSERT INTO dbo.chi_tiet_hoa_don (id_hoa_don, id_san_pham_chi_tiet, so_luong, don_gia, thanh_tien, trang_thai)
    VALUES (@idHd, @sp4, 1, @g4, @g4, 1);
    INSERT INTO dbo.lich_su_hoa_don (id_hoa_don, trang_thai, thoi_gian, ghi_chu, hanh_dong, nguoi_thao_tac)
    VALUES (@idHd, 'DA_HOAN_THANH', @ngayHd, N'Thanh toán thành công tại quầy', N'CHUYEN_TRANG_THAI', N'Lê Huỳnh Đức');

    -- HD 4 (-4 ngày): ONLINE, DA_HOAN_THANH, Chuyển khoản
    SET @ngayHd = DATEADD(DAY, -4, @now);
    SET @tHang = @g5 * 1 + @g6 * 1; SET @ship = 35000; SET @giam = 0;
    SET @tong = @tHang + @ship; SET @sauGiam = @tong - @giam;
    INSERT INTO dbo.hoa_don (
        id_phuong_thuc_thanh_toan, id_khach_hang, id_nhan_vien, id_phieu_giam_gia, id_ca_lam_viec,
        ma_hoa_don, loai_don, phi_van_chuyen, tong_tien, tien_sau_giam_gia, tien_giam,
        ten_khach_hang, so_dien_thoai_khach_hang, dia_chi_nhan_hang,
        ngay_tao, ngay_cap_nhat, nguoi_cap_nhat, trang_thai, ghi_chu, da_xoa
    )
    VALUES (
        @ptChuyenKhoan, @idKhachHang, @idAdmin, NULL, NULL,
        'HD_DEMO_04', 'ONLINE', @ship, @tong, @sauGiam, @giam,
        N'Phạm Vũ Hoàng Anh', '0987654323', N'99 Cầu Giấy, Phường Cầu Giấy, Thành phố Hà Nội',
        @ngayHd, DATEADD(HOUR, 24, @ngayHd), N'Phạm Vũ Hoàng Anh', 'DA_HOAN_THANH', N'Đã thanh toán QR và hoàn tất giao hàng', 0
    );
    SET @idHd = SCOPE_IDENTITY();
    INSERT INTO dbo.chi_tiet_hoa_don (id_hoa_don, id_san_pham_chi_tiet, so_luong, don_gia, thanh_tien, trang_thai)
    VALUES (@idHd, @sp5, 1, @g5, @g5, 1), (@idHd, @sp6, 1, @g6, @g6, 1);
    INSERT INTO dbo.lich_su_hoa_don (id_hoa_don, trang_thai, thoi_gian, ghi_chu, hanh_dong, nguoi_thao_tac)
    VALUES
        (@idHd, 'DA_XAC_NHAN',   @ngayHd, N'Xác nhận chuyển khoản hợp lệ', N'CHUYEN_TRANG_THAI', N'Phạm Vũ Hoàng Anh'),
        (@idHd, 'DA_HOAN_THANH', DATEADD(HOUR, 24, @ngayHd), N'Khách đã nhận hàng', N'CHUYEN_TRANG_THAI', N'Phạm Vũ Hoàng Anh');

    -- HD 5 (-2 ngày): ONLINE, DA_HOAN_THANH, COD
    SET @ngayHd = DATEADD(DAY, -2, @now);
    SET @tHang = @g7 * 2; SET @ship = 25000; SET @giam = 0;
    SET @tong = @tHang + @ship; SET @sauGiam = @tong - @giam;
    INSERT INTO dbo.hoa_don (
        id_phuong_thuc_thanh_toan, id_khach_hang, id_nhan_vien, id_phieu_giam_gia, id_ca_lam_viec,
        ma_hoa_don, loai_don, phi_van_chuyen, tong_tien, tien_sau_giam_gia, tien_giam,
        ten_khach_hang, so_dien_thoai_khach_hang, dia_chi_nhan_hang,
        ngay_tao, ngay_cap_nhat, nguoi_cap_nhat, trang_thai, ghi_chu, da_xoa
    )
    VALUES (
        @ptCod, @idKhachHang, @idStaff, NULL, NULL,
        'HD_DEMO_05', 'ONLINE', @ship, @tong, @sauGiam, @giam,
        N'Phạm Vũ Hoàng Anh', '0987654323', N'242 Xã Đàn, Phường Văn Miếu - Quốc Tử Giám, Thành phố Hà Nội',
        @ngayHd, DATEADD(HOUR, 18, @ngayHd), N'Lê Huỳnh Đức', 'DA_HOAN_THANH', N'Hoàn tất giao hàng COD', 0
    );
    SET @idHd = SCOPE_IDENTITY();
    INSERT INTO dbo.chi_tiet_hoa_don (id_hoa_don, id_san_pham_chi_tiet, so_luong, don_gia, thanh_tien, trang_thai)
    VALUES (@idHd, @sp7, 2, @g7, @g7 * 2, 1);
    INSERT INTO dbo.lich_su_hoa_don (id_hoa_don, trang_thai, thoi_gian, ghi_chu, hanh_dong, nguoi_thao_tac)
    VALUES (@idHd, 'DA_HOAN_THANH', DATEADD(HOUR, 18, @ngayHd), N'Đơn hàng đã hoàn thành', N'CHUYEN_TRANG_THAI', N'Lê Huỳnh Đức');

    -- HD 6 (hôm qua trong CA_DEMO_01): TAI_QUAY, DA_HOAN_THANH, Tiền mặt + dùng PGG_DEMO10
    SET @ngayHd = DATEADD(HOUR, 10, @yesterday);
    SET @tHang = @g8 * 1 + @g9 * 1; SET @ship = 0;
    SET @giam = CASE WHEN (@tHang * 0.10) > 200000 THEN 200000 ELSE ROUND(@tHang * 0.10, 0) END;
    SET @tong = @tHang + @ship; SET @sauGiam = @tong - @giam;
    SET @hd6SauGiam = @sauGiam;
    INSERT INTO dbo.hoa_don (
        id_phuong_thuc_thanh_toan, id_khach_hang, id_nhan_vien, id_phieu_giam_gia, id_ca_lam_viec,
        ma_hoa_don, loai_don, phi_van_chuyen, tong_tien, tien_sau_giam_gia, tien_giam, ten_giam_gia_ung_dung,
        ten_khach_hang, so_dien_thoai_khach_hang, dia_chi_nhan_hang,
        ngay_tao, ngay_cap_nhat, nguoi_cap_nhat, trang_thai, ghi_chu, da_xoa
    )
    VALUES (
        @ptTienMat, @idKhachHang, @idStaff, @idPgg10, @idCaLamViec1,
        'HD_DEMO_06', 'TAI_QUAY', @ship, @tong, @sauGiam, @giam, N'PGG_DEMO10 - Giảm 10% đơn từ 500K',
        N'Phạm Vũ Hoàng Anh', '0987654323', N'Mua trực tiếp tại cửa hàng',
        @ngayHd, @ngayHd, N'Lê Huỳnh Đức', 'DA_HOAN_THANH', N'Đơn tiền mặt thuộc CA_DEMO_01', 0
    );
    SET @idHd = SCOPE_IDENTITY();
    INSERT INTO dbo.chi_tiet_hoa_don (id_hoa_don, id_san_pham_chi_tiet, so_luong, don_gia, thanh_tien, trang_thai)
    VALUES (@idHd, @sp8, 1, @g8, @g8, 1), (@idHd, @sp9, 1, @g9, @g9, 1);
    INSERT INTO dbo.lich_su_su_dung_phieu_giam_gia (id_khach_hang, id_phieu_giam_gia, id_hoa_don, so_tien_giam, thoi_gian)
    VALUES (@idKhachHang, @idPgg10, @idHd, @giam, @ngayHd);
    INSERT INTO dbo.lich_su_hoa_don (id_hoa_don, trang_thai, thoi_gian, ghi_chu, hanh_dong, nguoi_thao_tac)
    VALUES (@idHd, 'DA_HOAN_THANH', @ngayHd, N'Thanh toán tiền mặt tại quầy', N'CHUYEN_TRANG_THAI', N'Lê Huỳnh Đức');

    -- HD 7 (hôm qua trong CA_DEMO_01): TAI_QUAY, DA_HOAN_THANH, Chuyển khoản
    SET @ngayHd = DATEADD(HOUR, 13, @yesterday);
    SET @tHang = @g10 * 1; SET @ship = 0; SET @giam = 0;
    SET @tong = @tHang + @ship; SET @sauGiam = @tong - @giam;
    SET @hd7SauGiam = @sauGiam;
    INSERT INTO dbo.hoa_don (
        id_phuong_thuc_thanh_toan, id_khach_hang, id_nhan_vien, id_phieu_giam_gia, id_ca_lam_viec,
        ma_hoa_don, loai_don, phi_van_chuyen, tong_tien, tien_sau_giam_gia, tien_giam,
        ten_khach_hang, so_dien_thoai_khach_hang, dia_chi_nhan_hang,
        ngay_tao, ngay_cap_nhat, nguoi_cap_nhat, trang_thai, ghi_chu, da_xoa
    )
    VALUES (
        @ptChuyenKhoan, @idKhachHang, @idStaff, NULL, @idCaLamViec1,
        'HD_DEMO_07', 'TAI_QUAY', @ship, @tong, @sauGiam, @giam,
        N'Phạm Vũ Hoàng Anh', '0987654323', N'Mua trực tiếp tại cửa hàng',
        @ngayHd, @ngayHd, N'Lê Huỳnh Đức', 'DA_HOAN_THANH', N'Đơn chuyển khoản thuộc CA_DEMO_01', 0
    );
    SET @idHd = SCOPE_IDENTITY();
    INSERT INTO dbo.chi_tiet_hoa_don (id_hoa_don, id_san_pham_chi_tiet, so_luong, don_gia, thanh_tien, trang_thai)
    VALUES (@idHd, @sp10, 1, @g10, @g10, 1);
    INSERT INTO dbo.lich_su_hoa_don (id_hoa_don, trang_thai, thoi_gian, ghi_chu, hanh_dong, nguoi_thao_tac)
    VALUES (@idHd, 'DA_HOAN_THANH', @ngayHd, N'Thanh toán chuyển khoản tại quầy', N'CHUYEN_TRANG_THAI', N'Lê Huỳnh Đức');

    -- Đối soát khớp chính xác doanh thu CA_DEMO_01 với 2 hóa đơn vừa tạo
    UPDATE dbo.ca_lam_viec
    SET tong_hoa_don   = 2,
        tong_doanh_thu = @hd6SauGiam + @hd7SauGiam,
        tien_mat_thu   = @hd6SauGiam,
        tien_khong_mat = @hd7SauGiam,
        tien_du_kien   = 2000000 + @hd6SauGiam,
        tien_thuc_te   = 2000000 + @hd6SauGiam,
        chenh_lech     = 0,
        ngay_cap_nhat  = @now,
        nguoi_cap_nhat = N'demo-script'
    WHERE id = @idCaLamViec1;

    -- HD 8 (hôm nay): ONLINE, CHO_XAC_NHAN, COD (sẵn sàng demo xác nhận đơn & sửa địa chỉ)
    SET @ngayHd = DATEADD(HOUR, -3, @now);
    SET @tHang = @g1 * 1; SET @ship = 30000; SET @giam = 0;
    SET @tong = @tHang + @ship; SET @sauGiam = @tong - @giam;
    INSERT INTO dbo.hoa_don (
        id_phuong_thuc_thanh_toan, id_khach_hang, id_nhan_vien, id_phieu_giam_gia, id_ca_lam_viec,
        ma_hoa_don, loai_don, phi_van_chuyen, tong_tien, tien_sau_giam_gia, tien_giam,
        ten_khach_hang, so_dien_thoai_khach_hang, dia_chi_nhan_hang,
        ngay_tao, ngay_cap_nhat, nguoi_cap_nhat, trang_thai, ghi_chu, da_xoa
    )
    VALUES (
        @ptCod, @idKhachHang, NULL, NULL, NULL,
        'HD_DEMO_08', 'ONLINE', @ship, @tong, @sauGiam, @giam,
        N'Phạm Vũ Hoàng Anh', '0987654323', N'242 Xã Đàn, Phường Văn Miếu - Quốc Tử Giám, Thành phố Hà Nội',
        @ngayHd, @ngayHd, N'Phạm Vũ Hoàng Anh', 'CHO_XAC_NHAN', N'Đơn Online mới đặt - dùng để demo xác nhận / đổi địa chỉ', 0
    );
    SET @idHd = SCOPE_IDENTITY();
    INSERT INTO dbo.chi_tiet_hoa_don (id_hoa_don, id_san_pham_chi_tiet, so_luong, don_gia, thanh_tien, trang_thai)
    VALUES (@idHd, @sp1, 1, @g1, @g1, 1);
    INSERT INTO dbo.lich_su_hoa_don (id_hoa_don, trang_thai, thoi_gian, ghi_chu, hanh_dong, nguoi_thao_tac)
    VALUES (@idHd, 'CHO_XAC_NHAN', @ngayHd, N'Khách hàng vừa đặt đơn Online', N'CHUYEN_TRANG_THAI', N'Phạm Vũ Hoàng Anh');

    -- HD 9 (hôm nay): ONLINE, DA_XAC_NHAN, Chuyển khoản
    SET @ngayHd = DATEADD(HOUR, -2, @now);
    SET @tHang = @g2 * 1; SET @ship = 30000; SET @giam = 0;
    SET @tong = @tHang + @ship; SET @sauGiam = @tong - @giam;
    INSERT INTO dbo.hoa_don (
        id_phuong_thuc_thanh_toan, id_khach_hang, id_nhan_vien, id_phieu_giam_gia, id_ca_lam_viec,
        ma_hoa_don, loai_don, phi_van_chuyen, tong_tien, tien_sau_giam_gia, tien_giam,
        ten_khach_hang, so_dien_thoai_khach_hang, dia_chi_nhan_hang,
        ngay_tao, ngay_cap_nhat, nguoi_cap_nhat, trang_thai, ghi_chu, da_xoa
    )
    VALUES (
        @ptChuyenKhoan, @idKhachHang, @idAdmin, NULL, NULL,
        'HD_DEMO_09', 'ONLINE', @ship, @tong, @sauGiam, @giam,
        N'Phạm Vũ Hoàng Anh', '0987654323', N'99 Cầu Giấy, Phường Cầu Giấy, Thành phố Hà Nội',
        @ngayHd, DATEADD(MINUTE, 30, @ngayHd), N'Phạm Vũ Hoàng Anh', 'DA_XAC_NHAN', N'Đơn Online đã xác nhận, chờ đóng gói', 0
    );
    SET @idHd = SCOPE_IDENTITY();
    INSERT INTO dbo.chi_tiet_hoa_don (id_hoa_don, id_san_pham_chi_tiet, so_luong, don_gia, thanh_tien, trang_thai)
    VALUES (@idHd, @sp2, 1, @g2, @g2, 1);
    INSERT INTO dbo.lich_su_hoa_don (id_hoa_don, trang_thai, thoi_gian, ghi_chu, hanh_dong, nguoi_thao_tac)
    VALUES
        (@idHd, 'CHO_XAC_NHAN', @ngayHd, N'Khách hàng đặt đơn Online', N'CHUYEN_TRANG_THAI', N'Phạm Vũ Hoàng Anh'),
        (@idHd, 'DA_XAC_NHAN',  DATEADD(MINUTE, 30, @ngayHd), N'Admin đã xác nhận đơn hàng', N'CHUYEN_TRANG_THAI', N'Phạm Vũ Hoàng Anh');

    -- HD 10 (hôm nay): ONLINE, DANG_GIAO_HANG, COD
    SET @ngayHd = DATEADD(HOUR, -1, @now);
    SET @tHang = @g4 * 1; SET @ship = 35000; SET @giam = 0;
    SET @tong = @tHang + @ship; SET @sauGiam = @tong - @giam;
    INSERT INTO dbo.hoa_don (
        id_phuong_thuc_thanh_toan, id_khach_hang, id_nhan_vien, id_phieu_giam_gia, id_ca_lam_viec,
        ma_hoa_don, loai_don, phi_van_chuyen, tong_tien, tien_sau_giam_gia, tien_giam,
        ten_khach_hang, so_dien_thoai_khach_hang, dia_chi_nhan_hang,
        ngay_tao, ngay_cap_nhat, nguoi_cap_nhat, trang_thai, ghi_chu, da_xoa
    )
    VALUES (
        @ptCod, @idKhachHang, @idStaff, NULL, NULL,
        'HD_DEMO_10', 'ONLINE', @ship, @tong, @sauGiam, @giam,
        N'Phạm Vũ Hoàng Anh', '0987654323', N'242 Xã Đàn, Phường Văn Miếu - Quốc Tử Giám, Thành phố Hà Nội',
        @ngayHd, DATEADD(MINUTE, 45, @ngayHd), N'Lê Huỳnh Đức', 'DANG_GIAO_HANG', N'Đơn Online đang bàn giao vận chuyển', 0
    );
    SET @idHd = SCOPE_IDENTITY();
    INSERT INTO dbo.chi_tiet_hoa_don (id_hoa_don, id_san_pham_chi_tiet, so_luong, don_gia, thanh_tien, trang_thai)
    VALUES (@idHd, @sp4, 1, @g4, @g4, 1);
    INSERT INTO dbo.lich_su_hoa_don (id_hoa_don, trang_thai, thoi_gian, ghi_chu, hanh_dong, nguoi_thao_tac)
    VALUES
        (@idHd, 'CHO_XAC_NHAN',   @ngayHd, N'Khách hàng đặt đơn Online', N'CHUYEN_TRANG_THAI', N'Phạm Vũ Hoàng Anh'),
        (@idHd, 'DA_XAC_NHAN',    DATEADD(MINUTE, 20, @ngayHd), N'Đã xác nhận đơn hàng', N'CHUYEN_TRANG_THAI', N'Lê Huỳnh Đức'),
        (@idHd, 'DANG_GIAO_HANG', DATEADD(MINUTE, 45, @ngayHd), N'Đã giao cho đơn vị vận chuyển', N'CHUYEN_TRANG_THAI', N'Lê Huỳnh Đức');

    COMMIT TRANSACTION;
    PRINT N'==> Đã chuẩn bị dữ liệu demo PolyShoes thành công!';
END TRY
BEGIN CATCH
    IF @@TRANCOUNT > 0
        ROLLBACK TRANSACTION;
    THROW;
END CATCH;
GO

-- =============================================================================
-- 7. KIỂM TRA NHANH KẾT QUẢ SAU KHI CHẠY
-- =============================================================================
SELECT N'NHAN_VIEN' AS bang, nv.id, vt.ma_vai_tro, nv.ma_nhan_vien, nv.ten_tai_khoan, nv.email
FROM dbo.nhan_vien nv
JOIN dbo.vai_tro vt ON vt.id = nv.id_vai_tro
ORDER BY nv.id;

SELECT N'KHACH_HANG' AS bang, id, ma_khach_hang, ten_tai_khoan, ten_khach_hang, email, vai_tro
FROM dbo.khach_hang
ORDER BY id;

SELECT N'TONG_QUAN' AS nhom,
    (SELECT COUNT(*) FROM dbo.san_pham)           AS san_pham,
    (SELECT COUNT(*) FROM dbo.san_pham_chi_tiet)  AS bien_the,
    (SELECT COUNT(*) FROM dbo.dot_giam_gia)       AS dot_giam_gia,
    (SELECT COUNT(*) FROM dbo.phieu_giam_gia)     AS phieu_giam_gia,
    (SELECT COUNT(*) FROM dbo.lich_lam_viec)      AS lich_lam_viec,
    (SELECT COUNT(*) FROM dbo.ca_lam_viec)        AS ca_lam_viec,
    (SELECT COUNT(*) FROM dbo.hoa_don)            AS hoa_don,
    (SELECT COUNT(*) FROM dbo.dia_chi_khach_hang) AS dia_chi_kh;
GO
