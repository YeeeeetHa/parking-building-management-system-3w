USE [MainParkingDB];
SET QUOTED_IDENTIFIER ON;
SET XACT_ABORT ON;
GO

IF COL_LENGTH('dbo.Pricing_rules', 'revision_no') IS NULL
    ALTER TABLE dbo.Pricing_rules ADD revision_no int NOT NULL CONSTRAINT DF_Pricing_rules_revision_no DEFAULT (1);
IF COL_LENGTH('dbo.Pricing_rules', 'replaces_rule_id') IS NULL
    ALTER TABLE dbo.Pricing_rules ADD replaces_rule_id int NULL;
IF COL_LENGTH('dbo.Pricing_rules', 'created_at') IS NULL
    ALTER TABLE dbo.Pricing_rules ADD created_at datetime NOT NULL CONSTRAINT DF_Pricing_rules_created_at DEFAULT GETDATE();
GO
IF NOT EXISTS (SELECT 1 FROM sys.foreign_keys WHERE name='FK_PricingRules_Replaces')
    ALTER TABLE dbo.Pricing_rules ADD CONSTRAINT FK_PricingRules_Replaces
        FOREIGN KEY (replaces_rule_id) REFERENCES dbo.Pricing_rules(rule_id);
GO

IF COL_LENGTH('dbo.Payment', 'revenue_source') IS NULL
    ALTER TABLE dbo.Payment ADD revenue_source varchar(30) NOT NULL CONSTRAINT DF_Payment_revenue_source DEFAULT ('STANDARD_BOOKING');
IF COL_LENGTH('dbo.Payment', 'pricing_rule_id') IS NULL ALTER TABLE dbo.Payment ADD pricing_rule_id int NULL;
IF COL_LENGTH('dbo.Payment', 'rate_revision') IS NULL ALTER TABLE dbo.Payment ADD rate_revision int NULL;
IF COL_LENGTH('dbo.Payment', 'snapshot_first_hour_price') IS NULL ALTER TABLE dbo.Payment ADD snapshot_first_hour_price decimal(10,2) NULL;
IF COL_LENGTH('dbo.Payment', 'snapshot_next_hour_price') IS NULL ALTER TABLE dbo.Payment ADD snapshot_next_hour_price decimal(10,2) NULL;
IF COL_LENGTH('dbo.Payment', 'snapshot_max_daily_price') IS NULL ALTER TABLE dbo.Payment ADD snapshot_max_daily_price decimal(10,2) NULL;
IF COL_LENGTH('dbo.Payment', 'snapshot_rounding_minutes') IS NULL ALTER TABLE dbo.Payment ADD snapshot_rounding_minutes int NULL;
IF COL_LENGTH('dbo.Payment', 'price_snapshot_at') IS NULL ALTER TABLE dbo.Payment ADD price_snapshot_at datetime NULL;
IF COL_LENGTH('dbo.Payment', 'base_fee') IS NULL ALTER TABLE dbo.Payment ADD base_fee decimal(10,2) NOT NULL CONSTRAINT DF_Payment_base_fee DEFAULT (0);
IF COL_LENGTH('dbo.Payment', 'extra_hours_fee') IS NULL ALTER TABLE dbo.Payment ADD extra_hours_fee decimal(10,2) NOT NULL CONSTRAINT DF_Payment_extra_hours_fee DEFAULT (0);
IF COL_LENGTH('dbo.Payment', 'peak_surcharge') IS NULL ALTER TABLE dbo.Payment ADD peak_surcharge decimal(10,2) NOT NULL CONSTRAINT DF_Payment_peak_surcharge DEFAULT (0);
IF COL_LENGTH('dbo.Payment', 'overdue_fee') IS NULL ALTER TABLE dbo.Payment ADD overdue_fee decimal(10,2) NOT NULL CONSTRAINT DF_Payment_overdue_fee DEFAULT (0);
IF COL_LENGTH('dbo.Payment', 'billed_hours') IS NULL ALTER TABLE dbo.Payment ADD billed_hours int NULL;
GO
UPDATE p SET revenue_source = CASE WHEN UPPER(COALESCE(b.source_type,''))='WALK_IN'
    THEN 'WALK_IN' ELSE 'STANDARD_BOOKING' END
FROM dbo.Payment p JOIN dbo.Ticket t ON t.ticket_id=p.ticket_id
LEFT JOIN dbo.Booking b ON b.booking_id=t.booking_id;
GO
IF NOT EXISTS (SELECT 1 FROM sys.foreign_keys WHERE name='FK_Payment_PricingRule')
    ALTER TABLE dbo.Payment ADD CONSTRAINT FK_Payment_PricingRule
        FOREIGN KEY (pricing_rule_id) REFERENCES dbo.Pricing_rules(rule_id);
GO

IF COL_LENGTH('dbo.Monthly_pass', 'last_renewal_price') IS NULL ALTER TABLE dbo.Monthly_pass ADD last_renewal_price decimal(10,2) NULL;
IF COL_LENGTH('dbo.Monthly_pass', 'total_paid') IS NULL ALTER TABLE dbo.Monthly_pass ADD total_paid decimal(12,2) NOT NULL CONSTRAINT DF_MonthlyPass_total_paid DEFAULT (0);
IF COL_LENGTH('dbo.Monthly_pass', 'renewal_count') IS NULL ALTER TABLE dbo.Monthly_pass ADD renewal_count int NOT NULL CONSTRAINT DF_MonthlyPass_renewal_count DEFAULT (0);
IF COL_LENGTH('dbo.Monthly_pass', 'last_renewed_at') IS NULL ALTER TABLE dbo.Monthly_pass ADD last_renewed_at datetime NULL;
IF COL_LENGTH('dbo.Monthly_pass', 'live_license_plate') IS NULL
    ALTER TABLE dbo.Monthly_pass ADD live_license_plate AS
        (CASE WHEN status IN ('ACTIVE','SUSPENDED','PENDING_PAYMENT') THEN license_plate END) PERSISTED;
GO
UPDATE dbo.Monthly_pass SET total_paid=price_paid WHERE total_paid=0 AND status<>'PENDING_PAYMENT';
GO

IF OBJECT_ID('dbo.Monthly_pass_renewal','U') IS NULL
BEGIN
    CREATE TABLE dbo.Monthly_pass_renewal(
        renewal_id int IDENTITY(1,1) NOT NULL PRIMARY KEY,
        pass_id int NOT NULL,
        previous_end_date datetime NOT NULL,
        new_end_date datetime NOT NULL,
        price_snapshot decimal(10,2) NOT NULL,
        payment_method_id int NULL,
        revenue_source varchar(30) NOT NULL CONSTRAINT DF_MonthlyPassRenewal_source DEFAULT ('MONTHLY_PASS'),
        status varchar(20) NOT NULL CONSTRAINT DF_MonthlyPassRenewal_status DEFAULT ('VERIFIED'),
        vnpay_txn_ref varchar(100) NULL,
        created_at datetime NOT NULL CONSTRAINT DF_MonthlyPassRenewal_created_at DEFAULT GETDATE(),
        CONSTRAINT FK_MonthlyPassRenewal_Pass FOREIGN KEY(pass_id) REFERENCES dbo.Monthly_pass(pass_id),
        CONSTRAINT FK_MonthlyPassRenewal_Method FOREIGN KEY(payment_method_id) REFERENCES dbo.Payment_method(payment_method_id)
    );
    CREATE INDEX IX_MonthlyPassRenewal_pass_id ON dbo.Monthly_pass_renewal(pass_id,created_at);
    CREATE UNIQUE INDEX UQ_MonthlyPassRenewal_vnpay_txn_ref ON dbo.Monthly_pass_renewal(vnpay_txn_ref) WHERE vnpay_txn_ref IS NOT NULL;
END;
GO

IF COL_LENGTH('dbo.Monthly_pass_renewal','vnpay_txn_ref') IS NULL
    ALTER TABLE dbo.Monthly_pass_renewal ADD vnpay_txn_ref varchar(100) NULL;
IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE object_id=OBJECT_ID('dbo.Monthly_pass_renewal') AND name='UQ_MonthlyPassRenewal_vnpay_txn_ref')
    CREATE UNIQUE INDEX UQ_MonthlyPassRenewal_vnpay_txn_ref ON dbo.Monthly_pass_renewal(vnpay_txn_ref) WHERE vnpay_txn_ref IS NOT NULL;
GO

IF EXISTS (SELECT 1 FROM sys.indexes WHERE object_id=OBJECT_ID('dbo.Monthly_pass') AND name='UQ_MonthlyPass_Active_LicensePlate')
    DROP INDEX UQ_MonthlyPass_Active_LicensePlate ON dbo.Monthly_pass;
CREATE UNIQUE NONCLUSTERED INDEX UQ_MonthlyPass_Active_LicensePlate
    ON dbo.Monthly_pass(license_plate) WHERE status IN ('ACTIVE','SUSPENDED','PENDING_PAYMENT');
IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE object_id=OBJECT_ID('dbo.Monthly_pass') AND name='UQ_MonthlyPass_vnpay_txn_ref')
    CREATE UNIQUE INDEX UQ_MonthlyPass_vnpay_txn_ref ON dbo.Monthly_pass(vnpay_txn_ref) WHERE vnpay_txn_ref IS NOT NULL;
GO

IF NOT EXISTS (SELECT 1 FROM dbo.SystemConfig WHERE config_key='BILLING_ROUNDING_MINUTES')
    INSERT INTO dbo.SystemConfig(config_key,config_value) VALUES ('BILLING_ROUNDING_MINUTES','60');
GO
