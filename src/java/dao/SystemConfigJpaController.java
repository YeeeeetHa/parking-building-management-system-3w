package dao;

import constants.SQLCommands;
import dao.exceptions.NonexistentEntityException;
import dto.SystemConfig;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.persistence.EntityManagerFactory;

/**
 * JPA controller for {@link SystemConfig} with in-memory TTL caching.
 */
public class SystemConfigJpaController extends BaseJpaDao<SystemConfig, String> {

    private static volatile Map<String, String> cachedConfigMap = null;
    private static volatile long cacheTimestamp = 0L;
    private static final long CACHE_TTL_MS = 60000L;

    public SystemConfigJpaController(EntityManagerFactory emf) {
        super(emf, SystemConfig.class);
    }

    private static synchronized void invalidateCache() {
        cachedConfigMap = null;
        cacheTimestamp = 0L;
    }

    public void destroy(String id) throws NonexistentEntityException {
        if (!removeById(id)) {
            throw new NonexistentEntityException("The systemConfig with id " + id + " no longer exists.");
        }
        invalidateCache();
    }

    public SystemConfig findSystemConfig(String id) {
        return findById(id);
    }

    public Map<String, String> getAllValues() {
        long now = System.currentTimeMillis();
        Map<String, String> cached = cachedConfigMap;
        if (cached != null && (now - cacheTimestamp) < CACHE_TTL_MS) {
            return new LinkedHashMap<String, String>(cached);
        }
        List<SystemConfig> rows = queryList(SQLCommands.SYSTEM_CONFIG_LIST, SystemConfig.class);
        Map<String, String> values = new LinkedHashMap<String, String>();
        for (SystemConfig row : rows) {
            values.put(row.getConfigKey(), row.getConfigValue());
        }
        cachedConfigMap = values;
        cacheTimestamp = now;
        return values;
    }

    public String getValue(String key) {
        long now = System.currentTimeMillis();
        Map<String, String> cached = cachedConfigMap;
        if (cached != null && (now - cacheTimestamp) < CACHE_TTL_MS) {
            return cached.get(key);
        }
        return getAllValues().get(key);
    }

    public boolean updateValue(String key, String value) {
        inTxVoid(em -> {
            SystemConfig config = em.find(SystemConfig.class, key);
            if (config == null) {
                config = new SystemConfig(key);
                config.setConfigValue(value);
                config.setUpdatedAt(new Date());
                em.persist(config);
            } else {
                config.setConfigValue(value);
                config.setUpdatedAt(new Date());
            }
        });
        invalidateCache();
        emf.getCache().evict(SystemConfig.class, key);
        return true;
    }
}
