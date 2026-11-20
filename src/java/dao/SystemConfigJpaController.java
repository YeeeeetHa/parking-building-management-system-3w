/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package dao;

import dao.exceptions.NonexistentEntityException;
import dto.SystemConfig;
import java.io.Serializable;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import javax.persistence.EntityNotFoundException;
import constants.SQLCommands;

/**
 *
 * @author Walter Otter
 */
public class SystemConfigJpaController implements Serializable {

    public SystemConfigJpaController(EntityManagerFactory emf) {
        this.emf = emf;
    }
    private EntityManagerFactory emf = null;

    private static volatile Map<String, String> cachedConfigMap = null;
    private static volatile long cacheTimestamp = 0L;
    private static final long CACHE_TTL_MS = 60000L;

    private static synchronized void invalidateCache() {
        cachedConfigMap = null;
        cacheTimestamp = 0L;
    }

    public EntityManager getEntityManager() {
        return emf.createEntityManager();
    }

    public void destroy(String id) throws NonexistentEntityException {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            SystemConfig systemConfig;
            try {
                systemConfig = em.getReference(SystemConfig.class, id);
                systemConfig.getConfigKey();
            } catch (EntityNotFoundException enfe) {
                throw new NonexistentEntityException("The systemConfig with id " + id + " no longer exists.", enfe);
            }
            em.remove(systemConfig);
            em.getTransaction().commit();
            invalidateCache();
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    public SystemConfig findSystemConfig(String id) {
        EntityManager em = getEntityManager();
        try {
            return em.find(SystemConfig.class, id);
        } finally {
            em.close();
        }
    }

    /**
     * Returns all configuration values as a stable key/value map.
     *
     * @return configuration values ordered by key
     */
    public Map<String, String> getAllValues() {
        long now = System.currentTimeMillis();
        Map<String, String> cached = cachedConfigMap;
        if (cached != null && (now - cacheTimestamp) < CACHE_TTL_MS) {
            return new LinkedHashMap<String, String>(cached);
        }
        EntityManager em = getEntityManager();
        try {
            List<SystemConfig> rows = em.createQuery(SQLCommands.SYSTEM_CONFIG_LIST, SystemConfig.class)
                    .getResultList();
            Map<String, String> values = new LinkedHashMap<String, String>();
            for (SystemConfig row : rows) {
                values.put(row.getConfigKey(), row.getConfigValue());
            }
            cachedConfigMap = values;
            cacheTimestamp = now;
            return values;
        } finally {
            em.close();
        }
    }

    /**
     * Finds a configuration value by key.
     *
     * @param key the configuration key
     * @return the stored value, or {@code null}
     */
    public String getValue(String key) {
        long now = System.currentTimeMillis();
        Map<String, String> cached = cachedConfigMap;
        if (cached != null && (now - cacheTimestamp) < CACHE_TTL_MS) {
            return cached.get(key);
        }
        return getAllValues().get(key);
    }

    /**
     * Updates an existing configuration value.
     *
     * @param key the allowed configuration key
     * @param value the validated value
     * @return {@code true} when the row exists and was updated
     */
    public boolean updateValue(String key, String value) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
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
            em.getTransaction().commit();
            invalidateCache();
            // Clear L2 cache for SystemConfig to propagate changes instantly
            em.getEntityManagerFactory().getCache().evict(SystemConfig.class, key);
            return true;
        } catch (RuntimeException exception) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw exception;
        } finally {
            em.close();
        }
    }
    
}
