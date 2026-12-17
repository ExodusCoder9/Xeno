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

import com.xeno.client.common.render.gui.XenoGuiFramePool;
import com.xeno.client.common.render.gui.XenoGuiTextRenderStateExtension;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(GuiTextRenderState.class)
public abstract class XenoGuiTextRenderStateMixin implements XenoGuiTextRenderStateExtension {
    @Shadow @Mutable @Final private Font font;
    @Shadow @Mutable @Final private FormattedCharSequence text;
    @Shadow @Mutable @Final public Matrix3x2fc pose;
    @Shadow @Mutable @Final private int x;
    @Shadow @Mutable @Final private int y;
    @Shadow @Mutable @Final private int color;
    @Shadow @Mutable @Final private int backgroundColor;
    @Shadow @Mutable @Final private boolean dropShadow;
    @Shadow @Mutable @Final private boolean includeEmpty;
    @Shadow @Mutable @Final public @Nullable ScreenRectangle scissor;
    @Shadow private Font.@Nullable PreparedText preparedText;
    @Shadow private @Nullable ScreenRectangle bounds;

    @Unique
    private final Matrix3x2f xeno$ownedPose = new Matrix3x2f();

    @Unique
    private final ScreenRectangle xeno$ownedBounds = new ScreenRectangle(0, 0, 0, 0);

    @Unique
    private @Nullable String xeno$rawString;

    @Override
    public void xeno$resetTextState(
            Font font,
            @Nullable FormattedCharSequence text,
            @Nullable String rawString,
            Matrix3x2fc pose,
            int x,
            int y,
            int color,
            int backgroundColor,
            boolean dropShadow,
            boolean includeEmpty,
            @Nullable ScreenRectangle scissor
    ) {
        this.font = font;
        this.text = text;
        this.xeno$rawString = rawString;
        this.xeno$ownedPose.set(pose);
        this.pose = this.xeno$ownedPose;
        this.x = x;
        this.y = y;
        this.color = color;
        this.backgroundColor = backgroundColor;
        this.dropShadow = dropShadow;
        this.includeEmpty = includeEmpty;
        this.scissor = scissor;
        this.preparedText = null;
        this.bounds = null;
    }

    @Override
    public void xeno$clearRefs() {
        this.font = null;
        this.text = null;
        this.xeno$rawString = null;
        this.scissor = null;
        this.preparedText = null;
        this.bounds = null;
    }

    /**
     * @author ExodusCoder9
     * @reason ensurePrepared
     */
    @Overwrite
    public Font.PreparedText ensurePrepared() {
        if (this.preparedText == null) {
            XenoGuiFramePool pool = XenoGuiFramePool.get();
            pool.beginTextScope();
            try {
                if (this.xeno$rawString != null) {
                    this.preparedText = this.font.prepareText(
                            this.xeno$rawString,
                            (float) this.x,
                            (float) this.y,
                            this.color,
                            this.dropShadow,
                            this.backgroundColor
                    );
                } else {
                    this.preparedText = this.font.prepareText(
                            this.text,
                            (float) this.x,
                            (float) this.y,
                            this.color,
                            this.dropShadow,
                            this.includeEmpty,
                            this.backgroundColor
                    );
                }
            } finally {
                pool.endTextScope();
            }
            ScreenRectangle preparedBounds = this.preparedText.bounds();
            if (preparedBounds != null) {
                boolean has = XenoGuiFramePool.computeTransformedBounds(
                        this.xeno$ownedBounds,
                        preparedBounds.left(),
                        preparedBounds.top(),
                        preparedBounds.right(),
                        preparedBounds.bottom(),
                        this.pose,
                        this.scissor
                );
                this.bounds = has ? this.xeno$ownedBounds : null;
            }
        }
        return this.preparedText;
    }
}
