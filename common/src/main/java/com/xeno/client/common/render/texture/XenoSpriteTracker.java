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

package com.xeno.client.common.render.texture;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.jspecify.annotations.Nullable;

public final class XenoSpriteTracker {
    private static volatile boolean animationCullingEnabled = true;

    private XenoSpriteTracker() {
    }

    public static boolean isAnimationCullingEnabled() {
        return animationCullingEnabled;
    }

    public static void setAnimationCullingEnabled(boolean enabled) {
        animationCullingEnabled = enabled;
    }

    public static void markActive(@Nullable TextureAtlasSprite sprite) {
        if (sprite != null) {
            ((XenoSpriteContentsExtension) sprite.contents()).xeno$setActive(true);
        }
    }

    public static boolean hasAnimation(@Nullable TextureAtlasSprite sprite) {
        return sprite != null && ((XenoSpriteContentsExtension) sprite.contents()).xeno$hasAnimation();
    }
}
