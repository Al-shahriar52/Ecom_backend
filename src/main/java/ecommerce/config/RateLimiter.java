package ecommerce.config;

import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Small in-memory sliding-window limiter. Enough for a single backend instance
 * (if you ever run several instances, move this to Redis).
 */
@Component
public class RateLimiter {

    private final ConcurrentHashMap<String, Deque<Long>> hits = new ConcurrentHashMap<>();
    private final AtomicInteger calls = new AtomicInteger();

    /** Records a hit and returns true when it is still within the limit. */
    public boolean tryAcquire(String key, int max, long windowMs) {
        long now = System.currentTimeMillis();
        sweepSometimes(now);
        Deque<Long> q = hits.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (q) {
            trim(q, now, windowMs);
            if (q.size() >= max) return false;
            q.addLast(now);
            return true;
        }
    }

    /** Number of hits inside the window (does not record anything). */
    public int count(String key, long windowMs) {
        Deque<Long> q = hits.get(key);
        if (q == null) return 0;
        synchronized (q) {
            trim(q, System.currentTimeMillis(), windowMs);
            return q.size();
        }
    }

    /** Records a hit without checking. */
    public void record(String key) {
        Deque<Long> q = hits.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (q) {
            q.addLast(System.currentTimeMillis());
        }
    }

    public void clear(String key) {
        hits.remove(key);
    }

    private static void trim(Deque<Long> q, long now, long windowMs) {
        while (!q.isEmpty() && now - q.peekFirst() > windowMs) q.pollFirst();
    }

    /** Drops idle keys now and then so the map cannot grow forever. */
    private void sweepSometimes(long now) {
        if (calls.incrementAndGet() % 2000 != 0) return;
        hits.entrySet().removeIf(e -> {
            Deque<Long> q = e.getValue();
            synchronized (q) {
                return q.isEmpty() || now - q.peekLast() > 3_600_000L;
            }
        });
    }
}
