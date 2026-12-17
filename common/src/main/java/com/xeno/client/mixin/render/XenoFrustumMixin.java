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

import com.xeno.client.common.render.culling.XenoBranchlessFrustum;
import com.xeno.client.common.render.culling.XenoFrustumProvider;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Frustum.class)
public abstract class XenoFrustumMixin implements XenoFrustumProvider {
    @Shadow
    private double camX;

    @Shadow
    private double camY;

    @Shadow
    private double camZ;

    @Shadow
    @Final
    private Matrix4f matrix;

    @Unique
    private final XenoBranchlessFrustum xeno$branchlessFrustum = new XenoBranchlessFrustum();

    @Inject(method = "<init>(Lnet/minecraft/client/renderer/culling/Frustum;)V", at = @At("TAIL"))
    private void xeno$onCopyInit(Frustum frustum, CallbackInfo ci) {
        this.xeno$branchlessFrustum.set(this.matrix, this.camX, this.camY, this.camZ);
    }

    @Inject(method = "calculateFrustum", at = @At("TAIL"))
    private void xeno$onCalculateFrustum(Matrix4fc modelView, Matrix4f projection, CallbackInfo ci) {
        this.xeno$branchlessFrustum.set(this.matrix, this.camX, this.camY, this.camZ);
    }

    @Inject(method = "set(Lnet/minecraft/client/renderer/culling/Frustum;)V", at = @At("TAIL"))
    private void xeno$onSet(Frustum frustum, CallbackInfo ci) {
        this.xeno$branchlessFrustum.set(this.matrix, this.camX, this.camY, this.camZ);
    }

    @Inject(method = "prepare", at = @At("TAIL"))
    private void xeno$onPrepare(double camX, double camY, double camZ, CallbackInfo ci) {
        this.xeno$branchlessFrustum.setCameraPos(camX, camY, camZ);
    }

    @Inject(method = "offset(F)Lnet/minecraft/client/renderer/culling/Frustum;", at = @At("TAIL"))
    private void xeno$onOffset(float offset, CallbackInfoReturnable<Frustum> cir) {
        this.xeno$branchlessFrustum.setCameraPos(this.camX, this.camY, this.camZ);
    }

    @Inject(method = "offsetToFullyIncludeCameraCube", at = @At("TAIL"))
    private void xeno$onOffsetCube(int cubeSize, CallbackInfoReturnable<Frustum> cir) {
        this.xeno$branchlessFrustum.setCameraPos(this.camX, this.camY, this.camZ);
    }

    /**
     * @author ExodusCoder9
     * @reason isVisible
     */
    @Overwrite
    public boolean isVisible(AABB bb) {
        return this.xeno$branchlessFrustum.isVisible(bb);
    }

    /**
     * @author ExodusCoder9
     * @reason pointInFrustum
     */
    @Overwrite
    public boolean pointInFrustum(double x, double y, double z) {
        return this.xeno$branchlessFrustum.pointInFrustum(x, y, z);
    }

    /**
     * @author ExodusCoder9
     * @reason cubeInFrustum
     */
    @Overwrite
    public int cubeInFrustum(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        return this.xeno$branchlessFrustum.cubeInFrustum(minX, minY, minZ, maxX, maxY, maxZ);
    }

    @Shadow
    protected abstract void calculateFrustum(Matrix4fc modelView, Matrix4f projection);

    @Override
    public XenoBranchlessFrustum xeno$getBranchlessFrustum() {
        return this.xeno$branchlessFrustum;
    }

    @Override
    public void xeno$recalculate(Matrix4fc modelView, Matrix4f projection) {
        this.calculateFrustum(modelView, projection);
    }
}
