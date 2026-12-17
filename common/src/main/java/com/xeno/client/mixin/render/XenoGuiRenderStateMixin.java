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
import com.xeno.client.common.render.gui.XenoGuiRenderStateNodeExtension;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import net.minecraft.client.renderer.state.gui.PanoramaRenderState;
import net.minecraft.client.renderer.state.gui.ScreenArea;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

@Mixin(GuiRenderState.class)
public abstract class XenoGuiRenderStateMixin {
    @Unique
    private static final VarHandle XENO_CURRENT_HANDLE;

    @Unique
    private static final Constructor<?> XENO_NODE_CTOR;

    static {
        try {
            Class<?> nodeClass = Class.forName("net.minecraft.client.renderer.state.gui.GuiRenderState$Node");
            MethodHandles.Lookup lookup = MethodHandles.privateLookupIn(GuiRenderState.class, MethodHandles.lookup());
            VarHandle found = null;
            for (Field field : GuiRenderState.class.getDeclaredFields()) {
                if (field.getType() == nodeClass) {
                    found = lookup.unreflectVarHandle(field);
                    break;
                }
            }
            if (found == null) {
                found = lookup.findVarHandle(GuiRenderState.class, "current", nodeClass);
            }
            XENO_CURRENT_HANDLE = found;
            Constructor<?> ctor = nodeClass.getDeclaredConstructor(nodeClass);
            ctor.setAccessible(true);
            XENO_NODE_CTOR = ctor;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Failed to resolve GuiRenderState$Node accessors", e);
        }
    }

    @Shadow
    @Final
    private List<Object> strata;

    @Shadow
    private int firstStratumAfterBlur;

    @Shadow
    @Final
    private Set<Object> itemModelIdentities;

    @Shadow
    private @Nullable ScreenRectangle lastElementBounds;

    @Shadow
    public @Nullable PanoramaRenderState panoramaRenderState;

    @Shadow
    public Vector4f clearColorOverride;

    @Shadow
    private @Nullable ScreenRectangle windowRectangleForDebug;

    @Unique
    private final ArrayList<Object> xeno$pooledStrata = new ArrayList<>(4);

    /**
     * @author ExodusCoder9
     * @reason nextStratum
     */
    @Overwrite
    public void nextStratum() {
        Object node;
        if (!this.xeno$pooledStrata.isEmpty()) {
            node = this.xeno$pooledStrata.removeLast();
        } else {
            try {
                node = XENO_NODE_CTOR.newInstance((Object) null);
            } catch (ReflectiveOperationException e) {
                throw new RuntimeException(e);
            }
        }
        XENO_CURRENT_HANDLE.set(this, node);
        this.strata.add(node);
    }

    /**
     * @author ExodusCoder9
     * @reason reset
     */
    @Overwrite
    public void reset() {
        this.itemModelIdentities.clear();
        List<Object> active = this.strata;
        for (int i = 0, len = active.size(); i < len; i++) {
            Object root = active.get(i);
            XenoGuiRenderStateNodeExtension ext = (XenoGuiRenderStateNodeExtension) root;
            while (ext != null) {
                ext.xeno$clearFrameLists();
                ext = ext.xeno$getUp();
            }
            this.xeno$pooledStrata.add(root);
        }
        active.clear();
        this.firstStratumAfterBlur = Integer.MAX_VALUE;
        this.lastElementBounds = null;
        this.nextStratum();
        this.panoramaRenderState = null;
        this.clearColorOverride.set(0.0F);
        this.windowRectangleForDebug = null;
        XenoGuiFramePool.get().resetAll();
    }

    /**
     * @author ExodusCoder9
     * @reason hasIntersection
     */
    @Overwrite
    private boolean hasIntersection(ScreenRectangle bounds, @Nullable List<? extends ScreenArea> areas) {
        if (areas == null) {
            return false;
        }
        for (int i = 0, len = areas.size(); i < len; i++) {
            ScreenRectangle areaBounds = areas.get(i).bounds();
            if (areaBounds != null && areaBounds.intersects(bounds)) {
                return true;
            }
        }
        return false;
    }

    /**
     * @author ExodusCoder9
     * @reason forEachElement
     */
    @Overwrite
    public void forEachElement(Consumer<GuiElementRenderState> consumer, GuiRenderState.TraverseRange range) {
        int start = 0;
        int end = this.strata.size();
        if (range == GuiRenderState.TraverseRange.BEFORE_BLUR) {
            end = Math.min(this.firstStratumAfterBlur, end);
        } else if (range == GuiRenderState.TraverseRange.AFTER_BLUR) {
            start = this.firstStratumAfterBlur;
        }
        for (int i = start; i < end; i++) {
            XenoGuiRenderStateNodeExtension node = (XenoGuiRenderStateNodeExtension) this.strata.get(i);
            while (node != null) {
                List<GuiElementRenderState> elements = node.xeno$getElementStates();
                if (elements != null) {
                    for (int j = 0, len = elements.size(); j < len; j++) {
                        consumer.accept(elements.get(j));
                    }
                }
                List<GuiElementRenderState> glyphs = node.xeno$getGlyphStates();
                if (glyphs != null) {
                    for (int j = 0, len = glyphs.size(); j < len; j++) {
                        consumer.accept(glyphs.get(j));
                    }
                }
                node = node.xeno$getUp();
            }
        }
    }

    /**
     * @author ExodusCoder9
     * @reason forEachText
     */
    @Overwrite
    public void forEachText(Consumer<GuiTextRenderState> consumer) {
        Object savedCurrent = XENO_CURRENT_HANDLE.get(this);
        for (int i = 0, sLen = this.strata.size(); i < sLen; i++) {
            XenoGuiRenderStateNodeExtension node = (XenoGuiRenderStateNodeExtension) this.strata.get(i);
            while (node != null) {
                List<GuiTextRenderState> texts = node.xeno$getTextStates();
                if (texts != null) {
                    XENO_CURRENT_HANDLE.set(this, node);
                    for (int j = 0, tLen = texts.size(); j < tLen; j++) {
                        consumer.accept(texts.get(j));
                    }
                }
                node = node.xeno$getUp();
            }
        }
        XENO_CURRENT_HANDLE.set(this, savedCurrent);
    }
}
