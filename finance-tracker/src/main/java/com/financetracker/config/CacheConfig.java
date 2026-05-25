package com.financetracker.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.*;
import java.util.concurrent.TimeUnit;

/**
 * TUTORIAL: Caffeine Cache Configuration
 * ----------------------------------------
 * Caffeine is a high-performance in-process (JVM-local) cache.
 * "In-process" means it lives inside the JVM — no network call, sub-microsecond reads.
 *
 * CAFFEINE vs REDIS — when to choose which:
 *   Caffeine (we use this):
 *   + Zero infrastructure — no extra server needed
 *   + Fastest possible — same JVM, no serialisation, no network
 *   + Perfect for a single-instance app
 *   - Each instance has its own cache — if you run 3 instances, they have 3 separate caches
 *   - Cache is lost on restart
 *
 *   Redis (distributed cache):
 *   + Shared across ALL instances — consistent view
 *   + Survives app restarts
 *   - Requires a Redis server (cost, ops overhead)
 *   - Network latency on every cache hit (~1-2ms vs ~1µs for Caffeine)
 *   Use Redis when running multiple app instances (Kubernetes, horizontal scaling).
 *
 *   For this app: Caffeine is the right choice. Personal finance data is per-user
 *   and cache is evicted on every mutation, so stale data between instances
 *   is not a concern for a single-instance deployment.
 *
 * CACHE CONFIGURATION:
 *   maximumSize(500):
 *     LRU (Least Recently Used) eviction kicks in when 500 entries are held.
 *     The entry that was accessed least recently is removed first.
 *     500 is generous for a personal finance app — most users won't saturate it.
 *
 *   expireAfterWrite(5, MINUTES):
 *     TTL (Time To Live) — each entry expires 5 minutes after being written.
 *     Even without explicit @CacheEvict calls, stale data disappears after 5 min.
 *     This is a safety net for edge cases (e.g. direct DB edits during debugging).
 *
 *   recordStats():
 *     Enables cache hit/miss statistics. Access via:
 *     ((CaffeineCache) cacheManager.getCache("transactions")).getNativeCache().stats()
 *     Useful for monitoring — high miss rate signals the TTL is too short.
 *
 * THREE CACHES:
 *   "monthlySummary" — report totals per userId-month-year
 *   "transactions"   — paginated list per userId + filter params
 *   "budgets"        — budget list and alert status per userId
 */
@Configuration
public class CacheConfig {

    @Bean
    public CacheManager cacheManager() {
        CaffeineCacheManager manager = new CaffeineCacheManager(
            "monthlySummary", "transactions", "budgets"
        );
        manager.setCaffeine(
            Caffeine.newBuilder()
                .maximumSize(500)
                .expireAfterWrite(5, TimeUnit.MINUTES)
                .recordStats()
        );
        return manager;
    }
}
