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

package com.xeno.client.common.config;

import com.xeno.client.common.render.texture.XenoSpriteTracker;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class XenoConfig {
    private static final Path CONFIG_PATH = Path.of("config", "xeno.properties");

    private static volatile boolean glNoErrorContext = true;
    private static volatile boolean animationCulling = true;
    private static volatile boolean particleCulling = true;
    private static volatile boolean particleBatching = true;
    private static volatile boolean fogOcclusion = true;

    static {
        load();
    }

    private XenoConfig() {
    }

    public static boolean isGlNoErrorContext() {
        return glNoErrorContext;
    }

    public static void setGlNoErrorContext(boolean enabled) {
        glNoErrorContext = enabled;
        save();
    }

    public static boolean isAnimationCulling() {
        return animationCulling;
    }

    public static void setAnimationCulling(boolean enabled) {
        animationCulling = enabled;
        XenoSpriteTracker.setAnimationCullingEnabled(enabled);
        save();
    }

    public static boolean isParticleCulling() {
        return particleCulling;
    }

    public static void setParticleCulling(boolean enabled) {
        particleCulling = enabled;
        save();
    }

    public static boolean isParticleBatching() {
        return particleBatching;
    }

    public static void setParticleBatching(boolean enabled) {
        particleBatching = enabled;
        save();
    }

    public static boolean isFogOcclusion() {
        return fogOcclusion;
    }

    public static void setFogOcclusion(boolean enabled) {
        fogOcclusion = enabled;
        save();
    }

    public static void load() {
        if (!Files.exists(CONFIG_PATH)) {
            return;
        }
        Properties props = new Properties();
        try (InputStream in = Files.newInputStream(CONFIG_PATH)) {
            props.load(in);
            glNoErrorContext = Boolean.parseBoolean(props.getProperty("glNoErrorContext", "true"));
            animationCulling = Boolean.parseBoolean(props.getProperty("animationCulling", "true"));
            particleCulling = Boolean.parseBoolean(props.getProperty("particleCulling", "true"));
            particleBatching = Boolean.parseBoolean(props.getProperty("particleBatching", "true"));
            fogOcclusion = Boolean.parseBoolean(props.getProperty("fogOcclusion", "true"));
            XenoSpriteTracker.setAnimationCullingEnabled(animationCulling);
        } catch (IOException ignored) {
        }
    }

    public static void save() {
        Properties props = new Properties();
        props.setProperty("glNoErrorContext", Boolean.toString(glNoErrorContext));
        props.setProperty("animationCulling", Boolean.toString(animationCulling));
        props.setProperty("particleCulling", Boolean.toString(particleCulling));
        props.setProperty("particleBatching", Boolean.toString(particleBatching));
        props.setProperty("fogOcclusion", Boolean.toString(fogOcclusion));
        try {
            Path parent = CONFIG_PATH.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            try (OutputStream out = Files.newOutputStream(CONFIG_PATH)) {
                props.store(out, "Xeno configuration");
            }
        } catch (IOException ignored) {
        }
    }
}
