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

package com.xeno.client.gui.settings;

import net.minecraft.client.CloudStatus;
import net.minecraft.client.GraphicsPreset;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.TextureFilteringMethod;
import net.minecraft.server.level.ParticleStatus;

import java.util.Map;

public final class XenoVideoPresetHelper {
    private XenoVideoPresetHelper() {
    }

    public static boolean isPresetControlledOption(Options options, OptionInstance<?> option) {
        return option == options.biomeBlendRadius()
            || option == options.renderDistance()
            || option == options.simulationDistance()
            || option == options.ambientOcclusion()
            || option == options.cloudStatus()
            || option == options.particles()
            || option == options.mipmapLevels()
            || option == options.entityShadows()
            || option == options.entityDistanceScaling()
            || option == options.cloudRange()
            || option == options.cutoutLeaves()
            || option == options.improvedFog()
            || option == options.improvedTransparency()
            || option == options.weatherRadius()
            || option == options.maxAnisotropyBit()
            || option == options.textureFiltering();
    }

    public static void applyPresetToPending(
        Options options,
        Map<OptionInstance<?>, Object> pendingChanges,
        GraphicsPreset preset
    ) {
        if (preset == GraphicsPreset.CUSTOM) {
            return;
        }
        pendingChanges.put(options.graphicsPreset(), preset);

        if (preset == GraphicsPreset.FAST) {
            pendingChanges.put(options.biomeBlendRadius(), 1);
            pendingChanges.put(options.renderDistance(), 8);
            pendingChanges.put(options.simulationDistance(), 6);
            pendingChanges.put(options.ambientOcclusion(), false);
            pendingChanges.put(options.cloudStatus(), CloudStatus.FAST);
            pendingChanges.put(options.particles(), ParticleStatus.DECREASED);
            pendingChanges.put(options.mipmapLevels(), 2);
            pendingChanges.put(options.entityShadows(), false);
            pendingChanges.put(options.entityDistanceScaling(), 0.75);
            pendingChanges.put(options.cloudRange(), 32);
            pendingChanges.put(options.cutoutLeaves(), false);
            pendingChanges.put(options.improvedFog(), false);
            pendingChanges.put(options.improvedTransparency(), false);
            pendingChanges.put(options.weatherRadius(), 5);
            pendingChanges.put(options.maxAnisotropyBit(), 1);
            pendingChanges.put(options.textureFiltering(), TextureFilteringMethod.NONE);
        } else if (preset == GraphicsPreset.FANCY) {
            pendingChanges.put(options.biomeBlendRadius(), 2);
            pendingChanges.put(options.renderDistance(), 16);
            pendingChanges.put(options.simulationDistance(), 12);
            pendingChanges.put(options.ambientOcclusion(), true);
            pendingChanges.put(options.cloudStatus(), CloudStatus.FANCY);
            pendingChanges.put(options.particles(), ParticleStatus.ALL);
            pendingChanges.put(options.mipmapLevels(), 4);
            pendingChanges.put(options.entityShadows(), true);
            pendingChanges.put(options.entityDistanceScaling(), 1.0);
            pendingChanges.put(options.cloudRange(), 64);
            pendingChanges.put(options.cutoutLeaves(), true);
            pendingChanges.put(options.improvedFog(), true);
            pendingChanges.put(options.improvedTransparency(), false);
            pendingChanges.put(options.weatherRadius(), 10);
            pendingChanges.put(options.maxAnisotropyBit(), 1);
            pendingChanges.put(options.textureFiltering(), TextureFilteringMethod.RGSS);
        } else if (preset == GraphicsPreset.FABULOUS) {
            pendingChanges.put(options.biomeBlendRadius(), 2);
            pendingChanges.put(options.renderDistance(), 32);
            pendingChanges.put(options.simulationDistance(), 12);
            pendingChanges.put(options.ambientOcclusion(), true);
            pendingChanges.put(options.cloudStatus(), CloudStatus.FANCY);
            pendingChanges.put(options.particles(), ParticleStatus.ALL);
            pendingChanges.put(options.mipmapLevels(), 4);
            pendingChanges.put(options.entityShadows(), true);
            pendingChanges.put(options.entityDistanceScaling(), 1.25);
            pendingChanges.put(options.cloudRange(), 128);
            pendingChanges.put(options.cutoutLeaves(), true);
            pendingChanges.put(options.improvedFog(), true);
            pendingChanges.put(options.improvedTransparency(), true);
            pendingChanges.put(options.weatherRadius(), 10);
            pendingChanges.put(options.maxAnisotropyBit(), 2);
            pendingChanges.put(options.textureFiltering(), TextureFilteringMethod.ANISOTROPIC);
        }
    }
}
