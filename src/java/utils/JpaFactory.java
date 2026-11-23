package utils;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.persistence.EntityManagerFactory;
import javax.persistence.Persistence;

/**
 * JpaFactory — singleton factory providing access to the shared
 * {@link EntityManagerFactory} and cached JPA controller instances.
 */
public class JpaFactory {

    private static volatile EntityManagerFactory emf;
    private static final Map<Class<?>, Object> CONTROLLERS = new ConcurrentHashMap<Class<?>, Object>();

    private JpaFactory() {
    }

    public static EntityManagerFactory getEntityManagerFactory() {
        if (emf == null) {
            synchronized (JpaFactory.class) {
                if (emf == null) {
                    emf = Persistence.createEntityManagerFactory("Parking_SlotPU");
                }
            }
        }
        return emf;
    }

    public static void closeAll() {
        synchronized (JpaFactory.class) {
            if (emf != null && emf.isOpen()) {
                emf.close();
            }
            emf = null;
            CONTROLLERS.clear();
        }
    }

    @SuppressWarnings("unchecked")
    public static <T> T get(Class<T> type) {
        T existing = (T) CONTROLLERS.get(type);
        if (existing != null) {
            return existing;
        }
        synchronized (JpaFactory.class) {
            existing = (T) CONTROLLERS.get(type);
            if (existing == null) {
                try {
                    existing = type.getConstructor(EntityManagerFactory.class)
                            .newInstance(getEntityManagerFactory());
                } catch (ReflectiveOperationException ex) {
                    throw new IllegalStateException("Cannot instantiate JPA controller: " + type.getName(), ex);
                }
                CONTROLLERS.put(type, existing);
            }
            return existing;
        }
    }
}
