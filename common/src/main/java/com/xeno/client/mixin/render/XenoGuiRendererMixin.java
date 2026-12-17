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

import com.xeno.client.common.render.gui.XenoReusableGlyphVisitor;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Consumer;

@Mixin(GuiRenderer.class)
public abstract class XenoGuiRendererMixin {
    @Shadow
    @Final
    private GuiRenderState renderState;

    @Unique
    private XenoReusableGlyphVisitor xeno$glyphVisitor;

    @Unique
    private Consumer<GuiTextRenderState> xeno$textPreparer;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void xeno$initReusableVisitors(CallbackInfo ci) {
        this.xeno$glyphVisitor = new XenoReusableGlyphVisitor(this.renderState);
        this.xeno$textPreparer = this::xeno$prepareSingleText;
    }

    @Unique
    private void xeno$prepareSingleText(GuiTextRenderState state) {
        this.xeno$glyphVisitor.setContext(state.pose, state.scissor);
        state.ensurePrepared().visit(this.xeno$glyphVisitor);
        this.xeno$glyphVisitor.clearContext();
    }

    /**
     * @author ExodusCoder9
     * @reason prepareText
     */
    @Overwrite
    private void prepareText() {
        this.renderState.forEachText(this.xeno$textPreparer);
    }
}
