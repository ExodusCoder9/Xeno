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

import com.xeno.client.common.render.chunk.XenoSectionCopyExtension;
import net.minecraft.client.renderer.chunk.SectionCopy;
import net.minecraft.core.Holder;
import net.minecraft.util.ZeroBitStorage;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.EmptyLevelChunk;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.PalettedContainerRO;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SectionCopy.class)
public abstract class XenoSectionCopyMixin implements XenoSectionCopyExtension {
    @Unique
    private @Nullable PalettedContainerRO<Holder<Biome>> xeno$biomes;

    @Unique
    private @Nullable Biome xeno$singleBiome;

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
            PalettedContainer<Holder<Biome>> copied = section.getBiomes().copy();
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
}
