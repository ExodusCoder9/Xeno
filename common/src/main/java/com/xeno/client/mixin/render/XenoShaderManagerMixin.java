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

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.xeno.client.common.render.chunk.XenoSectionCompiler;
import java.io.FileNotFoundException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ShaderManager.class)
public abstract class XenoShaderManagerMixin {
    @WrapOperation(
        method = "loadConfigs(Lnet/minecraft/server/packs/resources/ResourceManager;)Lnet/minecraft/client/renderer/ShaderManager$Configs;",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/server/packs/resources/ResourceManager;listResources(Ljava/lang/String;Lnet/minecraft/server/packs/resources/ResourceManager$Selector;)Ljava/util/Map;"
        )
    )
    private static Map<Identifier, Resource> xeno$injectXenoShaders(
        ResourceManager manager, String directory, ResourceManager.Selector selector,
        Operation<Map<Identifier, Resource>> original
    ) {
        Map<Identifier, Resource> files = original.call(manager, directory, selector);
        Identifier terrainVsh = Identifier.fromNamespaceAndPath("xeno", "shaders/core/terrain.vsh");
        if (!files.containsKey(terrainVsh)) {
            Map<Identifier, Resource> mutableFiles = new HashMap<>(files);
            PackResources defaultPack = manager.getResource(Identifier.withDefaultNamespace("shaders/core/terrain.vsh"))
                .map(Resource::source)
                .orElse(null);
            mutableFiles.put(terrainVsh, new Resource(Objects.requireNonNull(defaultPack), () -> {
                InputStream is = XenoSectionCompiler.class.getResourceAsStream("/assets/xeno/shaders/core/terrain.vsh");
                if (is == null) {
                    throw new FileNotFoundException("Could not find xeno terrain shader in classpath: /assets/xeno/shaders/core/terrain.vsh");
                }
                return is;
            }));
            return mutableFiles;
        }
        return files;
    }
}
