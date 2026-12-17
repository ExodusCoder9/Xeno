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

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityEquipment;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.EnumMap;

@Mixin(EntityEquipment.class)
public abstract class XenoEntityEquipmentMixin {
    @Unique
    private static final EquipmentSlot[] XENO_SLOTS = EquipmentSlot.values();

    @Shadow @Final private EnumMap<EquipmentSlot, ItemStack> items;

    /**
     * @author ExodusCoder9
     * @reason tick
     */
    @Overwrite
    public void tick(Entity entity) {
        EnumMap<EquipmentSlot, ItemStack> map = this.items;
        if (map.isEmpty()) {
            return;
        }
        EquipmentSlot[] slots = XENO_SLOTS;
        for (int i = 0; i < slots.length; i++) {
            EquipmentSlot slot = slots[i];
            ItemStack stack = map.get(slot);
            if (stack != null && !stack.isEmpty()) {
                stack.inventoryTick(entity.level(), entity, slot);
            }
        }
    }
}
