-- =====================================================================
-- 2026-08-13 — Customer Issue domain (Report Issue track)
-- Adds the Customer_issue table used by the "Report Issue" flow so that
-- operational incidents (lost card, occupied slot, vehicle damage, ...)
-- are kept separate from the Feedback domain.
--
-- This script is idempotent: it only creates the table when it does not
-- already exist. It matches the table folded into MainParkingDB.sql.
-- =====================================================================

IF OBJECT_ID(N'dbo.Customer_issue', N'U') IS NULL
BEGIN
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
        CHECK ([status] IN ('open','in_progress','resolved','closed','escalated'));

    ALTER TABLE [dbo].[Customer_issue] WITH CHECK ADD CONSTRAINT [CK_CustomerIssue_priority]
        CHECK ([priority] IN ('low','medium','high','critical'));

    ALTER TABLE [dbo].[Customer_issue] WITH CHECK ADD CONSTRAINT [CK_CustomerIssue_anchor]
        CHECK ([booking_id] IS NOT NULL OR [pass_id] IS NOT NULL);
END
GO
