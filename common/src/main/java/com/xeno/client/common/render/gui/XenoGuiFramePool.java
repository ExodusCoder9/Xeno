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
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.gui.font.glyphs.BakedSheetGlyph;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.item.TrackingItemStackRenderState;
import net.minecraft.client.renderer.state.gui.GuiItemRenderState;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import net.minecraft.network.chat.Style;
import net.minecraft.util.Mth;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fStack;
import org.joml.Matrix3x2fc;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;

public final class XenoGuiFramePool {
    private static final ThreadLocal<XenoGuiFramePool> THREAD_POOL =
            ThreadLocal.withInitial(XenoGuiFramePool::new);

    private final ArrayList<XenoColoredRectangleRenderState> coloredRectPool = new ArrayList<>(128);
    private int coloredRectCursor;

    private final ArrayList<XenoBlitRenderState> blitPool = new ArrayList<>(128);
    private int blitCursor;

    private final ArrayList<XenoGlyphRenderState> glyphRenderStatePool = new ArrayList<>(512);
    private int glyphRenderStateCursor;

    private final ArrayList<GuiTextRenderState> textRenderStatePool = new ArrayList<>(64);
    private int textRenderStateCursor;

    private final ArrayList<Font.PreparedText> preparedTextPool = new ArrayList<>(64);
    private int preparedTextCursor;

    private final ArrayList<TextRenderable.Styled> glyphInstancePool = new ArrayList<>(512);
    private int glyphInstanceCursor;

    private final ArrayList<ScreenRectangle> rectPool = new ArrayList<>(64);
    private int rectCursor;

    private final ArrayList<Matrix3x2fStack> poseStackPool = new ArrayList<>(8);
    private int poseStackCursor;

    private final ArrayList<TrackingItemStackRenderState> trackingItemPool = new ArrayList<>(64);
    private int trackingItemCursor;

    private final ArrayList<Matrix3x2f> itemMatrixPool = new ArrayList<>(64);
    private int itemMatrixCursor;

    private final ArrayList<GuiItemRenderState> guiItemPool = new ArrayList<>(64);
    private int guiItemCursor;

    private int textScopeDepth;

    private XenoGuiFramePool() {
    }

    public static XenoGuiFramePool get() {
        return THREAD_POOL.get();
    }

    public static boolean computeTransformedBounds(
            ScreenRectangle target,
            int left,
            int top,
            int right,
            int bottom,
            Matrix3x2fc pose,
            @Nullable ScreenRectangle scissor
    ) {
        float m00 = pose.m00();
        float m01 = pose.m01();
        float m10 = pose.m10();
        float m11 = pose.m11();
        float m20 = pose.m20();
        float m21 = pose.m21();

        float ax = m00 * (float) left + m10 * (float) top + m20;
        float ay = m01 * (float) left + m11 * (float) top + m21;
        float bx = m00 * (float) right + m10 * (float) top + m20;
        float by = m01 * (float) right + m11 * (float) top + m21;
        float cx = m00 * (float) left + m10 * (float) bottom + m20;
        float cy = m01 * (float) left + m11 * (float) bottom + m21;
        float dx = m00 * (float) right + m10 * (float) bottom + m20;
        float dy = m01 * (float) right + m11 * (float) bottom + m21;

        float minX = Math.min(Math.min(ax, cx), Math.min(bx, dx));
        float maxX = Math.max(Math.max(ax, cx), Math.max(bx, dx));
        float minY = Math.min(Math.min(ay, cy), Math.min(by, dy));
        float maxY = Math.max(Math.max(ay, cy), Math.max(by, dy));

        int l = Mth.floor(minX);
        int t = Mth.floor(minY);
        int w = Mth.ceil(maxX - minX);
        int h = Mth.ceil(maxY - minY);
        int r = l + w;
        int b = t + h;

        if (scissor != null) {
            l = Math.max(l, scissor.left());
            t = Math.max(t, scissor.top());
            r = Math.min(r, scissor.right());
            b = Math.min(b, scissor.bottom());
            if (l >= r || t >= b) {
                return false;
            }
        }
        ((XenoScreenRectangleExtension) (Object) target).xeno$setBounds(l, t, r - l, b - t);
        return true;
    }

    public XenoColoredRectangleRenderState acquireColoredRect(
            GuiPipeline pipeline,
            TextureSetup textureSetup,
            Matrix3x2fc pose,
            int x0,
            int y0,
            int x1,
            int y1,
            int col1,
            int col2,
            @Nullable ScreenRectangle scissor
    ) {
        XenoColoredRectangleRenderState state;
        int idx = this.coloredRectCursor++;
        if (idx < this.coloredRectPool.size()) {
            state = this.coloredRectPool.get(idx);
        } else {
            state = new XenoColoredRectangleRenderState();
            this.coloredRectPool.add(state);
        }
        state.set(pipeline, textureSetup, pose, x0, y0, x1, y1, col1, col2, scissor);
        return state;
    }

    public XenoBlitRenderState acquireBlitRenderState(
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
            @Nullable ScreenRectangle scissor
    ) {
        XenoBlitRenderState state;
        int idx = this.blitCursor++;
        if (idx < this.blitPool.size()) {
            state = this.blitPool.get(idx);
        } else {
            state = new XenoBlitRenderState();
            this.blitPool.add(state);
        }
        state.set(pipeline, textureSetup, pose, x0, y0, x1, y1, u0, u1, v0, v1, color, scissor);
        return state;
    }

    public XenoGlyphRenderState acquireGlyphRenderState(
            Matrix3x2fc pose,
            TextRenderable renderable,
            @Nullable ScreenRectangle scissor
    ) {
        XenoGlyphRenderState state;
        int idx = this.glyphRenderStateCursor++;
        if (idx < this.glyphRenderStatePool.size()) {
            state = this.glyphRenderStatePool.get(idx);
        } else {
            state = new XenoGlyphRenderState();
            this.glyphRenderStatePool.add(state);
        }
        state.set(pose, renderable, scissor);
        return state;
    }

    public @Nullable GuiTextRenderState pollPooledTextRenderState() {
        if (this.textRenderStateCursor < this.textRenderStatePool.size()) {
            return this.textRenderStatePool.get(this.textRenderStateCursor++);
        }
        return null;
    }

    public void registerNewTextRenderState(GuiTextRenderState state) {
        this.textRenderStatePool.add(state);
        this.textRenderStateCursor++;
    }

    public void beginTextScope() {
        this.textScopeDepth++;
    }

    public void endTextScope() {
        if (this.textScopeDepth > 0) {
            this.textScopeDepth--;
        }
    }

    public boolean isTextScopeActive() {
        return this.textScopeDepth > 0;
    }

    public Font.@Nullable PreparedText pollPooledPreparedText(
            Font font,
            float x,
            float y,
            int color,
            int backgroundColor,
            boolean drawShadow,
            boolean includeEmpty
    ) {
        if (this.preparedTextCursor < this.preparedTextPool.size()) {
            Font.PreparedText text = this.preparedTextPool.get(this.preparedTextCursor++);
            ((XenoPreparedTextBuilderExtension) text).xeno$resetBuilder(
                    font,
                    x,
                    y,
                    color,
                    backgroundColor,
                    drawShadow,
                    includeEmpty
            );
            return text;
        }
        return null;
    }

    public void registerNewPreparedText(Font.PreparedText text) {
        this.preparedTextPool.add(text);
        this.preparedTextCursor++;
    }

    public TextRenderable.@Nullable Styled pollPooledGlyphInstance(
            float x,
            float y,
            int color,
            int shadowColor,
            BakedSheetGlyph glyph,
            Style style,
            float boldOffset,
            float shadowOffset
    ) {
        if (this.glyphInstanceCursor < this.glyphInstancePool.size()) {
            TextRenderable.Styled inst = this.glyphInstancePool.get(this.glyphInstanceCursor++);
            ((XenoGlyphInstanceExtension) inst).xeno$setGlyphInstance(
                    x,
                    y,
                    color,
                    shadowColor,
                    glyph,
                    style,
                    boldOffset,
                    shadowOffset
            );
            return inst;
        }
        return null;
    }

    public void registerNewGlyphInstance(TextRenderable.Styled inst) {
        this.glyphInstancePool.add(inst);
        this.glyphInstanceCursor++;
    }

    public ScreenRectangle acquireRect(int x, int y, int width, int height) {
        int idx = this.rectCursor++;
        if (idx < this.rectPool.size()) {
            ScreenRectangle rect = this.rectPool.get(idx);
            ((XenoScreenRectangleExtension) (Object) rect).xeno$setBounds(x, y, width, height);
            return rect;
        }
        ScreenRectangle rect = new ScreenRectangle(x, y, width, height);
        this.rectPool.add(rect);
        return rect;
    }

    public void resetAll() {
        int rectUsed = Math.min(this.coloredRectCursor, this.coloredRectPool.size());
        for (int i = 0; i < rectUsed; i++) {
            this.coloredRectPool.get(i).clearRefs();
        }
        this.coloredRectCursor = 0;

        int blitUsed = Math.min(this.blitCursor, this.blitPool.size());
        for (int i = 0; i < blitUsed; i++) {
            this.blitPool.get(i).clearRefs();
        }
        this.blitCursor = 0;

        int glyphRenderUsed = Math.min(this.glyphRenderStateCursor, this.glyphRenderStatePool.size());
        for (int i = 0; i < glyphRenderUsed; i++) {
            this.glyphRenderStatePool.get(i).clearRefs();
        }
        this.glyphRenderStateCursor = 0;

        int textStateUsed = Math.min(this.textRenderStateCursor, this.textRenderStatePool.size());
        for (int i = 0; i < textStateUsed; i++) {
            ((XenoGuiTextRenderStateExtension) (Object) this.textRenderStatePool.get(i)).xeno$clearRefs();
        }
        this.textRenderStateCursor = 0;

        int preparedUsed = Math.min(this.preparedTextCursor, this.preparedTextPool.size());
        for (int i = 0; i < preparedUsed; i++) {
            ((XenoPreparedTextBuilderExtension) this.preparedTextPool.get(i)).xeno$clearRefs();
        }
        this.preparedTextCursor = 0;

        int glyphInstUsed = Math.min(this.glyphInstanceCursor, this.glyphInstancePool.size());
        for (int i = 0; i < glyphInstUsed; i++) {
            ((XenoGlyphInstanceExtension) this.glyphInstancePool.get(i)).xeno$clearRefs();
        }
        this.glyphInstanceCursor = 0;

        this.rectCursor = 0;
        this.poseStackCursor = 0;
        this.textScopeDepth = 0;

        int trackingUsed = Math.min(this.trackingItemCursor, this.trackingItemPool.size());
        for (int i = 0; i < trackingUsed; i++) {
            this.trackingItemPool.get(i).clear();
        }
        this.trackingItemCursor = 0;
        this.itemMatrixCursor = 0;

        int guiItemUsed = Math.min(this.guiItemCursor, this.guiItemPool.size());
        for (int i = 0; i < guiItemUsed; i++) {
            ((XenoGuiItemRenderStateExtension) (Object) this.guiItemPool.get(i)).xeno$clearRefs();
        }
        this.guiItemCursor = 0;
    }

    public TrackingItemStackRenderState acquireTrackingItemState() {
        int idx = this.trackingItemCursor++;
        if (idx < this.trackingItemPool.size()) {
            TrackingItemStackRenderState state = this.trackingItemPool.get(idx);
            state.clear();
            return state;
        }
        TrackingItemStackRenderState state = new TrackingItemStackRenderState();
        this.trackingItemPool.add(state);
        return state;
    }

    public Matrix3x2f acquireItemMatrix(Matrix3x2fc src) {
        int idx = this.itemMatrixCursor++;
        if (idx < this.itemMatrixPool.size()) {
            return this.itemMatrixPool.get(idx).set(src);
        }
        Matrix3x2f mat = new Matrix3x2f(src);
        this.itemMatrixPool.add(mat);
        return mat;
    }

    public GuiItemRenderState acquireGuiItemRenderState(
            Matrix3x2f pose,
            TrackingItemStackRenderState itemState,
            int x,
            int y,
            @Nullable ScreenRectangle scissor
    ) {
        int idx = this.guiItemCursor++;
        if (idx < this.guiItemPool.size()) {
            GuiItemRenderState state = this.guiItemPool.get(idx);
            ((XenoGuiItemRenderStateExtension) (Object) state).xeno$resetItemState(pose, itemState, x, y, scissor);
            return state;
        }
        GuiItemRenderState state = new GuiItemRenderState(pose, itemState, x, y, scissor);
        this.guiItemPool.add(state);
        return state;
    }

    public Matrix3x2fStack borrowPoseStack(int capacity) {
        if (this.poseStackCursor < this.poseStackPool.size()) {
            Matrix3x2fStack stack = this.poseStackPool.get(this.poseStackCursor++);
            stack.clear();
            return stack;
        }
        Matrix3x2fStack stack = new Matrix3x2fStack(capacity);
        this.poseStackPool.add(stack);
        this.poseStackCursor++;
        return stack;
    }
}
