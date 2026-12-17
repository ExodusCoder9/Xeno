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
import org.lwjgl.vulkan.VkCommandBuffer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.List;

@Mixin(targets = "com.mojang.renderpearl.backend.vulkan.VulkanQueue$Submission$SubmitStage", remap = false)
public abstract class XenoSubmitStageMixin implements XenoSubmitStageAccess {
    @Shadow @Final private List<Object> waits;
    @Shadow @Final private List<VkCommandBuffer> commandBuffers;
    @Shadow @Final private List<Object> signals;

    @Override
    public List<Object> xeno$waits() {
        return this.waits;
    }

    @Override
    public List<VkCommandBuffer> xeno$commandBuffers() {
        return this.commandBuffers;
    }

    @Override
    public List<Object> xeno$signals() {
        return this.signals;
    }

    @Override
    public void xeno$clearLists() {
        this.waits.clear();
        this.commandBuffers.clear();
        this.signals.clear();
    }
}
