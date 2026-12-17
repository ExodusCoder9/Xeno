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

package com.xeno.client.mixin.entity;

import com.xeno.client.common.entity.XenoEntityMovementAccess;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.Optional;

@Mixin(targets = "net.minecraft.world.entity.Entity$Movement")
public abstract class XenoEntityMovementMixin implements XenoEntityMovementAccess {
    @Shadow
    @Final
    private Vec3 from;

    @Shadow
    @Final
    private Vec3 to;

    @SuppressWarnings("OptionalUsedAsFieldOrParameterType")
    @Shadow
    @Final
    private Optional<Vec3> axisDependentOriginalMovement;

    @Override
    public Vec3 xeno$from() {
        return this.from;
    }

    @Override
    public Vec3 xeno$to() {
        return this.to;
    }

    @Override
    public Optional<Vec3> xeno$axisDependentOriginalMovement() {
        return this.axisDependentOriginalMovement;
    }
}
