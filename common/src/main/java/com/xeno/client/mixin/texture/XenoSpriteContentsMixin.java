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

package com.xeno.client.mixin.texture;

import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.xeno.client.common.render.texture.XenoAnimationStateExtension;
import com.xeno.client.common.render.texture.XenoSpriteContentsExtension;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.server.packs.metadata.MetadataSectionType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.Optional;

@Mixin(SpriteContents.class)
public abstract class XenoSpriteContentsMixin implements XenoSpriteContentsExtension {
    @Shadow
    @Final
    private List<MetadataSectionType.WithValue<?>> additionalMetadata;

    @Shadow
    public abstract boolean isAnimated();

    @Unique
    private boolean xeno$active;

    @Override
    public boolean xeno$hasAnimation() {
        return this.isAnimated();
    }

    @Override
    public boolean xeno$isActive() {
        return this.xeno$active;
    }

    @Override
    public void xeno$setActive(boolean active) {
        this.xeno$active = active;
    }

    /**
     * @author Xeno
     * @reason getAdditionalMetadata
     */
    @Overwrite
    public <T> Optional<T> getAdditionalMetadata(MetadataSectionType<T> section) {
        List<MetadataSectionType.WithValue<?>> list = this.additionalMetadata;
        for (int i = 0, len = list.size(); i < len; i++) {
            Optional<T> opt = list.get(i).unwrapToType(section);
            if (opt.isPresent()) {
                return opt;
            }
        }
        return Optional.empty();
    }

    @Inject(method = "createAnimationState", at = @At("RETURN"))
    private void xeno$attachOwner(GpuBufferSlice uboSlice, int spriteUboSize, CallbackInfoReturnable<SpriteContents.AnimationState> cir) {
        SpriteContents.AnimationState state = cir.getReturnValue();
        if (state != null) {
            ((XenoAnimationStateExtension) state).xeno$setOwner((SpriteContents) (Object) this);
        }
    }
}
