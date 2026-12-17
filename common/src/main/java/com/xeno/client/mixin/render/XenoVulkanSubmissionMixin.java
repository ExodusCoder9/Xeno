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

import com.xeno.client.common.render.XenoSubmitStageAccess;
import it.unimi.dsi.fastutil.objects.ReferenceArrayList;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Constructor;
import java.util.ArrayList;

@Mixin(targets = "com.mojang.renderpearl.backend.vulkan.VulkanQueue$Submission", remap = false)
public abstract class XenoVulkanSubmissionMixin {
    @Shadow
    private boolean closed;

    @Shadow
    @Final
    private ReferenceArrayList<Object> stages;

    @Unique
    private static final ThreadLocal<ArrayList<Object>> XENO$STAGE_POOL =
            ThreadLocal.withInitial(() -> new ArrayList<>(16));

    @Unique
    private static final MethodHandle XENO$STAGE_CTOR;

    @Unique
    private static final MethodHandle XENO$SEMAPHORE_OP_CTOR;

    static {
        try {
            MethodHandles.Lookup lookup = MethodHandles.lookup();
            Class<?> stageCls = Class.forName("com.mojang.renderpearl.backend.vulkan.VulkanQueue$Submission$SubmitStage");
            Constructor<?> stageCtor = stageCls.getDeclaredConstructor();
            stageCtor.setAccessible(true);
            XENO$STAGE_CTOR = lookup.unreflectConstructor(stageCtor);

            Class<?> opCls = Class.forName("com.mojang.renderpearl.backend.vulkan.VulkanQueue$Submission$SemaphoreOp");
            Constructor<?> opCtor = opCls.getDeclaredConstructor(long.class, long.class, long.class);
            opCtor.setAccessible(true);
            XENO$SEMAPHORE_OP_CTOR = lookup.unreflectConstructor(opCtor);
        } catch (Throwable t) {
            throw new ExceptionInInitializerError(t);
        }
    }

    @Unique
    private static Object xeno$borrowStage() {
        ArrayList<Object> pool = XENO$STAGE_POOL.get();
        if (!pool.isEmpty()) {
            return pool.remove(pool.size() - 1);
        }
        try {
            return XENO$STAGE_CTOR.invoke();
        } catch (Throwable t) {
            throw new RuntimeException(t);
        }
    }

    @Unique
    private static Object xeno$newSemaphoreOp(long semaphore, long value, long stageMask) {
        try {
            return XENO$SEMAPHORE_OP_CTOR.invoke(semaphore, value, stageMask);
        } catch (Throwable t) {
            throw new RuntimeException(t);
        }
    }

    /**
     * @author ExodusCoder9
     * @reason waitSemaphore
     */
    @Overwrite
    public void waitSemaphore(long semaphore, long value, long stageMask) {
        if (this.closed) {
            throw new IllegalStateException("Attempt to use closed Submission");
        }
        XenoSubmitStageAccess top = (XenoSubmitStageAccess) this.stages.top();
        if (!top.xeno$commandBuffers().isEmpty() || !top.xeno$signals().isEmpty()) {
            Object next = xeno$borrowStage();
            this.stages.add(next);
            top = (XenoSubmitStageAccess) next;
        }
        top.xeno$waits().add(xeno$newSemaphoreOp(semaphore, value, stageMask));
    }

    /**
     * @author ExodusCoder9
     * @reason executeCommands
     */
    @Overwrite
    public void executeCommands(VkCommandBuffer commandBuffer) {
        if (this.closed) {
            throw new IllegalStateException("Attempt to use closed Submission");
        }
        XenoSubmitStageAccess top = (XenoSubmitStageAccess) this.stages.top();
        if (!top.xeno$signals().isEmpty()) {
            Object next = xeno$borrowStage();
            this.stages.add(next);
            top = (XenoSubmitStageAccess) next;
        }
        top.xeno$commandBuffers().add(commandBuffer);
    }

    @Inject(method = "close", at = @At("RETURN"))
    private void xeno$recycleStages(CallbackInfo ci) {
        ArrayList<Object> pool = XENO$STAGE_POOL.get();
        for (int i = 0, len = this.stages.size(); i < len; i++) {
            Object stage = this.stages.get(i);
            ((XenoSubmitStageAccess) stage).xeno$clearLists();
            if (pool.size() < 64) {
                pool.add(stage);
            }
        }
        this.stages.clear();
    }
}
