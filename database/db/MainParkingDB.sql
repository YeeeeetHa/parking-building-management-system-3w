USE [master];
GO
IF EXISTS (SELECT name FROM sys.databases WHERE name = N'MainParkingDB')
BEGIN
    ALTER DATABASE [MainParkingDB] SET SINGLE_USER WITH ROLLBACK IMMEDIATE;
    DROP DATABASE [MainParkingDB];
END
GO
CREATE DATABASE [MainParkingDB]
GO
ALTER DATABASE [MainParkingDB] SET COMPATIBILITY_LEVEL = 150
GO
USE [MainParkingDB]
GO
IF (1 = FULLTEXTSERVICEPROPERTY('IsFullTextInstalled'))
begin
EXEC [MainParkingDB].[dbo].[sp_fulltext_database] @action = 'enable'
end
GO
ALTER DATABASE [MainParkingDB] SET ANSI_NULL_DEFAULT OFF 
GO
ALTER DATABASE [MainParkingDB] SET ANSI_NULLS ON 
GO
ALTER DATABASE [MainParkingDB] SET ANSI_PADDING ON 
GO
ALTER DATABASE [MainParkingDB] SET ANSI_WARNINGS ON 
GO
ALTER DATABASE [MainParkingDB] SET ARITHABORT ON 
GO
ALTER DATABASE [MainParkingDB] SET AUTO_CLOSE OFF 
GO
ALTER DATABASE [MainParkingDB] SET AUTO_SHRINK OFF 
GO
ALTER DATABASE [MainParkingDB] SET AUTO_UPDATE_STATISTICS ON 
GO
ALTER DATABASE [MainParkingDB] SET CURSOR_CLOSE_ON_COMMIT OFF 
GO
ALTER DATABASE [MainParkingDB] SET CURSOR_DEFAULT  GLOBAL 
GO
ALTER DATABASE [MainParkingDB] SET CONCAT_NULL_YIELDS_NULL ON 
GO
ALTER DATABASE [MainParkingDB] SET NUMERIC_ROUNDABORT OFF 
GO
ALTER DATABASE [MainParkingDB] SET QUOTED_IDENTIFIER ON 
GO
ALTER DATABASE [MainParkingDB] SET RECURSIVE_TRIGGERS OFF 
GO
ALTER DATABASE [MainParkingDB] SET  ENABLE_BROKER 
GO
ALTER DATABASE [MainParkingDB] SET AUTO_UPDATE_STATISTICS_ASYNC OFF 
GO
ALTER DATABASE [MainParkingDB] SET DATE_CORRELATION_OPTIMIZATION OFF 
GO
ALTER DATABASE [MainParkingDB] SET TRUSTWORTHY OFF 
GO
ALTER DATABASE [MainParkingDB] SET ALLOW_SNAPSHOT_ISOLATION OFF 
GO
ALTER DATABASE [MainParkingDB] SET PARAMETERIZATION SIMPLE 
GO
ALTER DATABASE [MainParkingDB] SET READ_COMMITTED_SNAPSHOT OFF 
GO
ALTER DATABASE [MainParkingDB] SET HONOR_BROKER_PRIORITY OFF 
GO
ALTER DATABASE [MainParkingDB] SET RECOVERY SIMPLE 
GO
ALTER DATABASE [MainParkingDB] SET  MULTI_USER 
GO
ALTER DATABASE [MainParkingDB] SET PAGE_VERIFY CHECKSUM  
GO
ALTER DATABASE [MainParkingDB] SET DB_CHAINING OFF 
GO
ALTER DATABASE [MainParkingDB] SET FILESTREAM( NON_TRANSACTED_ACCESS = OFF ) 
GO
ALTER DATABASE [MainParkingDB] SET TARGET_RECOVERY_TIME = 60 SECONDS 
GO
ALTER DATABASE [MainParkingDB] SET DELAYED_DURABILITY = DISABLED 
GO
ALTER DATABASE [MainParkingDB] SET ACCELERATED_DATABASE_RECOVERY = OFF  
GO
ALTER DATABASE [MainParkingDB] SET QUERY_STORE = ON
GO
ALTER DATABASE [MainParkingDB] SET QUERY_STORE (OPERATION_MODE = READ_WRITE, CLEANUP_POLICY = (STALE_QUERY_THRESHOLD_DAYS = 30), DATA_FLUSH_INTERVAL_SECONDS = 900, INTERVAL_LENGTH_MINUTES = 60, MAX_STORAGE_SIZE_MB = 1000, QUERY_CAPTURE_MODE = AUTO, SIZE_BASED_CLEANUP_MODE = AUTO, MAX_PLANS_PER_QUERY = 200, WAIT_STATS_CAPTURE_MODE = ON)
GO
USE [MainParkingDB]
GO

SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO

-- =====================================================================
-- 0. Building Table
-- =====================================================================
CREATE TABLE [dbo].[Building](
	[building_id] [int] IDENTITY(1,1) NOT NULL,
	[code] [varchar](50) NOT NULL,
	[name] [nvarchar](255) NOT NULL,
	[address] [nvarchar](500) NULL,
	[status] [varchar](20) NOT NULL CONSTRAINT [DF_Building_status] DEFAULT ('ACTIVE'),
	[created_at] [datetime] NOT NULL CONSTRAINT [DF_Building_created_at] DEFAULT (getdate()),
 CONSTRAINT [PK_Building] PRIMARY KEY CLUSTERED ([building_id] ASC),
 CONSTRAINT [UQ_Building_Code] UNIQUE NONCLUSTERED ([code] ASC)
) ON [PRIMARY]
GO

IF NOT EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('dbo.Building') AND name = 'created_at')
BEGIN
    ALTER TABLE [dbo].[Building] ADD [created_at] [datetime] NOT NULL CONSTRAINT [DF_Building_created_at] DEFAULT (getdate());
END
GO

-- =====================================================================
-- 1. Floor Table
-- =====================================================================
CREATE TABLE [dbo].[Floor](
	[floor_id] [int] IDENTITY(1,1) NOT NULL,
	[building_id] [int] NULL,
	[floor_code] [nvarchar](100) NOT NULL,
	[name] [nvarchar](255) NULL,
	[description] [nvarchar](1000) NULL,
	[status] [varchar](20) NOT NULL CONSTRAINT [DF_Floor_status] DEFAULT ('ACTIVE'),
	[is_active] [bit] NOT NULL CONSTRAINT [DF_Floor_is_active] DEFAULT ((1)),
	[created_at] [datetime] NOT NULL CONSTRAINT [DF_Floor_created_at] DEFAULT (getdate()),
 CONSTRAINT [PK_Floor] PRIMARY KEY CLUSTERED ([floor_id] ASC)
) ON [PRIMARY]
GO

IF NOT EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('dbo.Floor') AND name = 'status')
BEGIN
    ALTER TABLE [dbo].[Floor] ADD [status] [varchar](20) NOT NULL CONSTRAINT [DF_Floor_status] DEFAULT ('ACTIVE');
END
GO

IF NOT EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('dbo.Floor') AND name = 'created_at')
BEGIN
    ALTER TABLE [dbo].[Floor] ADD [created_at] [datetime] NOT NULL CONSTRAINT [DF_Floor_created_at] DEFAULT (getdate());
END
GO

-- =====================================================================
-- 2. Parking_area Table
-- =====================================================================
CREATE TABLE [dbo].[Parking_area](
	[area_id] [int] IDENTITY(1,1) NOT NULL,
	[area_code] [varchar](50) NOT NULL,
	[description] [nvarchar](255) NULL,
	[vehicle_type_id] [int] NULL,
	[floor_id] [int] NULL,
	[status] [varchar](20) NOT NULL CONSTRAINT [DF_Parking_area_status] DEFAULT ('ACTIVE'),
	[is_active] [bit] NOT NULL CONSTRAINT [DF_Parking_area_is_active] DEFAULT ((1)),
	[map_layout] [nvarchar](50) NULL CONSTRAINT [DF_Parking_area_map_layout] DEFAULT ('STANDARD_CAR'),
	[created_at] [datetime] NOT NULL CONSTRAINT [DF_Parking_area_created_at] DEFAULT (getdate()),
 CONSTRAINT [PK_Parking_Area] PRIMARY KEY CLUSTERED ([area_id] ASC)
) ON [PRIMARY]
GO

IF NOT EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('dbo.Parking_area') AND name = 'status')
BEGIN
    ALTER TABLE [dbo].[Parking_area] ADD [status] [varchar](20) NOT NULL CONSTRAINT [DF_Parking_area_status] DEFAULT ('ACTIVE');
END
GO

IF NOT EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('dbo.Parking_area') AND name = 'map_layout')
BEGIN
    ALTER TABLE [dbo].[Parking_area] ADD [map_layout] [nvarchar](50) NULL CONSTRAINT [DF_Parking_area_map_layout] DEFAULT ('STANDARD_CAR');
END
GO

IF NOT EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('dbo.Parking_area') AND name = 'created_at')
BEGIN
    ALTER TABLE [dbo].[Parking_area] ADD [created_at] [datetime] NOT NULL CONSTRAINT [DF_Parking_area_created_at] DEFAULT (getdate());
END
GO

-- =====================================================================
-- 3. Parking_slot Table
-- =====================================================================
CREATE TABLE [dbo].[Parking_slot](
	[slot_id] [int] IDENTITY(1,1) NOT NULL,
	[area_id] [int] NOT NULL,
	[vehicle_type_id] [int] NULL,
	[rate_plan_id] [int] NULL,
	[slot_code] [varchar](50) NOT NULL,
	[slot_type] [varchar](20) NOT NULL,
	[status] [varchar](20) NOT NULL CONSTRAINT [DF_Parking_slot_status] DEFAULT ('Empty'),
	[is_active] [bit] NOT NULL CONSTRAINT [DF_Parking_slot_is_active] DEFAULT ((1)),
	[created_at] [datetime] NOT NULL CONSTRAINT [DF_Parking_slot_created_at] DEFAULT (getdate()),
 CONSTRAINT [PK_Parking_Slot] PRIMARY KEY CLUSTERED ([slot_id] ASC)
) ON [PRIMARY]
GO

IF NOT EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('dbo.Parking_slot') AND name = 'created_at')
BEGIN
    ALTER TABLE [dbo].[Parking_slot] ADD [created_at] [datetime] NOT NULL CONSTRAINT [DF_Parking_slot_created_at] DEFAULT (getdate());
END
GO

-- =====================================================================
-- 4. Vehicle_type Table
-- =====================================================================
CREATE TABLE [dbo].[Vehicle_type](
	[vehicle_type_id] [int] IDENTITY(1,1) NOT NULL,
	[type_name] [nvarchar](50) NOT NULL,
	[description] [nvarchar](255) NULL,
	[is_active] [bit] NOT NULL CONSTRAINT [DF_VehicleType_is_active] DEFAULT (1),
	[created_at] [datetime] NOT NULL CONSTRAINT [DF_VehicleType_created_at] DEFAULT (getdate()),
 CONSTRAINT [PK_Vehicle_Type] PRIMARY KEY CLUSTERED ([vehicle_type_id] ASC)
) ON [PRIMARY]
GO

IF NOT EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('dbo.Vehicle_type') AND name = 'is_active')
BEGIN
    ALTER TABLE [dbo].[Vehicle_type] ADD [is_active] [bit] NOT NULL CONSTRAINT [DF_VehicleType_is_active] DEFAULT (1);
END
GO

IF NOT EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('dbo.Vehicle_type') AND name = 'created_at')
BEGIN
    ALTER TABLE [dbo].[Vehicle_type] ADD [created_at] [datetime] NOT NULL CONSTRAINT [DF_VehicleType_created_at] DEFAULT (getdate());
END
GO

-- =====================================================================
-- 5b. Customer Table
-- =====================================================================
CREATE TABLE [dbo].[Customer](
	[customer_id] [int] IDENTITY(1,1) NOT NULL,
	[name] [nvarchar](100) NOT NULL,
	[email] [varchar](100) NOT NULL,
	[password_hash] [varchar](255) NOT NULL,
	[identity_card] [varchar](20) NULL,
	[address] [nvarchar](255) NULL,
	[status] [varchar](20) NOT NULL CONSTRAINT [DF_Customer_status] DEFAULT ('ACTIVE'),
	[failed_attempts] [int] NOT NULL CONSTRAINT [DF_Customer_failed_attempts] DEFAULT (0),
	[locked_until] [datetime] NULL,
	[created_at] [datetime] NOT NULL CONSTRAINT [DF_Customer_created_at] DEFAULT (getdate()),
 CONSTRAINT [PK_Customer] PRIMARY KEY CLUSTERED ([customer_id] ASC),
 CONSTRAINT [UQ_Customer_Email] UNIQUE NONCLUSTERED ([email] ASC)
) ON [PRIMARY]
GO
CREATE UNIQUE NONCLUSTERED INDEX [UQ_Customer_IdentityCard_NotNull] ON [dbo].[Customer]([identity_card]) WHERE [identity_card] IS NOT NULL AND [identity_card] <> '';
GO

-- =====================================================================
-- 6. Vehicle Table
-- =====================================================================
CREATE TABLE [dbo].[Vehicle](
	[vehicle_id] [int] IDENTITY(1,1) NOT NULL,
	[customer_id] [int] NULL,
	[vehicle_type_id] [int] NOT NULL,
	[license_plate] [varchar](20) NOT NULL,
	[model] [nvarchar](50) NULL,
	[color] [nvarchar](30) NULL,
	[registration_card] [varchar](255) NULL,
	[created_at] [datetime] NOT NULL CONSTRAINT [DF_Vehicle_created_at] DEFAULT (getdate()),
 CONSTRAINT [PK_Vehicle] PRIMARY KEY CLUSTERED ([vehicle_id] ASC),
 CONSTRAINT [UQ_Vehicle_Plate] UNIQUE NONCLUSTERED ([license_plate] ASC)
) ON [PRIMARY]
GO

-- =====================================================================
-- 6b. Vehicle_ownership_history Table
-- =====================================================================
IF NOT EXISTS (SELECT * FROM sys.objects WHERE object_id = OBJECT_ID(N'[dbo].[Vehicle_ownership_history]') AND type in (N'U'))
BEGIN
CREATE TABLE [dbo].[Vehicle_ownership_history](
	[history_id] [int] IDENTITY(1,1) NOT NULL,
	[vehicle_id] [int] NOT NULL,
	[old_customer_id] [int] NULL,
	[new_customer_id] [int] NULL,
	[changed_at] [datetime] NOT NULL CONSTRAINT [DF_Vehicle_ownership_history_changed_at] DEFAULT (getdate()),
	[notes] [nvarchar](500) NULL,
 CONSTRAINT [PK_Vehicle_ownership_history] PRIMARY KEY CLUSTERED ([history_id] ASC),
 CONSTRAINT [FK_Vehicle_ownership_history_Vehicle] FOREIGN KEY ([vehicle_id]) REFERENCES [dbo].[Vehicle] ([vehicle_id]),
 CONSTRAINT [FK_Vehicle_ownership_history_OldCustomer] FOREIGN KEY ([old_customer_id]) REFERENCES [dbo].[Customer] ([customer_id]),
 CONSTRAINT [FK_Vehicle_ownership_history_NewCustomer] FOREIGN KEY ([new_customer_id]) REFERENCES [dbo].[Customer] ([customer_id])
) ON [PRIMARY];
END
GO

-- =====================================================================
-- 7. Staff Table
-- =====================================================================
CREATE TABLE [dbo].[Staff](
	[staff_id] [int] IDENTITY(1,1) NOT NULL,
	[name] [nvarchar](100) NOT NULL,
	[phone] [varchar](15) NULL,
	[email] [varchar](100) NOT NULL,
	[role] [varchar](20) NOT NULL,
	[create_at] [datetime] NOT NULL CONSTRAINT [DF_Staff_create_at] DEFAULT (getdate()),
	[status] [varchar](20) NOT NULL CONSTRAINT [DF_Staff_status] DEFAULT ('active'),
	[password] [varchar](255) NOT NULL,
	[profile_picture] [varchar](255) NULL,
	[description] [nvarchar](1000) NULL,
	[failed_attempts] [int] NOT NULL CONSTRAINT [DF_Staff_failed_attempts] DEFAULT ((0)),
	[locked_until] [datetime] NULL,
 CONSTRAINT [PK_Staff] PRIMARY KEY CLUSTERED ([staff_id] ASC),
 CONSTRAINT [UQ_Staff_Name] UNIQUE NONCLUSTERED ([name] ASC)
) ON [PRIMARY]
GO

-- =====================================================================
-- 7a. Shift_template Table (reusable shift hours)
-- =====================================================================
CREATE TABLE [dbo].[Shift_template](
	[shift_template_id] [int] IDENTITY(1,1) NOT NULL,
	[name] [nvarchar](50) NOT NULL,
	[start_time] [time](0) NOT NULL,
	[end_time] [time](0) NOT NULL,
	[crosses_midnight] [bit] NOT NULL CONSTRAINT [DF_ShiftTemplate_crosses_midnight] DEFAULT ((0)),
	[sort_order] [int] NOT NULL CONSTRAINT [DF_ShiftTemplate_sort_order] DEFAULT ((0)),
	[is_active] [bit] NOT NULL CONSTRAINT [DF_ShiftTemplate_is_active] DEFAULT ((1)),
	[created_at] [datetime] NOT NULL CONSTRAINT [DF_ShiftTemplate_created_at] DEFAULT (getdate()),
	[updated_at] [datetime] NOT NULL CONSTRAINT [DF_ShiftTemplate_updated_at] DEFAULT (getdate()),
 CONSTRAINT [PK_Shift_template] PRIMARY KEY CLUSTERED ([shift_template_id] ASC)
) ON [PRIMARY]
GO

CREATE UNIQUE INDEX [UQ_ShiftTemplate_ActiveName]
	ON [dbo].[Shift_template]([name])
	WHERE [is_active] = 1;
GO

IF NOT EXISTS (SELECT 1 FROM [dbo].[Shift_template] WHERE [name] = N'Morning')
    INSERT INTO [dbo].[Shift_template] ([name], [start_time], [end_time], [crosses_midnight], [sort_order], [is_active])
    VALUES (N'Morning', '06:00:00', '14:00:00', 0, 1, 1);
IF NOT EXISTS (SELECT 1 FROM [dbo].[Shift_template] WHERE [name] = N'Afternoon')
    INSERT INTO [dbo].[Shift_template] ([name], [start_time], [end_time], [crosses_midnight], [sort_order], [is_active])
    VALUES (N'Afternoon', '14:00:00', '22:00:00', 0, 2, 1);
IF NOT EXISTS (SELECT 1 FROM [dbo].[Shift_template] WHERE [name] = N'Night')
    INSERT INTO [dbo].[Shift_template] ([name], [start_time], [end_time], [crosses_midnight], [sort_order], [is_active])
    VALUES (N'Night', '22:00:00', '06:00:00', 1, 3, 1);
GO

-- =====================================================================
-- 7b. Staff_assignment Table (shift roster)
-- =====================================================================
CREATE TABLE [dbo].[Staff_assignment](
	[assignment_id] [int] IDENTITY(1,1) NOT NULL,
	[staff_id] [int] NOT NULL,
	[assigned_by_staff_id] [int] NOT NULL,
	[building_id] [int] NOT NULL,
	[floor_id] [int] NULL,
	[area_id] [int] NULL,
	[shift_template_id] [int] NULL,
	[duty_type] [varchar](20) NOT NULL CONSTRAINT [DF_StaffAssignment_duty_type] DEFAULT ('BOTH'),
	[start_at] [datetime] NOT NULL,
	[end_at] [datetime] NOT NULL,
	[status] [varchar](20) NOT NULL CONSTRAINT [DF_StaffAssignment_status] DEFAULT ('SCHEDULED'),
	[note] [nvarchar](500) NULL,
	[created_at] [datetime] NOT NULL CONSTRAINT [DF_StaffAssignment_created_at] DEFAULT (getdate()),
	[updated_at] [datetime] NOT NULL CONSTRAINT [DF_StaffAssignment_updated_at] DEFAULT (getdate()),
 CONSTRAINT [PK_Staff_assignment] PRIMARY KEY CLUSTERED ([assignment_id] ASC),
 CONSTRAINT [CK_StaffAssignment_time_range] CHECK ([end_at] > [start_at]),
 CONSTRAINT [CK_StaffAssignment_duty_type] CHECK ([duty_type] IN ('ENTRY', 'EXIT', 'BOTH')),
 CONSTRAINT [CK_StaffAssignment_status] CHECK ([status] IN ('SCHEDULED', 'ACTIVE', 'COMPLETED', 'CANCELLED'))
) ON [PRIMARY]
GO

CREATE INDEX [IX_StaffAssignment_staff_time] ON [dbo].[Staff_assignment]([staff_id], [start_at], [end_at]);
CREATE INDEX [IX_StaffAssignment_building_start] ON [dbo].[Staff_assignment]([building_id], [start_at]);
CREATE INDEX [IX_StaffAssignment_status_start] ON [dbo].[Staff_assignment]([status], [start_at]);
CREATE INDEX [IX_StaffAssignment_template] ON [dbo].[Staff_assignment]([shift_template_id], [start_at]);
GO

-- =====================================================================
-- 8. Booking Table
-- =====================================================================
CREATE TABLE [dbo].[Booking](
	[booking_id] [int] IDENTITY(1,1) NOT NULL,
	[customer_name] [nvarchar](100) NOT NULL,
	[customer_email] [varchar](100) NULL,
	[license_plate] [varchar](20) NOT NULL,
	[vehicle_type_id] [int] NOT NULL,
	[slot_id] [int] NOT NULL,
	[target_time] [datetime] NOT NULL,
	[departure_time] [datetime] NULL,
	[overstay_minutes] [int] NOT NULL CONSTRAINT [DF_Booking_overstay_minutes] DEFAULT ((0)),
	[overstay_penalty] [decimal](10, 2) NOT NULL CONSTRAINT [DF_Booking_overstay_penalty] DEFAULT ((0)),
	[created_at] [datetime] NOT NULL CONSTRAINT [DF_Booking_created_at] DEFAULT (getdate()),
	[status] [varchar](20) NOT NULL CONSTRAINT [DF_Booking_status] DEFAULT ('active'),
	[payment_method] [varchar](20) NOT NULL CONSTRAINT [DF_Booking_payment_method] DEFAULT ('Cash'),
	[vnpay_txn_ref] [varchar](50) NULL,
	[cancellation_reason] [nvarchar](max) NULL,
	[edit_reason] [nvarchar](max) NULL,
	[source_type] [varchar](20) NOT NULL CONSTRAINT [DF_Booking_source_type] DEFAULT ('CUSTOMER'),
	[created_by_staff_id] [int] NULL,
	[idempotency_key] [varchar](100) NULL,
	[customer_id] [int] NULL,
	[rescheduled_from_id] [int] NULL,
 CONSTRAINT [PK_Booking] PRIMARY KEY CLUSTERED ([booking_id] ASC)
) ON [PRIMARY] TEXTIMAGE_ON [PRIMARY]
GO

-- =====================================================================
-- 9. Ticket Table
-- =====================================================================
CREATE TABLE [dbo].[Ticket](
	[ticket_id] [int] IDENTITY(1,1) NOT NULL,
	[booking_id] [int] NULL,
	[vehicle_id] [int] NULL,
	[check_in_by] [int] NULL,
	[entry_time] [datetime] NULL,
	[entry_image_url] [varchar](255) NULL,
	[face_image_path] [nvarchar](500) NULL,
	[license_plate_snapshot] [varchar](20) NULL,
	[qr_code] [varchar](255) NULL,
	[ticket_code] [varchar](20) NULL,
	[guest_claim_token] [varchar](255) NULL,
	[status] [varchar](20) NOT NULL CONSTRAINT [DF_Ticket_status] DEFAULT ('ACTIVE'),
	[ticket_type] [varchar](20) NOT NULL CONSTRAINT [DF_Ticket_ticket_type] DEFAULT ('BOOKING'),
	[monthly_pass_id] [int] NULL,
	[expected_check_out_at] [datetime] NULL,
	[check_out_time] [datetime] NULL,
	[check_out_by] [int] NULL,
	[note] [nvarchar](max) NULL,
 CONSTRAINT [PK_Ticket] PRIMARY KEY CLUSTERED ([ticket_id] ASC),
 CONSTRAINT [UQ_Ticket_QR] UNIQUE NONCLUSTERED ([qr_code] ASC)
) ON [PRIMARY] TEXTIMAGE_ON [PRIMARY]
GO

CREATE UNIQUE NONCLUSTERED INDEX [UQ_Ticket_Code] ON [dbo].[Ticket]([ticket_code])
    WHERE [ticket_code] IS NOT NULL;
GO

-- =====================================================================
-- 9a. QR_card Table
-- =====================================================================
CREATE TABLE [dbo].[QR_card](
	[card_id] [int] IDENTITY(1,1) NOT NULL,
	[card_code] [varchar](40) NOT NULL,
	[qr_token] [varchar](255) NOT NULL,
	[status] [varchar](20) NOT NULL CONSTRAINT [DF_QR_card_status] DEFAULT ('AVAILABLE'),
	[active_ticket_id] [int] NULL,
	[created_at] [datetime2] NOT NULL CONSTRAINT [DF_QR_card_created_at] DEFAULT (SYSDATETIME()),
	[updated_at] [datetime2] NOT NULL CONSTRAINT [DF_QR_card_updated_at] DEFAULT (SYSDATETIME()),
 CONSTRAINT [PK_QR_card] PRIMARY KEY CLUSTERED ([card_id] ASC),
 CONSTRAINT [UQ_QR_card_code] UNIQUE NONCLUSTERED ([card_code] ASC),
 CONSTRAINT [UQ_QR_card_token] UNIQUE NONCLUSTERED ([qr_token] ASC)
) ON [PRIMARY]
GO

-- =====================================================================
-- 9b. QR_card_session Table
-- =====================================================================
CREATE TABLE [dbo].[QR_card_session](
	[session_id] [int] IDENTITY(1,1) NOT NULL,
	[card_id] [int] NOT NULL,
	[ticket_id] [int] NOT NULL,
	[assigned_by_staff_id] [int] NOT NULL,
	[assigned_at] [datetime2] NOT NULL CONSTRAINT [DF_QR_card_session_assigned_at] DEFAULT (SYSDATETIME()),
	[returned_by_staff_id] [int] NULL,
	[returned_at] [datetime2] NULL,
	[status] [varchar](20) NOT NULL CONSTRAINT [DF_QR_card_session_status] DEFAULT ('ACTIVE'),
 CONSTRAINT [PK_QR_card_session] PRIMARY KEY CLUSTERED ([session_id] ASC)
) ON [PRIMARY]
GO

-- =====================================================================
-- 10. Payment_method Table
-- =====================================================================
CREATE TABLE [dbo].[Payment_method](
	[payment_method_id] [int] IDENTITY(1,1) NOT NULL,
	[method_name] [nvarchar](50) NOT NULL,
	[is_active] [bit] NOT NULL CONSTRAINT [DF_Payment_method_is_active] DEFAULT ((1)),
 CONSTRAINT [PK_Payment_Method] PRIMARY KEY CLUSTERED ([payment_method_id] ASC)
) ON [PRIMARY]
GO

-- =====================================================================
-- 11. Payment Table
-- =====================================================================
CREATE TABLE [dbo].[Payment](
	[payment_id] [int] IDENTITY(1,1) NOT NULL,
	[ticket_id] [int] NOT NULL,
	[payment_method_id] [int] NOT NULL,
	[amount] [decimal](10, 2) NOT NULL,
	[discount] [decimal](10, 2) NOT NULL CONSTRAINT [DF_Payment_discount] DEFAULT ((0.00)),
	[final_amount] [decimal](10, 2) NOT NULL,
	[payment_time] [datetime] NOT NULL CONSTRAINT [DF_Payment_payment_time] DEFAULT (getdate()),
	[status] [varchar](30) NOT NULL,
	[note] [nvarchar](max) NULL,
	[collected_by_staff_id] [int] NULL,
	[verified_by_staff_id] [int] NULL,
	[verification_time] [datetime] NULL,
	[collected_amount] [decimal](10, 2) NULL,
	[revenue_source] [varchar](30) NOT NULL CONSTRAINT [DF_Payment_revenue_source] DEFAULT ('STANDARD_BOOKING'),
	[pricing_rule_id] [int] NULL,
	[rate_revision] [int] NULL,
	[snapshot_first_hour_price] [decimal](10, 2) NULL,
	[snapshot_next_hour_price] [decimal](10, 2) NULL,
	[snapshot_max_daily_price] [decimal](10, 2) NULL,
	[snapshot_rounding_minutes] [int] NULL,
	[price_snapshot_at] [datetime] NULL,
	[base_fee] [decimal](10, 2) NOT NULL CONSTRAINT [DF_Payment_base_fee] DEFAULT ((0.00)),
	[extra_hours_fee] [decimal](10, 2) NOT NULL CONSTRAINT [DF_Payment_extra_hours_fee] DEFAULT ((0.00)),
	[peak_surcharge] [decimal](10, 2) NOT NULL CONSTRAINT [DF_Payment_peak_surcharge] DEFAULT ((0.00)),
	[overdue_fee] [decimal](10, 2) NOT NULL CONSTRAINT [DF_Payment_overdue_fee] DEFAULT ((0.00)),
	[billed_hours] [int] NULL,
 CONSTRAINT [PK_Payment] PRIMARY KEY CLUSTERED ([payment_id] ASC)
) ON [PRIMARY] TEXTIMAGE_ON [PRIMARY]
GO

-- =====================================================================
-- 12. Pricing_rules Table
-- =====================================================================
CREATE TABLE [dbo].[Pricing_rules](
	[rule_id] [int] IDENTITY(1,1) NOT NULL,
	[vehicle_type_id] [int] NOT NULL,
	[first_hour_price] [decimal](10, 2) NOT NULL,
	[next_hour_price] [decimal](10, 2) NOT NULL,
	[max_daily_price] [decimal](10, 2) NOT NULL,
	[is_active] [bit] NOT NULL CONSTRAINT [DF_Pricing_rules_is_active] DEFAULT ((1)),
	[effective_from] [date] NOT NULL,
	[effective_to] [date] NOT NULL,
	[revision_no] [int] NOT NULL CONSTRAINT [DF_Pricing_rules_revision_no] DEFAULT ((1)),
	[replaces_rule_id] [int] NULL,
	[created_at] [datetime] NOT NULL CONSTRAINT [DF_Pricing_rules_created_at] DEFAULT (GETDATE()),
 CONSTRAINT [PK_Pricing_Rules] PRIMARY KEY CLUSTERED ([rule_id] ASC)
) ON [PRIMARY]
GO
ALTER TABLE [dbo].[Pricing_rules] WITH CHECK ADD CONSTRAINT [FK_PricingRules_Replaces]
    FOREIGN KEY ([replaces_rule_id]) REFERENCES [dbo].[Pricing_rules] ([rule_id]);
ALTER TABLE [dbo].[Pricing_rules] WITH CHECK ADD CONSTRAINT [CK_PricingRules_revision]
    CHECK ([revision_no] > 0 AND [effective_to] >= [effective_from]);
GO

-- =====================================================================
-- 13. Feedback Table
-- =====================================================================
CREATE TABLE [dbo].[Feedback](
	[feedback_id] [int] IDENTITY(1,1) NOT NULL,
	[customer_name] [nvarchar](100) NULL,
	[email] [varchar](100) NULL,
	[license_plate] [varchar](20) NULL,
	[feedback_type] [varchar](50) NOT NULL,
	[content] [nvarchar](max) NOT NULL,
	[created_at] [datetime] NOT NULL CONSTRAINT [DF_Feedback_created_at] DEFAULT (getdate()),
	[status] [varchar](20) NOT NULL CONSTRAINT [DF_Feedback_status] DEFAULT ('Open'),
	[staff_note] [nvarchar](max) NULL,
	[severity] [nvarchar](20) NULL,
	[handled_by_staff_id] [int] NULL,
	[customer_id] [int] NULL,
	[resolved_at] [datetime2] NULL,
	[updated_at] [datetime2] NULL,
 CONSTRAINT [PK_Feedback] PRIMARY KEY CLUSTERED ([feedback_id] ASC)
) ON [PRIMARY] TEXTIMAGE_ON [PRIMARY]
GO

-- =====================================================================
-- 13b. FeedbackAttachment Table
-- =====================================================================
CREATE TABLE [dbo].[FeedbackAttachment](
	[attachment_id] [int] IDENTITY(1,1) NOT NULL,
	[feedback_id] [int] NOT NULL,
	[file_name] [nvarchar](255) NOT NULL,
	[file_path] [nvarchar](500) NOT NULL,
	[file_type] [varchar](50) NOT NULL,
	[file_size] [bigint] NOT NULL,
	[uploaded_at] [datetime] NOT NULL CONSTRAINT [DF_FeedbackAttachment_uploaded_at] DEFAULT (GETDATE()),
 CONSTRAINT [PK_FeedbackAttachment] PRIMARY KEY CLUSTERED ([attachment_id] ASC)
) ON [PRIMARY]
GO

ALTER TABLE [dbo].[FeedbackAttachment] WITH CHECK ADD CONSTRAINT [FK_FeedbackAttachment_Feedback]
    FOREIGN KEY ([feedback_id]) REFERENCES [dbo].[Feedback] ([feedback_id]) ON DELETE CASCADE
GO

-- =====================================================================
-- 14. Parking_log Table
-- =====================================================================
CREATE TABLE [dbo].[Parking_log](
	[log_id] [int] IDENTITY(1,1) NOT NULL,
	[ticket_id] [int] NOT NULL,
	[staff_id] [int] NOT NULL,
	[action] [varchar](20) NOT NULL,
	[action_time] [datetime] NOT NULL CONSTRAINT [DF_Parking_log_action_time] DEFAULT (getdate()),
	[camera_id] [varchar](50) NULL,
	[note] [nvarchar](max) NULL,
 CONSTRAINT [PK_Parking_Log] PRIMARY KEY CLUSTERED ([log_id] ASC)
) ON [PRIMARY] TEXTIMAGE_ON [PRIMARY]
GO

-- =====================================================================
-- 15. SystemConfig Table
-- =====================================================================
CREATE TABLE [dbo].[SystemConfig](
	[config_key] [varchar](50) NOT NULL,
	[config_value] [nvarchar](100) NOT NULL,
	[updated_at] [datetime2](7) NOT NULL CONSTRAINT [DF_SystemConfig_updated_at] DEFAULT (sysdatetime()),
 CONSTRAINT [PK_SystemConfig] PRIMARY KEY CLUSTERED ([config_key] ASC)
) ON [PRIMARY]
GO

-- =====================================================================
-- 16. Refund_exception Table
-- =====================================================================
CREATE TABLE [dbo].[Refund_exception](
	[refund_exception_id] [int] IDENTITY(1,1) NOT NULL PRIMARY KEY,
	[booking_id] [int] NULL,
	[ticket_id] [int] NULL,
	[payment_id] [int] NULL,
	[customer_name] [nvarchar](100) NULL,
	[customer_email] [varchar](100) NULL,
	[license_plate] [varchar](20) NULL,
	[payment_method] [varchar](30) NULL,
	[original_amount] [decimal](10, 2) NOT NULL CONSTRAINT DF_RefundException_original_amount DEFAULT ((0)),
	[refund_amount] [decimal](10, 2) NOT NULL CONSTRAINT DF_RefundException_refund_amount DEFAULT ((0)),
	[refund_reason] [nvarchar](500) NULL,
	[exception_type] [varchar](50) NOT NULL,
	[exception_category] [varchar](50) NOT NULL CONSTRAINT DF_RefundException_category DEFAULT ('refund'),
	[title] [nvarchar](150) NULL,
	[description] [nvarchar](1000) NULL,
	[reference_type] [varchar](50) NULL,
	[reference_id] [varchar](100) NULL,
	[priority] [varchar](20) NOT NULL CONSTRAINT DF_RefundException_priority DEFAULT ('medium'),
	[status] [varchar](30) NOT NULL CONSTRAINT DF_RefundException_status DEFAULT ('pending_review'),
	[retry_count] [int] NOT NULL CONSTRAINT DF_RefundException_retry_count DEFAULT ((0)),
	[staff_note] [nvarchar](1000) NULL,
	[created_by] [int] NULL,
	[handled_by] [int] NULL,
	[created_at] [datetime2] NOT NULL CONSTRAINT DF_RefundException_created_at DEFAULT SYSDATETIME(),
	[updated_at] [datetime2] NOT NULL CONSTRAINT DF_RefundException_updated_at DEFAULT SYSDATETIME(),
	[resolved_at] [datetime2] NULL
) ON [PRIMARY]
GO

-- =====================================================================
-- 17. Revenue_adjustment Table
-- =====================================================================
CREATE TABLE [dbo].[Revenue_adjustment](
	[adjustment_id] [bigint] IDENTITY(1,1) NOT NULL PRIMARY KEY,
	[exception_id] [int] NOT NULL,
	[booking_id] [int] NULL,
	[payment_id] [int] NULL,
	[adjustment_type] [varchar](20) NOT NULL,
	[amount] [decimal](12, 2) NOT NULL,
	[status] [varchar](20) NOT NULL CONSTRAINT DF_RevenueAdjustment_status DEFAULT ('posted'),
	[reference] [varchar](100) NULL,
	[created_at] [datetime2] NOT NULL CONSTRAINT DF_RevenueAdjustment_created_at DEFAULT SYSDATETIME(),
	[updated_at] [datetime2] NOT NULL CONSTRAINT DF_RevenueAdjustment_updated_at DEFAULT SYSDATETIME(),
	CONSTRAINT UQ_RevenueAdjustment_exception_type UNIQUE (exception_id, adjustment_type),
	CONSTRAINT CK_RevenueAdjustment_type CHECK (adjustment_type IN ('refund', 'fine')),
	CONSTRAINT CK_RevenueAdjustment_status CHECK (status IN ('posted', 'voided'))
) ON [PRIMARY]
GO

-- =====================================================================
-- 17a. Slot_hold Table
-- =====================================================================
CREATE TABLE [dbo].[Slot_hold](
	[slot_hold_id] [int] IDENTITY(1,1) NOT NULL PRIMARY KEY,
	[slot_id] [int] NOT NULL,
	[hold_token] [varchar](80) NOT NULL,
	[arrival_time] [datetime] NOT NULL,
	[departure_time] [datetime] NOT NULL,
	[hold_until] [datetime] NOT NULL,
	[status] [varchar](20) NOT NULL CONSTRAINT [DF_Slot_hold_status] DEFAULT ('active'),
	[created_at] [datetime] NOT NULL CONSTRAINT [DF_Slot_hold_created_at] DEFAULT (GETDATE()),
	[release_reason] [nvarchar](200) NULL
) ON [PRIMARY]
GO

-- =====================================================================
-- 17b. Audit_log Table
-- =====================================================================
CREATE TABLE [dbo].[Audit_log](
	[audit_id] [int] IDENTITY(1,1) NOT NULL PRIMARY KEY,
	[staff_id] [int] NULL,
	[action] [varchar](80) NOT NULL,
	[target_type] [varchar](80) NULL,
	[target_id] [varchar](80) NULL,
	[detail] [nvarchar](1000) NULL,
	[created_at] [datetime2] NOT NULL CONSTRAINT [DF_Audit_log_created_at] DEFAULT SYSDATETIME()
) ON [PRIMARY]
GO

-- =====================================================================
-- 17d. Payment_status_history Table
-- =====================================================================
CREATE TABLE [dbo].[Payment_status_history](
	[history_id] [int] IDENTITY(1,1) NOT NULL PRIMARY KEY,
	[payment_id] [int] NOT NULL,
	[previous_status] [varchar](30) NOT NULL,
	[new_status] [varchar](30) NOT NULL,
	[staff_id] [int] NOT NULL,
	[amount] [decimal](10, 2) NOT NULL,
	[note] [nvarchar](500) NULL,
	[created_at] [datetime] NOT NULL CONSTRAINT [DF_PaymentStatusHistory_created_at] DEFAULT GETDATE(),
	CONSTRAINT [FK_PaymentStatusHistory_Payment] FOREIGN KEY([payment_id]) REFERENCES [dbo].[Payment] ([payment_id]),
	CONSTRAINT [FK_PaymentStatusHistory_Staff] FOREIGN KEY([staff_id]) REFERENCES [dbo].[Staff] ([staff_id])
) ON [PRIMARY];
GO
CREATE INDEX [IX_PaymentStatusHistory_payment_id] ON [dbo].[Payment_status_history]([payment_id]);
CREATE INDEX [IX_PaymentStatusHistory_staff_id] ON [dbo].[Payment_status_history]([staff_id]);
GO

-- =====================================================================
-- 17e. Payment_status_override Table
-- =====================================================================
CREATE TABLE [dbo].[Payment_status_override](
	[override_id] [int] IDENTITY(1,1) NOT NULL PRIMARY KEY,
	[payment_id] [int] NOT NULL,
	[staff_id] [int] NOT NULL,
	[previous_status] [varchar](30) NOT NULL,
	[new_status] [varchar](30) NOT NULL,
	[override_reason] [nvarchar](500) NOT NULL,
	[created_at] [datetime] NOT NULL CONSTRAINT [DF_PaymentStatusOverride_created_at] DEFAULT GETDATE(),
	CONSTRAINT [FK_PaymentStatusOverride_Payment] FOREIGN KEY([payment_id]) REFERENCES [dbo].[Payment] ([payment_id]),
	CONSTRAINT [FK_PaymentStatusOverride_Staff] FOREIGN KEY([staff_id]) REFERENCES [dbo].[Staff] ([staff_id])
) ON [PRIMARY];
GO
CREATE INDEX [IX_PaymentStatusOverride_payment_id] ON [dbo].[Payment_status_override]([payment_id]);
CREATE INDEX [IX_PaymentStatusOverride_staff_id] ON [dbo].[Payment_status_override]([staff_id]);
GO

-- =====================================================================
-- 17f. Monthly_pass_plan Table
-- =====================================================================
CREATE TABLE [dbo].[Monthly_pass_plan](
	[plan_id] [int] IDENTITY(1,1) NOT NULL,
	[plan_name] [nvarchar](100) NOT NULL,
	[vehicle_type_id] [int] NOT NULL,
	[area_id] [int] NULL,
	[monthly_price] [decimal](10, 2) NOT NULL,
	[description] [nvarchar](500) NULL,
	[is_active] [bit] NOT NULL CONSTRAINT [DF_MonthlyPassPlan_is_active] DEFAULT (1),
	[created_at] [datetime] NOT NULL CONSTRAINT [DF_MonthlyPassPlan_created_at] DEFAULT GETDATE(),
 CONSTRAINT [PK_Monthly_pass_plan] PRIMARY KEY CLUSTERED ([plan_id] ASC)
) ON [PRIMARY]
GO
ALTER TABLE [dbo].[Monthly_pass_plan] WITH CHECK ADD CONSTRAINT [FK_MonthlyPassPlan_VehicleType] FOREIGN KEY([vehicle_type_id]) REFERENCES [dbo].[Vehicle_type] ([vehicle_type_id]);
ALTER TABLE [dbo].[Monthly_pass_plan] WITH CHECK ADD CONSTRAINT [FK_MonthlyPassPlan_Area] FOREIGN KEY([area_id]) REFERENCES [dbo].[Parking_area] ([area_id]);
GO

-- =====================================================================
-- 17g. Monthly_pass Table
-- =====================================================================
CREATE TABLE [dbo].[Monthly_pass](
	[pass_id] [int] IDENTITY(1,1) NOT NULL,
	[pass_code] [varchar](30) NOT NULL,
	[customer_id] [int] NOT NULL,
	[plan_id] [int] NOT NULL,
	[license_plate] [varchar](20) NOT NULL,
	[vehicle_type_id] [int] NOT NULL,
	[start_date] [datetime] NOT NULL,
	[end_date] [datetime] NOT NULL,
	[price_paid] [decimal](10, 2) NOT NULL,
	[status] [varchar](20) NOT NULL CONSTRAINT [DF_MonthlyPass_status] DEFAULT ('ACTIVE'),
	[deactivation_reason] [nvarchar](500) NULL,
	[deactivated_by_staff_id] [int] NULL,
	[payment_method_id] [int] NULL,
	[vnpay_txn_ref] [varchar](100) NULL,
	[created_at] [datetime] NOT NULL CONSTRAINT [DF_MonthlyPass_created_at] DEFAULT GETDATE(),
	[last_renewal_price] [decimal](10, 2) NULL,
	[total_paid] [decimal](12, 2) NOT NULL CONSTRAINT [DF_MonthlyPass_total_paid] DEFAULT ((0.00)),
	[renewal_count] [int] NOT NULL CONSTRAINT [DF_MonthlyPass_renewal_count] DEFAULT ((0)),
	[last_renewed_at] [datetime] NULL,
	[live_license_plate] AS (CASE WHEN [status] IN ('ACTIVE','SUSPENDED','PENDING_PAYMENT') THEN [license_plate] END) PERSISTED,
 CONSTRAINT [PK_Monthly_pass] PRIMARY KEY CLUSTERED ([pass_id] ASC),
 CONSTRAINT [UQ_Monthly_pass_code] UNIQUE NONCLUSTERED ([pass_code] ASC)
) ON [PRIMARY]
GO
ALTER TABLE [dbo].[Monthly_pass] WITH CHECK ADD CONSTRAINT [FK_MonthlyPass_Customer] FOREIGN KEY([customer_id]) REFERENCES [dbo].[Customer] ([customer_id]);
ALTER TABLE [dbo].[Monthly_pass] WITH CHECK ADD CONSTRAINT [FK_MonthlyPass_Plan] FOREIGN KEY([plan_id]) REFERENCES [dbo].[Monthly_pass_plan] ([plan_id]);
ALTER TABLE [dbo].[Monthly_pass] WITH CHECK ADD CONSTRAINT [FK_MonthlyPass_VehicleType] FOREIGN KEY([vehicle_type_id]) REFERENCES [dbo].[Vehicle_type] ([vehicle_type_id]);
ALTER TABLE [dbo].[Monthly_pass] WITH CHECK ADD CONSTRAINT [FK_MonthlyPass_Staff_Deactivated] FOREIGN KEY([deactivated_by_staff_id]) REFERENCES [dbo].[Staff] ([staff_id]);
ALTER TABLE [dbo].[Monthly_pass] WITH CHECK ADD CONSTRAINT [FK_MonthlyPass_PaymentMethod] FOREIGN KEY([payment_method_id]) REFERENCES [dbo].[Payment_method] ([payment_method_id]);
ALTER TABLE [dbo].[Monthly_pass] WITH CHECK ADD CONSTRAINT [CK_MonthlyPass_Status] CHECK ([status] IN ('ACTIVE', 'EXPIRED', 'PENDING_PAYMENT', 'CANCELLED', 'SUSPENDED', 'PENDING_APPROVAL'));
CREATE INDEX [IX_MonthlyPass_license_plate] ON [dbo].[Monthly_pass]([license_plate]);
CREATE UNIQUE NONCLUSTERED INDEX [UQ_MonthlyPass_Active_LicensePlate]
    ON [dbo].[Monthly_pass]([license_plate]) WHERE [status] IN ('ACTIVE','SUSPENDED','PENDING_PAYMENT');
CREATE INDEX [IX_MonthlyPass_customer_id] ON [dbo].[Monthly_pass]([customer_id]);
CREATE INDEX [IX_MonthlyPass_status_end_date] ON [dbo].[Monthly_pass]([status], [end_date]);
CREATE UNIQUE INDEX [UQ_MonthlyPass_vnpay_txn_ref] ON [dbo].[Monthly_pass]([vnpay_txn_ref]) WHERE [vnpay_txn_ref] IS NOT NULL;
GO

-- Immutable monthly-pass renewal price snapshots.
CREATE TABLE [dbo].[Monthly_pass_renewal](
	[renewal_id] [int] IDENTITY(1,1) NOT NULL PRIMARY KEY,
	[pass_id] [int] NOT NULL,
	[previous_end_date] [datetime] NOT NULL,
	[new_end_date] [datetime] NOT NULL,
	[price_snapshot] [decimal](10, 2) NOT NULL,
	[payment_method_id] [int] NULL,
	[revenue_source] [varchar](30) NOT NULL CONSTRAINT [DF_MonthlyPassRenewal_source] DEFAULT ('MONTHLY_PASS'),
	[status] [varchar](20) NOT NULL CONSTRAINT [DF_MonthlyPassRenewal_status] DEFAULT ('VERIFIED'),
	[vnpay_txn_ref] [varchar](100) NULL,
	[created_at] [datetime] NOT NULL CONSTRAINT [DF_MonthlyPassRenewal_created_at] DEFAULT GETDATE(),
	CONSTRAINT [FK_MonthlyPassRenewal_Pass] FOREIGN KEY ([pass_id]) REFERENCES [dbo].[Monthly_pass] ([pass_id]),
	CONSTRAINT [FK_MonthlyPassRenewal_Method] FOREIGN KEY ([payment_method_id]) REFERENCES [dbo].[Payment_method] ([payment_method_id]),
	CONSTRAINT [CK_MonthlyPassRenewal_source] CHECK ([revenue_source] = 'MONTHLY_PASS')
);
CREATE INDEX [IX_MonthlyPassRenewal_pass_id] ON [dbo].[Monthly_pass_renewal]([pass_id], [created_at]);
CREATE UNIQUE INDEX [UQ_MonthlyPassRenewal_vnpay_txn_ref] ON [dbo].[Monthly_pass_renewal]([vnpay_txn_ref]) WHERE [vnpay_txn_ref] IS NOT NULL;
GO

-- =====================================================================
-- 17h. Blacklist Table
-- =====================================================================
CREATE TABLE [dbo].[Blacklist](
	[blacklist_id] [int] IDENTITY(1,1) NOT NULL,
	[customer_name] [nvarchar](100) NOT NULL,
	[email] [varchar](255) NULL,
	[license_plate] [varchar](20) NULL,
	[reason] [nvarchar](1000) NULL,
	[email_normalized] AS (LOWER(NULLIF(LTRIM(RTRIM([email])), ''))) PERSISTED,
	[license_plate_normalized] AS (CAST(UPPER(REPLACE(REPLACE(REPLACE(NULLIF(LTRIM(RTRIM([license_plate])), ''), '-', ''), ' ', ''), '.', '')) AS varchar(20))) PERSISTED,
	[entry_type] [varchar](20) NOT NULL CONSTRAINT [DF_Blacklist_entry_type] DEFAULT ('MANUAL'),
	[source_debt_id] [int] NULL,
	[created_by_staff_id] [int] NULL,
	[created_at] [datetime2](7) NOT NULL CONSTRAINT [DF_Blacklist_created_at] DEFAULT (SYSDATETIME()),
	[updated_by_staff_id] [int] NULL,
	[updated_at] [datetime2](7) NOT NULL CONSTRAINT [DF_Blacklist_updated_at] DEFAULT (SYSDATETIME()),
 CONSTRAINT [PK_Blacklist] PRIMARY KEY CLUSTERED ([blacklist_id] ASC),
	CONSTRAINT [CK_Blacklist_identifier] CHECK (NULLIF(LTRIM(RTRIM([email])), '') IS NOT NULL OR NULLIF(LTRIM(RTRIM([license_plate])), '') IS NOT NULL),
	CONSTRAINT [CK_Blacklist_entry_type] CHECK ([entry_type] IN ('MANUAL', 'FINANCIAL')),
	CONSTRAINT [CK_Blacklist_entry_source] CHECK (([entry_type] = 'MANUAL' AND [source_debt_id] IS NULL AND [created_by_staff_id] IS NOT NULL) OR ([entry_type] = 'FINANCIAL' AND [source_debt_id] IS NOT NULL))
) ON [PRIMARY]
GO
ALTER TABLE [dbo].[Blacklist] WITH CHECK ADD CONSTRAINT [FK_Blacklist_CreatedBy] FOREIGN KEY([created_by_staff_id]) REFERENCES [dbo].[Staff] ([staff_id]);
ALTER TABLE [dbo].[Blacklist] WITH CHECK ADD CONSTRAINT [FK_Blacklist_UpdatedBy] FOREIGN KEY([updated_by_staff_id]) REFERENCES [dbo].[Staff] ([staff_id]);
GO
CREATE UNIQUE INDEX [UQ_Blacklist_Email] ON [dbo].[Blacklist]([email_normalized]) WHERE [email] IS NOT NULL AND [entry_type] = 'MANUAL';
CREATE UNIQUE INDEX [UQ_Blacklist_LicensePlate] ON [dbo].[Blacklist]([license_plate_normalized]) WHERE [license_plate] IS NOT NULL AND [entry_type] = 'MANUAL';
CREATE INDEX [IX_Blacklist_updated_at] ON [dbo].[Blacklist]([updated_at] DESC);
GO

-- =====================================================================
-- 17i. Overstay Debt Table
-- =====================================================================
CREATE TABLE [dbo].[Overstay_debt](
	[overstay_debt_id] [int] IDENTITY(1,1) NOT NULL,
	[booking_id] [int] NOT NULL,
	[ticket_id] [int] NULL,
	[customer_id] [int] NULL,
	[customer_name] [nvarchar](100) NOT NULL,
	[customer_email] [varchar](100) NULL,
	[license_plate] [varchar](20) NOT NULL,
	[amount] [decimal](10,2) NOT NULL,
	[due_at] [datetime] NOT NULL,
	[status] [varchar](20) NOT NULL CONSTRAINT [DF_OverstayDebt_status] DEFAULT ('PENDING'),
	[vnpay_txn_ref] [varchar](100) NULL,
	[blacklist_id] [int] NULL,
	[created_at] [datetime] NOT NULL CONSTRAINT [DF_OverstayDebt_created_at] DEFAULT (GETDATE()),
	[paid_at] [datetime] NULL,
 CONSTRAINT [PK_Overstay_debt] PRIMARY KEY CLUSTERED ([overstay_debt_id] ASC),
	CONSTRAINT [CK_OverstayDebt_status] CHECK ([status] IN ('PENDING', 'PAID', 'BLACKLISTED', 'CANCELLED')),
	CONSTRAINT [CK_OverstayDebt_amount] CHECK ([amount] > 0),
	CONSTRAINT [FK_OverstayDebt_Booking] FOREIGN KEY ([booking_id]) REFERENCES [dbo].[Booking]([booking_id]),
	CONSTRAINT [FK_OverstayDebt_Ticket] FOREIGN KEY ([ticket_id]) REFERENCES [dbo].[Ticket]([ticket_id]),
	CONSTRAINT [FK_OverstayDebt_Customer] FOREIGN KEY ([customer_id]) REFERENCES [dbo].[Customer]([customer_id]),
	CONSTRAINT [FK_OverstayDebt_Blacklist] FOREIGN KEY ([blacklist_id]) REFERENCES [dbo].[Blacklist]([blacklist_id]) ON DELETE SET NULL
) ON [PRIMARY]
GO
ALTER TABLE [dbo].[Blacklist] WITH CHECK ADD CONSTRAINT [FK_Blacklist_SourceDebt] FOREIGN KEY([source_debt_id]) REFERENCES [dbo].[Overstay_debt]([overstay_debt_id]);
GO
CREATE UNIQUE INDEX [UQ_OverstayDebt_booking] ON [dbo].[Overstay_debt]([booking_id]);
CREATE UNIQUE INDEX [UQ_OverstayDebt_vnpay_txn_ref] ON [dbo].[Overstay_debt]([vnpay_txn_ref]) WHERE [vnpay_txn_ref] IS NOT NULL;
CREATE INDEX [IX_OverstayDebt_status_due] ON [dbo].[Overstay_debt]([status], [due_at]);
CREATE INDEX [IX_OverstayDebt_identifiers] ON [dbo].[Overstay_debt]([customer_email], [license_plate]);
CREATE UNIQUE INDEX [UQ_Blacklist_source_debt] ON [dbo].[Blacklist]([source_debt_id]) WHERE [source_debt_id] IS NOT NULL;
GO

-- =====================================================================
-- 17j. Blacklist Report Review Workflow
-- =====================================================================
CREATE TABLE [dbo].[Blacklist_report](
	[report_id] [int] IDENTITY(1,1) NOT NULL,
	[customer_name] [nvarchar](100) NOT NULL,
	[email] [varchar](255) NULL,
	[license_plate] [varchar](20) NULL,
	[reason] [nvarchar](1000) NOT NULL,
	[evidence_url] [nvarchar](2000) NULL,
	[booking_id] [int] NULL,
	[email_normalized] AS (LOWER(NULLIF(LTRIM(RTRIM([email])), ''))) PERSISTED,
	[license_plate_normalized] AS (CAST(UPPER(REPLACE(REPLACE(REPLACE(NULLIF(LTRIM(RTRIM([license_plate])), ''), '-', ''), ' ', ''), '.', '')) AS varchar(20))) PERSISTED,
	[status] [varchar](20) NOT NULL CONSTRAINT [DF_BlacklistReport_status] DEFAULT ('PENDING'),
	[reported_by_staff_id] [int] NOT NULL,
	[created_at] [datetime2](7) NOT NULL CONSTRAINT [DF_BlacklistReport_created_at] DEFAULT (SYSDATETIME()),
	[reviewed_by_staff_id] [int] NULL,
	[reviewed_at] [datetime2](7) NULL,
	[review_note] [nvarchar](1000) NULL,
	[blacklist_id] [int] NULL,
	CONSTRAINT [PK_Blacklist_report] PRIMARY KEY CLUSTERED ([report_id] ASC),
	CONSTRAINT [CK_BlacklistReport_identifier] CHECK (NULLIF(LTRIM(RTRIM([email])), '') IS NOT NULL OR NULLIF(LTRIM(RTRIM([license_plate])), '') IS NOT NULL),
	CONSTRAINT [CK_BlacklistReport_status] CHECK ([status] IN ('PENDING', 'APPROVED', 'REJECTED'))
) ON [PRIMARY]
GO
ALTER TABLE [dbo].[Blacklist_report] WITH CHECK ADD CONSTRAINT [FK_BlacklistReport_Booking] FOREIGN KEY([booking_id]) REFERENCES [dbo].[Booking] ([booking_id]);
ALTER TABLE [dbo].[Blacklist_report] WITH CHECK ADD CONSTRAINT [FK_BlacklistReport_Reporter] FOREIGN KEY([reported_by_staff_id]) REFERENCES [dbo].[Staff] ([staff_id]);
ALTER TABLE [dbo].[Blacklist_report] WITH CHECK ADD CONSTRAINT [FK_BlacklistReport_Reviewer] FOREIGN KEY([reviewed_by_staff_id]) REFERENCES [dbo].[Staff] ([staff_id]);
ALTER TABLE [dbo].[Blacklist_report] WITH CHECK ADD CONSTRAINT [FK_BlacklistReport_Blacklist] FOREIGN KEY([blacklist_id]) REFERENCES [dbo].[Blacklist] ([blacklist_id]) ON DELETE SET NULL;
GO
CREATE UNIQUE INDEX [UQ_BlacklistReport_PendingEmail] ON [dbo].[Blacklist_report]([email_normalized], [status]) WHERE [email] IS NOT NULL AND [status] = 'PENDING';
CREATE UNIQUE INDEX [UQ_BlacklistReport_PendingPlate] ON [dbo].[Blacklist_report]([license_plate_normalized], [status]) WHERE [license_plate] IS NOT NULL AND [status] = 'PENDING';
CREATE INDEX [IX_BlacklistReport_status_created] ON [dbo].[Blacklist_report]([status], [created_at] DESC);
CREATE INDEX [IX_BlacklistReport_reporter] ON [dbo].[Blacklist_report]([reported_by_staff_id], [created_at] DESC);
GO

-- =====================================================================
-- 18. Unique Indexes
-- =====================================================================
CREATE UNIQUE INDEX [UQ_Floor_floor_code] ON [dbo].[Floor]([floor_code]);
CREATE UNIQUE INDEX [UQ_Area_floor_code] ON [dbo].[Parking_area]([floor_id], [area_code]);
CREATE UNIQUE INDEX [UQ_Slot_area_slot_code] ON [dbo].[Parking_slot]([area_id], [slot_code]);
CREATE UNIQUE INDEX [UQ_Ticket_Booking] ON [dbo].[Ticket]([booking_id]) WHERE [booking_id] IS NOT NULL;
CREATE UNIQUE INDEX [UQ_Payment_Ticket] ON [dbo].[Payment]([ticket_id]);
CREATE UNIQUE INDEX [UQ_Booking_IdempotencyKey] ON [dbo].[Booking]([idempotency_key]) WHERE [idempotency_key] IS NOT NULL;
CREATE UNIQUE INDEX [UQ_QR_card_active_ticket] ON [dbo].[QR_card]([active_ticket_id]) WHERE [active_ticket_id] IS NOT NULL;
CREATE UNIQUE INDEX [UQ_QR_card_session_active_card] ON [dbo].[QR_card_session]([card_id]) WHERE [status] = 'ACTIVE';
CREATE INDEX [IX_QR_card_status] ON [dbo].[QR_card]([status]);
CREATE INDEX [IX_QR_card_session_ticket] ON [dbo].[QR_card_session]([ticket_id]);
CREATE INDEX [IX_Parking_area_area_code] ON [dbo].[Parking_area]([area_code]);
CREATE INDEX [IX_Parking_slot_slot_code] ON [dbo].[Parking_slot]([slot_code]);
CREATE INDEX [IX_Feedback_severity] ON [dbo].[Feedback]([severity]);
CREATE INDEX [IX_Feedback_handled_by] ON [dbo].[Feedback]([handled_by_staff_id]);
CREATE INDEX [IX_RefundException_booking_status] ON [dbo].[Refund_exception]([booking_id], [status]);
CREATE INDEX [IX_RefundException_payment_status] ON [dbo].[Refund_exception]([payment_id], [status]);
CREATE INDEX [IX_RefundException_category_status_priority] ON [dbo].[Refund_exception]([exception_category], [status], [priority], [created_at] DESC);
CREATE INDEX [IX_Booking_Slot_Status_Target] ON [dbo].[Booking]([slot_id], [status], [target_time]) INCLUDE ([departure_time]);
GO

-- =====================================================================
-- 19. Check Constraints
-- =====================================================================
ALTER TABLE [dbo].[Booking] WITH CHECK ADD CONSTRAINT [CK_Booking_SourceType] CHECK ([source_type] IN ('CUSTOMER', 'STAFF', 'WALK_IN'));
ALTER TABLE [dbo].[Ticket] WITH CHECK ADD CONSTRAINT [CK_Ticket_Type] CHECK ([ticket_type] IN ('BOOKING', 'WALK_IN', 'MONTHLY_PASS'));
ALTER TABLE [dbo].[QR_card] WITH CHECK ADD CONSTRAINT [CK_QR_card_status] CHECK ([status] IN ('AVAILABLE', 'IN_USE', 'LOST', 'DISABLED'));
ALTER TABLE [dbo].[QR_card_session] WITH CHECK ADD CONSTRAINT [CK_QR_card_session_status] CHECK ([status] IN ('ACTIVE', 'RETURNED', 'LOST'));
ALTER TABLE [dbo].[Customer] WITH CHECK ADD CONSTRAINT [CK_Customer_Status] CHECK ([status] IN ('ACTIVE', 'LOCKED', 'SUSPENDED'));
ALTER TABLE [dbo].[Refund_exception] WITH CHECK ADD CONSTRAINT [CK_RefundException_priority] CHECK ([priority] IN ('low', 'medium', 'high', 'critical'));
ALTER TABLE [dbo].[Refund_exception] WITH CHECK ADD CONSTRAINT [CK_RefundException_status] CHECK ([status] IN ('pending_review', 'acknowledged', 'approved', 'processing', 'on_hold', 'escalated', 'failed', 'manual_required', 'resolved', 'rejected', 'cancelled'));
GO

-- =====================================================================
-- 20. Foreign Key Constraints
-- =====================================================================
ALTER TABLE [dbo].[Floor] WITH CHECK ADD CONSTRAINT [FK_Floor_Building] FOREIGN KEY([building_id]) REFERENCES [dbo].[Building] ([building_id]);
ALTER TABLE [dbo].[Parking_area] WITH CHECK ADD CONSTRAINT [FK_ParkingArea_Floor] FOREIGN KEY([floor_id]) REFERENCES [dbo].[Floor] ([floor_id]);
ALTER TABLE [dbo].[Staff_assignment] WITH CHECK ADD CONSTRAINT [FK_StaffAssignment_Staff] FOREIGN KEY([staff_id]) REFERENCES [dbo].[Staff] ([staff_id]);
ALTER TABLE [dbo].[Staff_assignment] WITH CHECK ADD CONSTRAINT [FK_StaffAssignment_AssignedBy] FOREIGN KEY([assigned_by_staff_id]) REFERENCES [dbo].[Staff] ([staff_id]);
ALTER TABLE [dbo].[Staff_assignment] WITH CHECK ADD CONSTRAINT [FK_StaffAssignment_Building] FOREIGN KEY([building_id]) REFERENCES [dbo].[Building] ([building_id]);
ALTER TABLE [dbo].[Staff_assignment] WITH CHECK ADD CONSTRAINT [FK_StaffAssignment_Floor] FOREIGN KEY([floor_id]) REFERENCES [dbo].[Floor] ([floor_id]);
ALTER TABLE [dbo].[Staff_assignment] WITH CHECK ADD CONSTRAINT [FK_StaffAssignment_Area] FOREIGN KEY([area_id]) REFERENCES [dbo].[Parking_area] ([area_id]);
ALTER TABLE [dbo].[Staff_assignment] WITH CHECK ADD CONSTRAINT [FK_StaffAssignment_ShiftTemplate] FOREIGN KEY([shift_template_id]) REFERENCES [dbo].[Shift_template] ([shift_template_id]);
ALTER TABLE [dbo].[Parking_slot] WITH CHECK ADD CONSTRAINT [FK_Parking_Slot_Area] FOREIGN KEY([area_id]) REFERENCES [dbo].[Parking_area] ([area_id]);
ALTER TABLE [dbo].[Parking_slot] WITH CHECK ADD CONSTRAINT [FK_Parking_Slot_VehicleType] FOREIGN KEY([vehicle_type_id]) REFERENCES [dbo].[Vehicle_type] ([vehicle_type_id]);
ALTER TABLE [dbo].[Parking_slot] WITH CHECK ADD CONSTRAINT [FK_Parking_Slot_RatePlan] FOREIGN KEY([rate_plan_id]) REFERENCES [dbo].[Pricing_rules] ([rule_id]);
ALTER TABLE [dbo].[Booking] WITH CHECK ADD CONSTRAINT [FK_Booking_Slot] FOREIGN KEY([slot_id]) REFERENCES [dbo].[Parking_slot] ([slot_id]);
ALTER TABLE [dbo].[Booking] WITH CHECK ADD CONSTRAINT [FK_Booking_VehicleType] FOREIGN KEY([vehicle_type_id]) REFERENCES [dbo].[Vehicle_type] ([vehicle_type_id]);
ALTER TABLE [dbo].[Booking] WITH CHECK ADD CONSTRAINT [FK_Booking_Staff_created_by] FOREIGN KEY([created_by_staff_id]) REFERENCES [dbo].[Staff] ([staff_id]);
ALTER TABLE [dbo].[Vehicle] WITH CHECK ADD CONSTRAINT [FK_Vehicle_Type] FOREIGN KEY([vehicle_type_id]) REFERENCES [dbo].[Vehicle_type] ([vehicle_type_id]);
ALTER TABLE [dbo].[Vehicle] WITH CHECK ADD CONSTRAINT [FK_Vehicle_Customer] FOREIGN KEY([customer_id]) REFERENCES [dbo].[Customer] ([customer_id]);
ALTER TABLE [dbo].[Ticket] WITH CHECK ADD CONSTRAINT [FK_Ticket_Staff_In] FOREIGN KEY([check_in_by]) REFERENCES [dbo].[Staff] ([staff_id]);
ALTER TABLE [dbo].[Ticket] WITH CHECK ADD CONSTRAINT [FK_Ticket_Staff_Out] FOREIGN KEY([check_out_by]) REFERENCES [dbo].[Staff] ([staff_id]);
ALTER TABLE [dbo].[Ticket] WITH CHECK ADD CONSTRAINT [FK_Ticket_Vehicle] FOREIGN KEY([vehicle_id]) REFERENCES [dbo].[Vehicle] ([vehicle_id]);
ALTER TABLE [dbo].[Ticket] WITH CHECK ADD CONSTRAINT [FK_Ticket_MonthlyPass] FOREIGN KEY([monthly_pass_id]) REFERENCES [dbo].[Monthly_pass] ([pass_id]);
ALTER TABLE [dbo].[QR_card] WITH CHECK ADD CONSTRAINT [FK_QR_card_ActiveTicket] FOREIGN KEY([active_ticket_id]) REFERENCES [dbo].[Ticket] ([ticket_id]);
ALTER TABLE [dbo].[QR_card_session] WITH CHECK ADD CONSTRAINT [FK_QR_card_session_Card] FOREIGN KEY([card_id]) REFERENCES [dbo].[QR_card] ([card_id]);
ALTER TABLE [dbo].[QR_card_session] WITH CHECK ADD CONSTRAINT [FK_QR_card_session_Ticket] FOREIGN KEY([ticket_id]) REFERENCES [dbo].[Ticket] ([ticket_id]);
ALTER TABLE [dbo].[QR_card_session] WITH CHECK ADD CONSTRAINT [FK_QR_card_session_AssignedBy] FOREIGN KEY([assigned_by_staff_id]) REFERENCES [dbo].[Staff] ([staff_id]);
ALTER TABLE [dbo].[QR_card_session] WITH CHECK ADD CONSTRAINT [FK_QR_card_session_ReturnedBy] FOREIGN KEY([returned_by_staff_id]) REFERENCES [dbo].[Staff] ([staff_id]);
ALTER TABLE [dbo].[Booking] WITH CHECK ADD CONSTRAINT [FK_Booking_Customer] FOREIGN KEY([customer_id]) REFERENCES [dbo].[Customer] ([customer_id]);
ALTER TABLE [dbo].[Booking] WITH CHECK ADD CONSTRAINT [FK_Booking_RescheduledFrom] FOREIGN KEY([rescheduled_from_id]) REFERENCES [dbo].[Booking] ([booking_id]);
ALTER TABLE [dbo].[Payment] WITH CHECK ADD CONSTRAINT [FK_Payment_Method] FOREIGN KEY([payment_method_id]) REFERENCES [dbo].[Payment_method] ([payment_method_id]);
ALTER TABLE [dbo].[Payment] WITH CHECK ADD CONSTRAINT [FK_Payment_Ticket] FOREIGN KEY([ticket_id]) REFERENCES [dbo].[Ticket] ([ticket_id]);
ALTER TABLE [dbo].[Payment] WITH CHECK ADD CONSTRAINT [FK_Payment_CollectedBy] FOREIGN KEY([collected_by_staff_id]) REFERENCES [dbo].[Staff] ([staff_id]);
ALTER TABLE [dbo].[Payment] WITH CHECK ADD CONSTRAINT [FK_Payment_VerifiedBy] FOREIGN KEY([verified_by_staff_id]) REFERENCES [dbo].[Staff] ([staff_id]);
ALTER TABLE [dbo].[Payment] WITH CHECK ADD CONSTRAINT [FK_Payment_PricingRule] FOREIGN KEY([pricing_rule_id]) REFERENCES [dbo].[Pricing_rules] ([rule_id]);
ALTER TABLE [dbo].[Payment] WITH CHECK ADD CONSTRAINT [CK_Payment_RevenueSource]
    CHECK ([revenue_source] IN ('WALK_IN', 'STANDARD_BOOKING', 'MONTHLY_PASS', 'OVERDUE_FEE', 'REFUND', 'ADJUSTMENT'));
ALTER TABLE [dbo].[Payment] WITH CHECK ADD CONSTRAINT [CK_Payment_FeeBreakdown]
    CHECK ([base_fee] >= 0 AND [extra_hours_fee] >= 0 AND [peak_surcharge] >= 0 AND [overdue_fee] >= 0 AND [discount] >= 0 AND [final_amount] >= 0);
ALTER TABLE [dbo].[Pricing_rules] WITH CHECK ADD CONSTRAINT [FK_Pricing_Rules_VehicleType] FOREIGN KEY([vehicle_type_id]) REFERENCES [dbo].[Vehicle_type] ([vehicle_type_id]);
ALTER TABLE [dbo].[Parking_log] WITH CHECK ADD CONSTRAINT [FK_Parking_Log_Staff] FOREIGN KEY([staff_id]) REFERENCES [dbo].[Staff] ([staff_id]);
ALTER TABLE [dbo].[Parking_log] WITH CHECK ADD CONSTRAINT [FK_Parking_Log_Ticket] FOREIGN KEY([ticket_id]) REFERENCES [dbo].[Ticket] ([ticket_id]);
ALTER TABLE [dbo].[Feedback] WITH CHECK ADD CONSTRAINT [FK_Feedback_HandledBy_Staff] FOREIGN KEY([handled_by_staff_id]) REFERENCES [dbo].[Staff] ([staff_id]);
ALTER TABLE [dbo].[Feedback] WITH CHECK ADD CONSTRAINT [FK_Feedback_Customer] FOREIGN KEY([customer_id]) REFERENCES [dbo].[Customer] ([customer_id]);
CREATE INDEX [IX_Customer_email] ON [dbo].[Customer]([email]);
GO

-- =====================================================================
-- 20b. Customer Issue (Report Issue track)
-- =====================================================================
CREATE TABLE [dbo].[Customer_issue](
    [customer_issue_id] [int] IDENTITY(1,1) NOT NULL PRIMARY KEY,
    [customer_id]       [int] NOT NULL,
    [booking_id]        [int] NULL,
    [pass_id]           [int] NULL,
    [ticket_id]         [int] NULL,
    [issue_type]        [varchar](50) NOT NULL,
    [description]       [nvarchar](1000) NULL,
    [status]            [varchar](30) NOT NULL
                        CONSTRAINT [DF_CustomerIssue_status] DEFAULT ('open'),
    [priority]          [varchar](20) NOT NULL
                        CONSTRAINT [DF_CustomerIssue_priority] DEFAULT ('medium'),
    [staff_response]    [nvarchar](1000) NULL,
    [staff_note]        [nvarchar](1000) NULL,
    [staff_action]      [varchar](20) NULL,
    [handled_by_staff_id] [int] NULL,
    [created_at]        [datetime2] NOT NULL
                        CONSTRAINT [DF_CustomerIssue_created_at] DEFAULT SYSDATETIME(),
    [updated_at]        [datetime2] NOT NULL
                        CONSTRAINT [DF_CustomerIssue_updated_at] DEFAULT SYSDATETIME(),
    [resolved_at]       [datetime2] NULL,
    CONSTRAINT [FK_CustomerIssue_Customer] FOREIGN KEY([customer_id])
        REFERENCES [dbo].[Customer]([customer_id]),
    CONSTRAINT [FK_CustomerIssue_Booking] FOREIGN KEY([booking_id])
        REFERENCES [dbo].[Booking]([booking_id]),
    CONSTRAINT [FK_CustomerIssue_Pass] FOREIGN KEY([pass_id])
        REFERENCES [dbo].[Monthly_pass]([pass_id]),
    CONSTRAINT [FK_CustomerIssue_Ticket] FOREIGN KEY([ticket_id])
        REFERENCES [dbo].[Ticket]([ticket_id]),
    CONSTRAINT [FK_CustomerIssue_Staff] FOREIGN KEY([handled_by_staff_id])
        REFERENCES [dbo].[Staff]([staff_id])
) ON [PRIMARY];

CREATE INDEX [IX_CustomerIssue_status_created] ON [dbo].[Customer_issue]([status], [created_at] DESC);
CREATE INDEX [IX_CustomerIssue_customer]     ON [dbo].[Customer_issue]([customer_id]);
CREATE INDEX [IX_CustomerIssue_booking]      ON [dbo].[Customer_issue]([booking_id]) WHERE [booking_id] IS NOT NULL;

ALTER TABLE [dbo].[Customer_issue] WITH CHECK ADD CONSTRAINT [CK_CustomerIssue_status]
    CHECK ([status] IN ('open','in_progress','resolved','rejected','closed','escalated'));

ALTER TABLE [dbo].[Customer_issue] WITH CHECK ADD CONSTRAINT [CK_CustomerIssue_staff_action]
    CHECK ([staff_action] IS NULL OR [staff_action] IN ('relocate','checkout','reject'));

ALTER TABLE [dbo].[Customer_issue] WITH CHECK ADD CONSTRAINT [CK_CustomerIssue_priority]
    CHECK ([priority] IN ('low','medium','high','critical'));

ALTER TABLE [dbo].[Customer_issue] WITH CHECK ADD CONSTRAINT [CK_CustomerIssue_anchor]
    CHECK ([booking_id] IS NOT NULL OR [pass_id] IS NOT NULL);
GO

-- =====================================================================
-- 20c. Issue_attachment Table
-- =====================================================================
CREATE TABLE [dbo].[Issue_attachment](
	[attachment_id] [int] IDENTITY(1,1) NOT NULL,
	[issue_id] [int] NOT NULL,
	[file_name] [nvarchar](255) NOT NULL,
	[file_path] [nvarchar](500) NOT NULL,
	[file_type] [varchar](50) NOT NULL,
	[file_size] [bigint] NOT NULL,
	[uploaded_at] [datetime] NOT NULL CONSTRAINT [DF_Issue_attachment_uploaded_at] DEFAULT (GETDATE()),
 CONSTRAINT [PK_Issue_attachment] PRIMARY KEY CLUSTERED ([attachment_id] ASC)
) ON [PRIMARY]
GO

ALTER TABLE [dbo].[Issue_attachment] WITH CHECK ADD CONSTRAINT [FK_Issue_attachment_CustomerIssue]
    FOREIGN KEY ([issue_id]) REFERENCES [dbo].[Customer_issue] ([customer_issue_id]) ON DELETE CASCADE
GO

CREATE INDEX [IX_Issue_attachment_issue] ON [dbo].[Issue_attachment]([issue_id]);
GO

-- =====================================================================
-- 20b. System_notification Table
-- =====================================================================
IF OBJECT_ID(N'dbo.System_notification', N'U') IS NULL
BEGIN
    CREATE TABLE [dbo].[System_notification](
        [notification_id] [int] IDENTITY(1,1) NOT NULL,
        [event_type]      [varchar](50) NOT NULL,
        [title]           [nvarchar](200) NOT NULL,
        [body]            [nvarchar](1000) NULL,
        [target_role]     [varchar](20) NOT NULL CONSTRAINT [DF_SysNotif_target_role] DEFAULT ('ALL'),
        [customer_id]     [int] NULL,
        [entity_type]     [varchar](50) NULL,
        [entity_id]       [int] NULL,
        [created_at]      [datetime2](7) NOT NULL CONSTRAINT [DF_SysNotif_created_at] DEFAULT (SYSDATETIME()),
        [is_read]         [bit] NOT NULL CONSTRAINT [DF_SysNotif_is_read] DEFAULT ((0)),
     CONSTRAINT [PK_System_notification] PRIMARY KEY CLUSTERED ([notification_id] ASC),
     CONSTRAINT [FK_SysNotif_Customer] FOREIGN KEY([customer_id]) REFERENCES [dbo].[Customer]([customer_id]) ON DELETE CASCADE
    ) ON [PRIMARY];

    CREATE INDEX [IX_SysNotif_role_created] ON [dbo].[System_notification]([target_role], [created_at] DESC);
    CREATE INDEX [IX_SysNotif_customer] ON [dbo].[System_notification]([customer_id], [created_at] DESC);
END
GO

-- =====================================================================
-- 21. Stored Procedures
-- =====================================================================
CREATE PROCEDURE [dbo].[sp_disable_parking_slot] @slot_id INT AS
BEGIN
    SET NOCOUNT ON;
    IF EXISTS (SELECT 1 FROM dbo.Parking_slot WHERE slot_id = @slot_id AND status = 'OCCUPIED')
    BEGIN
        RAISERROR ('Cannot disable an occupied slot', 16, 1);
        RETURN;
    END;
    UPDATE dbo.Parking_slot SET is_active = 0 WHERE slot_id = @slot_id;
END;
GO

CREATE OR ALTER PROCEDURE [dbo].[sp_AlignDemoDataToCurrentDay] AS
BEGIN
    SET NOCOUNT ON;

    -- 1. Overdue bookings (IDs 1..3)
    UPDATE dbo.Booking
    SET target_time = DATEADD(minute, - (15 + booking_id * 12), SYSDATETIME()),
        departure_time = DATEADD(hour, 2, DATEADD(minute, - (15 + booking_id * 12), SYSDATETIME()))
    WHERE booking_id IN (1, 2, 3);

    -- 2. Awaiting Arrival (IDs 4..7)
    UPDATE dbo.Booking
    SET target_time = DATEADD(minute, - (booking_id - 4) * 2, SYSDATETIME()),
        departure_time = DATEADD(hour, 2, DATEADD(minute, - (booking_id - 4) * 2, SYSDATETIME()))
    WHERE booking_id IN (4, 5, 6, 7);

    -- 3. Today Upcoming 0 to 5 hours (IDs 8..50) with varying offsets
    UPDATE dbo.Booking
    SET target_time = DATEADD(minute, 15 + (booking_id - 8) * 7, SYSDATETIME()),
        departure_time = DATEADD(hour, 2, DATEADD(minute, 15 + (booking_id - 8) * 7, SYSDATETIME()))
    WHERE booking_id BETWEEN 8 AND 50;

    -- 4. Historical Past Bookings (IDs 51..60) to -1 to -7 days
    UPDATE dbo.Booking
    SET target_time = DATEADD(day, -((booking_id - 50) % 7 + 1), DATEADD(hour, -((booking_id - 50) * 2), SYSDATETIME())),
        departure_time = DATEADD(hour, 2, DATEADD(day, -((booking_id - 50) % 7 + 1), DATEADD(hour, -((booking_id - 50) * 2), SYSDATETIME())))
    WHERE booking_id BETWEEN 51 AND 60;

    -- 5. Far Future Scheduled Bookings (IDs 61..80 and 133..274) to +1 to +20 days
    UPDATE dbo.Booking
    SET target_time = DATEADD(day, ((booking_id % 19) + 1), DATEADD(minute, (booking_id % 60) * 8, SYSDATETIME())),
        departure_time = DATEADD(hour, 2, DATEADD(day, ((booking_id % 19) + 1), DATEADD(minute, (booking_id % 60) * 8, SYSDATETIME())))
    WHERE (booking_id BETWEEN 61 AND 80) OR (booking_id BETWEEN 133 AND 274);

    -- 6. Live Occupied Tickets to recent hours
    UPDATE dbo.Ticket
    SET entry_time = DATEADD(minute, -((ticket_id % 12 + 1) * 25), SYSDATETIME())
    WHERE check_out_time IS NULL AND status IN ('active', 'CHECKED_IN');

    -- 7. Synchronize physical parking slot statuses (all non-occupied slots reset to Empty, bookings driven dynamically by radar)
    UPDATE dbo.Parking_slot SET status = 'Empty'
    WHERE status NOT IN ('Maintenance', 'Removed', 'Disabled', 'Occupied');

    PRINT 'Successfully aligned all demo bookings and session timestamps dynamically!';
END;
GO

USE [master]
GO
ALTER DATABASE [MainParkingDB] SET READ_WRITE 
GO
