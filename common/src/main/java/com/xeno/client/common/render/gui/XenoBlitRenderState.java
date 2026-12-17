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

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.Objects;

public final class XenoBlitRenderState implements GuiElementRenderState {
    private final Matrix3x2f pose = new Matrix3x2f();
    private final ScreenRectangle boundsRect = new ScreenRectangle(0, 0, 0, 0);
    private @Nullable GuiPipeline pipeline;
    private @Nullable TextureSetup textureSetup;
    private @Nullable ScreenRectangle scissorArea;
    private int x0;
    private int y0;
    private int x1;
    private int y1;
    private float u0;
    private float u1;
    private float v0;
    private float v1;
    private int color;
    private boolean hasBounds;

    public void set(
            GuiPipeline pipeline,
            TextureSetup textureSetup,
            Matrix3x2fc pose,
            int x0,
            int y0,
            int x1,
            int y1,
            float u0,
            float u1,
            float v0,
            float v1,
            int color,
            @Nullable ScreenRectangle scissorArea
    ) {
        this.pipeline = pipeline;
        this.textureSetup = textureSetup;
        this.pose.set(pose);
        this.x0 = x0;
        this.y0 = y0;
        this.x1 = x1;
        this.y1 = y1;
        this.u0 = u0;
        this.u1 = u1;
        this.v0 = v0;
        this.v1 = v1;
        this.color = color;
        this.scissorArea = scissorArea;
        this.hasBounds = XenoGuiFramePool.computeTransformedBounds(
                this.boundsRect, x0, y0, x1, y1, this.pose, scissorArea
        );
    }

    public void clearRefs() {
        this.pipeline = null;
        this.textureSetup = null;
        this.scissorArea = null;
        this.hasBounds = false;
    }

    @Override
    public void buildVertices(VertexConsumer consumer) {
        consumer.addVertexWith2DPose(this.pose, (float) this.x0, (float) this.y0)
                .setUv(this.u0, this.v0)
                .setColor(this.color);
        consumer.addVertexWith2DPose(this.pose, (float) this.x0, (float) this.y1)
                .setUv(this.u0, this.v1)
                .setColor(this.color);
        consumer.addVertexWith2DPose(this.pose, (float) this.x1, (float) this.y1)
                .setUv(this.u1, this.v1)
                .setColor(this.color);
        consumer.addVertexWith2DPose(this.pose, (float) this.x1, (float) this.y0)
                .setUv(this.u1, this.v0)
                .setColor(this.color);
    }

    @Override
    public @NonNull GuiPipeline pipeline() {
        return Objects.requireNonNull(this.pipeline);
    }

    @Override
    public @NonNull TextureSetup textureSetup() {
        return Objects.requireNonNull(this.textureSetup);
    }

    @Override
    public @Nullable ScreenRectangle scissorArea() {
        return this.scissorArea;
    }

    @Override
    public @Nullable ScreenRectangle bounds() {
        return this.hasBounds ? this.boundsRect : null;
    }
}
