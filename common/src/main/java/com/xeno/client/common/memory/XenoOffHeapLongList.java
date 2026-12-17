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

package com.xeno.client.common.memory;

import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

public final class XenoOffHeapLongList {
    private long addr;
    private final CleanupState cleanupState;
    private int capacity;
    private int size;

    public XenoOffHeapLongList(int initialCapacity) {
        int cap = Math.max(16, initialCapacity);
        this.capacity = cap;
        this.addr = MemoryAccess.allocateMemory((long) cap << 3);
        this.cleanupState = new CleanupState(this.addr);
        MemoryAccess.registerCleanup(this, this.cleanupState);
    }

    public int size() {
        return this.size;
    }

    public boolean isEmpty() {
        return this.size == 0;
    }

    public void clear() {
        this.size = 0;
    }

    public void add(long value) {
        if (this.size >= this.capacity) {
            int newCap = this.capacity << 1;
            this.addr = MemoryAccess.reallocateMemory(this.addr, (long) newCap << 3);
            this.cleanupState.addr = this.addr;
            this.capacity = newCap;
        }
        MemoryAccess.putLong(this.addr + ((long) this.size++ << 3), value);
    }

    public void addAll(LongOpenHashSet set) {
        if (set.isEmpty()) {
            return;
        }
        int needed = this.size + set.size();
        if (needed > this.capacity) {
            int newCap = Math.max(needed, this.capacity << 1);
            this.addr = MemoryAccess.reallocateMemory(this.addr, (long) newCap << 3);
            this.cleanupState.addr = this.addr;
            this.capacity = newCap;
        }
        LongIterator it = set.iterator();
        while (it.hasNext()) {
            MemoryAccess.putLong(this.addr + ((long) this.size++ << 3), it.nextLong());
        }
    }

    public long getLong(int index) {
        return MemoryAccess.getLong(this.addr + ((long) index << 3));
    }

    private static final class CleanupState implements Runnable {
        volatile long addr;

        CleanupState(long addr) {
            this.addr = addr;
        }

        @Override
        public void run() {
            MemoryAccess.freeMemory(this.addr);
            this.addr = 0L;
        }
    }
}
