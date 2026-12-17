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

package com.xeno.client.common.render.gui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.joml.Matrix3x2fc;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

public final class XenoReusableGlyphVisitor implements Font.GlyphVisitor {
    private final GuiRenderState renderState;
    private @Nullable Matrix3x2fc pose;
    private @Nullable ScreenRectangle scissor;

    public XenoReusableGlyphVisitor(GuiRenderState renderState) {
        this.renderState = renderState;
    }

    public void setContext(Matrix3x2fc pose, @Nullable ScreenRectangle scissor) {
        this.pose = pose;
        this.scissor = scissor;
    }

    public void clearContext() {
        this.pose = null;
        this.scissor = null;
    }

    @Override
    public void acceptRenderable(@NonNull TextRenderable renderable) {
        this.renderState.addGlyphToCurrentLayer(
                XenoGuiFramePool.get().acquireGlyphRenderState(this.pose, renderable, this.scissor)
        );
    }
}
