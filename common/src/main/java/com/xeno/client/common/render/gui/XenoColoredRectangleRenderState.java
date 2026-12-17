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

public final class XenoColoredRectangleRenderState implements GuiElementRenderState {
    private final Matrix3x2f pose = new Matrix3x2f();
    private final ScreenRectangle boundsRect = new ScreenRectangle(0, 0, 0, 0);
    private @Nullable GuiPipeline pipeline;
    private @Nullable TextureSetup textureSetup;
    private @Nullable ScreenRectangle scissorArea;
    private int x0;
    private int y0;
    private int x1;
    private int y1;
    private int col1;
    private int col2;
    private boolean hasBounds;

    public void set(
            GuiPipeline pipeline,
            TextureSetup textureSetup,
            Matrix3x2fc pose,
            int x0,
            int y0,
            int x1,
            int y1,
            int col1,
            int col2,
            @Nullable ScreenRectangle scissorArea
    ) {
        this.pipeline = pipeline;
        this.textureSetup = textureSetup;
        this.pose.set(pose);
        this.x0 = x0;
        this.y0 = y0;
        this.x1 = x1;
        this.y1 = y1;
        this.col1 = col1;
        this.col2 = col2;
        this.scissorArea = scissorArea;
        this.hasBounds = XenoGuiFramePool.computeTransformedBounds(
                this.boundsRect,
                x0,
                y0,
                x1,
                y1,
                this.pose,
                scissorArea
        );
    }

    public void clearRefs() {
        this.pipeline = null;
        this.textureSetup = null;
        this.scissorArea = null;
    }

    @Override
    public void buildVertices(VertexConsumer consumer) {
        consumer.addVertexWith2DPose(this.pose, this.x0, this.y0).setColor(this.col1);
        consumer.addVertexWith2DPose(this.pose, this.x0, this.y1).setColor(this.col2);
        consumer.addVertexWith2DPose(this.pose, this.x1, this.y1).setColor(this.col2);
        consumer.addVertexWith2DPose(this.pose, this.x1, this.y0).setColor(this.col1);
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
