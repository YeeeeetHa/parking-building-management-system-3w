package dao;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Types;

/** Records immediate, idempotent revenue changes produced by exception actions. */
public final class RevenueAdjustmentDAO {
    private static final String CREATE_TABLE_SQL =
            "IF OBJECT_ID('dbo.Revenue_adjustment', 'U') IS NULL "
          + "BEGIN CREATE TABLE dbo.Revenue_adjustment ("
          + " adjustment_id bigint IDENTITY(1,1) NOT NULL PRIMARY KEY,"
          + " exception_id int NOT NULL, booking_id int NULL, payment_id int NULL,"
          + " adjustment_type varchar(20) NOT NULL, amount decimal(12,2) NOT NULL,"
          + " status varchar(20) NOT NULL CONSTRAINT DF_RevenueAdjustment_status DEFAULT ('posted'),"
          + " reference varchar(100) NULL,"
          + " created_at datetime2 NOT NULL CONSTRAINT DF_RevenueAdjustment_created_at DEFAULT SYSDATETIME(),"
          + " updated_at datetime2 NOT NULL CONSTRAINT DF_RevenueAdjustment_updated_at DEFAULT SYSDATETIME(),"
          + " CONSTRAINT UQ_RevenueAdjustment_exception_type UNIQUE (exception_id, adjustment_type),"
          + " CONSTRAINT CK_RevenueAdjustment_type CHECK (adjustment_type IN ('refund','fine')),"
          + " CONSTRAINT CK_RevenueAdjustment_status CHECK (status IN ('posted','voided'))"
          + ") END";

    private RevenueAdjustmentDAO() {}

    /**
     * Executes the ensureTable operation.
     * @param connection the connection parameter
     */
    public static void ensureTable(Connection connection) throws Exception {
        try (Statement statement = connection.createStatement()) {
            statement.execute(CREATE_TABLE_SQL);
        }
    }

    public static void post(Connection connection, int exceptionId, Integer bookingId, Integer paymentId,
            String type, BigDecimal signedAmount, String reference) throws Exception {
        String sql = "UPDATE dbo.Revenue_adjustment SET booking_id=?, payment_id=?, amount=?, status='posted', "
                + "reference=?, updated_at=SYSDATETIME() WHERE exception_id=? AND adjustment_type=?; "
                + "IF @@ROWCOUNT=0 INSERT INTO dbo.Revenue_adjustment "
                + "(exception_id, booking_id, payment_id, adjustment_type, amount, status, reference) "
                + "VALUES (?,?,?,?,?,'posted',?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            setNullableInt(ps, 1, bookingId);
            setNullableInt(ps, 2, paymentId);
            ps.setBigDecimal(3, signedAmount);
            ps.setString(4, reference);
            ps.setInt(5, exceptionId);
            ps.setString(6, type);
            ps.setInt(7, exceptionId);
            setNullableInt(ps, 8, bookingId);
            setNullableInt(ps, 9, paymentId);
            ps.setString(10, type);
            ps.setBigDecimal(11, signedAmount);
            ps.setString(12, reference);
            ps.executeUpdate();
        }
    }

    /**
     * Executes the voidForException operation.
     * @param connection the connection parameter
     * @param exceptionId the exceptionId parameter
     */
    public static void voidForException(Connection connection, int exceptionId) throws Exception {
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE dbo.Revenue_adjustment SET status='voided', updated_at=SYSDATETIME() "
                + "WHERE exception_id=? AND status='posted'")) {
            ps.setInt(1, exceptionId);
            ps.executeUpdate();
        }
    }

    /**
     * Executes the setNullableInt operation.
     * @param ps the ps parameter
     * @param index the index parameter
     * @param value the value parameter
     */
    private static void setNullableInt(PreparedStatement ps, int index, Integer value) throws Exception {
        if (value == null) ps.setNull(index, Types.INTEGER);
        else ps.setInt(index, value);
    }
}
