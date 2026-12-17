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

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2fc;
import org.joml.Matrix4f;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.Objects;

public final class XenoGlyphRenderState implements GuiElementRenderState {
    private static final ThreadLocal<Matrix4f> SCRATCH_MAT4 = ThreadLocal.withInitial(Matrix4f::new);

    private @Nullable Matrix3x2fc pose;
    private @Nullable TextRenderable renderable;
    private @Nullable ScreenRectangle scissorArea;

    public void set(Matrix3x2fc pose, TextRenderable renderable, @Nullable ScreenRectangle scissorArea) {
        this.pose = pose;
        this.renderable = renderable;
        this.scissorArea = scissorArea;
    }

    public void clearRefs() {
        this.pose = null;
        this.renderable = null;
        this.scissorArea = null;
    }

    @Override
    public void buildVertices(@NonNull VertexConsumer consumer) {
        Matrix4f mat = SCRATCH_MAT4.get().identity().mul(Objects.requireNonNull(this.pose));
        Objects.requireNonNull(this.renderable).render(mat, consumer, 15728880, true);
    }

    @Override
    public @NonNull GuiPipeline pipeline() {
        return Objects.requireNonNull(this.renderable).guiPipeline();
    }

    @Override
    public @NonNull TextureSetup textureSetup() {
        return TextureSetup.singleTextureWithLightmap(
                Objects.requireNonNull(this.renderable).textureView(),
                RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST)
        );
    }

    @Override
    public @Nullable ScreenRectangle scissorArea() {
        return this.scissorArea;
    }

    @Override
    public @Nullable ScreenRectangle bounds() {
        return null;
    }
}
