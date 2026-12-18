/*
 * Copyright (C) 2026 ExodusCoder9
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License version 3 as
 * published by the Free Software Foundation.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 *
 * Additional Permission under GNU GPL version 3 section 7:
 * This program is subject to The Linking Exception; see the LICENSE
 * file in the root of this repository for the full exception terms.
 */

package com.xeno.client.common.render.chunk;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.client.renderer.chunk.SectionCopy;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.lang.ref.WeakReference;
import java.util.concurrent.locks.StampedLock;

public final class XenoSectionCopyCache {
    private static final int STRIPE_COUNT = 32;
    private static final int STRIPE_MASK = STRIPE_COUNT - 1;
    private static final int MAX_ENTRIES_PER_STRIPE = 16384 / STRIPE_COUNT;

    private static final StampedLock[] LOCKS = new StampedLock[STRIPE_COUNT];
    @SuppressWarnings("unchecked")
    private static final Long2ObjectOpenHashMap<SectionCopy>[] SHARDS = new Long2ObjectOpenHashMap[STRIPE_COUNT];
    private static volatile @Nullable WeakReference<Level> cachedLevelRef;

    static {
        for (int i = 0; i < STRIPE_COUNT; i++) {
            LOCKS[i] = new StampedLock();
            SHARDS[i] = new Long2ObjectOpenHashMap<>(128);
        }
    }

    private XenoSectionCopyCache() {
    }

    private static int stripeFor(long key) {
        long h = key * 0x9E3779B97F4A7C15L;
        return Long.hashCode(h) & STRIPE_MASK;
    }

    private static boolean ensureLevel(Level level) {
        WeakReference<Level> ref = cachedLevelRef;
        if (ref != null && ref.get() == level) {
            return true;
        }
        long[] stamps = new long[STRIPE_COUNT];
        for (int i = 0; i < STRIPE_COUNT; i++) {
            stamps[i] = LOCKS[i].writeLock();
        }
        try {
            WeakReference<Level> recheck = cachedLevelRef;
            if (recheck != null && recheck.get() == level) {
                return true;
            }
            for (int i = 0; i < STRIPE_COUNT; i++) {
                releaseAll(SHARDS[i]);
                SHARDS[i].clear();
            }
            cachedLevelRef = new WeakReference<>(level);
            return false;
        } finally {
            for (int i = STRIPE_COUNT - 1; i >= 0; i--) {
                LOCKS[i].unlockWrite(stamps[i]);
            }
        }
    }

    public static @Nullable SectionCopy get(Level level, int sx, int sy, int sz) {
        if (!ensureLevel(level)) {
            return null;
        }
        long key = SectionPos.asLong(sx, sy, sz);
        int stripe = stripeFor(key);
        StampedLock lock = LOCKS[stripe];
        Long2ObjectOpenHashMap<SectionCopy> map = SHARDS[stripe];
        long stamp = lock.readLock();
        try {
            SectionCopy copy = map.get(key);
            if (copy != null) {
                ((XenoSectionCopyLifecycleExtension) copy).xeno$retain();
            }
            return copy;
        } finally {
            lock.unlockRead(stamp);
        }
    }

    public static void put(Level level, int sx, int sy, int sz, SectionCopy copy) {
        if (copy == null) {
            return;
        }
        ensureLevel(level);
        long key = SectionPos.asLong(sx, sy, sz);
        int stripe = stripeFor(key);
        StampedLock lock = LOCKS[stripe];
        Long2ObjectOpenHashMap<SectionCopy> map = SHARDS[stripe];
        long stamp = lock.writeLock();
        try {
            if (map.size() >= MAX_ENTRIES_PER_STRIPE) {
                releaseAll(map);
                map.clear();
            }
            ((XenoSectionCopyLifecycleExtension) copy).xeno$retain();
            SectionCopy previous = map.put(key, copy);
            if (previous != null && previous != copy) {
                ((XenoSectionCopyLifecycleExtension) previous).xeno$release();
            }
        } finally {
            lock.unlockWrite(stamp);
        }
    }

    public static void invalidate(int sx, int sy, int sz) {
        long key = SectionPos.asLong(sx, sy, sz);
        int stripe = stripeFor(key);
        StampedLock lock = LOCKS[stripe];
        Long2ObjectOpenHashMap<SectionCopy> map = SHARDS[stripe];
        long stamp = lock.writeLock();
        try {
            SectionCopy removed = map.remove(key);
            if (removed != null) {
                ((XenoSectionCopyLifecycleExtension) removed).xeno$release();
            }
        } finally {
            lock.unlockWrite(stamp);
        }
    }

    public static void invalidateChunks(LongOpenHashSet added, LongOpenHashSet removed, int minSectionY, int maxSectionY) {
        invalidateSet(removed, minSectionY, maxSectionY);
        invalidateSet(added, minSectionY, maxSectionY);
    }

    private static void invalidateSet(@Nullable LongOpenHashSet set, int minSectionY, int maxSectionY) {
        if (set == null || set.isEmpty()) {
            return;
        }
        LongIterator it = set.iterator();
        while (it.hasNext()) {
            long chunkKey = it.nextLong();
            int cx = ChunkPos.getX(chunkKey);
            int cz = ChunkPos.getZ(chunkKey);
            for (int sy = minSectionY; sy <= maxSectionY; sy++) {
                invalidate(cx, sy, cz);
            }
        }
    }

    public static void clear() {
        long[] stamps = new long[STRIPE_COUNT];
        for (int i = 0; i < STRIPE_COUNT; i++) {
            stamps[i] = LOCKS[i].writeLock();
        }
        try {
            for (int i = 0; i < STRIPE_COUNT; i++) {
                releaseAll(SHARDS[i]);
                SHARDS[i].clear();
            }
            cachedLevelRef = null;
        } finally {
            for (int i = STRIPE_COUNT - 1; i >= 0; i--) {
                LOCKS[i].unlockWrite(stamps[i]);
            }
        }
    }

    private static void releaseAll(Long2ObjectOpenHashMap<SectionCopy> map) {
        if (map.isEmpty()) {
            return;
        }
        for (SectionCopy copy : map.values()) {
            ((XenoSectionCopyLifecycleExtension) copy).xeno$release();
        }
    }
}
