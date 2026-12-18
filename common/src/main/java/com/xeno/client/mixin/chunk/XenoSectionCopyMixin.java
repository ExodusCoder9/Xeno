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

package com.xeno.client.mixin.chunk;

import com.xeno.client.common.memory.XenoLongArrayPool;
import com.xeno.client.common.render.chunk.XenoSectionCopyExtension;
import com.xeno.client.common.render.chunk.XenoSectionCopyLifecycleExtension;
import net.minecraft.client.renderer.chunk.SectionCopy;
import net.minecraft.core.Holder;
import net.minecraft.util.SimpleBitStorage;
import net.minecraft.util.ZeroBitStorage;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.EmptyLevelChunk;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.PalettedContainerRO;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

@Mixin(SectionCopy.class)
public abstract class XenoSectionCopyMixin implements XenoSectionCopyExtension, XenoSectionCopyLifecycleExtension {
    @Shadow
    @Final
    private @Nullable PalettedContainer<BlockState> section;

    @Unique
    private @Nullable PalettedContainerRO<Holder<Biome>> xeno$biomes;

    @Unique
    private @Nullable Biome xeno$singleBiome;

    @Unique
    private final AtomicInteger xeno$refCount = new AtomicInteger(0);

    @Unique
    private final AtomicBoolean xeno$arraysReturned = new AtomicBoolean(false);

    @Redirect(
        method = "<init>",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/chunk/PalettedContainer;copy()Lnet/minecraft/world/level/chunk/PalettedContainer;"
        )
    )
    private PalettedContainer<BlockState> xeno$pooledStatesCopy(PalettedContainer<BlockState> states) {
        XenoLongArrayPool.beginCopy();
        try {
            return states.copy();
        } finally {
            XenoLongArrayPool.endCopy();
        }
    }

    @Inject(method = "<init>", at = @At("RETURN"))
    private void xeno$captureBiomes(LevelChunk levelChunk, int sectionIndex, CallbackInfo ci) {
        if (levelChunk instanceof EmptyLevelChunk) {
            return;
        }
        LevelChunkSection[] sections = levelChunk.getSections();
        if (sectionIndex < 0 || sectionIndex >= sections.length) {
            return;
        }
        LevelChunkSection section = sections[sectionIndex];
        if (section != null) {
            XenoLongArrayPool.beginCopy();
            PalettedContainer<Holder<Biome>> copied;
            try {
                copied = section.getBiomes().copy();
            } finally {
                XenoLongArrayPool.endCopy();
            }
            this.xeno$biomes = copied;
            if (copied.data.storage() instanceof ZeroBitStorage) {
                Holder<Biome> holder = copied.data.palette().valueFor(0);
                if (holder != null) {
                    this.xeno$singleBiome = holder.value();
                }
            }
        }
    }

    @Override
    public @Nullable PalettedContainerRO<Holder<Biome>> xeno$getBiomes() {
        return this.xeno$biomes;
    }

    @Override
    public @Nullable Biome xeno$getSingleBiome() {
        return this.xeno$singleBiome;
    }

    @Override
    public void xeno$retain() {
        this.xeno$refCount.incrementAndGet();
    }

    @Override
    public void xeno$release() {
        if (this.xeno$refCount.decrementAndGet() <= 0 && this.xeno$arraysReturned.compareAndSet(false, true)) {
            if (this.section != null && this.section.data.storage() instanceof SimpleBitStorage bs) {
                XenoLongArrayPool.release(bs.getRaw());
            }
            if (this.xeno$biomes instanceof PalettedContainer<?> biomes && biomes.data.storage() instanceof SimpleBitStorage bs) {
                XenoLongArrayPool.release(bs.getRaw());
            }
        }
    }
}
