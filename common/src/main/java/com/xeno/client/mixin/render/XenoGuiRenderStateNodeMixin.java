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

import com.xeno.client.common.render.gui.XenoGuiRenderStateNodeExtension;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.lang.reflect.Field;
import java.util.List;

@Mixin(targets = "net.minecraft.client.renderer.state.gui.GuiRenderState$Node")
public abstract class XenoGuiRenderStateNodeMixin implements XenoGuiRenderStateNodeExtension {
    @Unique
    private static final VarHandle XENO_UP_HANDLE = xeno$resolveUpHandle();

    @Shadow
    public @Nullable List<GuiElementRenderState> elementStates;

    @Shadow
    public @Nullable List<GuiElementRenderState> glyphStates;

    @Shadow
    public @Nullable List<?> itemStates;

    @Shadow
    public @Nullable List<GuiTextRenderState> textStates;

    @Shadow
    public @Nullable List<?> picturesInPictureStates;

    @Unique
    private static VarHandle xeno$resolveUpHandle() {
        try {
            Class<?> nodeClass = Class.forName("net.minecraft.client.renderer.state.gui.GuiRenderState$Node");
            MethodHandles.Lookup lookup = MethodHandles.privateLookupIn(nodeClass, MethodHandles.lookup());
            for (Field field : nodeClass.getDeclaredFields()) {
                if (field.getType() == nodeClass && !"parent".equals(field.getName())) {
                    return lookup.unreflectVarHandle(field);
                }
            }
            return lookup.findVarHandle(nodeClass, "up", nodeClass);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Failed to resolve GuiRenderState$Node.up VarHandle", e);
        }
    }

    @Override
    public void xeno$clearFrameLists() {
        if (this.elementStates != null) {
            this.elementStates.clear();
        }
        if (this.glyphStates != null) {
            this.glyphStates.clear();
        }
        if (this.itemStates != null) {
            this.itemStates.clear();
        }
        if (this.textStates != null) {
            this.textStates.clear();
        }
        if (this.picturesInPictureStates != null) {
            this.picturesInPictureStates.clear();
        }
    }

    @Override
    public @Nullable XenoGuiRenderStateNodeExtension xeno$getUp() {
        return (XenoGuiRenderStateNodeExtension) XENO_UP_HANDLE.get(this);
    }

    @Override
    public @Nullable List<GuiTextRenderState> xeno$getTextStates() {
        return this.textStates;
    }

    @Override
    public @Nullable List<GuiElementRenderState> xeno$getElementStates() {
        return this.elementStates;
    }

    @Override
    public @Nullable List<GuiElementRenderState> xeno$getGlyphStates() {
        return this.glyphStates;
    }
}
