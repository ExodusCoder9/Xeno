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

package com.xeno.client.mixin.render;

import com.mojang.renderpearl.backend.util.TransientBlockAllocator;
import com.xeno.client.common.render.XenoTransientBlockAllocatorAccess;
import it.unimi.dsi.fastutil.objects.ReferenceArrayList;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.function.Consumer;

@Mixin(value = TransientBlockAllocator.class, remap = false)
public abstract class XenoTransientBlockAllocatorMixin<T extends TransientBlockAllocator.Allocator.Block>
        implements XenoTransientBlockAllocatorAccess {
    @Shadow
    @Final
    private long blockSize;

    @Shadow
    @Final
    private long maxAlignment;

    @Shadow
    @Final
    private TransientBlockAllocator.Allocator<T> allocator;

    @Shadow
    @Final
    private Consumer<T> onBlockUse;

    @Shadow
    @Final
    private ReferenceArrayList<T> specialBlocks;

    @Shadow
    private T currentBlock;

    @Shadow
    private long currentOffset;

    @Shadow
    public abstract boolean canAllocateInBlock(long size, long alignment);

    @Shadow
    public abstract boolean canAllocateInCurrentBlock(long size, long alignment);

    @Shadow
    protected abstract T allocateBlock();

    @Unique
    private T xeno$lastBlock;

    @Unique
    private long xeno$lastOffset;

    @Unique
    private long xeno$lastSize;

    @Override
    public void xeno$allocateRaw(long size, long alignment, long minSize, long step) {
        if (alignment > this.maxAlignment) {
            throw new IllegalArgumentException("Alignment requirement over maximum supported alignment");
        }
        if (size == this.blockSize) {
            this.xeno$lastBlock = this.allocateBlock();
            this.xeno$lastOffset = 0L;
            this.xeno$lastSize = this.blockSize;
            return;
        }
        if (!this.canAllocateInBlock(size, alignment)) {
            T block = this.allocator.alloc(size);
            this.onBlockUse.accept(block);
            this.specialBlocks.add(block);
            this.xeno$lastBlock = block;
            this.xeno$lastOffset = 0L;
            this.xeno$lastSize = size;
            return;
        }
        if (this.currentBlock == null) {
            this.currentBlock = this.allocateBlock();
            this.currentOffset = 0L;
        }
        if (this.canAllocateInCurrentBlock(size, alignment)) {
            long offset = Mth.roundToward(this.currentOffset, alignment);
            this.currentOffset = offset + size;
            this.xeno$lastBlock = this.currentBlock;
            this.xeno$lastOffset = offset;
            this.xeno$lastSize = size;
            return;
        }
        if (this.canAllocateInCurrentBlock(minSize, alignment)) {
            long offset = Mth.roundToward(this.currentOffset, alignment);
            long actualSize = ((this.blockSize - offset) / step) * step;
            this.currentOffset = offset + actualSize;
            this.xeno$lastBlock = this.currentBlock;
            this.xeno$lastOffset = offset;
            this.xeno$lastSize = actualSize;
            return;
        }
        T newBlock = this.allocateBlock();
        if (this.currentOffset > size) {
            this.currentBlock = newBlock;
            this.currentOffset = size;
        }
        this.xeno$lastBlock = newBlock;
        this.xeno$lastOffset = 0L;
        this.xeno$lastSize = size;
    }

    @Override
    public Object xeno$lastBlock() {
        return this.xeno$lastBlock;
    }

    @Override
    public long xeno$lastOffset() {
        return this.xeno$lastOffset;
    }

    @Override
    public long xeno$lastSize() {
        return this.xeno$lastSize;
    }
}
