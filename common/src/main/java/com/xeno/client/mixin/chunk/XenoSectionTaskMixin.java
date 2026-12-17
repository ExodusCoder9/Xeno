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

package com.xeno.client.mixin.chunk;

import com.xeno.client.common.render.chunk.XenoBuildTimeEstimator;
import com.xeno.client.common.render.chunk.XenoCompileBatch;
import com.xeno.client.common.render.chunk.XenoSectionTaskExtension;
import net.minecraft.client.renderer.SectionBufferBuilderPack;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

@Mixin(targets = "net.minecraft.client.renderer.chunk.SectionRenderDispatcher$RenderSection$SectionTask")
public abstract class XenoSectionTaskMixin implements XenoSectionTaskExtension {
    @Shadow
    protected volatile boolean isCompleted;

    @Shadow
    public abstract boolean isRecompile();

    @Unique
    private final AtomicInteger xeno$state = new AtomicInteger(0);

    @Unique
    private final AtomicBoolean xeno$cancelled = new AtomicBoolean(false);

    @Unique
    private final Object xeno$batchLock = new Object();

    @Unique
    private @Nullable XenoCompileBatch xeno$batch;

    @Unique
    private boolean xeno$finished;

    @Unique
    private boolean xeno$important;

    @Unique
    private long xeno$estimatedDurationNs = 1_000_000L;

    @Unique
    private long xeno$startTimeNs;

    @Inject(method = "runTask", at = @At("HEAD"))
    private void xeno$onRunTaskStart(
            SectionBufferBuilderPack buffers,
            CallbackInfoReturnable<SectionRenderDispatcher.RenderSection.SectionTask.SectionTaskResult> cir
    ) {
        this.xeno$startTimeNs = System.nanoTime();
    }

    @Inject(
            method = "runTask",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/chunk/SectionRenderDispatcher$RenderSection$SectionTask;complete()V",
                    shift = At.Shift.AFTER
            )
    )
    private void xeno$onRunTaskEnd(
            SectionBufferBuilderPack buffers,
            CallbackInfoReturnable<SectionRenderDispatcher.RenderSection.SectionTask.SectionTaskResult> cir
    ) {
        if (!this.xeno$cancelled.get() && this.xeno$startTimeNs != 0L) {
            XenoBuildTimeEstimator.recordTaskDuration(this.isRecompile(), System.nanoTime() - this.xeno$startTimeNs);
        }
        this.xeno$markFinished();
    }

    @Inject(method = "cancel", at = @At("HEAD"))
    private void xeno$onCancel(CallbackInfo ci) {
        this.xeno$cancelled.set(true);
        this.xeno$markFinished();
    }

    @Override
    public boolean xeno$isImportant() {
        return this.xeno$important;
    }

    @Override
    public void xeno$setImportant(boolean important) {
        this.xeno$important = important;
    }

    @Override
    public long xeno$getEstimatedDurationNs() {
        return this.xeno$estimatedDurationNs;
    }

    @Override
    public void xeno$setEstimatedDurationNs(long durationNs) {
        this.xeno$estimatedDurationNs = durationNs;
    }

    @Override
    public void xeno$attachBatch(XenoCompileBatch batch) {
        boolean notifyNow;
        synchronized (this.xeno$batchLock) {
            if (this.xeno$finished || this.isCompleted || this.xeno$cancelled.get()) {
                this.xeno$finished = true;
                notifyNow = true;
            } else {
                this.xeno$batch = batch;
                notifyNow = false;
            }
        }
        if (notifyNow) {
            batch.onTaskFinished();
        }
    }

    @Override
    public boolean xeno$tryClaim() {
        if (this.xeno$cancelled.get() || this.isCompleted) {
            return false;
        }
        return this.xeno$state.compareAndSet(0, 1);
    }

    @Override
    public void xeno$resetQueued() {
        if (!this.xeno$cancelled.get() && !this.isCompleted) {
            this.xeno$state.compareAndSet(1, 0);
        }
    }

    @Override
    public boolean xeno$isUnclaimed() {
        return this.xeno$state.get() == 0 && !this.xeno$cancelled.get() && !this.isCompleted;
    }

    @Override
    public boolean xeno$isMarkedCancelled() {
        return this.xeno$cancelled.get();
    }

    @Override
    public boolean xeno$isCompleted() {
        return this.isCompleted;
    }

    @Override
    public void xeno$markFinished() {
        this.xeno$state.set(2);
        XenoCompileBatch batchToNotify;
        synchronized (this.xeno$batchLock) {
            if (this.xeno$finished) {
                return;
            }
            this.xeno$finished = true;
            batchToNotify = this.xeno$batch;
            this.xeno$batch = null;
        }
        if (batchToNotify != null) {
            batchToNotify.onTaskFinished();
        }
    }
}
