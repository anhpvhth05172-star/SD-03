-- v112: Cho phep cung 1 bien the san pham co nhieu don gia khac nhau trong 1 hoa don (idempotent).
-- Luu y: SqlMigrationRunner tu boc toan bo script trong 1 transaction, khong dung BEGIN/COMMIT o day.

IF OBJECT_ID(N'dbo.chi_tiet_hoa_don', N'U') IS NOT NULL
BEGIN
    DECLARE @sql NVARCHAR(MAX) = N'';
    SELECT @sql = @sql
        + N'ALTER TABLE dbo.chi_tiet_hoa_don DROP CONSTRAINT ' + QUOTENAME(kc.name) + N';'
    FROM sys.key_constraints kc
    WHERE kc.parent_object_id = OBJECT_ID(N'dbo.chi_tiet_hoa_don')
      AND kc.type = 'UQ'
      AND (
          SELECT COUNT(*)
          FROM sys.index_columns ic
          WHERE ic.object_id = kc.parent_object_id
            AND ic.index_id = kc.unique_index_id
      ) = 2
      AND EXISTS (
          SELECT 1
          FROM sys.index_columns ic
          JOIN sys.columns c ON c.object_id = ic.object_id AND c.column_id = ic.column_id
          WHERE ic.object_id = kc.parent_object_id
            AND ic.index_id = kc.unique_index_id
            AND c.name = 'id_hoa_don'
      )
      AND EXISTS (
          SELECT 1
          FROM sys.index_columns ic
          JOIN sys.columns c ON c.object_id = ic.object_id AND c.column_id = ic.column_id
          WHERE ic.object_id = kc.parent_object_id
            AND ic.index_id = kc.unique_index_id
            AND c.name = 'id_san_pham_chi_tiet'
      );

    IF @sql <> N'' EXEC sp_executesql @sql;
END;
GO

IF OBJECT_ID(N'dbo.chi_tiet_hoa_don', N'U') IS NOT NULL
   AND NOT EXISTS (
       SELECT 1
       FROM sys.key_constraints kc
       WHERE kc.parent_object_id = OBJECT_ID(N'dbo.chi_tiet_hoa_don')
         AND kc.name = N'UQ_cthd'
   )
BEGIN
    ALTER TABLE dbo.chi_tiet_hoa_don
        ADD CONSTRAINT UQ_cthd UNIQUE (id_hoa_don, id_san_pham_chi_tiet, don_gia);
END;
GO
