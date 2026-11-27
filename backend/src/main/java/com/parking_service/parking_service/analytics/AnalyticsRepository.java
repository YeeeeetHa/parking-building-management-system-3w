package com.parking_service.parking_service.analytics;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Repository;

/**
 * Read-only PostgreSQL native analytics repository against unified {@code account} and governance tables.
 */
@Repository
public class AnalyticsRepository {

    @PersistenceContext
    private EntityManager em;

    public Object[] fetchSystemTotals() {
        List<?> rows = em.createNativeQuery(
                "SELECT "
                + "(SELECT COUNT(*) FROM account WHERE account_type = 'CUSTOMER'), "
                + "(SELECT COUNT(*) FROM account WHERE account_type IN ('ADMIN', 'PARKING_OWNER'))")
                .getResultList();
        return rows.isEmpty() ? new Object[]{0, 0} : (Object[]) rows.get(0);
    }

    public int countCustomersCreatedBetween(LocalDateTime start, LocalDateTime endExclusive) {
        return toInt(singleScalar(
                "SELECT COUNT(*) FROM account a WHERE a.account_type = 'CUSTOMER' "
                + "AND a.created_at >= ?1 AND a.created_at < ?2",
                Timestamp.valueOf(start), Timestamp.valueOf(endExclusive)));
    }

    public int countBlacklistCreatedBetween(LocalDateTime start, LocalDateTime endExclusive) {
        return toInt(singleScalar(
                "SELECT COUNT(DISTINCT bl.blacklist_id) FROM blacklist_entry bl "
                + "WHERE bl.created_at >= ?1 AND bl.created_at < ?2",
                Timestamp.valueOf(start), Timestamp.valueOf(endExclusive)));
    }

    public int countFeedbackCreatedBetween(LocalDateTime start, LocalDateTime endExclusive) {
        return toInt(singleScalar(
                "SELECT COUNT(DISTINCT sc.case_id) FROM support_case sc "
                + "WHERE UPPER(BTRIM(sc.case_category)) = 'FEEDBACK' "
                + "AND sc.created_at >= ?1 AND sc.created_at < ?2",
                Timestamp.valueOf(start), Timestamp.valueOf(endExclusive)));
    }

    @SuppressWarnings("unchecked")
    public List<Object[]> fetchAuditAndNoticeActivities(LocalDateTime start, LocalDateTime endExclusive) {
        Timestamp startTs = Timestamp.valueOf(start);
        Timestamp endTs = Timestamp.valueOf(endExclusive);
        Query q = em.createNativeQuery(
                "SELECT event_id, source_type, action_name, target_type, target_id, title, detail, actor, created_at FROM ("
                + "SELECT 'AUDIT-' || CAST(al.audit_id AS varchar(20)) AS event_id, "
                + "CASE WHEN al.account_id IS NULL THEN 'SYSTEM' ELSE 'STAFF' END AS source_type, al.action AS action_name, "
                + "COALESCE(al.target_type,'') AS target_type, COALESCE(al.target_id,'') AS target_id, "
                + "REPLACE(al.action, '_', ' ') AS title, COALESCE(al.detail,'') AS detail, "
                + "COALESCE(NULLIF(acc.name,''),'System') AS actor, TO_CHAR(al.created_at, 'YYYY-MM-DD HH24:MI:SS') AS created_at "
                + "FROM audit_log al LEFT JOIN account acc ON acc.account_id = al.account_id "
                + "WHERE al.created_at >= ?1 AND al.created_at < ?2 UNION ALL "
                + "SELECT 'NOTICE-' || CAST(sn.notification_id AS varchar(20)), 'SYSTEM', sn.event_type, "
                + "COALESCE(sn.entity_type,''), COALESCE(CAST(sn.entity_id AS varchar(80)),''), sn.title, COALESCE(sn.body,''), "
                + "'System', TO_CHAR(sn.created_at, 'YYYY-MM-DD HH24:MI:SS') FROM system_notification sn "
                + "WHERE UPPER(sn.target_role) IN ('ALL','CUSTOMER','PARKING_OWNER','ADMIN','USER') "
                + "AND sn.created_at >= ?3 AND sn.created_at < ?4) activity ORDER BY created_at DESC LIMIT 100");
        q.setParameter(1, startTs);
        q.setParameter(2, endTs);
        q.setParameter(3, startTs);
        q.setParameter(4, endTs);
        return q.getResultList();
    }

    @SuppressWarnings("unchecked")
    public List<Object[]> fetchCustomerCreatedActivities(LocalDateTime start, LocalDateTime endExclusive) {
        Query q = em.createNativeQuery(
                "SELECT 'ACCOUNT-' || CAST(a.account_id AS varchar(20)), 'USER', "
                + "'ACCOUNT_CREATED', a.account_type, CAST(a.account_id AS varchar(20)), "
                + "'Account created', CONCAT(a.name, ' (', a.email, ')'), a.name, "
                + "TO_CHAR(a.created_at, 'YYYY-MM-DD HH24:MI:SS') FROM account a "
                + "WHERE a.created_at >= ?1 AND a.created_at < ?2 ORDER BY a.created_at DESC LIMIT 100");
        q.setParameter(1, Timestamp.valueOf(start));
        q.setParameter(2, Timestamp.valueOf(endExclusive));
        return q.getResultList();
    }

    private Object singleScalar(String sql, Object... params) {
        Query q = em.createNativeQuery(sql);
        for (int i = 0; i < params.length; i++) {
            q.setParameter(i + 1, params[i]);
        }
        List<?> res = q.getResultList();
        return res.isEmpty() ? 0 : res.get(0);
    }

    public static int toInt(Object val) {
        return val instanceof Number n ? n.intValue() : 0;
    }
}
