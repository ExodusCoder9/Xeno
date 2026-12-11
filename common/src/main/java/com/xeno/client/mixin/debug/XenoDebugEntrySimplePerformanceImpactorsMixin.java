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

package com.xeno.client.mixin.debug;

import com.mojang.blaze3d.systems.RenderSystem;
import com.xeno.client.common.render.chunk.XenoDrawBackend;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.debug.DebugEntrySimplePerformanceImpactors;
import net.minecraft.client.gui.components.debug.DebugScreenDisplayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Locale;

@Mixin(DebugEntrySimplePerformanceImpactors.class)
public abstract class XenoDebugEntrySimplePerformanceImpactorsMixin {
    @Inject(
        method = "display",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;isChunkRenderingUsingMultiDrawIndirect()Z"),
        cancellable = true
    )
    private void xeno$overrideTerrainRenderingLine(
        DebugScreenDisplayer displayer,
        @Nullable Level serverOrClientLevel,
        @Nullable LevelChunk clientChunk,
        @Nullable LevelChunk serverChunk,
        CallbackInfo ci
    ) {
        ci.cancel();
        String backendName = XenoDrawBackend.getActiveBackend().getDebugName();
        if (backendName == null) {
            boolean isMultiDrawIndirect = Minecraft.getInstance().levelRenderer.isChunkRenderingUsingMultiDrawIndirect();
            if (isMultiDrawIndirect) {
                String deviceBackend = RenderSystem.getDevice().getDeviceInfo().backendName();
                backendName = deviceBackend != null && deviceBackend.equalsIgnoreCase("Vulkan")
                    ? "Multi Draw VK (Xeno)"
                    : "Multi Draw GL (Xeno)";
            } else {
                backendName = "naive";
            }
        }
        displayer.addToGroup(net.minecraft.client.gui.components.debug.DebugGroups.PERFORMANCE_IMPACTORS, String.format(Locale.ROOT, "Terrain Rendering: %s", backendName));
    }
}
