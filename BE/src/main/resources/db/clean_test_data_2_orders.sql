-- =============================================================================
-- POLYSHOES (SD-03) - SCRIPT DỌN SẠCH DATA TEST & TẠO 2 HÓA ĐƠN THẬT (OFFLINE + ONLINE)
-- =============================================================================
-- Mục đích:
--   1. Dọn toàn bộ dữ liệu test/giao dịch cũ (hội thoại, tin nhắn, phiên đăng nhập,
--      giỏ hàng, hóa đơn, chi tiết & lịch sử hóa đơn, ca làm việc, lịch làm việc,
--      đợt giảm giá, phiếu giảm giá, địa chỉ khách hàng, sản phẩm test > 21).
--   2. Giữ lại & chuẩn hóa đúng 3 tài khoản chính (mật khẩu: jacksonks@0104):
--        - Admin      (nhan_vien - ADMIN): anhpvhth05172@gmail.com
--        - Nhân viên  (nhan_vien - STAFF): duc@gmail.com
--        - Khách hàng (khach_hang - USER): jacksonks2008@gmail.com
--   3. Giữ lại danh mục sản phẩm thật (SP001 - SP021), bật trạng thái, tồn kho = 30.
--   4. Thêm 2 hóa đơn đã hoàn thành thật trong NGÀY HÔM NAY (không giảm giá, có
--      lịch sử hóa đơn, trừ tồn kho, kèm 1 ca POS đã kết ca khớp số liệu) để
--      Thống kê (Hôm nay / Tuần / Tháng / Năm) không bị trống cả Offline & Online:
--        - HD261201: TAI_QUAY (Offline) - DA_HOAN_THANH - Tiền mặt (PT01)
--        - HD261202: ONLINE             - DA_HOAN_THANH - Chuyển khoản (PT02)
--
-- Lưu ý an toàn:
--   - File đặt ngoài thư mục db/migration/ nên Spring Boot KHÔNG tự chạy.
--   - Backup database trước khi chạy:
--       sqlcmd -S localhost -E -Q "BACKUP DATABASE PolyShoesDB TO DISK = N'C:\Temp\PolyShoesDB_before_clean.bak' WITH INIT"
--   - Chạy script (bắt buộc -f 65001 để giữ chuẩn tiếng Việt UTF-8):
--       sqlcmd -S localhost -E -d PolyShoesDB -f 65001 -b -i BE\src\main\resources\db\clean_test_data_2_orders.sql
-- =============================================================================

SET NOCOUNT ON;
SET XACT_ABORT ON;
SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
GO

BEGIN TRY
    BEGIN TRANSACTION;

    -- =========================================================================
    -- 1. DỌN SẠCH DỮ LIỆU TEST & GIAO DỊCH CŨ (CON -> CHA)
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

    -- Xóa sản phẩm test tạo tay (SP022, SP220, SP221, id > 21)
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
    -- 2. GIỮ LẠI & CHUẨN HÓA 3 TÀI KHOẢN CHÍNH (MẬT KHẨU: jacksonks@0104)
    -- =========================================================================
    DECLARE @pwdDemo VARCHAR(255) = '$2a$10$edx4lY00AmExDPxkinWKh.MEU1a5dH3Yxx2wo8qngAgTXXS.3QoGq';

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

    DECLARE @idAdmin BIGINT = (SELECT MIN(id) FROM dbo.nhan_vien WHERE LOWER(LTRIM(RTRIM(email))) = 'anhpvhth05172@gmail.com');
    DECLARE @idStaff BIGINT = (SELECT MIN(id) FROM dbo.nhan_vien WHERE LOWER(LTRIM(RTRIM(email))) = 'duc@gmail.com');

    DELETE FROM dbo.nhan_vien
    WHERE (@idAdmin IS NULL OR id <> @idAdmin)
      AND (@idStaff IS NULL OR id <> @idStaff);

    IF @idAdmin IS NOT NULL
    BEGIN
        UPDATE dbo.nhan_vien
        SET id_vai_tro     = @idVaiTroAdmin,
            ma_nhan_vien   = 'AnhPVH',
            ten_tai_khoan  = N'Phạm Vũ Hoàng Anh',
            email          = 'anhpvhth05172@gmail.com',
            mat_khau       = @pwdDemo,
            so_dien_thoai  = '0987654321',
            gioi_tinh      = N'NAM',
            que_quan       = N'Thành phố Hà Nội',
            phuong         = N'Phường Văn Miếu - Quốc Tử Giám',
            dia_chi_cu_the = N'242 Xã Đàn',
            ngay_sinh      = '2004-06-16',
            trang_thai     = 1,
            ngay_cap_nhat  = SYSDATETIME(),
            nguoi_cap_nhat = N'clean-script'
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
            '2004-06-16', 1, N'clean-script'
        );
        SET @idAdmin = SCOPE_IDENTITY();
    END;

    IF @idStaff IS NOT NULL
    BEGIN
        UPDATE dbo.nhan_vien
        SET id_vai_tro     = @idVaiTroStaff,
            ma_nhan_vien   = 'DucLH',
            ten_tai_khoan  = N'Lê Huỳnh Đức',
            email          = 'duc@gmail.com',
            mat_khau       = @pwdDemo,
            so_dien_thoai  = '0987654322',
            gioi_tinh      = N'NAM',
            que_quan       = N'Thành phố Hà Nội',
            phuong         = N'Phường Dịch Vọng Hậu',
            dia_chi_cu_the = N'123 Cầu Giấy',
            ngay_sinh      = '2003-03-15',
            trang_thai     = 1,
            ngay_cap_nhat  = SYSDATETIME(),
            nguoi_cap_nhat = N'clean-script'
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
            '2003-03-15', 1, N'clean-script'
        );
        SET @idStaff = SCOPE_IDENTITY();
    END;

    DECLARE @idKhachHang BIGINT = (SELECT MIN(id) FROM dbo.khach_hang WHERE LOWER(LTRIM(RTRIM(email))) = 'jacksonks2008@gmail.com');

    DELETE FROM dbo.khach_hang
    WHERE @idKhachHang IS NULL OR id <> @idKhachHang;

    IF @idKhachHang IS NOT NULL
    BEGIN
        UPDATE dbo.khach_hang
        SET ma_khach_hang  = 'KH000001',
            ten_tai_khoan  = N'hoanganh',
            ten_khach_hang = N'Phạm Vũ Hoàng Anh',
            email          = 'jacksonks2008@gmail.com',
            mat_khau       = @pwdDemo,
            so_dien_thoai  = '0987654323',
            so_cccd        = '001204012345',
            ngay_sinh      = '2004-06-16',
            gioi_tinh      = N'NAM',
            trang_thai     = 1,
            vai_tro        = N'USER',
            ngay_cap_nhat  = SYSDATETIME(),
            nguoi_cap_nhat = N'clean-script'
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
            '0987654323', '001204012345', '2004-06-16', N'NAM', 1, N'USER', N'clean-script'
        );
        SET @idKhachHang = SCOPE_IDENTITY();
    END;

    INSERT INTO dbo.dia_chi_khach_hang (
        id_khach_hang, ma_dia_chi, ten_chi_chi, thanh_pho, phuong, dia_chi_cu_the, mac_dinh, trang_thai
    )
    VALUES (
        @idKhachHang, 'DC001', N'Nhà riêng', N'Thành phố Hà Nội',
        N'Phường Văn Miếu - Quốc Tử Giám', N'242 Xã Đàn', 1, 1
    );

    -- =========================================================================
    -- 3. CHUẨN HÓA SẢN PHẨM THẬT & LỊCH LÀM VIỆC
    -- =========================================================================
    UPDATE dbo.san_pham
    SET trang_thai    = 1,
        ngay_cap_nhat = SYSDATETIME();

    UPDATE dbo.san_pham_chi_tiet
    SET trang_thai  = 1,
        so_luong    = 30,
        trong_luong = CASE WHEN trong_luong IS NULL OR trong_luong <= 0 THEN 500 ELSE trong_luong END,
        gia_ban     = CASE WHEN gia_ban IS NULL OR gia_ban < 1000 THEN 1250000 ELSE gia_ban END;

    UPDATE dbo.ca_lam SET dang_bat = 1;

    DECLARE @now DATETIME2 = SYSDATETIME();
    DECLARE @today DATE = CAST(@now AS DATE);
    DECLARE @tStartToday DATETIME2 = CAST(@today AS DATETIME2);

    -- Xếp lịch đủ 3 ca cho nhân viên duc@gmail.com từ hôm qua đến +6 ngày
    DECLARE @d INT = -1;
    WHILE @d <= 6
    BEGIN
        INSERT INTO dbo.lich_lam_viec (id_nhan_vien, id_ca_lam, ngay_lam, nguoi_tao)
        SELECT @idStaff, cl.id, DATEADD(DAY, @d, @today), N'clean-script'
        FROM dbo.ca_lam cl
        WHERE cl.dang_bat = 1;

        SET @d += 1;
    END;

    -- =========================================================================
    -- 4. CHỌN ĐỘNG 2 BIẾN THỂ TỪ 2 SẢN PHẨM THẬT KHÁC NHAU
    -- =========================================================================
    DECLARE @spList TABLE (rn INT PRIMARY KEY, id_spct BIGINT, gia DECIMAL(18,2));
    ;WITH per_sp AS (
        SELECT
            sp.id AS id_sp,
            ct.id AS id_spct,
            ct.gia_ban,
            ROW_NUMBER() OVER (PARTITION BY sp.id ORDER BY ct.id) AS sp_rn
        FROM dbo.san_pham_chi_tiet ct
        JOIN dbo.san_pham sp ON sp.id = ct.id_san_pham
        WHERE sp.trang_thai = 1 AND ct.trang_thai = 1
    )
    INSERT INTO @spList (rn, id_spct, gia)
    SELECT TOP 2
        ROW_NUMBER() OVER (ORDER BY id_sp) AS rn,
        id_spct,
        gia_ban
    FROM per_sp
    WHERE sp_rn = 1
    ORDER BY id_sp;

    DECLARE @spOff BIGINT, @giaOff DECIMAL(18,2);
    DECLARE @spOn  BIGINT, @giaOn  DECIMAL(18,2);

    SELECT @spOff = id_spct, @giaOff = gia FROM @spList WHERE rn = 1;
    SELECT @spOn  = id_spct, @giaOn  = gia FROM @spList WHERE rn = 2;

    IF @spOff IS NULL
    BEGIN
        RAISERROR(N'Không tìm thấy biến thể sản phẩm đang bán để tạo hóa đơn.', 16, 1);
    END;
    IF @spOn IS NULL
    BEGIN
        SET @spOn = @spOff;
        SET @giaOn = @giaOff;
    END;

    -- =========================================================================
    -- 5. TẠO 2 HÓA ĐƠN THẬT ĐÃ HOÀN THÀNH TRONG NGÀY HÔM NAY (1 OFFLINE + 1 ONLINE)
    -- =========================================================================
    DECLARE @ptTienMat BIGINT = (SELECT TOP 1 id FROM dbo.phuong_thuc_thanh_toan WHERE ma_phuong_thuc = 'PT01' ORDER BY id);
    DECLARE @ptChuyenKhoan BIGINT = (SELECT TOP 1 id FROM dbo.phuong_thuc_thanh_toan WHERE ma_phuong_thuc = 'PT02' ORDER BY id);
    IF @ptChuyenKhoan IS NULL SET @ptChuyenKhoan = (SELECT TOP 1 id FROM dbo.phuong_thuc_thanh_toan WHERE ma_phuong_thuc = 'PT03' ORDER BY id);
    IF @ptTienMat IS NULL SET @ptTienMat = (SELECT TOP 1 id FROM dbo.phuong_thuc_thanh_toan ORDER BY id);
    IF @ptChuyenKhoan IS NULL SET @ptChuyenKhoan = @ptTienMat;

    -- Giữ mốc thời gian an toàn nằm trọn trong ngày hôm nay
    DECLARE @tOff DATETIME2 = CASE WHEN DATEADD(MINUTE, -90, @now) < @tStartToday THEN DATEADD(MINUTE, 1, @tStartToday) ELSE DATEADD(MINUTE, -90, @now) END;
    DECLARE @tOn  DATETIME2 = CASE WHEN DATEADD(MINUTE, -30, @now) < @tStartToday THEN DATEADD(MINUTE, 2, @tStartToday) ELSE DATEADD(MINUTE, -30, @now) END;
    DECLARE @tCaMo DATETIME2 = CASE WHEN DATEADD(MINUTE, -30, @tOff) < @tStartToday THEN @tStartToday ELSE DATEADD(MINUTE, -30, @tOff) END;
    DECLARE @tCaKet DATETIME2 = CASE WHEN DATEADD(MINUTE, 15, @tOff) > @now THEN @now ELSE DATEADD(MINUTE, 15, @tOff) END;

    -- 5.1. Ca POS đã kết ca khớp chính xác với đơn tại quầy HD261201
    DECLARE @idCaSang BIGINT = (SELECT TOP 1 id FROM dbo.ca_lam WHERE ma_ca = N'sang' ORDER BY id);
    IF @idCaSang IS NULL SET @idCaSang = (SELECT TOP 1 id FROM dbo.ca_lam ORDER BY id);

    DECLARE @idCaLamViec BIGINT;
    INSERT INTO dbo.ca_lam_viec (
        ma_ca, id_nhan_vien, id_ca_lam, ten_quy,
        thoi_gian_mo, thoi_gian_ket, tien_dau_ca, trang_thai,
        tong_hoa_don, tong_doanh_thu, tien_mat_thu, tien_khong_mat,
        tien_hoan_mat, tien_du_kien, tien_thuc_te, chenh_lech,
        ghi_chu_mo, da_xoa, ngay_tao
    )
    VALUES (
        'CA_POS_01', @idStaff, @idCaSang, N'Quầy tổng 01',
        @tCaMo, @tCaKet, 2000000, 'DA_KET_CA',
        1, @giaOff, @giaOff, 0,
        0, 2000000 + @giaOff, 2000000 + @giaOff, 0,
        N'Ca bán hàng tại quầy thực tế', 0, @tCaMo
    );
    SET @idCaLamViec = SCOPE_IDENTITY();

    INSERT INTO dbo.lich_su_ca (id_ca_lam_viec, hanh_dong, id_nhan_vien, thoi_gian, ghi_chu)
    VALUES
        (@idCaLamViec, 'MO_CA',  @idStaff, @tCaMo,  N'Nhân viên Lê Huỳnh Đức mở ca'),
        (@idCaLamViec, 'KET_CA', @idStaff, @tCaKet, N'Kết ca khớp 1 hóa đơn tại quầy');

    -- 5.2. Hóa đơn 1: OFFLINE (TAI_QUAY) - DA_HOAN_THANH - Tiền mặt (PT01)
    DECLARE @idHdOff BIGINT;
    INSERT INTO dbo.hoa_don (
        id_phuong_thuc_thanh_toan, id_khach_hang, id_nhan_vien, id_phieu_giam_gia, id_ca_lam_viec,
        ma_hoa_don, loai_don, phi_van_chuyen, tong_tien, tien_sau_giam_gia, tien_giam,
        ten_khach_hang, so_dien_thoai_khach_hang, dia_chi_nhan_hang,
        ngay_tao, ngay_cap_nhat, nguoi_cap_nhat, trang_thai, ghi_chu, da_xoa
    )
    VALUES (
        @ptTienMat, @idKhachHang, @idStaff, NULL, @idCaLamViec,
        'HD261201', 'TAI_QUAY', 0, @giaOff, @giaOff, 0,
        N'Phạm Vũ Hoàng Anh', '0987654323', N'Mua trực tiếp tại cửa hàng',
        @tOff, @tOff, N'Lê Huỳnh Đức', 'DA_HOAN_THANH', N'Mua hàng trực tiếp tại quầy', 0
    );
    SET @idHdOff = SCOPE_IDENTITY();

    INSERT INTO dbo.chi_tiet_hoa_don (id_hoa_don, id_san_pham_chi_tiet, so_luong, don_gia, thanh_tien, trang_thai)
    VALUES (@idHdOff, @spOff, 1, @giaOff, @giaOff, 1);

    UPDATE dbo.san_pham_chi_tiet
    SET so_luong = so_luong - 1
    WHERE id = @spOff AND so_luong > 0;

    INSERT INTO dbo.lich_su_hoa_don (id_hoa_don, trang_thai, thoi_gian, ghi_chu, hanh_dong, nguoi_thao_tac)
    VALUES (@idHdOff, 'DA_HOAN_THANH', @tOff, N'Thanh toán tiền mặt thành công tại quầy POS', N'CHUYEN_TRANG_THAI', N'Lê Huỳnh Đức (Nhân viên)');

    -- 5.3. Hóa đơn 2: ONLINE - DA_HOAN_THANH - Chuyển khoản (PT02) - Phí ship 25.000đ
    DECLARE @shipOn DECIMAL(18,2) = 25000;
    DECLARE @idHdOn BIGINT;
    INSERT INTO dbo.hoa_don (
        id_phuong_thuc_thanh_toan, id_khach_hang, id_nhan_vien, id_phieu_giam_gia, id_ca_lam_viec,
        ma_hoa_don, loai_don, phi_van_chuyen, tong_tien, tien_sau_giam_gia, tien_giam,
        ten_khach_hang, so_dien_thoai_khach_hang, dia_chi_nhan_hang,
        to_province_id, to_district_id, to_ward_code,
        ngay_tao, ngay_cap_nhat, nguoi_cap_nhat, trang_thai, ghi_chu, da_xoa
    )
    VALUES (
        @ptChuyenKhoan, @idKhachHang, @idAdmin, NULL, NULL,
        'HD261202', 'ONLINE', @shipOn, @giaOn + @shipOn, @giaOn + @shipOn, 0,
        N'Phạm Vũ Hoàng Anh', '0987654323', N'242 Xã Đàn, Phường Văn Miếu - Quốc Tử Giám, Thành phố Hà Nội',
        201, 1488, N'1A0301',
        @tOn, @now, N'Phạm Vũ Hoàng Anh', 'DA_HOAN_THANH', N'Đơn hàng Online đã thanh toán chuyển khoản và giao thành công', 0
    );
    SET @idHdOn = SCOPE_IDENTITY();

    INSERT INTO dbo.chi_tiet_hoa_don (id_hoa_don, id_san_pham_chi_tiet, so_luong, don_gia, thanh_tien, trang_thai)
    VALUES (@idHdOn, @spOn, 1, @giaOn, @giaOn, 1);

    UPDATE dbo.san_pham_chi_tiet
    SET so_luong = so_luong - 1
    WHERE id = @spOn AND so_luong > 0;

    INSERT INTO dbo.lich_su_hoa_don (id_hoa_don, trang_thai, thoi_gian, ghi_chu, hanh_dong, nguoi_thao_tac)
    VALUES
        (@idHdOn, 'CHO_XAC_NHAN',   @tOn,                    N'Khách hàng đặt đơn Online',                        N'CHUYEN_TRANG_THAI', N'Phạm Vũ Hoàng Anh'),
        (@idHdOn, 'DA_XAC_NHAN',    DATEADD(MINUTE, 5,  @tOn), N'Admin xác nhận chuyển khoản & đơn hàng',        N'CHUYEN_TRANG_THAI', N'Phạm Vũ Hoàng Anh (ADMIN)'),
        (@idHdOn, 'DANG_GIAO_HANG', DATEADD(MINUTE, 12, @tOn), N'Bàn giao đơn vị vận chuyển giao đến khách hàng',  N'CHUYEN_TRANG_THAI', N'Phạm Vũ Hoàng Anh (ADMIN)'),
        (@idHdOn, 'DA_HOAN_THANH',  @now,                    N'Khách hàng đã nhận hàng thành công',             N'CHUYEN_TRANG_THAI', N'Phạm Vũ Hoàng Anh (ADMIN)');

    COMMIT TRANSACTION;
    PRINT N'==> Đã dọn sạch data test và tạo thành công 2 hóa đơn thật (1 Offline + 1 Online)!';
END TRY
BEGIN CATCH
    IF @@TRANCOUNT > 0
        ROLLBACK TRANSACTION;
    THROW;
END CATCH;
GO

-- =============================================================================
-- 6. KIỂM TRA NHANH KẾT QUẢ SAU KHI CHẠY
-- =============================================================================
SELECT N'TONG_QUAN' AS nhom,
    (SELECT COUNT(*) FROM dbo.nhan_vien)      AS nhan_vien,
    (SELECT COUNT(*) FROM dbo.khach_hang)     AS khach_hang,
    (SELECT COUNT(*) FROM dbo.san_pham)       AS san_pham,
    (SELECT COUNT(*) FROM dbo.hoa_don)        AS hoa_don,
    (SELECT COUNT(*) FROM dbo.ca_lam_viec)    AS ca_lam_viec,
    (SELECT COUNT(*) FROM dbo.dot_giam_gia)   AS dot_giam_gia,
    (SELECT COUNT(*) FROM dbo.phieu_giam_gia) AS phieu_giam_gia;

SELECT
    hd.ma_hoa_don,
    hd.loai_don,
    hd.trang_thai,
    ptt.ma_phuong_thuc,
    hd.phi_van_chuyen,
    hd.tien_sau_giam_gia,
    (hd.tien_sau_giam_gia - hd.phi_van_chuyen) AS doanh_thu_khong_ship,
    hd.ngay_tao
FROM dbo.hoa_don hd
LEFT JOIN dbo.phuong_thuc_thanh_toan ptt ON ptt.id = hd.id_phuong_thuc_thanh_toan
ORDER BY hd.id;
GO
