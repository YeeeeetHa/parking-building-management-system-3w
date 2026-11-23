package dao;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import javax.persistence.EntityTransaction;
import javax.persistence.Query;
import javax.persistence.TypedQuery;

/**
 * Shared base DAO providing EntityManager lifecycle, transaction, CRUD,
 * JPQL/native query, and row-conversion helpers for all JPA controllers.
 *
 * @param <T>  primary JPA entity type (may be {@code Object} for native-SQL DAOs)
 * @param <ID> primary key type
 */
public abstract class BaseJpaDao<T, ID> implements Serializable {

    private static final long serialVersionUID = 1L;

    protected final EntityManagerFactory emf;
    protected final Class<T> entityClass;

    protected BaseJpaDao(EntityManagerFactory emf, Class<T> entityClass) {
        this.emf = emf;
        this.entityClass = entityClass;
    }

    protected BaseJpaDao(EntityManagerFactory emf) {
        this(emf, null);
    }

    public EntityManager getEntityManager() {
        return emf.createEntityManager();
    }

    // ========================
    //  EM & Transaction Helpers
    // ========================

    @FunctionalInterface
    public interface CheckedEmFunction<R> {
        R apply(EntityManager em) throws Exception;
    }

    @FunctionalInterface
    public interface CheckedEmConsumer {
        void accept(EntityManager em) throws Exception;
    }

    protected <R> R withEm(Function<EntityManager, R> action) {
        EntityManager em = getEntityManager();
        try {
            return action.apply(em);
        } finally {
            em.close();
        }
    }

    protected void withEmVoid(Consumer<EntityManager> action) {
        EntityManager em = getEntityManager();
        try {
            action.accept(em);
        } finally {
            em.close();
        }
    }

    protected <R> R inTx(Function<EntityManager, R> action) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            R result = action.apply(em);
            if (em.getTransaction().isActive()) {
                em.getTransaction().commit();
            }
            return result;
        } catch (RuntimeException | Error ex) {
            rollbackIfActive(em);
            throw ex;
        } finally {
            em.close();
        }
    }

    protected void inTxVoid(Consumer<EntityManager> action) {
        inTx(em -> {
            action.accept(em);
            return null;
        });
    }

    protected <R> R inTxChecked(CheckedEmFunction<R> action) throws Exception {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            R result = action.apply(em);
            if (em.getTransaction().isActive()) {
                em.getTransaction().commit();
            }
            return result;
        } catch (Exception | Error ex) {
            rollbackIfActive(em);
            throw ex;
        } finally {
            em.close();
        }
    }

    protected void inTxCheckedVoid(CheckedEmConsumer action) throws Exception {
        inTxChecked(em -> {
            action.accept(em);
            return null;
        });
    }

    protected static void rollbackIfActive(EntityManager em) {
        if (em == null) {
            return;
        }
        try {
            EntityTransaction tx = em.getTransaction();
            if (tx != null && tx.isActive()) {
                tx.rollback();
            }
        } catch (RuntimeException ignored) {
            // Keep original exception
        }
    }

    // ========================
    //  Generic Entity CRUD
    // ========================

    private Class<T> requireEntityClass() {
        if (entityClass == null) {
            throw new IllegalStateException(getClass().getSimpleName() + " has no entityClass configured.");
        }
        return entityClass;
    }

    protected T findById(ID id) {
        if (id == null) {
            return null;
        }
        Class<T> type = requireEntityClass();
        return withEm(em -> em.find(type, id));
    }

    protected List<T> findAllEntities() {
        Class<T> type = requireEntityClass();
        return withEm(em -> em.createQuery("SELECT e FROM " + type.getSimpleName() + " e", type).getResultList());
    }

    protected List<T> findEntitiesPage(int maxResults, int firstResult) {
        Class<T> type = requireEntityClass();
        return withEm(em -> em.createQuery("SELECT e FROM " + type.getSimpleName() + " e", type)
                .setFirstResult(Math.max(0, firstResult))
                .setMaxResults(Math.max(1, maxResults))
                .getResultList());
    }

    protected long countEntities() {
        Class<T> type = requireEntityClass();
        return withEm(em -> em.createQuery("SELECT COUNT(e) FROM " + type.getSimpleName() + " e", Long.class)
                .getSingleResult());
    }

    protected T persistEntity(T entity) {
        return inTx(em -> {
            em.persist(entity);
            return entity;
        });
    }

    protected T mergeEntity(T entity) {
        return inTx(em -> em.merge(entity));
    }

    protected boolean removeById(ID id) {
        if (id == null) {
            return false;
        }
        Class<T> type = requireEntityClass();
        return inTx(em -> {
            T ref = em.find(type, id);
            if (ref == null) {
                return false;
            }
            em.remove(ref);
            return true;
        });
    }

    // ========================
    //  Query Binding & Execution
    // ========================

    protected static <Q extends Query> Q bindParams(Q q, Object... params) {
        if (params != null) {
            for (int i = 0; i < params.length; i++) {
                q.setParameter(i + 1, params[i]);
            }
        }
        return q;
    }

    protected static <Q extends Query> Q bindParams(Q q, List<?> params) {
        if (params != null) {
            for (int i = 0; i < params.size(); i++) {
                q.setParameter(i + 1, params.get(i));
            }
        }
        return q;
    }

    protected static <R> List<R> queryList(EntityManager em, String jpql, Class<R> resultClass, Object... params) {
        TypedQuery<R> q = em.createQuery(jpql, resultClass);
        return bindParams(q, params).getResultList();
    }

    protected <R> List<R> queryList(String jpql, Class<R> resultClass, Object... params) {
        return withEm(em -> queryList(em, jpql, resultClass, params));
    }

    protected static <R> R queryFirst(EntityManager em, String jpql, Class<R> resultClass, Object... params) {
        TypedQuery<R> q = em.createQuery(jpql, resultClass);
        bindParams(q, params);
        q.setMaxResults(1);
        List<R> rows = q.getResultList();
        return rows.isEmpty() ? null : rows.get(0);
    }

    protected <R> R queryFirst(String jpql, Class<R> resultClass, Object... params) {
        return withEm(em -> queryFirst(em, jpql, resultClass, params));
    }

    protected static <R> R querySingle(EntityManager em, String jpql, Class<R> resultClass, Object... params) {
        return bindParams(em.createQuery(jpql, resultClass), params).getSingleResult();
    }

    protected <R> R querySingle(String jpql, Class<R> resultClass, Object... params) {
        return withEm(em -> querySingle(em, jpql, resultClass, params));
    }

    protected static int executeUpdate(EntityManager em, String jpql, Object... params) {
        return bindParams(em.createQuery(jpql), params).executeUpdate();
    }

    protected int executeUpdate(String jpql, Object... params) {
        return inTx(em -> executeUpdate(em, jpql, params));
    }

    // ========================
    //  Native SQL Helpers
    // ========================

    @SuppressWarnings("unchecked")
    protected static List<Object[]> nativeRows(EntityManager em, String sql, Object... params) {
        List<?> raw = bindParams(em.createNativeQuery(sql), params).getResultList();
        return toObjectArrayList(raw);
    }

    @SuppressWarnings("unchecked")
    protected static List<Object[]> nativeRows(EntityManager em, String sql, List<?> params) {
        List<?> raw = bindParams(em.createNativeQuery(sql), params).getResultList();
        return toObjectArrayList(raw);
    }

    protected List<Object[]> nativeRows(String sql, Object... params) {
        return withEm(em -> nativeRows(em, sql, params));
    }

    protected List<Object[]> nativeRows(String sql, List<?> params) {
        return withEm(em -> nativeRows(em, sql, params));
    }

    private static List<Object[]> toObjectArrayList(List<?> raw) {
        List<Object[]> rows = new ArrayList<Object[]>(raw.size());
        for (Object item : raw) {
            if (item instanceof Object[]) {
                rows.add((Object[]) item);
            } else {
                rows.add(new Object[]{item});
            }
        }
        return rows;
    }

    protected static Object[] nativeSingleRow(EntityManager em, String sql, Object... params) {
        List<?> rows = bindParams(em.createNativeQuery(sql), params).setMaxResults(1).getResultList();
        if (rows.isEmpty()) {
            return null;
        }
        Object first = rows.get(0);
        return first instanceof Object[] ? (Object[]) first : new Object[]{first};
    }

    protected static Object[] nativeSingleRow(EntityManager em, String sql, List<?> params) {
        List<?> rows = bindParams(em.createNativeQuery(sql), params).setMaxResults(1).getResultList();
        if (rows.isEmpty()) {
            return null;
        }
        Object first = rows.get(0);
        return first instanceof Object[] ? (Object[]) first : new Object[]{first};
    }

    protected Object[] nativeSingleRow(String sql, Object... params) {
        return withEm(em -> nativeSingleRow(em, sql, params));
    }

    protected static Object nativeScalar(EntityManager em, String sql, Object... params) {
        List<?> rows = bindParams(em.createNativeQuery(sql), params).setMaxResults(1).getResultList();
        if (rows.isEmpty()) {
            return null;
        }
        Object first = rows.get(0);
        return first instanceof Object[] ? ((Object[]) first)[0] : first;
    }

    protected static Object nativeScalar(EntityManager em, String sql, List<?> params) {
        List<?> rows = bindParams(em.createNativeQuery(sql), params).setMaxResults(1).getResultList();
        if (rows.isEmpty()) {
            return null;
        }
        Object first = rows.get(0);
        return first instanceof Object[] ? ((Object[]) first)[0] : first;
    }

    protected Object nativeScalar(String sql, Object... params) {
        return withEm(em -> nativeScalar(em, sql, params));
    }

    protected static int nativeUpdate(EntityManager em, String sql, Object... params) {
        return bindParams(em.createNativeQuery(sql), params).executeUpdate();
    }

    protected static int nativeUpdate(EntityManager em, String sql, List<?> params) {
        return bindParams(em.createNativeQuery(sql), params).executeUpdate();
    }

    protected int nativeUpdate(String sql, Object... params) {
        return inTx(em -> nativeUpdate(em, sql, params));
    }

    // ========================
    //  Row Value Conversions
    // ========================

    protected static int toInt(Object v) {
        if (v == null) {
            return 0;
        }
        if (v instanceof Number) {
            return ((Number) v).intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(v).trim());
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    protected static long toLong(Object v) {
        if (v == null) {
            return 0L;
        }
        if (v instanceof Number) {
            return ((Number) v).longValue();
        }
        try {
            return Long.parseLong(String.valueOf(v).trim());
        } catch (NumberFormatException ex) {
            return 0L;
        }
    }

    protected static Integer toNullableInt(Object v) {
        if (v == null) {
            return null;
        }
        if (v instanceof Number) {
            return Integer.valueOf(((Number) v).intValue());
        }
        try {
            return Integer.valueOf(String.valueOf(v).trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    protected static BigDecimal toBigDecimal(Object v) {
        if (v == null) {
            return BigDecimal.ZERO;
        }
        if (v instanceof BigDecimal) {
            return (BigDecimal) v;
        }
        if (v instanceof Number) {
            return BigDecimal.valueOf(((Number) v).doubleValue());
        }
        try {
            String s = String.valueOf(v).trim();
            return s.isEmpty() ? BigDecimal.ZERO : new BigDecimal(s);
        } catch (NumberFormatException ex) {
            return BigDecimal.ZERO;
        }
    }

    protected static String toStr(Object v) {
        return v == null ? "" : String.valueOf(v);
    }

    protected static String toNullableStr(Object v) {
        return v == null ? null : String.valueOf(v);
    }

    protected static Date toDate(Object v) {
        return v instanceof Date ? (Date) v : null;
    }

    protected static boolean toBool(Object v) {
        if (v instanceof Boolean) {
            return ((Boolean) v).booleanValue();
        }
        if (v instanceof Number) {
            return ((Number) v).intValue() != 0;
        }
        return v != null && Boolean.parseBoolean(String.valueOf(v).trim());
    }

    protected static String escapeLike(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
