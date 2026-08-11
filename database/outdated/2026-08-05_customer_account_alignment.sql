SET XACT_ABORT ON;
BEGIN TRANSACTION;

DECLARE @CustomerId int;
DECLARE @Email varchar(100) = 'dphamtung123@gmail.com';
DECLARE @Phone varchar(15) = '0943158903';

SELECT @CustomerId = customer_id
FROM dbo.Customer WITH (UPDLOCK, HOLDLOCK)
WHERE LOWER(email) = LOWER(@Email);

IF @CustomerId IS NULL
    THROW 51000, 'Target customer account was not found.', 1;

IF EXISTS (
    SELECT 1
    FROM dbo.Customer
    WHERE phone = @Phone AND customer_id <> @CustomerId
)
    THROW 51001, 'Target phone number is already used by another customer.', 1;

UPDATE dbo.Customer
SET name = N'Pham Tung Duong',
    phone = @Phone,
    status = 'ACTIVE',
    failed_attempts = 0,
    locked_until = NULL
WHERE customer_id = @CustomerId;

UPDATE dbo.Booking
SET customer_id = @CustomerId,
    customer_name = N'Pham Tung Duong',
    customer_email = @Email,
    customer_phone = @Phone
WHERE customer_id = @CustomerId
   OR LOWER(customer_email) = LOWER(@Email)
   OR customer_phone IN ('0901000004', @Phone);

COMMIT TRANSACTION;
