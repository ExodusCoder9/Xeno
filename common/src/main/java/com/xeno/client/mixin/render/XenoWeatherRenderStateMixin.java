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

import com.xeno.client.common.memory.MemoryAccess;
import com.xeno.client.common.render.XenoWeatherRenderStateExtension;
import net.minecraft.client.renderer.state.level.WeatherRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WeatherRenderState.class)
public abstract class XenoWeatherRenderStateMixin implements XenoWeatherRenderStateExtension {
    @Unique
    private long xeno$rainAddr;

    @Unique
    private int xeno$rainCap;

    @Unique
    private int xeno$rainCount;

    @Unique
    private long xeno$snowAddr;

    @Unique
    private int xeno$snowCap;

    @Unique
    private int xeno$snowCount;

    @Inject(method = "reset", at = @At("TAIL"))
    private void xeno$resetOffHeapCounts(CallbackInfo ci) {
        this.xeno$rainCount = 0;
        this.xeno$snowCount = 0;
    }

    @Override
    public void xeno$addRainColumn(int x, int z, int bottomY, int topY, float uOffset, float vOffset, int lightCoords) {
        int idx = this.xeno$rainCount;
        if (idx >= this.xeno$rainCap) {
            int newCap = Math.max(256, this.xeno$rainCap << 1);
            long newBytes = (long) newCap * COLUMN_STRIDE_BYTES;
            this.xeno$rainAddr = this.xeno$rainAddr == 0L
                    ? MemoryAccess.allocateMemory(newBytes)
                    : MemoryAccess.reallocateMemory(this.xeno$rainAddr, newBytes);
            this.xeno$rainCap = newCap;
        }
        long ptr = this.xeno$rainAddr + (long) idx * COLUMN_STRIDE_BYTES;
        MemoryAccess.putInt(ptr, x);
        MemoryAccess.putInt(ptr + 4L, z);
        MemoryAccess.putInt(ptr + 8L, bottomY);
        MemoryAccess.putInt(ptr + 12L, topY);
        MemoryAccess.putFloat(ptr + 16L, uOffset);
        MemoryAccess.putFloat(ptr + 20L, vOffset);
        MemoryAccess.putInt(ptr + 24L, lightCoords);
        this.xeno$rainCount = idx + 1;
    }

    @Override
    public void xeno$addSnowColumn(int x, int z, int bottomY, int topY, float uOffset, float vOffset, int lightCoords) {
        int idx = this.xeno$snowCount;
        if (idx >= this.xeno$snowCap) {
            int newCap = Math.max(256, this.xeno$snowCap << 1);
            long newBytes = (long) newCap * COLUMN_STRIDE_BYTES;
            this.xeno$snowAddr = this.xeno$snowAddr == 0L
                    ? MemoryAccess.allocateMemory(newBytes)
                    : MemoryAccess.reallocateMemory(this.xeno$snowAddr, newBytes);
            this.xeno$snowCap = newCap;
        }
        long ptr = this.xeno$snowAddr + (long) idx * COLUMN_STRIDE_BYTES;
        MemoryAccess.putInt(ptr, x);
        MemoryAccess.putInt(ptr + 4L, z);
        MemoryAccess.putInt(ptr + 8L, bottomY);
        MemoryAccess.putInt(ptr + 12L, topY);
        MemoryAccess.putFloat(ptr + 16L, uOffset);
        MemoryAccess.putFloat(ptr + 20L, vOffset);
        MemoryAccess.putInt(ptr + 24L, lightCoords);
        this.xeno$snowCount = idx + 1;
    }

    @Override
    public long xeno$rainAddr() {
        return this.xeno$rainAddr;
    }

    @Override
    public int xeno$rainCount() {
        return this.xeno$rainCount;
    }

    @Override
    public long xeno$snowAddr() {
        return this.xeno$snowAddr;
    }

    @Override
    public int xeno$snowCount() {
        return this.xeno$snowCount;
    }
}
