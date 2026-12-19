IF COL_LENGTH('dbo.chi_tiet_hoa_don', 'gia_goc') IS NULL
BEGIN
    ALTER TABLE dbo.chi_tiet_hoa_don ADD gia_goc DECIMAL(18, 2) NULL;
END;
GO

IF COL_LENGTH('dbo.chi_tiet_hoa_don', 'phan_tram_giam') IS NULL
BEGIN
    ALTER TABLE dbo.chi_tiet_hoa_don ADD phan_tram_giam DECIMAL(5, 2) NULL;
END;
GO
