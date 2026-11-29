/*
 * Copyright (C) 2026 ExodusCoder9
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.xeno.client.mixin;

import com.xeno.client.common.debug.XenoDebugEntry;
import net.minecraft.client.gui.components.debug.DebugScreenEntryList;
import net.minecraft.client.gui.components.debug.DebugScreenEntryStatus;
import net.minecraft.client.gui.components.debug.DebugScreenProfile;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;

@Mixin(DebugScreenEntryList.class)
public abstract class XenoDebugScreenEntryListMixin {
    @Final
    @Shadow
    private Map<Identifier, DebugScreenEntryStatus> allStatuses;

    @Shadow
    public abstract void rebuildCurrentList();

    @Inject(method = "<init>", at = @At("RETURN"))
    private void xeno$enableDebugEntriesOnInit(CallbackInfo ci) {
        if (!this.allStatuses.containsKey(XenoDebugEntry.DEBUG_ENTRY_FULL)
                && !this.allStatuses.containsKey(XenoDebugEntry.DEBUG_ENTRY_REDUCED)) {
            this.xeno$applyDefaults(false);
        }
    }

    @Inject(method = "resetToProfile", at = @At("TAIL"))
    private void xeno$enableDebugEntriesOnProfileReset(DebugScreenProfile profile, CallbackInfo ci) {
        boolean full = profile != DebugScreenProfile.PERFORMANCE;
        Identifier other = full ? XenoDebugEntry.DEBUG_ENTRY_REDUCED : XenoDebugEntry.DEBUG_ENTRY_FULL;
        this.allStatuses.remove(other);
        this.xeno$applyDefaults(full);
    }

    @Inject(method = "setStatus", at = @At("HEAD"))
    private void xeno$enforceMutualExclusionOnSetStatus(
            Identifier entry,
            DebugScreenEntryStatus status,
            CallbackInfo ci
    ) {
        if (status != DebugScreenEntryStatus.NEVER) {
            this.xeno$disableOtherDebugEntry(entry);
        }
    }

    @Inject(method = "toggleStatus", at = @At("RETURN"))
    private void xeno$enforceMutualExclusionOnToggleStatus(
            Identifier entry,
            CallbackInfoReturnable<Boolean> cir
    ) {
        DebugScreenEntryStatus status = this.allStatuses.get(entry);
        if (status != null && status != DebugScreenEntryStatus.NEVER && this.xeno$disableOtherDebugEntry(entry)) {
            this.rebuildCurrentList();
        }
    }

    @Inject(method = "rebuildCurrentList", at = @At("HEAD"))
    private void xeno$dedupeDebugEntriesBeforeRebuild(CallbackInfo ci) {
        DebugScreenEntryStatus full = this.allStatuses.get(XenoDebugEntry.DEBUG_ENTRY_FULL);
        DebugScreenEntryStatus reduced = this.allStatuses.get(XenoDebugEntry.DEBUG_ENTRY_REDUCED);
        if (full != null && full != DebugScreenEntryStatus.NEVER
                && reduced != null && reduced != DebugScreenEntryStatus.NEVER) {
            this.allStatuses.put(XenoDebugEntry.DEBUG_ENTRY_REDUCED, DebugScreenEntryStatus.NEVER);
        }
    }

    @Unique
    private boolean xeno$disableOtherDebugEntry(Identifier enabledEntry) {
        Identifier other = null;
        if (XenoDebugEntry.DEBUG_ENTRY_FULL.equals(enabledEntry)) {
            other = XenoDebugEntry.DEBUG_ENTRY_REDUCED;
        } else if (XenoDebugEntry.DEBUG_ENTRY_REDUCED.equals(enabledEntry)) {
            other = XenoDebugEntry.DEBUG_ENTRY_FULL;
        }
        if (other == null) {
            return false;
        }
        DebugScreenEntryStatus otherStatus = this.allStatuses.get(other);
        if (otherStatus != null && otherStatus != DebugScreenEntryStatus.NEVER) {
            this.allStatuses.put(other, DebugScreenEntryStatus.NEVER);
            return true;
        }
        return false;
    }

    @Unique
    private void xeno$applyDefaults(boolean full) {
        Identifier entry = full ? XenoDebugEntry.DEBUG_ENTRY_FULL : XenoDebugEntry.DEBUG_ENTRY_REDUCED;
        this.allStatuses.putIfAbsent(entry, DebugScreenEntryStatus.IN_OVERLAY);
        this.allStatuses.putIfAbsent(XenoDebugEntry.FPS_PERCENTILES, DebugScreenEntryStatus.IN_OVERLAY);
    }
}
