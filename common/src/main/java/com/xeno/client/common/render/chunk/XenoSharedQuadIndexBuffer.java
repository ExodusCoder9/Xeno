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

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.blaze3d.systems.RenderSystem;
import com.xeno.client.common.memory.MemoryAccess;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import org.jspecify.annotations.Nullable;

public final class XenoSharedQuadIndexBuffer {
	private static final int INDICES_PER_QUAD = 6;
	private static final int VERTICES_PER_QUAD = 4;
	private static final int INITIAL_INDEX_COUNT = 65536;

	private @Nullable GpuBuffer buffer;
	private IndexType type = IndexType.SHORT;
	private int indexCount;

	public void ensureCapacity(int requiredIndexCount) {
		if (requiredIndexCount <= this.indexCount && this.buffer != null) {
			return;
		}

		int newIndexCount = Math.max(requiredIndexCount, Math.max(this.indexCount * 2, INITIAL_INDEX_COUNT));
		newIndexCount = (newIndexCount + INDICES_PER_QUAD - 1) / INDICES_PER_QUAD * INDICES_PER_QUAD;
		int quadCount = newIndexCount / INDICES_PER_QUAD;
		int vertexCount = quadCount * VERTICES_PER_QUAD;
		IndexType newType = IndexType.least(vertexCount);
		int byteSize = roundUp4((long) newIndexCount * newType.bytes);

		ByteBuffer data = ByteBuffer.allocateDirect(byteSize).order(ByteOrder.nativeOrder());
		long address = MemoryAccess.getAddress(data);
		if (newType == IndexType.SHORT) {
			this.fillQuadsShort(address, quadCount);
		} else {
			this.fillQuadsInt(address, quadCount);
		}

		GpuDevice device = RenderSystem.getDevice();
		if (this.buffer != null) {
			this.buffer.close();
		}

		this.buffer = device.createBuffer(() -> "Xeno shared quad index buffer", 64, data);
		this.type = newType;
		this.indexCount = newIndexCount;
	}

	private void fillQuadsShort(long address, int quadCount) {
		for (int i = 0; i < quadCount; i++) {
			int base = i * VERTICES_PER_QUAD;
			long offset = address + (long) i * 12L;
			MemoryAccess.putLong(offset, MemoryAccess.packShorts((short) base, (short) (base + 1), (short) (base + 2), (short) (base + 2)));
			MemoryAccess.putInt(offset + 8L, MemoryAccess.packShorts((short) (base + 3), (short) base));
		}
	}

	private void fillQuadsInt(long address, int quadCount) {
		for (int i = 0; i < quadCount; i++) {
			int base = i * VERTICES_PER_QUAD;
			long offset = address + (long) i * 24L;
			MemoryAccess.putLong(offset, MemoryAccess.packInts(base, base + 1));
			MemoryAccess.putLong(offset + 8L, MemoryAccess.packInts(base + 2, base + 2));
			MemoryAccess.putLong(offset + 16L, MemoryAccess.packInts(base + 3, base));
		}
	}

	private static int roundUp4(long bytes) {
		return (int) ((bytes + 3L) & ~3L);
	}

	public boolean hasCapacity(int indexCount) {
		return this.buffer != null && indexCount <= this.indexCount;
	}

	public @Nullable GpuBuffer buffer() {
		return this.buffer;
	}

	public IndexType type() {
		return this.type;
	}

	public int indexCount() {
		return this.indexCount;
	}

	public long byteSize() {
		return this.buffer != null ? (long) this.indexCount * this.type.bytes : 0L;
	}
}
