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

public final class XenoOffHeapLongSet {
    private static final long EMPTY = Long.MIN_VALUE;
    private static final long TOMBSTONE = Long.MIN_VALUE + 1L;

    private long addr;
    private final CleanupState cleanupState;
    private int capacity;
    private int mask;
    private int size;
    private int tombstones;
    private boolean hasEmpty;
    private boolean hasTombstone;

    public XenoOffHeapLongSet(int initialCapacity) {
        int cap = Integer.highestOneBit(Math.max(16, initialCapacity) - 1) << 1;
        this.capacity = cap;
        this.mask = cap - 1;
        this.addr = MemoryAccess.allocateMemory((long) cap << 3);
        this.cleanupState = new CleanupState(this.addr);
        MemoryAccess.registerCleanup(this, this.cleanupState);
        fillEmpty(this.addr, cap);
    }

    private static void fillEmpty(long addr, int count) {
        for (int i = 0; i < count; i++) {
            MemoryAccess.putLong(addr + ((long) i << 3), EMPTY);
        }
    }

    private static int mixSlot(long key, int mask) {
        long h = key * 0x9E3779B97F4A7C15L;
        h ^= h >>> 32;
        return (int) h & mask;
    }

    public boolean isEmpty() {
        return this.size == 0 && !this.hasEmpty && !this.hasTombstone;
    }

    public int size() {
        return this.size + (this.hasEmpty ? 1 : 0) + (this.hasTombstone ? 1 : 0);
    }

    public void clear() {
        if (!this.isEmpty() || this.tombstones > 0) {
            fillEmpty(this.addr, this.capacity);
            this.size = 0;
            this.tombstones = 0;
            this.hasEmpty = false;
            this.hasTombstone = false;
        }
    }

    public boolean contains(long key) {
        if (key == EMPTY) {
            return this.hasEmpty;
        }
        if (key == TOMBSTONE) {
            return this.hasTombstone;
        }
        long base = this.addr;
        int m = this.mask;
        int slot = mixSlot(key, m);
        while (true) {
            long k = MemoryAccess.getLong(base + ((long) slot << 3));
            if (k == key) {
                return true;
            }
            if (k == EMPTY) {
                return false;
            }
            slot = (slot + 1) & m;
        }
    }

    public boolean add(long key) {
        if (key == EMPTY) {
            if (this.hasEmpty) {
                return false;
            }
            this.hasEmpty = true;
            return true;
        }
        if (key == TOMBSTONE) {
            if (this.hasTombstone) {
                return false;
            }
            this.hasTombstone = true;
            return true;
        }
        if ((this.size + this.tombstones + 1) * 2 >= this.capacity) {
            rehash(this.tombstones > this.size ? this.capacity : this.capacity << 1);
        }
        long base = this.addr;
        int m = this.mask;
        int slot = mixSlot(key, m);
        int firstTombstone = -1;
        while (true) {
            long k = MemoryAccess.getLong(base + ((long) slot << 3));
            if (k == key) {
                return false;
            }
            if (k == EMPTY) {
                int dst = firstTombstone >= 0 ? firstTombstone : slot;
                if (firstTombstone >= 0) {
                    this.tombstones--;
                }
                MemoryAccess.putLong(base + ((long) dst << 3), key);
                this.size++;
                return true;
            }
            if (k == TOMBSTONE && firstTombstone < 0) {
                firstTombstone = slot;
            }
            slot = (slot + 1) & m;
        }
    }

    public boolean remove(long key) {
        if (key == EMPTY) {
            if (!this.hasEmpty) {
                return false;
            }
            this.hasEmpty = false;
            return true;
        }
        if (key == TOMBSTONE) {
            if (!this.hasTombstone) {
                return false;
            }
            this.hasTombstone = false;
            return true;
        }
        long base = this.addr;
        int m = this.mask;
        int slot = mixSlot(key, m);
        while (true) {
            long k = MemoryAccess.getLong(base + ((long) slot << 3));
            if (k == key) {
                MemoryAccess.putLong(base + ((long) slot << 3), TOMBSTONE);
                this.size--;
                this.tombstones++;
                return true;
            }
            if (k == EMPTY) {
                return false;
            }
            slot = (slot + 1) & m;
        }
    }

    private void rehash(int newCap) {
        long oldAddr = this.addr;
        int oldCap = this.capacity;
        long newAddr = MemoryAccess.allocateMemory((long) newCap << 3);
        fillEmpty(newAddr, newCap);
        int newMask = newCap - 1;
        for (int i = 0; i < oldCap; i++) {
            long k = MemoryAccess.getLong(oldAddr + ((long) i << 3));
            if (k != EMPTY && k != TOMBSTONE) {
                int slot = mixSlot(k, newMask);
                while (MemoryAccess.getLong(newAddr + ((long) slot << 3)) != EMPTY) {
                    slot = (slot + 1) & newMask;
                }
                MemoryAccess.putLong(newAddr + ((long) slot << 3), k);
            }
        }
        MemoryAccess.freeMemory(oldAddr);
        this.addr = newAddr;
        this.cleanupState.addr = newAddr;
        this.capacity = newCap;
        this.mask = newMask;
        this.tombstones = 0;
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
