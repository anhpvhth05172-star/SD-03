-- =============================================================================
-- POLYSHOES (SD-03) - SCHEMA TẠO TOÀN BỘ 34 BẢNG ĐANG CÓ TRONG DỰ ÁN (SQL SERVER)
-- =============================================================================
-- Mục đích:
--   Khởi tạo đầy đủ 34 bảng đang hoạt động của hệ thống PolyShoes:
--     * 32 bảng tương ứng 32 JPA Entity trong com.example.datn.entity
--     * 1 bảng cấu hình hệ thống (cau_hinh_he_thong - dùng bởi CauHinhPhiShipService)
--     * 1 bảng lịch sử chạy migration (__chay_sql - dùng bởi SqlMigrationRunner)
--   Không bao gồm:
--     * sysdiagrams (bảng hệ thống của SSMS)
--     * Các bảng cũ đã được dọn dẹp tại v111 (de_giay, than_giay, hinh_thuc_thanh_toan,
--       danh_muc_ca_lam_viec, lich_su_thanh_toan)
--
-- Lưu ý vị trí file:
--   File này đặt tại BE/src/main/resources/db/ (NGOÀI thư mục db/migration/)
--   để SqlMigrationRunner không tự động thực thi lại khi khởi động Spring Boot.
--
-- Cách chạy (UTF-8):
--   sqlcmd -I -S localhost -E -d PolyShoesDB -f 65001 -i schema_polyshoes_all_tables.sql
--
-- Nếu tạo mới hoàn toàn trên database trống:
--   CREATE DATABASE PolyShoesDB;
--   GO
--   USE PolyShoesDB;
--   GO
-- =============================================================================

SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
GO

-- =============================================================================
-- PHẦN 1: DANH MỤC ĐỘC LẬP, KHUYẾN MÃI & HỆ THỐNG (14 bảng)
-- =============================================================================

-- 1. vai_tro
IF OBJECT_ID(N'dbo.vai_tro', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.vai_tro (
        id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_vai_tro PRIMARY KEY,
        ma_vai_tro VARCHAR(50) NOT NULL CONSTRAINT UQ_vai_tro_ma UNIQUE,
        ten_vai_tro NVARCHAR(100) NOT NULL,
        mo_ta NVARCHAR(500) NULL,
        trang_thai BIT NOT NULL CONSTRAINT DF_vai_tro_trang_thai DEFAULT 1
    );
END;
GO

-- 2. xuat_xu
IF OBJECT_ID(N'dbo.xuat_xu', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.xuat_xu (
        id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_xuat_xu PRIMARY KEY,
        ma_xuat_xu VARCHAR(50) NOT NULL CONSTRAINT UQ_xuat_xu_ma UNIQUE,
        ten_xuat_xu NVARCHAR(100) NOT NULL,
        mo_ta NVARCHAR(MAX) NULL,
        trang_thai BIT NOT NULL CONSTRAINT DF_xuat_xu_trang_thai DEFAULT 1
    );
END;
GO

-- 3. thuong_hieu
IF OBJECT_ID(N'dbo.thuong_hieu', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.thuong_hieu (
        id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_thuong_hieu PRIMARY KEY,
        ma_thuong_hieu VARCHAR(50) NOT NULL CONSTRAINT UQ_thuong_hieu_ma UNIQUE,
        ten_thuong_hieu NVARCHAR(150) NOT NULL,
        mo_ta NVARCHAR(500) NULL,
        trang_thai BIT NOT NULL CONSTRAINT DF_thuong_hieu_trang_thai DEFAULT 1
    );
END;
GO

-- 4. chat_lieu
IF OBJECT_ID(N'dbo.chat_lieu', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.chat_lieu (
        id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_chat_lieu PRIMARY KEY,
        ma_chat_lieu VARCHAR(50) NOT NULL CONSTRAINT UQ_chat_lieu_ma UNIQUE,
        ten_chat_lieu NVARCHAR(100) NOT NULL,
        mo_ta NVARCHAR(500) NULL,
        trang_thai BIT NOT NULL CONSTRAINT DF_chat_lieu_trang_thai DEFAULT 1
    );
END;
GO

-- 5. kieu_dang
IF OBJECT_ID(N'dbo.kieu_dang', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.kieu_dang (
        id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_kieu_dang PRIMARY KEY,
        ma_kieu_dang VARCHAR(50) NOT NULL CONSTRAINT UQ_kieu_dang_ma UNIQUE,
        ten_kieu_dang NVARCHAR(100) NOT NULL,
        mo_ta NVARCHAR(MAX) NULL,
        trang_thai BIT NOT NULL CONSTRAINT DF_kieu_dang_trang_thai DEFAULT 1
    );
END;
GO

-- 6. loai_giay
IF OBJECT_ID(N'dbo.loai_giay', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.loai_giay (
        id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_loai_giay PRIMARY KEY,
        ma_loai_giay VARCHAR(50) NOT NULL CONSTRAINT UQ_loai_giay_ma UNIQUE,
        ten_loai_giay NVARCHAR(100) NOT NULL,
        mo_ta NVARCHAR(500) NULL,
        trang_thai BIT NOT NULL CONSTRAINT DF_loai_giay_trang_thai DEFAULT 1
    );
END;
GO

-- 7. mau_sac
IF OBJECT_ID(N'dbo.mau_sac', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.mau_sac (
        id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_mau_sac PRIMARY KEY,
        ma_mau VARCHAR(50) NOT NULL CONSTRAINT UQ_mau_sac_ma UNIQUE,
        ten_mau NVARCHAR(100) NOT NULL,
        mo_ta NVARCHAR(MAX) NULL,
        trang_thai BIT NOT NULL CONSTRAINT DF_mau_sac_trang_thai DEFAULT 1
    );
END;
GO

-- 8. kich_co
IF OBJECT_ID(N'dbo.kich_co', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.kich_co (
        id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_kich_co PRIMARY KEY,
        ma_kich_co VARCHAR(50) NOT NULL CONSTRAINT UQ_kich_co_ma UNIQUE,
        ten_kich_co NVARCHAR(50) NOT NULL,
        mo_ta NVARCHAR(MAX) NULL,
        trang_thai BIT NOT NULL CONSTRAINT DF_kich_co_trang_thai DEFAULT 1
    );
END;
GO

-- 9. phuong_thuc_thanh_toan
IF OBJECT_ID(N'dbo.phuong_thuc_thanh_toan', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.phuong_thuc_thanh_toan (
        id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_phuong_thuc_thanh_toan PRIMARY KEY,
        ma_phuong_thuc VARCHAR(50) NOT NULL CONSTRAINT UQ_phuong_thuc_thanh_toan_ma UNIQUE,
        ten_phuong_thuc NVARCHAR(100) NOT NULL,
        trang_thai BIT NOT NULL CONSTRAINT DF_phuong_thuc_thanh_toan_trang_thai DEFAULT 1
    );
END;
GO

-- 10. ca_lam
IF OBJECT_ID(N'dbo.ca_lam', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.ca_lam (
        id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_ca_lam PRIMARY KEY,
        ma_ca NVARCHAR(50) NOT NULL CONSTRAINT uq_ca_lam_ma UNIQUE,
        ten_ca NVARCHAR(100) NOT NULL,
        bat_dau TIME NOT NULL,
        ket_thuc TIME NOT NULL,
        dang_bat BIT NOT NULL CONSTRAINT DF_ca_lam_dang_bat DEFAULT 1,
        ngay_tao DATETIME2 NOT NULL CONSTRAINT DF_ca_lam_ngay_tao DEFAULT SYSUTCDATETIME(),
        ngay_cap_nhat DATETIME2 NULL,
        nguoi_tao NVARCHAR(100) NULL,
        nguoi_cap_nhat NVARCHAR(100) NULL
    );
END;
GO

-- 11. dot_giam_gia
IF OBJECT_ID(N'dbo.dot_giam_gia', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.dot_giam_gia (
        id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_dot_giam_gia PRIMARY KEY,
        ma_dot_giam_gia VARCHAR(50) NOT NULL CONSTRAINT UQ_dot_giam_gia_ma UNIQUE,
        ten_dot_giam_gia NVARCHAR(200) NOT NULL,
        phan_tram_giam DECIMAL(5,2) NOT NULL CONSTRAINT CK_dot_giam_gia_phan_tram CHECK (phan_tram_giam >= 0 AND phan_tram_giam <= 100),
        ngay_bat_dau DATETIME2 NOT NULL,
        ngay_ket_thuc DATETIME2 NOT NULL,
        trang_thai BIT NOT NULL CONSTRAINT DF_dot_giam_gia_trang_thai DEFAULT 1,
        ngay_tao DATETIME2 NOT NULL CONSTRAINT DF_dot_giam_gia_ngay_tao DEFAULT SYSDATETIME(),
        mo_ta NVARCHAR(MAX) NULL,
        CONSTRAINT CK_dot_giam_gia_thoi_gian CHECK (ngay_ket_thuc >= ngay_bat_dau)
    );
END;
GO

-- 12. phieu_giam_gia
IF OBJECT_ID(N'dbo.phieu_giam_gia', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.phieu_giam_gia (
        id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_phieu_giam_gia PRIMARY KEY,
        ma_phieu_giam_gia VARCHAR(50) NOT NULL CONSTRAINT UQ_phieu_giam_gia_ma UNIQUE,
        ten_phieu_giam_gia NVARCHAR(200) NOT NULL,
        loai_giam_gia VARCHAR(30) NOT NULL CONSTRAINT CK_phieu_giam_gia_loai CHECK (loai_giam_gia IN ('AMOUNT', 'PERCENT')),
        gia_tri_giam DECIMAL(18,2) NOT NULL,
        giam_toi_da DECIMAL(18,2) NULL,
        hoa_don_toi_thieu DECIMAL(18,2) NULL,
        ngay_bat_dau DATETIME2 NOT NULL,
        ngay_ket_thuc DATETIME2 NOT NULL,
        so_luong INT NOT NULL CONSTRAINT DF_phieu_giam_gia_so_luong DEFAULT 0,
        so_luong_da_su_dung INT NOT NULL CONSTRAINT DF_phieu_giam_gia_so_luong_da_su_dung DEFAULT 0,
        gioi_han_moi_tai_khoan INT NOT NULL CONSTRAINT DF_phieu_giam_gia_gioi_han DEFAULT 1,
        trang_thai BIT NOT NULL CONSTRAINT DF_phieu_giam_gia_trang_thai DEFAULT 1,
        ngay_tao DATETIME2 NOT NULL CONSTRAINT DF_phieu_giam_gia_ngay_tao DEFAULT SYSDATETIME(),
        ngay_cap_nhat DATETIME2 NULL,
        mo_ta NVARCHAR(500) NULL,
        pham_vi NVARCHAR(50) NOT NULL CONSTRAINT DF_phieu_giam_gia_pham_vi DEFAULT N'CONG_KHAI',
        CONSTRAINT CK_phieu_giam_gia_so_luong CHECK (so_luong >= 0 AND so_luong_da_su_dung >= 0),
        CONSTRAINT CK_phieu_giam_gia_thoi_gian CHECK (ngay_ket_thuc >= ngay_bat_dau)
    );
END;
GO

-- 13. cau_hinh_he_thong
IF OBJECT_ID(N'dbo.cau_hinh_he_thong', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.cau_hinh_he_thong (
        ma_cau_hinh VARCHAR(100) NOT NULL CONSTRAINT PK_cau_hinh_he_thong PRIMARY KEY,
        gia_tri NVARCHAR(500) NOT NULL,
        ngay_cap_nhat DATETIME2 NOT NULL CONSTRAINT DF_cau_hinh_he_thong_ngay_cap_nhat DEFAULT SYSDATETIME(),
        nguoi_cap_nhat NVARCHAR(150) NULL
    );
END;
GO

-- 14. __chay_sql
IF OBJECT_ID(N'dbo.__chay_sql', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.__chay_sql (
        ten_file NVARCHAR(255) NOT NULL CONSTRAINT PK___chay_sql PRIMARY KEY,
        ap_luc DATETIME2 NOT NULL CONSTRAINT DF___chay_sql_ap_luc DEFAULT SYSDATETIME()
    );
END;
GO

-- =============================================================================
-- PHẦN 2: NGƯỜI DÙNG, ĐỊA CHỈ & PHIÊN ĐĂNG NHẬP (4 bảng)
-- =============================================================================

-- 15. nhan_vien
IF OBJECT_ID(N'dbo.nhan_vien', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.nhan_vien (
        id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_nhan_vien PRIMARY KEY,
        id_vai_tro BIGINT NOT NULL,
        ma_nhan_vien VARCHAR(50) NOT NULL CONSTRAINT UQ_nhan_vien_ma UNIQUE,
        ten_tai_khoan NVARCHAR(100) NOT NULL,
        mat_khau VARCHAR(255) NOT NULL,
        email NVARCHAR(150) NULL,
        so_dien_thoai VARCHAR(20) NULL,
        anh_nhan_vien NVARCHAR(MAX) NULL,
        gioi_tinh NVARCHAR(20) NULL,
        que_quan NVARCHAR(150) NULL,
        phuong NVARCHAR(100) NULL,
        dia_chi_cu_the NVARCHAR(255) NULL,
        ngay_sinh DATE NULL,
        trang_thai BIT NOT NULL CONSTRAINT DF_nhan_vien_trang_thai DEFAULT 1,
        ngay_tao DATETIME2 NOT NULL CONSTRAINT DF_nhan_vien_ngay_tao DEFAULT SYSDATETIME(),
        nguoi_tao NVARCHAR(100) NULL,
        ngay_cap_nhat DATETIME2 NULL,
        nguoi_cap_nhat NVARCHAR(100) NULL,
        CONSTRAINT FK_nhan_vien_vai_tro FOREIGN KEY (id_vai_tro) REFERENCES dbo.vai_tro(id)
    );
END;
GO

-- 16. khach_hang
IF OBJECT_ID(N'dbo.khach_hang', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.khach_hang (
        id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_khach_hang PRIMARY KEY,
        ma_khach_hang VARCHAR(50) NOT NULL CONSTRAINT UQ_khach_hang_ma UNIQUE,
        ten_tai_khoan NVARCHAR(100) NOT NULL CONSTRAINT UQ_khach_hang_ten_tai_khoan UNIQUE,
        ten_khach_hang NVARCHAR(150) NOT NULL,
        email NVARCHAR(150) NULL,
        mat_khau VARCHAR(255) NOT NULL,
        so_dien_thoai VARCHAR(20) NULL,
        so_cccd NVARCHAR(20) NULL,
        ngay_sinh DATE NULL,
        gioi_tinh NVARCHAR(20) NULL,
        trang_thai BIT NOT NULL CONSTRAINT DF_khach_hang_trang_thai DEFAULT 1,
        vai_tro NVARCHAR(20) NOT NULL CONSTRAINT DF_khach_hang_vai_tro DEFAULT N'USER',
        ngay_tao DATETIME2 NOT NULL CONSTRAINT DF_khach_hang_ngay_tao DEFAULT SYSDATETIME(),
        nguoi_tao NVARCHAR(100) NULL,
        ngay_cap_nhat DATETIME2 NULL,
        nguoi_cap_nhat NVARCHAR(100) NULL
    );
END;
GO

-- 17. dia_chi_khach_hang
IF OBJECT_ID(N'dbo.dia_chi_khach_hang', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.dia_chi_khach_hang (
        id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_dia_chi_khach_hang PRIMARY KEY,
        id_khach_hang BIGINT NOT NULL,
        ma_dia_chi VARCHAR(50) NOT NULL,
        ten_chi_chi NVARCHAR(100) NULL,
        thanh_pho NVARCHAR(100) NULL,
        phuong NVARCHAR(100) NULL,
        dia_chi_cu_the NVARCHAR(255) NOT NULL,
        mac_dinh BIT NOT NULL CONSTRAINT DF_dia_chi_khach_hang_mac_dinh DEFAULT 0,
        trang_thai BIT NOT NULL CONSTRAINT DF_dia_chi_khach_hang_trang_thai DEFAULT 1,
        CONSTRAINT FK_dia_chi_khach_hang FOREIGN KEY (id_khach_hang) REFERENCES dbo.khach_hang(id)
    );
END;
GO

-- 18. phien_dang_nhap
IF OBJECT_ID(N'dbo.phien_dang_nhap', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.phien_dang_nhap (
        id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_phien_dang_nhap PRIMARY KEY,
        id_khach_hang BIGINT NULL,
        id_nhan_vien BIGINT NULL,
        refresh_token_hash VARCHAR(64) NOT NULL,
        ngay_tao DATETIME2 NOT NULL,
        hoat_dong_cuoi DATETIME2 NOT NULL,
        revoked BIT NOT NULL CONSTRAINT DF_phien_dang_nhap_revoked DEFAULT 0,
        ngay_dang_xuat DATETIME2 NULL,
        CONSTRAINT FK_phien_dang_nhap_khach_hang FOREIGN KEY (id_khach_hang) REFERENCES dbo.khach_hang(id)
    );
END;
GO

-- =============================================================================
-- PHẦN 3: SẢN PHẨM, BIẾN THỂ, HÌNH ẢNH & ĐỢT GIẢM GIÁ CHI TIẾT (4 bảng)
-- =============================================================================

-- 19. san_pham
IF OBJECT_ID(N'dbo.san_pham', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.san_pham (
        id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_san_pham PRIMARY KEY,
        id_xuat_xu BIGINT NOT NULL,
        id_thuong_hieu BIGINT NOT NULL,
        id_chat_lieu BIGINT NOT NULL,
        id_kieu_dang BIGINT NOT NULL,
        id_loai_giay BIGINT NOT NULL,
        ma_san_pham VARCHAR(50) NOT NULL CONSTRAINT UQ_san_pham_ma UNIQUE,
        ten_san_pham NVARCHAR(200) NOT NULL,
        doi_tuong NVARCHAR(100) NULL,
        tinh_nang NVARCHAR(1000) NULL,
        mo_ta NVARCHAR(MAX) NULL,
        ngay_tao DATETIME2 NOT NULL CONSTRAINT DF_san_pham_ngay_tao DEFAULT SYSDATETIME(),
        ngay_cap_nhat DATETIME2 NULL,
        nguoi_tao NVARCHAR(100) NULL,
        nguoi_cap_nhat NVARCHAR(100) NULL,
        trang_thai BIT NOT NULL CONSTRAINT DF_san_pham_trang_thai DEFAULT 1,
        CONSTRAINT FK_san_pham_xuat_xu FOREIGN KEY (id_xuat_xu) REFERENCES dbo.xuat_xu(id),
        CONSTRAINT FK_san_pham_thuong_hieu FOREIGN KEY (id_thuong_hieu) REFERENCES dbo.thuong_hieu(id),
        CONSTRAINT FK_san_pham_chat_lieu FOREIGN KEY (id_chat_lieu) REFERENCES dbo.chat_lieu(id),
        CONSTRAINT FK_san_pham_kieu_dang FOREIGN KEY (id_kieu_dang) REFERENCES dbo.kieu_dang(id),
        CONSTRAINT FK_san_pham_loai_giay FOREIGN KEY (id_loai_giay) REFERENCES dbo.loai_giay(id)
    );
END;
GO

-- 20. san_pham_chi_tiet
IF OBJECT_ID(N'dbo.san_pham_chi_tiet', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.san_pham_chi_tiet (
        id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_san_pham_chi_tiet PRIMARY KEY,
        id_san_pham BIGINT NOT NULL,
        id_kich_co BIGINT NOT NULL,
        id_mau_sac BIGINT NOT NULL,
        ma_chi_tiet_san_pham VARCHAR(80) NOT NULL CONSTRAINT UQ_san_pham_chi_tiet_ma UNIQUE,
        so_luong INT NOT NULL CONSTRAINT DF_san_pham_chi_tiet_so_luong DEFAULT 0 CONSTRAINT CK_spct_so_luong CHECK (so_luong >= 0),
        gia_ban DECIMAL(18,2) NOT NULL CONSTRAINT CK_spct_gia_ban CHECK (gia_ban >= 0),
        trang_thai BIT NOT NULL CONSTRAINT DF_san_pham_chi_tiet_trang_thai DEFAULT 1,
        ngay_tao DATETIME2 NOT NULL CONSTRAINT DF_san_pham_chi_tiet_ngay_tao DEFAULT SYSDATETIME(),
        trong_luong DECIMAL(10,2) NULL,
        nguoi_cap_nhat NVARCHAR(100) NULL,
        CONSTRAINT FK_spct_san_pham FOREIGN KEY (id_san_pham) REFERENCES dbo.san_pham(id),
        CONSTRAINT FK_spct_kich_co FOREIGN KEY (id_kich_co) REFERENCES dbo.kich_co(id),
        CONSTRAINT FK_spct_mau_sac FOREIGN KEY (id_mau_sac) REFERENCES dbo.mau_sac(id)
    );
END;
GO

-- 21. hinh_anh_san_pham
IF OBJECT_ID(N'dbo.hinh_anh_san_pham', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.hinh_anh_san_pham (
        id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_hinh_anh_san_pham PRIMARY KEY,
        id_san_pham BIGINT NOT NULL,
        ten_anh NVARCHAR(255) NULL,
        duong_dan NVARCHAR(MAX) NULL,
        ngay_tao DATETIME2 NOT NULL CONSTRAINT DF_hinh_anh_san_pham_ngay_tao DEFAULT SYSDATETIME(),
        CONSTRAINT FK_hinh_anh_san_pham FOREIGN KEY (id_san_pham) REFERENCES dbo.san_pham(id)
    );
END;
GO

-- 22. dot_giam_gia_chi_tiet
IF OBJECT_ID(N'dbo.dot_giam_gia_chi_tiet', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.dot_giam_gia_chi_tiet (
        id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_dot_giam_gia_chi_tiet PRIMARY KEY,
        id_dot_giam_gia BIGINT NOT NULL,
        id_san_pham_chi_tiet BIGINT NOT NULL,
        ngay_tao DATETIME2 NOT NULL CONSTRAINT DF_dot_giam_gia_chi_tiet_ngay_tao DEFAULT SYSDATETIME(),
        trang_thai BIT NOT NULL CONSTRAINT DF_dot_giam_gia_chi_tiet_trang_thai DEFAULT 1,
        CONSTRAINT UQ_dot_giam_gia_chi_tiet UNIQUE (id_dot_giam_gia, id_san_pham_chi_tiet),
        CONSTRAINT FK_dgct_dot_giam_gia FOREIGN KEY (id_dot_giam_gia) REFERENCES dbo.dot_giam_gia(id),
        CONSTRAINT FK_dgct_san_pham_chi_tiet FOREIGN KEY (id_san_pham_chi_tiet) REFERENCES dbo.san_pham_chi_tiet(id)
    );
END;
GO

-- =============================================================================
-- PHẦN 4: LỊCH LÀM VIỆC & GIAO CA (3 bảng)
-- =============================================================================

-- 23. lich_lam_viec
IF OBJECT_ID(N'dbo.lich_lam_viec', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.lich_lam_viec (
        id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_lich_lam_viec PRIMARY KEY,
        id_nhan_vien BIGINT NOT NULL,
        id_ca_lam BIGINT NOT NULL,
        ngay_lam DATE NOT NULL,
        ngay_tao DATETIME2 NOT NULL CONSTRAINT DF_lich_lam_viec_ngay_tao DEFAULT SYSUTCDATETIME(),
        ngay_cap_nhat DATETIME2 NULL,
        nguoi_tao NVARCHAR(100) NULL,
        nguoi_cap_nhat NVARCHAR(100) NULL,
        CONSTRAINT UQ_lich UNIQUE (id_nhan_vien, id_ca_lam, ngay_lam),
        CONSTRAINT fk_lich_lam_viec_nhan_vien FOREIGN KEY (id_nhan_vien) REFERENCES dbo.nhan_vien(id),
        CONSTRAINT fk_lich_lam_viec_ca_lam FOREIGN KEY (id_ca_lam) REFERENCES dbo.ca_lam(id)
    );
END;
GO

-- 24. ca_lam_viec
IF OBJECT_ID(N'dbo.ca_lam_viec', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.ca_lam_viec (
        id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_ca_lam_viec PRIMARY KEY,
        ma_ca VARCHAR(30) NOT NULL CONSTRAINT UQ_ca_lam_viec_ma UNIQUE,
        id_nhan_vien BIGINT NOT NULL,
        id_ca_lam BIGINT NULL,
        ten_quy NVARCHAR(50) NOT NULL CONSTRAINT DF_ca_lam_viec_ten_quy DEFAULT N'Quầy tổng',
        thoi_gian_mo DATETIME2 NOT NULL,
        thoi_gian_ket DATETIME2 NULL,
        tien_dau_ca DECIMAL(18,2) NOT NULL CONSTRAINT CK_ca_lam_viec_tien_dau_ca CHECK (tien_dau_ca >= 0),
        trang_thai VARCHAR(20) NOT NULL,
        tong_hoa_don INT NULL,
        tong_doanh_thu DECIMAL(18,2) NULL,
        tien_mat_thu DECIMAL(18,2) NULL,
        tien_khong_mat DECIMAL(18,2) NULL,
        tien_hoan_mat DECIMAL(18,2) NULL,
        tien_du_kien DECIMAL(18,2) NULL,
        tien_thuc_te DECIMAL(18,2) NULL,
        chenh_lech DECIMAL(18,2) NULL,
        ly_do_lech NVARCHAR(255) NULL,
        ghi_chu_mo NVARCHAR(255) NULL,
        da_xoa BIT NOT NULL CONSTRAINT DF_ca_lam_viec_da_xoa DEFAULT 0,
        ngay_tao DATETIME2 NOT NULL CONSTRAINT DF_ca_lam_viec_ngay_tao DEFAULT SYSUTCDATETIME(),
        ngay_cap_nhat DATETIME2 NULL,
        nguoi_cap_nhat NVARCHAR(100) NULL,
        CONSTRAINT FK_ca_lam_viec_nhan_vien FOREIGN KEY (id_nhan_vien) REFERENCES dbo.nhan_vien(id),
        CONSTRAINT fk_ca_lam_viec_ca_lam FOREIGN KEY (id_ca_lam) REFERENCES dbo.ca_lam(id)
    );
END;
GO

-- 25. lich_su_ca
IF OBJECT_ID(N'dbo.lich_su_ca', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.lich_su_ca (
        id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_lich_su_ca PRIMARY KEY,
        id_ca_lam_viec BIGINT NOT NULL,
        hanh_dong VARCHAR(30) NOT NULL,
        id_nhan_vien BIGINT NOT NULL,
        thoi_gian DATETIME2 NOT NULL CONSTRAINT DF_lich_su_ca_thoi_gian DEFAULT SYSUTCDATETIME(),
        truoc_sau NVARCHAR(MAX) NULL,
        ghi_chu NVARCHAR(255) NULL,
        CONSTRAINT FK_lich_su_ca_ca_lam_viec FOREIGN KEY (id_ca_lam_viec) REFERENCES dbo.ca_lam_viec(id),
        CONSTRAINT FK_lich_su_ca_nhan_vien FOREIGN KEY (id_nhan_vien) REFERENCES dbo.nhan_vien(id)
    );
END;
GO

-- =============================================================================
-- PHẦN 5: GIỎ HÀNG (2 bảng)
-- =============================================================================

-- 26. gio_hang
IF OBJECT_ID(N'dbo.gio_hang', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.gio_hang (
        id INT IDENTITY(1,1) NOT NULL CONSTRAINT PK_gio_hang PRIMARY KEY,
        ma_gio_hang NVARCHAR(255) NULL,
        ngay_tao DATETIME2 NULL,
        ngay_cap_nhat DATETIME2 NULL,
        trang_thai NVARCHAR(255) NULL,
        id_khach_hang BIGINT NULL,
        CONSTRAINT FK_gio_hang_khach_hang FOREIGN KEY (id_khach_hang) REFERENCES dbo.khach_hang(id)
    );
END;
GO

-- 27. gio_hang_chi_tiet
IF OBJECT_ID(N'dbo.gio_hang_chi_tiet', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.gio_hang_chi_tiet (
        id INT IDENTITY(1,1) NOT NULL CONSTRAINT PK_gio_hang_chi_tiet PRIMARY KEY,
        so_luong INT NULL,
        don_gia INT NULL,
        ngay_them DATETIME2 NULL,
        id_gio_hang INT NULL,
        id_san_pham_chi_tiet BIGINT NULL,
        CONSTRAINT FK_gio_hang_chi_tiet_gio_hang FOREIGN KEY (id_gio_hang) REFERENCES dbo.gio_hang(id),
        CONSTRAINT FK_gio_hang_chi_tiet_san_pham_chi_tiet FOREIGN KEY (id_san_pham_chi_tiet) REFERENCES dbo.san_pham_chi_tiet(id)
    );
END;
GO

-- =============================================================================
-- PHẦN 6: HÓA ĐƠN & PHIẾU GIẢM GIÁ KHÁCH HÀNG (5 bảng)
-- =============================================================================

-- 28. hoa_don
IF OBJECT_ID(N'dbo.hoa_don', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.hoa_don (
        id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_hoa_don PRIMARY KEY,
        id_phuong_thuc_thanh_toan BIGINT NULL,
        id_khach_hang BIGINT NULL,
        id_nhan_vien BIGINT NULL,
        id_phieu_giam_gia BIGINT NULL,
        id_ca_lam_viec BIGINT NULL,
        ma_hoa_don VARCHAR(50) NOT NULL CONSTRAINT UQ_hoa_don_ma UNIQUE,
        loai_don VARCHAR(30) NOT NULL CONSTRAINT CK_hoa_don_loai_don CHECK (loai_don IN ('TAI_QUAY', 'ONLINE')),
        phi_van_chuyen DECIMAL(18,2) NOT NULL CONSTRAINT DF_hoa_don_phi_van_chuyen DEFAULT 0,
        tong_tien DECIMAL(18,2) NOT NULL CONSTRAINT DF_hoa_don_tong_tien DEFAULT 0,
        tien_sau_giam_gia DECIMAL(18,2) NOT NULL CONSTRAINT DF_hoa_don_tien_sau_giam_gia DEFAULT 0,
        tien_giam DECIMAL(18,2) NULL,
        ten_giam_gia_ung_dung NVARCHAR(200) NULL,
        ten_khach_hang NVARCHAR(150) NULL,
        so_dien_thoai_khach_hang VARCHAR(20) NULL,
        dia_chi_nhan_hang NVARCHAR(500) NULL,
        to_province_id INT NULL,
        to_district_id INT NULL,
        to_ward_code NVARCHAR(20) NULL,
        ngay_tao DATETIME2 NOT NULL CONSTRAINT DF_hoa_don_ngay_tao DEFAULT SYSDATETIME(),
        ngay_cap_nhat DATETIME2 NULL,
        nguoi_cap_nhat NVARCHAR(100) NULL,
        trang_thai VARCHAR(30) NOT NULL,
        ghi_chu NVARCHAR(1000) NULL,
        da_xoa BIT NOT NULL CONSTRAINT DF_hoa_don_da_xoa DEFAULT 0,
        CONSTRAINT FK_hoa_don_phuong_thuc FOREIGN KEY (id_phuong_thuc_thanh_toan) REFERENCES dbo.phuong_thuc_thanh_toan(id),
        CONSTRAINT FK_hoa_don_khach_hang FOREIGN KEY (id_khach_hang) REFERENCES dbo.khach_hang(id),
        CONSTRAINT FK_hoa_don_nhan_vien FOREIGN KEY (id_nhan_vien) REFERENCES dbo.nhan_vien(id),
        CONSTRAINT FK_hoa_don_phieu_giam_gia FOREIGN KEY (id_phieu_giam_gia) REFERENCES dbo.phieu_giam_gia(id),
        CONSTRAINT FK_hoa_don_ca_lam_viec FOREIGN KEY (id_ca_lam_viec) REFERENCES dbo.ca_lam_viec(id)
    );
END;
GO

-- 29. chi_tiet_hoa_don
IF OBJECT_ID(N'dbo.chi_tiet_hoa_don', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.chi_tiet_hoa_don (
        id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_chi_tiet_hoa_don PRIMARY KEY,
        id_hoa_don BIGINT NOT NULL,
        id_san_pham_chi_tiet BIGINT NOT NULL,
        so_luong INT NOT NULL CONSTRAINT CK_cthd_so_luong CHECK (so_luong > 0),
        don_gia DECIMAL(18,2) NOT NULL CONSTRAINT CK_cthd_don_gia CHECK (don_gia >= 0),
        thanh_tien DECIMAL(18,2) NOT NULL CONSTRAINT CK_cthd_thanh_tien CHECK (thanh_tien >= 0),
        ghi_chu NVARCHAR(500) NULL,
        trang_thai BIT NOT NULL CONSTRAINT DF_chi_tiet_hoa_don_trang_thai DEFAULT 1,
        CONSTRAINT UQ_cthd UNIQUE (id_hoa_don, id_san_pham_chi_tiet),
        CONSTRAINT FK_cthd_hoa_don FOREIGN KEY (id_hoa_don) REFERENCES dbo.hoa_don(id),
        CONSTRAINT FK_cthd_spct FOREIGN KEY (id_san_pham_chi_tiet) REFERENCES dbo.san_pham_chi_tiet(id)
    );
END;
GO

-- 30. lich_su_hoa_don
IF OBJECT_ID(N'dbo.lich_su_hoa_don', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.lich_su_hoa_don (
        id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_lich_su_hoa_don PRIMARY KEY,
        id_hoa_don BIGINT NOT NULL,
        trang_thai VARCHAR(30) NOT NULL,
        thoi_gian DATETIME2 NOT NULL CONSTRAINT DF_lich_su_hoa_don_thoi_gian DEFAULT SYSDATETIME(),
        ghi_chu NVARCHAR(500) NULL,
        hanh_dong NVARCHAR(100) NULL,
        nguoi_thao_tac NVARCHAR(150) NULL,
        CONSTRAINT FK_lshd_hoa_don FOREIGN KEY (id_hoa_don) REFERENCES dbo.hoa_don(id)
    );
END;
GO

-- 31. khach_hang_phieu_giam_gia
IF OBJECT_ID(N'dbo.khach_hang_phieu_giam_gia', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.khach_hang_phieu_giam_gia (
        id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_khach_hang_phieu_giam_gia PRIMARY KEY,
        id_khach_hang BIGINT NOT NULL,
        id_phieu_giam_gia BIGINT NOT NULL,
        ngay_su_dung DATETIME2 NULL,
        trang_thai BIT NOT NULL CONSTRAINT DF_khach_hang_phieu_giam_gia_trang_thai DEFAULT 1,
        CONSTRAINT UQ_khach_hang_phieu_giam_gia UNIQUE (id_khach_hang, id_phieu_giam_gia),
        CONSTRAINT FK_kh_pgg_khach_hang FOREIGN KEY (id_khach_hang) REFERENCES dbo.khach_hang(id),
        CONSTRAINT FK_kh_pgg_phieu_giam_gia FOREIGN KEY (id_phieu_giam_gia) REFERENCES dbo.phieu_giam_gia(id)
    );
END;
GO

-- 32. lich_su_su_dung_phieu_giam_gia
IF OBJECT_ID(N'dbo.lich_su_su_dung_phieu_giam_gia', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.lich_su_su_dung_phieu_giam_gia (
        id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_lich_su_su_dung_phieu_giam_gia PRIMARY KEY,
        id_khach_hang BIGINT NOT NULL,
        id_phieu_giam_gia BIGINT NOT NULL,
        id_hoa_don BIGINT NULL,
        so_tien_giam DECIMAL(18,2) NULL,
        thoi_gian DATETIME2 NOT NULL CONSTRAINT DF_lich_su_su_dung_phieu_giam_gia_thoi_gian DEFAULT SYSDATETIME(),
        CONSTRAINT UQ_lssd_khach_hang_hoa_don_phieu UNIQUE (id_khach_hang, id_hoa_don, id_phieu_giam_gia),
        CONSTRAINT FK_lssd_khach_hang FOREIGN KEY (id_khach_hang) REFERENCES dbo.khach_hang(id),
        CONSTRAINT FK_lssd_phieu_giam_gia FOREIGN KEY (id_phieu_giam_gia) REFERENCES dbo.phieu_giam_gia(id),
        CONSTRAINT FK_lssd_hoa_don FOREIGN KEY (id_hoa_don) REFERENCES dbo.hoa_don(id)
    );
END;
GO

-- =============================================================================
-- PHẦN 7: CHAT HỖ TRỢ KHÁCH HÀNG (2 bảng)
-- =============================================================================

-- 33. hoi_thoai
IF OBJECT_ID(N'dbo.hoi_thoai', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.hoi_thoai (
        id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_hoi_thoai PRIMARY KEY,
        loai NVARCHAR(20) NOT NULL CONSTRAINT DF_hoi_thoai_loai DEFAULT N'NHAN_VIEN',
        trang_thai NVARCHAR(20) NOT NULL CONSTRAINT DF_hoi_thoai_trang_thai DEFAULT N'DANG_MO',
        id_khach_hang BIGINT NULL,
        ma_an_danh NVARCHAR(64) NULL,
        id_nhan_vien_phu_trach BIGINT NULL,
        ten_khach NVARCHAR(100) NULL,
        tong_tin_khach INT NOT NULL CONSTRAINT DF_hoi_thoai_tong_tin_khach DEFAULT 0,
        tong_tin_nhan_vien INT NOT NULL CONSTRAINT DF_hoi_thoai_tong_tin_nhan_vien DEFAULT 0,
        ngay_tao DATETIME2 NOT NULL CONSTRAINT DF_hoi_thoai_ngay_tao DEFAULT SYSDATETIME(),
        ngay_cap_nhat DATETIME2 NOT NULL CONSTRAINT DF_hoi_thoai_ngay_cap_nhat DEFAULT SYSDATETIME(),
        CONSTRAINT FK_hoi_thoai_khach_hang FOREIGN KEY (id_khach_hang) REFERENCES dbo.khach_hang(id),
        CONSTRAINT FK_hoi_thoai_nhan_vien FOREIGN KEY (id_nhan_vien_phu_trach) REFERENCES dbo.nhan_vien(id)
    );
END;
GO

-- 34. tin_nhan
IF OBJECT_ID(N'dbo.tin_nhan', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.tin_nhan (
        id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_tin_nhan PRIMARY KEY,
        id_hoi_thoai BIGINT NOT NULL,
        loai_nguoi_gui NVARCHAR(20) NOT NULL,
        id_nguoi_gui BIGINT NULL,
        noi_dung NVARCHAR(2000) NOT NULL,
        da_doc BIT NOT NULL CONSTRAINT DF_tin_nhan_da_doc DEFAULT 0,
        ngay_tao DATETIME2 NOT NULL CONSTRAINT DF_tin_nhan_ngay_tao DEFAULT SYSDATETIME(),
        CONSTRAINT FK_tin_nhan_hoi_thoai FOREIGN KEY (id_hoi_thoai) REFERENCES dbo.hoi_thoai(id)
    );
END;
GO

-- =============================================================================
-- PHẦN 8: INDEXES TỐI ƯU TRUY VẤN & FILTERED UNIQUE INDEXES
-- =============================================================================

SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
GO

-- dot_giam_gia
IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'IX_dot_giam_gia_thoi_gian' AND object_id = OBJECT_ID(N'dbo.dot_giam_gia'))
    CREATE NONCLUSTERED INDEX IX_dot_giam_gia_thoi_gian ON dbo.dot_giam_gia (ngay_bat_dau, ngay_ket_thuc);
GO

-- phieu_giam_gia
IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'IX_phieu_giam_gia_thoi_gian' AND object_id = OBJECT_ID(N'dbo.phieu_giam_gia'))
    CREATE NONCLUSTERED INDEX IX_phieu_giam_gia_thoi_gian ON dbo.phieu_giam_gia (ngay_bat_dau, ngay_ket_thuc);
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'IX_pgg_trang_thai_ngay' AND object_id = OBJECT_ID(N'dbo.phieu_giam_gia'))
    CREATE NONCLUSTERED INDEX IX_pgg_trang_thai_ngay
    ON dbo.phieu_giam_gia (trang_thai, ngay_bat_dau, ngay_ket_thuc)
    INCLUDE (ma_phieu_giam_gia, loai_giam_gia, gia_tri_giam, so_luong, so_luong_da_su_dung, hoa_don_toi_thieu, giam_toi_da);
GO

-- phien_dang_nhap
IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'UX_phien_dang_nhap_refresh_token_hash' AND object_id = OBJECT_ID(N'dbo.phien_dang_nhap'))
    CREATE UNIQUE NONCLUSTERED INDEX UX_phien_dang_nhap_refresh_token_hash ON dbo.phien_dang_nhap (refresh_token_hash);
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'IDX_phien_dang_nhap_khach_hang' AND object_id = OBJECT_ID(N'dbo.phien_dang_nhap'))
    CREATE NONCLUSTERED INDEX IDX_phien_dang_nhap_khach_hang ON dbo.phien_dang_nhap (id_khach_hang);
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'IDX_phien_dang_nhap_nhan_vien' AND object_id = OBJECT_ID(N'dbo.phien_dang_nhap'))
    CREATE NONCLUSTERED INDEX IDX_phien_dang_nhap_nhan_vien ON dbo.phien_dang_nhap (id_nhan_vien);
GO

-- san_pham
IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'IX_san_pham_trang_thai' AND object_id = OBJECT_ID(N'dbo.san_pham'))
    CREATE NONCLUSTERED INDEX IX_san_pham_trang_thai
    ON dbo.san_pham (trang_thai)
    INCLUDE (ma_san_pham, ten_san_pham, id_thuong_hieu, id_loai_giay);
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'IX_san_pham_thuong_hieu' AND object_id = OBJECT_ID(N'dbo.san_pham'))
    CREATE NONCLUSTERED INDEX IX_san_pham_thuong_hieu ON dbo.san_pham (id_thuong_hieu);
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'IX_san_pham_loai_giay' AND object_id = OBJECT_ID(N'dbo.san_pham'))
    CREATE NONCLUSTERED INDEX IX_san_pham_loai_giay ON dbo.san_pham (id_loai_giay);
GO

-- san_pham_chi_tiet
IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'IX_spct_id_san_pham_trang_thai' AND object_id = OBJECT_ID(N'dbo.san_pham_chi_tiet'))
    CREATE NONCLUSTERED INDEX IX_spct_id_san_pham_trang_thai
    ON dbo.san_pham_chi_tiet (id_san_pham, trang_thai)
    INCLUDE (id_mau_sac, id_kich_co, so_luong, gia_ban, ma_chi_tiet_san_pham);
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'IX_spct_trang_thai' AND object_id = OBJECT_ID(N'dbo.san_pham_chi_tiet'))
    CREATE NONCLUSTERED INDEX IX_spct_trang_thai
    ON dbo.san_pham_chi_tiet (trang_thai)
    INCLUDE (id_san_pham, id_mau_sac, id_kich_co, so_luong, gia_ban, ma_chi_tiet_san_pham);
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'IX_spct_ma' AND object_id = OBJECT_ID(N'dbo.san_pham_chi_tiet'))
    CREATE NONCLUSTERED INDEX IX_spct_ma ON dbo.san_pham_chi_tiet (ma_chi_tiet_san_pham);
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'IX_spct_kich_co' AND object_id = OBJECT_ID(N'dbo.san_pham_chi_tiet'))
    CREATE NONCLUSTERED INDEX IX_spct_kich_co ON dbo.san_pham_chi_tiet (id_kich_co);
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'IX_spct_mau_sac' AND object_id = OBJECT_ID(N'dbo.san_pham_chi_tiet'))
    CREATE NONCLUSTERED INDEX IX_spct_mau_sac ON dbo.san_pham_chi_tiet (id_mau_sac);
GO

-- hinh_anh_san_pham
IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'IX_hasp_id_san_pham' AND object_id = OBJECT_ID(N'dbo.hinh_anh_san_pham'))
    CREATE NONCLUSTERED INDEX IX_hasp_id_san_pham
    ON dbo.hinh_anh_san_pham (id_san_pham)
    INCLUDE (duong_dan);
GO

-- lich_lam_viec
IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'ix_lich_lam_viec_ngay' AND object_id = OBJECT_ID(N'dbo.lich_lam_viec'))
    CREATE NONCLUSTERED INDEX ix_lich_lam_viec_ngay ON dbo.lich_lam_viec (ngay_lam);
GO

-- ca_lam_viec
IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'ix_ca_lam_viec_ca_lam' AND object_id = OBJECT_ID(N'dbo.ca_lam_viec'))
    CREATE NONCLUSTERED INDEX ix_ca_lam_viec_ca_lam ON dbo.ca_lam_viec (id_ca_lam);
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'IX_ca_lam_viec_trang_thai' AND object_id = OBJECT_ID(N'dbo.ca_lam_viec'))
    CREATE NONCLUSTERED INDEX IX_ca_lam_viec_trang_thai ON dbo.ca_lam_viec (trang_thai, thoi_gian_mo DESC);
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'uq_ca_dang_mo_nv' AND object_id = OBJECT_ID(N'dbo.ca_lam_viec'))
    CREATE UNIQUE NONCLUSTERED INDEX uq_ca_dang_mo_nv
    ON dbo.ca_lam_viec (id_nhan_vien)
    WHERE trang_thai = 'DANG_MO' AND da_xoa = 0;
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'uq_ca_dang_mo_he_thong' AND object_id = OBJECT_ID(N'dbo.ca_lam_viec'))
    CREATE UNIQUE NONCLUSTERED INDEX uq_ca_dang_mo_he_thong
    ON dbo.ca_lam_viec (trang_thai)
    WHERE trang_thai = 'DANG_MO' AND da_xoa = 0;
GO

-- hoa_don
IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'IX_hoa_don_trang_thai_ngay_tao' AND object_id = OBJECT_ID(N'dbo.hoa_don'))
    CREATE NONCLUSTERED INDEX IX_hoa_don_trang_thai_ngay_tao
    ON dbo.hoa_don (trang_thai, ngay_tao DESC, da_xoa)
    INCLUDE (ma_hoa_don, loai_don, tong_tien, tien_sau_giam_gia, id_khach_hang, id_nhan_vien, id_phuong_thuc_thanh_toan, id_ca_lam_viec);
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'IX_hoa_don_id_khach_hang' AND object_id = OBJECT_ID(N'dbo.hoa_don'))
    CREATE NONCLUSTERED INDEX IX_hoa_don_id_khach_hang
    ON dbo.hoa_don (id_khach_hang, da_xoa)
    INCLUDE (trang_thai, ngay_tao, tong_tien, tien_sau_giam_gia);
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'IX_hoa_don_id_ca_lam_viec' AND object_id = OBJECT_ID(N'dbo.hoa_don'))
    CREATE NONCLUSTERED INDEX IX_hoa_don_id_ca_lam_viec
    ON dbo.hoa_don (id_ca_lam_viec)
    WHERE id_ca_lam_viec IS NOT NULL;
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'IX_hoa_don_ma_hoa_don' AND object_id = OBJECT_ID(N'dbo.hoa_don'))
    CREATE NONCLUSTERED INDEX IX_hoa_don_ma_hoa_don ON dbo.hoa_don (ma_hoa_don);
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'IX_hoa_don_nhan_vien' AND object_id = OBJECT_ID(N'dbo.hoa_don'))
    CREATE NONCLUSTERED INDEX IX_hoa_don_nhan_vien ON dbo.hoa_don (id_nhan_vien);
GO

-- chi_tiet_hoa_don
IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'IX_chi_tiet_hoa_don_id_hoa_don' AND object_id = OBJECT_ID(N'dbo.chi_tiet_hoa_don'))
    CREATE NONCLUSTERED INDEX IX_chi_tiet_hoa_don_id_hoa_don
    ON dbo.chi_tiet_hoa_don (id_hoa_don)
    INCLUDE (id_san_pham_chi_tiet, so_luong, don_gia, thanh_tien, trang_thai);
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'IX_chi_tiet_hoa_don_id_spct' AND object_id = OBJECT_ID(N'dbo.chi_tiet_hoa_don'))
    CREATE NONCLUSTERED INDEX IX_chi_tiet_hoa_don_id_spct ON dbo.chi_tiet_hoa_don (id_san_pham_chi_tiet);
GO

-- lich_su_hoa_don
IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'IX_lshd_id_hoa_don' AND object_id = OBJECT_ID(N'dbo.lich_su_hoa_don'))
    CREATE NONCLUSTERED INDEX IX_lshd_id_hoa_don ON dbo.lich_su_hoa_don (id_hoa_don, thoi_gian DESC);
GO

-- lich_su_su_dung_phieu_giam_gia
IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'IX_lssd_kh_pgg' AND object_id = OBJECT_ID(N'dbo.lich_su_su_dung_phieu_giam_gia'))
    CREATE NONCLUSTERED INDEX IX_lssd_kh_pgg ON dbo.lich_su_su_dung_phieu_giam_gia (id_khach_hang, id_phieu_giam_gia);
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'IX_lssd_id_hoa_don' AND object_id = OBJECT_ID(N'dbo.lich_su_su_dung_phieu_giam_gia'))
    CREATE NONCLUSTERED INDEX IX_lssd_id_hoa_don ON dbo.lich_su_su_dung_phieu_giam_gia (id_hoa_don);
GO

-- hoi_thoai
IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'IX_hoi_thoai_ma_an_danh' AND object_id = OBJECT_ID(N'dbo.hoi_thoai'))
    CREATE NONCLUSTERED INDEX IX_hoi_thoai_ma_an_danh ON dbo.hoi_thoai (ma_an_danh);
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'IX_hoi_thoai_khach_hang' AND object_id = OBJECT_ID(N'dbo.hoi_thoai'))
    CREATE NONCLUSTERED INDEX IX_hoi_thoai_khach_hang ON dbo.hoi_thoai (id_khach_hang);
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'IX_hoi_thoai_loai_trang_thai' AND object_id = OBJECT_ID(N'dbo.hoi_thoai'))
    CREATE NONCLUSTERED INDEX IX_hoi_thoai_loai_trang_thai ON dbo.hoi_thoai (loai, trang_thai);
GO

-- tin_nhan
IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'IX_tin_nhan_hoi_thoai_id' AND object_id = OBJECT_ID(N'dbo.tin_nhan'))
    CREATE NONCLUSTERED INDEX IX_tin_nhan_hoi_thoai_id ON dbo.tin_nhan (id_hoi_thoai, id);
GO
