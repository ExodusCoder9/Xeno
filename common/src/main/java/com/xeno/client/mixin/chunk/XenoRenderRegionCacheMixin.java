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

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.xeno.client.common.render.chunk.XenoSectionCopyCache;
import com.xeno.client.common.render.chunk.XenoSectionCopyExtension;
import net.minecraft.client.renderer.chunk.RenderRegionCache;
import net.minecraft.client.renderer.chunk.SectionCopy;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(RenderRegionCache.class)
public abstract class XenoRenderRegionCacheMixin {
    @WrapOperation(
        method = "createRegion",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/chunk/RenderRegionCache;getSectionDataCopy(Lnet/minecraft/world/level/Level;III)Lnet/minecraft/client/renderer/chunk/SectionCopy;"
        )
    )
    private SectionCopy xeno$reuseSectionCopy(
            RenderRegionCache instance,
            Level level,
            int sectionX,
            int sectionY,
            int sectionZ,
            Operation<SectionCopy> original
    ) {
        SectionCopy cached = XenoSectionCopyCache.get(level, sectionX, sectionY, sectionZ);
        if (cached != null) {
            return cached;
        }
        SectionCopy created = original.call(instance, level, sectionX, sectionY, sectionZ);
        if (created != null && ((XenoSectionCopyExtension) created).xeno$getBiomes() != null) {
            XenoSectionCopyCache.put(level, sectionX, sectionY, sectionZ, created);
        }
        return created;
    }
}
