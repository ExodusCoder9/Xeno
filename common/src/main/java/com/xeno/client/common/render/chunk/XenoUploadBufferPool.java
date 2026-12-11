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

import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.concurrent.ConcurrentLinkedQueue;

public final class XenoUploadBufferPool {
    private static final int MIN_BUCKET_SHIFT = 12;
    private static final int MAX_BUCKET_SHIFT = 22;
    private static final int BUCKET_COUNT = MAX_BUCKET_SHIFT - MIN_BUCKET_SHIFT + 1;
    private static final int MAX_POOLED_PER_BUCKET = 48;

    @SuppressWarnings("unchecked")
    private static final ConcurrentLinkedQueue<ByteBuffer>[] BUCKETS = new ConcurrentLinkedQueue[BUCKET_COUNT];

    static {
        for (int i = 0; i < BUCKET_COUNT; i++) {
            BUCKETS[i] = new ConcurrentLinkedQueue<>();
        }
    }

    private XenoUploadBufferPool() {
    }

    public static Slice copyFrom(ByteBuffer src) {
        int size = src.remaining();
        if (size <= 0) {
            return null;
        }
        int bucket = bucketForSize(size);
        ByteBuffer dst = null;
        if (bucket >= 0) {
            dst = BUCKETS[bucket].poll();
        }
        if (dst == null) {
            int allocSize = bucket >= 0 ? (1 << (MIN_BUCKET_SHIFT + bucket)) : size;
            dst = MemoryUtil.memAlloc(allocSize);
        }
        MemoryUtil.memCopy(MemoryUtil.memAddress(src), MemoryUtil.memAddress(dst), size);
        dst.position(0);
        dst.limit(size);
        return new Slice(dst, size, bucket);
    }

    private static int bucketForSize(int size) {
        if (size > (1 << MAX_BUCKET_SHIFT)) {
            return -1;
        }
        int minSize = 1 << MIN_BUCKET_SHIFT;
        if (size <= minSize) {
            return 0;
        }
        int highestBit = 32 - Integer.numberOfLeadingZeros(size - 1);
        return Math.max(0, highestBit - MIN_BUCKET_SHIFT);
    }

    public static final class Slice {
        private final ByteBuffer buffer;
        private final int size;
        private final int bucket;
        private boolean released;

        Slice(ByteBuffer buffer, int size, int bucket) {
            this.buffer = buffer;
            this.size = size;
            this.bucket = bucket;
        }

        public ByteBuffer buffer() {
            return this.buffer;
        }

        public int size() {
            return this.size;
        }

        public void release() {
            if (this.released) {
                return;
            }
            this.released = true;
            if (this.bucket >= 0 && BUCKETS[this.bucket].size() < MAX_POOLED_PER_BUCKET) {
                this.buffer.clear();
                BUCKETS[this.bucket].offer(this.buffer);
            } else {
                MemoryUtil.memFree(this.buffer);
            }
        }
    }
}
