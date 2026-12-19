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

import com.xeno.client.common.render.XenoDriverWorkarounds;
import com.xeno.client.common.render.XenoRenderFramePool;
import net.minecraft.client.Minecraft;
import net.minecraft.client.main.GameConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class XenoMinecraftRenderFrameMixin {
    @Inject(method = "<init>", at = @At("TAIL"))
    private void xeno$initDriverWorkarounds(GameConfig gameConfig, CallbackInfo ci) {
        XenoDriverWorkarounds.getHardwareInfo();
    }

    @Inject(method = "renderFrame", at = @At("RETURN"))
    private void xeno$resetRenderFramePool(boolean advanceGameTime, CallbackInfo ci) {
        XenoRenderFramePool.get().reset();
    }
}
