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

package com.xeno.client.mixin.gui;

import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.xeno.client.common.render.font.XenoBidiFastPath;
import com.xeno.client.common.render.gui.XenoGuiFramePool;
import com.xeno.client.common.render.gui.XenoGuiTextRenderStateExtension;
import com.xeno.client.common.render.gui.XenoScissorStackExtension;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.item.TrackingItemStackRenderState;
import net.minecraft.client.renderer.state.gui.GuiItemRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fStack;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.lang.reflect.Field;

@Mixin(GuiGraphicsExtractor.class)
public abstract class XenoGuiGraphicsExtractorMixin {
    @Unique
    private static final VarHandle XENO_SCISSOR_STACK_HANDLE = xeno$resolveScissorHandle();

    @Shadow
    @Final
    private Matrix3x2fStack pose;

    @Shadow
    @Final
    private Minecraft minecraft;

    @Shadow
    @Final
    private GuiRenderState guiRenderState;

    @Unique
    private static VarHandle xeno$resolveScissorHandle() {
        try {
            Class<?> stackClass = Class.forName("net.minecraft.client.gui.GuiGraphicsExtractor$ScissorStack");
            MethodHandles.Lookup lookup = MethodHandles.privateLookupIn(GuiGraphicsExtractor.class, MethodHandles.lookup());
            for (Field field : GuiGraphicsExtractor.class.getDeclaredFields()) {
                if (field.getType() == stackClass) {
                    return lookup.unreflectVarHandle(field);
                }
            }
            return lookup.findVarHandle(GuiGraphicsExtractor.class, "scissorStack", stackClass);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Failed to resolve GuiGraphicsExtractor.scissorStack VarHandle", e);
        }
    }

    @Unique
    private @Nullable ScreenRectangle xeno$peekScissor() {
        return ((XenoScissorStackExtension) XENO_SCISSOR_STACK_HANDLE.get(this)).xeno$peek();
    }

    @Redirect(
            method = "<init>(Lnet/minecraft/client/Minecraft;Lnet/minecraft/client/renderer/state/gui/GuiRenderState;II)V",
            at = @At(value = "NEW", target = "(I)Lorg/joml/Matrix3x2fStack;")
    )
    private Matrix3x2fStack xeno$borrowPoseStack(int stackSize) {
        return XenoGuiFramePool.get().borrowPoseStack(stackSize);
    }

    /**
     * @author ExodusCoder9
     * @reason innerFill
     */
    @Overwrite
    private void innerFill(
            GuiPipeline pipeline,
            TextureSetup textureSetup,
            int x0,
            int y0,
            int x1,
            int y1,
            int col1,
            @Nullable Integer col2
    ) {
        int c2 = col2 != null ? col2 : col1;
        this.guiRenderState.addGuiElement(XenoGuiFramePool.get().acquireColoredRect(
                pipeline,
                textureSetup,
                this.pose,
                x0,
                y0,
                x1,
                y1,
                col1,
                c2,
                this.xeno$peekScissor()
        ));
    }

    /**
     * @author ExodusCoder9
     * @reason text
     */
    @Overwrite
    public void text(Font font, @Nullable String text, int x, int y, int color, boolean dropShadow) {
        if (text == null) {
            return;
        }
        if (ARGB.alpha(color) == 0) {
            return;
        }
        if (!Language.getInstance().isDefaultRightToLeft() && XenoBidiFastPath.isPureLtrString(text)) {
            this.xeno$submitText(font, null, text, x, y, color, dropShadow);
            return;
        }
        this.text(font, Language.getInstance().getVisualOrder(FormattedText.of(text)), x, y, color, dropShadow);
    }

    /**
     * @author ExodusCoder9
     * @reason text
     */
    @Overwrite
    public void text(Font font, FormattedCharSequence text, int x, int y, int color, boolean dropShadow) {
        if (ARGB.alpha(color) == 0) {
            return;
        }
        this.xeno$submitText(font, text, null, x, y, color, dropShadow);
    }

    @Unique
    private void xeno$submitText(
            Font font,
            @Nullable FormattedCharSequence seq,
            @Nullable String rawString,
            int x,
            int y,
            int color,
            boolean dropShadow
    ) {
        ScreenRectangle scissor = this.xeno$peekScissor();
        XenoGuiFramePool pool = XenoGuiFramePool.get();
        GuiTextRenderState state = pool.pollPooledTextRenderState();
        if (state == null) {
            state = new GuiTextRenderState(font, seq != null ? seq : FormattedCharSequence.EMPTY, this.pose, x, y, color, 0, dropShadow, false, scissor);
            ((XenoGuiTextRenderStateExtension) (Object) state).xeno$resetTextState(
                    font,
                    seq,
                    rawString,
                    this.pose,
                    x,
                    y,
                    color,
                    0,
                    dropShadow,
                    false,
                    scissor
            );
            pool.registerNewTextRenderState(state);
        } else {
            ((XenoGuiTextRenderStateExtension) (Object) state).xeno$resetTextState(
                    font,
                    seq,
                    rawString,
                    this.pose,
                    x,
                    y,
                    color,
                    0,
                    dropShadow,
                    false,
                    scissor
            );
        }
        this.guiRenderState.addText(state);
    }

    /**
     * @author ExodusCoder9
     * @reason item
     */
    @Overwrite
    private void item(
            @Nullable LivingEntity entity,
            @Nullable Level level,
            ItemStack stack,
            int x,
            int y,
            int seed
    ) {
        if (stack.isEmpty()) {
            return;
        }
        XenoGuiFramePool pool = XenoGuiFramePool.get();
        TrackingItemStackRenderState itemState = pool.acquireTrackingItemState();
        this.minecraft.getItemModelResolver().updateForTopItem(
                itemState,
                stack,
                ItemDisplayContext.GUI,
                level,
                entity,
                seed
        );
        Matrix3x2f mat = pool.acquireItemMatrix(this.pose);
        GuiItemRenderState guiItem = pool.acquireGuiItemRenderState(
                mat,
                itemState,
                x,
                y,
                this.xeno$peekScissor()
        );
        this.guiRenderState.addItem(guiItem);
    }

    /**
     * @author ExodusCoder9
     * @reason innerBlit
     */
    @Overwrite
    private void innerBlit(
            GuiPipeline pipeline,
            GpuTextureView textureView,
            GpuSampler sampler,
            int x0,
            int y0,
            int x1,
            int y1,
            float u0,
            float u1,
            float v0,
            float v1,
            int color
    ) {
        this.guiRenderState.addGuiElement(
                XenoGuiFramePool.get().acquireBlitRenderState(
                        pipeline,
                        TextureSetup.singleTexture(textureView, sampler),
                        this.pose,
                        x0,
                        y0,
                        x1,
                        y1,
                        u0,
                        u1,
                        v0,
                        v1,
                        color,
                        this.xeno$peekScissor()
                )
        );
    }
}
