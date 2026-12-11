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

package com.xeno.client.mixin.texture;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.xeno.client.common.render.chunk.XenoSectionCompiler;
import net.minecraft.client.resources.ClientPackSource;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.VanillaPackResourcesBuilder;
import net.minecraft.util.FileSystemUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.net.URL;
import java.nio.file.Path;

@Mixin(ClientPackSource.class)
public abstract class ClientPackSourceMixin {
    @ModifyExpressionValue(
        method = "createVanillaPackSource",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/server/packs/VanillaPackResourcesBuilder;pushJarResources()Lnet/minecraft/server/packs/VanillaPackResourcesBuilder;"
        )
    )
    private static VanillaPackResourcesBuilder xeno$addXenoResources(VanillaPackResourcesBuilder builder) {
        builder.exposeNamespace("xeno");
        try {
            URL url = XenoSectionCompiler.class.getResource("/assets/xeno/lang/en_us.json");
            if (url != null) {
                Path enUsPath = FileSystemUtil.safeGetPath(url.toURI());
                Path rootPath = enUsPath.getParent().getParent().getParent().getParent();
                if (rootPath != null) {
                    builder.pushUniversalPath(rootPath);
                    return builder;
                }
            }
        } catch (Exception ignored) {
        }
        builder.pushClasspathResources(PackType.CLIENT_RESOURCES, XenoSectionCompiler.class);
        return builder;
    }
}
