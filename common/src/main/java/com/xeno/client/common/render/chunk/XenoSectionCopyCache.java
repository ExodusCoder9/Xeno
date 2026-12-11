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

public final class XenoSectionCopyCache {
    private static final int MAX_ENTRIES = 16384;
    private static final Long2ObjectOpenHashMap<SectionCopy> CACHE = new Long2ObjectOpenHashMap<>(2048);
    private static @Nullable WeakReference<Level> cachedLevelRef;

    private XenoSectionCopyCache() {
    }

    public static synchronized @Nullable SectionCopy get(Level level, int sx, int sy, int sz) {
        if (cachedLevelRef == null || cachedLevelRef.get() != level) {
            CACHE.clear();
            cachedLevelRef = new WeakReference<>(level);
            return null;
        }
        return CACHE.get(SectionPos.asLong(sx, sy, sz));
    }

    public static synchronized void put(Level level, int sx, int sy, int sz, SectionCopy copy) {
        if (copy == null) {
            return;
        }
        if (cachedLevelRef == null || cachedLevelRef.get() != level) {
            CACHE.clear();
            cachedLevelRef = new WeakReference<>(level);
        }
        if (CACHE.size() >= MAX_ENTRIES) {
            CACHE.clear();
        }
        CACHE.put(SectionPos.asLong(sx, sy, sz), copy);
    }

    public static synchronized void invalidate(int sx, int sy, int sz) {
        CACHE.remove(SectionPos.asLong(sx, sy, sz));
    }

    public static synchronized void invalidateChunks(LongOpenHashSet added, LongOpenHashSet removed, int minSectionY, int maxSectionY) {
        if (CACHE.isEmpty()) {
            return;
        }
        if (removed != null && !removed.isEmpty()) {
            LongIterator it = removed.iterator();
            while (it.hasNext()) {
                long chunkKey = it.nextLong();
                int cx = ChunkPos.getX(chunkKey);
                int cz = ChunkPos.getZ(chunkKey);
                for (int sy = minSectionY; sy <= maxSectionY; sy++) {
                    CACHE.remove(SectionPos.asLong(cx, sy, cz));
                }
            }
        }
        if (added != null && !added.isEmpty()) {
            LongIterator it = added.iterator();
            while (it.hasNext()) {
                long chunkKey = it.nextLong();
                int cx = ChunkPos.getX(chunkKey);
                int cz = ChunkPos.getZ(chunkKey);
                for (int sy = minSectionY; sy <= maxSectionY; sy++) {
                    CACHE.remove(SectionPos.asLong(cx, sy, cz));
                }
            }
        }
    }

    public static synchronized void clear() {
        CACHE.clear();
        cachedLevelRef = null;
    }
}
