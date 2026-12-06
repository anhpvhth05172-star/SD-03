-- Them cot danh gia phien chat cho bang dbo.hoi_thoai (idempotent)
IF OBJECT_ID('dbo.hoi_thoai', 'U') IS NOT NULL
BEGIN
    IF COL_LENGTH('dbo.hoi_thoai', 'so_sao') IS NULL
    BEGIN
        ALTER TABLE dbo.hoi_thoai ADD so_sao INT NULL;
    END;

    IF COL_LENGTH('dbo.hoi_thoai', 'nhan_xet_danh_gia') IS NULL
    BEGIN
        ALTER TABLE dbo.hoi_thoai ADD nhan_xet_danh_gia NVARCHAR(500) NULL;
    END;

    IF COL_LENGTH('dbo.hoi_thoai', 'ngay_danh_gia') IS NULL
    BEGIN
        ALTER TABLE dbo.hoi_thoai ADD ngay_danh_gia DATETIME2 NULL;
    END;

    IF COL_LENGTH('dbo.hoi_thoai', 'da_xu_ly_danh_gia') IS NULL
    BEGIN
        ALTER TABLE dbo.hoi_thoai ADD da_xu_ly_danh_gia BIT NOT NULL CONSTRAINT DF_hoi_thoai_da_xu_ly_danh_gia DEFAULT 0;
    END;
END;
