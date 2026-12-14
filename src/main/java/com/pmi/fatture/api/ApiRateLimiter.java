package com.pmi.fatture.api;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Limite semplice per client IP: max N richieste al minuto. */
public final class ApiRateLimiter {
    private final int maxPerMinute;
    private final Map<String, Deque<Long>> hits = new ConcurrentHashMap<>();

    public ApiRateLimiter(int maxPerMinute) {
        this.maxPerMinute = Math.max(1, maxPerMinute);
    }

    public boolean allow(String clientKey) {
        long now = System.currentTimeMillis();
        long windowStart = now - 60_000L;
        Deque<Long> queue = hits.computeIfAbsent(clientKey, ignored -> new ArrayDeque<>());
        synchronized (queue) {
            while (!queue.isEmpty() && queue.peekFirst() < windowStart) queue.removeFirst();
            if (queue.size() >= maxPerMinute) return false;
            queue.addLast(now);
            return true;
        }
    }
}
