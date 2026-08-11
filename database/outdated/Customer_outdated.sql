-- =====================================================================
-- Outdated Backup: Customer Table & Seed Data
-- Moved from main queries as all customer details (name, phone, email)
-- are directly tracked inside the dbo.Booking table.
-- =====================================================================

IF NOT EXISTS (SELECT * FROM sys.objects WHERE object_id = OBJECT_ID(N'[dbo].[Customer]') AND type in (N'U'))
BEGIN
    CREATE TABLE [dbo].[Customer](
        [customer_id] [int] IDENTITY(1,1) NOT NULL,
        [name] [nvarchar](100) NOT NULL,
        [phone] [varchar](15) NOT NULL,
        [email] [varchar](100) NULL,
        [address] [nvarchar](255) NULL,
        [created_at] [datetime] NOT NULL CONSTRAINT [DF_Customer_created_at] DEFAULT (getdate()),
        CONSTRAINT [PK_Customer] PRIMARY KEY CLUSTERED ([customer_id] ASC)
    ) ON [PRIMARY];
END
GO

-- Legacy Seed Data for Customer Table
DELETE FROM dbo.Customer;
DBCC CHECKIDENT ('dbo.Customer', RESEED, 0);

SET IDENTITY_INSERT dbo.Customer ON;
INSERT INTO dbo.Customer (customer_id, phone, name, email) VALUES
(1, '0900000001', N'Nguyen Van A', 'nguyenvana@gmail.com'),
(2, '0900000002', N'Tran Thi B', 'tranthib@gmail.com'),
(3, '0900000003', N'Le Van C', 'levanc@gmail.com'),
(4, '0900000004', N'Pham Van D', 'phamvand@gmail.com'),
(5, '0900000005', N'Hoang Thi E', 'hoangthie@gmail.com'),
(6, '0900000006', N'Vu Van F', 'vuf@gmail.com'),
(7, '0900000007', N'Dang Thi G', 'dangg@gmail.com'),
(8, '0900000008', N'Bui Van H', 'buih@gmail.com'),
(9, '0900000009', N'Do Thi I', 'doi@gmail.com'),
(10, '0900000010', N'Ngo Van K', 'ngok@gmail.com'),
(11, '0900000011', N'Duong Thi L', 'duongl@gmail.com'),
(12, '0900000012', N'Ly Van M', 'lym@gmail.com'),
(13, '0900000013', N'Dinh Thi N', 'dinhn@gmail.com'),
(14, '0900000014', N'Trinh Van O', 'trinho@gmail.com'),
(15, '0900000015', N'Doan Thi P', 'doanp@gmail.com'),
(16, '0900000016', N'Mai Van Q', 'maiq@gmail.com'),
(17, '0900000017', N'Dao Thi R', 'daor@gmail.com'),
(18, '0900000018', N'Cao Van S', 'caos@gmail.com'),
(19, '0900000019', N'Huu Thi T', 'huut@gmail.com'),
(20, '0900000020', N'Phan Van U', 'phanu@gmail.com');
SET IDENTITY_INSERT dbo.Customer OFF;
GO

-- Foreign Key Constraint (Optional when Customer table is used)
-- ALTER TABLE [dbo].[Vehicle] WITH CHECK ADD CONSTRAINT [FK_Vehicle_Customer] FOREIGN KEY([customer_id]) REFERENCES [dbo].[Customer] ([customer_id]);
