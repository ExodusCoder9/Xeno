package com.xeno.client.common.memory;

import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;

public final class XenoLongArrayPool {
    private static final int MAX_PER_BUCKET = 256;
    private static final int BUCKET_SLOTS = 64;
    private static final int[] BUCKET_LENGTHS = new int[BUCKET_SLOTS];
    private static final Bucket[] BUCKETS = new Bucket[BUCKET_SLOTS];
    private static final ThreadLocal<int[]> COPY_DEPTH = ThreadLocal.withInitial(() -> new int[1]);

    static {
        for (int i = 0; i < BUCKET_SLOTS; i++) {
            BUCKETS[i] = new Bucket();
        }
    }

    private XenoLongArrayPool() {
    }

    public static void beginCopy() {
        COPY_DEPTH.get()[0]++;
    }

    public static void endCopy() {
        int[] depth = COPY_DEPTH.get();
        if (depth[0] > 0) {
            depth[0]--;
        }
    }

    public static boolean isCopying() {
        return COPY_DEPTH.get()[0] > 0;
    }

    private static int findSlot(int length) {
        int idx = (length * 0x9E3779B9) >>> 26;
        for (int i = 0; i < BUCKET_SLOTS; i++) {
            int slot = (idx + i) & (BUCKET_SLOTS - 1);
            int existing = BUCKET_LENGTHS[slot];
            if (existing == length) {
                return slot;
            }
            if (existing == 0) {
                synchronized (BUCKET_LENGTHS) {
                    if (BUCKET_LENGTHS[slot] == 0) {
                        BUCKET_LENGTHS[slot] = length;
                        return slot;
                    }
                    if (BUCKET_LENGTHS[slot] == length) {
                        return slot;
                    }
                }
            }
        }
        return -1;
    }

    public static long[] acquire(int length) {
        if (length <= 0 || length > 4096) {
            return new long[length];
        }
        int slot = findSlot(length);
        if (slot < 0) {
            return new long[length];
        }
        Bucket bucket = BUCKETS[slot];
        long[] arr = bucket.queue.poll();
        if (arr != null) {
            bucket.count.decrementAndGet();
            return arr;
        }
        return new long[length];
    }

    public static void release(long[] arr) {
        if (arr == null || arr.length <= 0 || arr.length > 4096) {
            return;
        }
        int slot = findSlot(arr.length);
        if (slot < 0) {
            return;
        }
        Bucket bucket = BUCKETS[slot];
        if (bucket.count.get() >= MAX_PER_BUCKET) {
            return;
        }
        if (bucket.count.incrementAndGet() <= MAX_PER_BUCKET) {
            bucket.queue.offer(arr);
        } else {
            bucket.count.decrementAndGet();
        }
    }

    private static final class Bucket {
        final ConcurrentLinkedQueue<long[]> queue = new ConcurrentLinkedQueue<>();
        final AtomicInteger count = new AtomicInteger(0);
    }
}
