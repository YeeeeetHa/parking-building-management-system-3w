package utils;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Shared in-memory expiring session token registry for {@link SessionManager}
 * and {@link CustomerSessionManager}. Each caller holds its own isolated instance.
 */
final class TokenSessionStore<T> {

    private final long ttlMillis;
    private final ConcurrentHashMap<String, Entry<T>> activeTokens = new ConcurrentHashMap<>();

    TokenSessionStore(long ttlMillis) {
        this.ttlMillis = ttlMillis;
    }

    void save(String token, T principal) {
        if (principal != null && token != null) {
            activeTokens.put(token, new Entry<>(principal, System.currentTimeMillis() + ttlMillis));
        }
    }

    void invalidate(String token) {
        if (token != null) {
            activeTokens.remove(token);
        }
    }

    T get(String token) {
        if (token == null) {
            return null;
        }
        Entry<T> entry = activeTokens.get(token);
        if (entry == null) {
            return null;
        }
        if (entry.expiresAt < System.currentTimeMillis()) {
            activeTokens.remove(token);
            return null;
        }
        return entry.principal;
    }

    void touch(String token) {
        if (token == null) {
            return;
        }
        Entry<T> entry = activeTokens.get(token);
        if (entry != null && entry.expiresAt > System.currentTimeMillis()) {
            entry.expiresAt = System.currentTimeMillis() + ttlMillis;
        }
    }

    List<T> activePrincipals() {
        long now = System.currentTimeMillis();
        List<T> result = new ArrayList<>();
        for (Entry<T> entry : activeTokens.values()) {
            if (entry != null && entry.expiresAt > now && entry.principal != null) {
                result.add(entry.principal);
            }
        }
        return result;
    }

    private static final class Entry<T> {
        final T principal;
        long expiresAt;

        Entry(T principal, long expiresAt) {
            this.principal = principal;
            this.expiresAt = expiresAt;
        }
    }
}
