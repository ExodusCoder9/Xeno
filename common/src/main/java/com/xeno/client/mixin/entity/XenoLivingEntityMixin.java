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

import net.minecraft.core.Holder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

import java.util.Set;

@Mixin(LivingEntity.class)
public abstract class XenoLivingEntityMixin {
    @Shadow
    public abstract AttributeMap getAttributes();

    @Shadow
    protected abstract void onAttributeUpdated(Holder<Attribute> attribute);

    /**
     * @author ExodusCoder9
     * @reason refreshDirtyAttributes
     */
    @Overwrite
    private void refreshDirtyAttributes() {
        Set<AttributeInstance> attributes = this.getAttributes().getAttributesToUpdate();
        if (attributes.isEmpty()) {
            return;
        }
        for (AttributeInstance instance : attributes) {
            this.onAttributeUpdated(instance.getAttribute());
        }
        attributes.clear();
    }
}
