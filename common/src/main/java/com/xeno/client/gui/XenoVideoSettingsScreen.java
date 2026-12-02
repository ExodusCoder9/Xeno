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

package com.xeno.client.gui;

import com.mojang.blaze3d.platform.Monitor;
import com.mojang.blaze3d.platform.VideoMode;
import com.mojang.blaze3d.platform.Window;
import com.xeno.client.common.config.XenoConfig;
import com.xeno.client.gui.widget.XenoButton;
import com.xeno.client.gui.widget.XenoScroller;
import com.xeno.client.gui.widget.XenoSlider;
import com.xeno.client.gui.widget.XenoTab;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.Minecraft;
import net.minecraft.client.PreferredGraphicsApi;
import net.minecraft.client.TextureFilteringMethod;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.GraphicsPreset;
import net.minecraft.client.InactivityFpsLimit;
import net.minecraft.client.PrioritizeChunkUpdates;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.util.FormattedCharSequence;
import org.jspecify.annotations.NonNull;

public final class XenoVideoSettingsScreen extends Screen {

    public enum PerformanceImpact {
        LOW("xeno.options.impact.low", 0xFF4ADE80),
        MEDIUM("xeno.options.impact.medium", 0xFFFACC15),
        HIGH("xeno.options.impact.high", 0xFFEF4444);

        private final Component label;
        private final int color;

        PerformanceImpact(String translationKey, int color) {
            this.label = Component.translatable(translationKey);
            this.color = color;
        }

        public Component getText() {
            return this.label;
        }

        public int getColor() {
            return this.color;
        }
    }

    private record OptionEntry(AbstractWidget widget, Component description, PerformanceImpact impact, Component name, java.util.function.BooleanSupplier activeCondition) {
        OptionEntry(AbstractWidget widget, Component description, PerformanceImpact impact, Component name) {
            this(widget, description, impact, name, null);
        }
    }

    private static final Component TITLE = Component.translatable("xeno.options.title");
    private static final int ROW_HEIGHT = 30;

    private final Screen lastScreen;
    private final Options options;

    private int oldMipmaps;
    private int oldAnisotropyBit;
    private TextureFilteringMethod oldTextureFiltering;

    private final List<XenoTab> tabs = new ArrayList<>();
    private int currentTab = 0;

    private final List<OptionEntry> currentTabOptions = new ArrayList<>();
    private final Map<OptionInstance<?>, Object> pendingChanges = new HashMap<>();

    private boolean pendingAnimationCulling;
    private boolean pendingNativeOcclusion;
    private boolean pendingGlNoError;

    private Monitor resolutionMonitor;
    private int pendingResolution = -1;
    private int initialResolution = -1;
    private boolean resolutionEdited = false;

    private XenoScroller scroller;
    private float scrollOffset;
    private float targetScrollOffset;
    private long lastFrameNanos;
    private float activeTabY = 40.0F;
    private float hoverRowY = -1.0F;
    private float hoverRowAlpha = 0.0F;
    private float tooltipAlpha = 0.0F;
    private long warningBannerTime = 0;
    private OptionEntry lastHoveredOption = null;
    private long hoverStartTime = 0;

    public XenoVideoSettingsScreen(Screen lastScreen, Options options) {
        super(TITLE);
        this.lastScreen = lastScreen;
        this.options = options;
        this.oldMipmaps = options.mipmapLevels().get();
        this.oldAnisotropyBit = options.maxAnisotropyBit().get();
        this.oldTextureFiltering = options.textureFiltering().get();
        this.pendingAnimationCulling = XenoConfig.isAnimationCulling();
        this.pendingNativeOcclusion = XenoConfig.isNativeOcclusionCulling();
        this.pendingGlNoError = XenoConfig.isGlNoErrorContext();
    }

    @Override
    protected void init() {
        this.tabs.clear();
        this.scrollOffset = 0;
        this.targetScrollOffset = 0;
        this.lastFrameNanos = System.nanoTime();
        this.activeTabY = 40.0F + this.currentTab * 24.0F;
        this.hoverRowAlpha = 0.0F;
        this.tooltipAlpha = 0.0F;

        Window window = this.minecraft.getWindow();
        this.resolutionMonitor = window.findBestMonitor();
        this.initialResolution = queryInitialResolution();
        if (!this.resolutionEdited) {
            this.pendingResolution = this.initialResolution;
        }

        int tabY = 40;
        String[] tabKeys = {
                "xeno.options.tab.display",
                "xeno.options.tab.quality",
                "xeno.options.tab.performance",
                "xeno.options.tab.preferences",
                "xeno.options.tab.advanced"
        };
        for (int i = 0; i < tabKeys.length; i++) {
            final int tabIndex = i;
            XenoTab tab = new XenoTab(0, tabY, 110, 20, Component.translatable(tabKeys[i]), this.currentTab == i, _ -> {
                if (this.currentTab != tabIndex) {
                    this.currentTab = tabIndex;
                    this.scrollOffset = 0;
                    if (this.scroller != null) {
                        this.scroller.setScrollAmount(0);
                    }
                    this.rebuildWidgets();
                }
            }) {
                @Override
                protected void extractContents(@NonNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
                    int x = this.getX();
                    int y = this.getY();
                    int w = this.getWidth();
                    int h = this.getHeight();
                    boolean hovered = this.isHoveredOrFocused();

                    int textColor;

                    if (this.isSelected()) {
                        graphics.fillGradient(x + 4, y, x + w - 4, y + h, 0x208B5CF6, 0x108B5CF6);
                        textColor = 0xFFFFFFFF;
                    } else if (hovered) {
                        graphics.fill(x + 4, y, x + w - 4, y + h, 0x12FFFFFF);
                        textColor = 0xFFF4F4F5;
                    } else {
                        textColor = 0xFFA1A1AA;
                    }

                    graphics.text(
                            Minecraft.getInstance().font,
                            this.getMessage(),
                            x + 12,
                            y + (h - 8) / 2,
                            textColor
                    );
                }
            };
            this.tabs.add(tab);
            this.addRenderableWidget(tab);
            tabY += 24;
        }

        populateOptionsForTab(this.currentTab);

        this.scroller = XenoScroller.vertical(
                this.width - 12, 40,
                this.height - 40 - 35
        );
        this.addRenderableWidget(this.scroller);

        int applyX = this.width - 30 - 120;
        this.addRenderableWidget(new XenoButton(applyX, this.height - 30, 120, 20, Component.translatable("xeno.options.apply"), _ -> this.applyOptions()) {
            @Override
            protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
                int x = this.getX();
                int y = this.getY();
                int w = this.getWidth();
                int h = this.getHeight();
                boolean hovered = this.isHoveredOrFocused();

                int topColor = hovered ? 0x558B5CF6 : 0x368B5CF6;
                int botColor = hovered ? 0x407C3AED : 0x246D28D9;
                int borderColor = hovered ? 0xAA8B5CF6 : 0x558B5CF6;

                graphics.fillGradient(x, y, x + w, y + h, topColor, botColor);
                graphics.fill(x + 1, y + 1, x + w - 1, y + 2, 0x24FFFFFF);
                graphics.outline(x, y, w, h, borderColor);

                int textColor = hovered ? 0xFFFFFFFF : 0xFFE4E4E7;
                graphics.centeredText(
                        Minecraft.getInstance().font,
                        this.getMessage(),
                        x + w / 2,
                        y + (h - 8) / 2,
                        textColor
                );
            }
        });

        updateScrollerRange();
        updateWidgetPositions();
    }

    private int queryInitialResolution() {
        if (this.resolutionMonitor == null) {
            return -1;
        }
        Window window = this.minecraft.getWindow();
        Optional<VideoMode> preferred = window.getPreferredFullscreenVideoMode();
        return preferred.map(this.resolutionMonitor::indexOfMode).orElse(-1);
    }

    @SuppressWarnings("unchecked")
    private <T> T getOptionValue(OptionInstance<T> option) {
        if (this.pendingChanges.containsKey(option)) {
            return (T) this.pendingChanges.get(option);
        }
        return option.get();
    }

    private void markOptionChanged(OptionInstance<?> option, Object value) {
        this.pendingChanges.put(option, value);
        if (isPresetControlledOption(option)) {
            setGraphicsPresetToCustom();
        }
    }

    private boolean isPresetControlledOption(OptionInstance<?> option) {
        return option == this.options.biomeBlendRadius()
                || option == this.options.renderDistance()
                || option == this.options.simulationDistance()
                || option == this.options.ambientOcclusion()
                || option == this.options.cloudStatus()
                || option == this.options.particles()
                || option == this.options.mipmapLevels()
                || option == this.options.entityShadows()
                || option == this.options.entityDistanceScaling()
                || option == this.options.cloudRange()
                || option == this.options.cutoutLeaves()
                || option == this.options.improvedTransparency()
                || option == this.options.weatherRadius()
                || option == this.options.maxAnisotropyBit()
                || option == this.options.textureFiltering();
    }

    private void setGraphicsPresetToCustom() {
        this.pendingChanges.put(this.options.graphicsPreset(), GraphicsPreset.CUSTOM);
    }

    private void applyPresetToPending(GraphicsPreset preset) {
        if (preset == GraphicsPreset.CUSTOM) return;

        this.pendingChanges.put(this.options.graphicsPreset(), preset);

        if (preset == GraphicsPreset.FAST) {
            this.pendingChanges.put(this.options.biomeBlendRadius(), 1);
            this.pendingChanges.put(this.options.renderDistance(), 8);
            this.pendingChanges.put(this.options.simulationDistance(), 6);
            this.pendingChanges.put(this.options.ambientOcclusion(), false);
            this.pendingChanges.put(this.options.cloudStatus(), CloudStatus.FAST);
            this.pendingChanges.put(this.options.particles(), ParticleStatus.DECREASED);
            this.pendingChanges.put(this.options.mipmapLevels(), 2);
            this.pendingChanges.put(this.options.entityShadows(), false);
            this.pendingChanges.put(this.options.entityDistanceScaling(), 0.75);
            this.pendingChanges.put(this.options.cloudRange(), 32);
            this.pendingChanges.put(this.options.cutoutLeaves(), false);
            this.pendingChanges.put(this.options.improvedTransparency(), false);
            this.pendingChanges.put(this.options.weatherRadius(), 5);
            this.pendingChanges.put(this.options.maxAnisotropyBit(), 1);
            this.pendingChanges.put(this.options.textureFiltering(), TextureFilteringMethod.NONE);
        } else if (preset == GraphicsPreset.FANCY) {
            this.pendingChanges.put(this.options.biomeBlendRadius(), 2);
            this.pendingChanges.put(this.options.renderDistance(), 16);
            this.pendingChanges.put(this.options.simulationDistance(), 12);
            this.pendingChanges.put(this.options.ambientOcclusion(), true);
            this.pendingChanges.put(this.options.cloudStatus(), CloudStatus.FANCY);
            this.pendingChanges.put(this.options.particles(), ParticleStatus.ALL);
            this.pendingChanges.put(this.options.mipmapLevels(), 4);
            this.pendingChanges.put(this.options.entityShadows(), true);
            this.pendingChanges.put(this.options.entityDistanceScaling(), 1.0);
            this.pendingChanges.put(this.options.cloudRange(), 64);
            this.pendingChanges.put(this.options.cutoutLeaves(), true);
            this.pendingChanges.put(this.options.improvedTransparency(), false);
            this.pendingChanges.put(this.options.weatherRadius(), 10);
            this.pendingChanges.put(this.options.maxAnisotropyBit(), 1);
            this.pendingChanges.put(this.options.textureFiltering(), TextureFilteringMethod.RGSS);
        } else if (preset == GraphicsPreset.FABULOUS) {
            this.pendingChanges.put(this.options.biomeBlendRadius(), 2);
            this.pendingChanges.put(this.options.renderDistance(), 32);
            this.pendingChanges.put(this.options.simulationDistance(), 12);
            this.pendingChanges.put(this.options.ambientOcclusion(), true);
            this.pendingChanges.put(this.options.cloudStatus(), CloudStatus.FANCY);
            this.pendingChanges.put(this.options.particles(), ParticleStatus.ALL);
            this.pendingChanges.put(this.options.mipmapLevels(), 4);
            this.pendingChanges.put(this.options.entityShadows(), true);
            this.pendingChanges.put(this.options.entityDistanceScaling(), 1.25);
            this.pendingChanges.put(this.options.cloudRange(), 128);
            this.pendingChanges.put(this.options.cutoutLeaves(), true);
            this.pendingChanges.put(this.options.improvedTransparency(), true);
            this.pendingChanges.put(this.options.weatherRadius(), 10);
            this.pendingChanges.put(this.options.maxAnisotropyBit(), 2);
            this.pendingChanges.put(this.options.textureFiltering(), TextureFilteringMethod.ANISOTROPIC);
        }

        this.rebuildWidgets();
    }

    private void populateOptionsForTab(int tabIndex) {
        this.currentTabOptions.clear();

        if (tabIndex == 0) {
            addCycle(this.options.preferredGraphicsBackend(), "graphics_api", PerformanceImpact.HIGH);
            addResolution();
            addDoubleSlider(this.options.gamma(), "brightness", 0.0, 1.0, PerformanceImpact.LOW);
            addCycle(this.options.guiScale(), "gui_scale", PerformanceImpact.LOW);
            addToggle(this.options.fullscreen(), "fullscreen", PerformanceImpact.LOW);
            addToggle(this.options.exclusiveFullscreen(), "exclusive_fullscreen", PerformanceImpact.LOW);
            addToggle(this.options.enableVsync(), "vsync", PerformanceImpact.LOW);
            addSlider(this.options.framerateLimit(), "fps_limit", 10, 260, PerformanceImpact.LOW);

        } else if (tabIndex == 1) {
            addCycle(this.options.graphicsPreset(), "graphics", PerformanceImpact.HIGH);
            addToggle(this.options.ambientOcclusion(), "smooth_lighting", PerformanceImpact.MEDIUM);
            addCycle(this.options.cloudStatus(), "clouds", PerformanceImpact.LOW);
            addSlider(this.options.cloudRange(), "cloud_distance", 2, 128, PerformanceImpact.LOW);
            addCycle(this.options.biomeBlendRadius(), "biome_blend", PerformanceImpact.MEDIUM);
            addCycle(this.options.particles(), "particles", PerformanceImpact.MEDIUM);
            addCycle(this.options.mipmapLevels(), "mipmap", PerformanceImpact.LOW);
            addToggle(this.options.cutoutLeaves(), "cutout_leaves", PerformanceImpact.MEDIUM);
            addToggle(this.options.improvedTransparency(), "improved_transparency", PerformanceImpact.HIGH);
            addToggle(this.options.vignette(), "vignette", PerformanceImpact.LOW);
            addToggle(this.options.entityShadows(), "entity_shadows", PerformanceImpact.LOW);
            addSlider(this.options.weatherRadius(), "weather_radius", 3, 10, PerformanceImpact.MEDIUM);

        } else if (tabIndex == 2) {
            addSlider(this.options.renderDistance(), "render_distance", 2, 32, PerformanceImpact.HIGH);
            addSlider(this.options.simulationDistance(), "simulation_distance", 5, 32, PerformanceImpact.HIGH);
            addDoubleToggle(this.options.chunkSectionFadeInTime(), "chunk_fade_time", PerformanceImpact.LOW);
            addDoubleSlider(this.options.entityDistanceScaling(), "entity_distance", 0.5, 5.0, PerformanceImpact.HIGH);
            addCycle(this.options.prioritizeChunkUpdates(), "priority_chunk_updates", PerformanceImpact.MEDIUM);
            addCycle(this.options.inactivityFpsLimit(), "inactivity_fps_limit", PerformanceImpact.LOW);
            addDirectToggle(
                    "animate_only_visible_textures",
                    PerformanceImpact.MEDIUM,
                    () -> this.pendingAnimationCulling,
                    val -> this.pendingAnimationCulling = val
            );
            addDirectToggle(
                    "native_occlusion_culling",
                    PerformanceImpact.HIGH,
                    () -> this.pendingNativeOcclusion,
                    val -> this.pendingNativeOcclusion = val
            );
            addDirectToggle(
                    "gl_no_error",
                    PerformanceImpact.LOW,
                    () -> this.pendingGlNoError,
                    val -> this.pendingGlNoError = val,
                    () -> getOptionValue(this.options.preferredGraphicsBackend()) != PreferredGraphicsApi.VULKAN
            );

        } else if (tabIndex == 3) {
            addCycle(this.options.attackIndicator(), "attack_indicator", PerformanceImpact.LOW);
            addToggle(this.options.showAutosaveIndicator(), "autosave_indicator", PerformanceImpact.LOW);

        } else if (tabIndex == 4) {
            addCycle(this.options.textureFiltering(), "texture_filtering", PerformanceImpact.MEDIUM);
            addCycle(this.options.maxAnisotropyBit(), "anisotropic_value", PerformanceImpact.MEDIUM);
            addSlider(this.options.menuBackgroundBlurriness(), "menu_background_blurriness", 0, 10, PerformanceImpact.LOW);
        }
    }

    private Component getResolutionText() {
        if (this.resolutionMonitor == null) {
            return Component.translatable("xeno.options.value.unavailable");
        }
        if (this.pendingResolution == -1) {
            return Component.translatable("xeno.options.value.current");
        }
        VideoMode mode = this.resolutionMonitor.mode(this.pendingResolution);
        return Component.literal(mode.getWidth() + " x " + mode.getHeight());
    }

    private void addResolution() {
        if (this.resolutionMonitor == null) {
            return;
        }
        int maxMode = this.resolutionMonitor.modeCount() - 1;
        int index = this.currentTabOptions.size();
        int y = 40 + index * ROW_HEIGHT;

        double sliderValue = maxMode >= 0 ? (double) (this.pendingResolution + 1) / (maxMode + 1) : 0.0;
        Component msg = getResolutionText();

        XenoSlider slider = new XenoSlider(0, y, 80, 20, msg, sliderValue, s -> {
            if (maxMode >= 0) {
                int raw = (int) Math.round(s.getDoubleValue() * (maxMode + 1)) - 1;
                if (raw < -1) {
                    raw = -1;
                }
                if (raw > maxMode) {
                    raw = maxMode;
                }
                this.pendingResolution = raw;
                this.resolutionEdited = true;
                s.setMessage(getResolutionText());
            }
        }) {
            @Override
            protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
                drawOptionSlider(graphics, this);
            }
        };

        this.addRenderableWidget(slider);
        this.currentTabOptions.add(new OptionEntry(
                slider,
                Component.translatable("xeno.options.resolution.desc"),
                PerformanceImpact.LOW,
                Component.translatable("xeno.options.resolution")
        ));
    }

    private void addSlider(OptionInstance<Integer> option, String key, int min, int max, PerformanceImpact impact) {
        int index = this.currentTabOptions.size();
        int y = 40 + index * ROW_HEIGHT;
        int current = getOptionValue(option);

        boolean isSimDist = option == this.options.simulationDistance();
        boolean isFpsLimit = option == this.options.framerateLimit();
        boolean isWeather = option == this.options.weatherRadius();

        if (isSimDist && current < 5) {
            current = 5;
        }
        if (isFpsLimit && current > 250) {
            current = 260;
        }
        if (isWeather && current < 3) {
            current = 10;
        }

        double sliderValue;
        if (isFpsLimit) {
            if (current >= 260) {
                sliderValue = 1.0;
            } else {
                sliderValue = (double) (current - 10) / 250.0;
            }
        } else {
            sliderValue = max > min ? (double) (current - min) / (max - min) : 0.0;
        }

        Component msg = getSliderValueText(option, current);

        XenoSlider slider = new XenoSlider(0, y, 80, 20, msg, sliderValue, s -> {
            int value;
            if (isFpsLimit) {
                int rawValue = 10 + (int) Math.round(s.getDoubleValue() * 250);
                value = ((rawValue + 5) / 10) * 10;
                if (value > 250) {
                    value = 260;
                }
            } else {
                value = min + (int) Math.round(s.getDoubleValue() * (max - min));
                if (isSimDist && value < 5) {
                    value = 5;
                }
                if (isWeather && value < 3) {
                    value = 3;
                }
            }
            markOptionChanged(option, value);
            s.setMessage(getSliderValueText(option, value));
        }) {
            @Override
            protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
                drawOptionSlider(graphics, this);
            }
        };

        this.addRenderableWidget(slider);
        this.currentTabOptions.add(new OptionEntry(slider, Component.translatable("xeno.options." + key + ".desc"), impact, Component.translatable("xeno.options." + key)));
    }

    private void addDoubleSlider(OptionInstance<Double> option, String key, double min, double max, PerformanceImpact impact) {
        int index = this.currentTabOptions.size();
        int y = 40 + index * ROW_HEIGHT;
        boolean isGamma = option == this.options.gamma();
        double current = getOptionValue(option);

        double sliderValue = (current - min) / (max - min);
        Component msg = isGamma ? getOptionValueText(option, current) : Component.literal(Math.round(current * 100) + "%");

        XenoSlider slider = new XenoSlider(0, y, 80, 20, msg, sliderValue, s -> {
            double rawVal = min + s.getDoubleValue() * (max - min);
            double value = isGamma ? Math.round(rawVal * 100.0) / 100.0 : Math.round(rawVal * 4.0) / 4.0;
            value = Math.clamp(value, min, max);
            markOptionChanged(option, value);
            s.setMessage(isGamma ? getOptionValueText(option, value) : Component.literal(Math.round(value * 100) + "%"));
        }) {
            @Override
            protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
                drawOptionSlider(graphics, this);
            }
        };

        this.addRenderableWidget(slider);
        this.currentTabOptions.add(new OptionEntry(slider, Component.translatable("xeno.options." + key + ".desc"), impact, Component.translatable("xeno.options." + key)));
    }

    private void addDoubleToggle(OptionInstance<Double> option, String key, PerformanceImpact impact) {
        int index = this.currentTabOptions.size();
        int y = 40 + index * ROW_HEIGHT;
        double current = getOptionValue(option);
        Component msg = getOptionValueText(option, current);

        XenoButton button = new XenoButton(0, y, 120, 20, msg, btn -> {
            double val = getOptionValue(option);
            double nextVal = val > 0.0 ? 0.0 : 0.75;
            markOptionChanged(option, nextVal);
            btn.setMessage(getOptionValueText(option, nextVal));
        }) {
            @Override
            protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
                int x = this.getX();
                int y = this.getY();
                int w = this.getWidth();
                int h = this.getHeight();
                boolean hovered = this.isHoveredOrFocused();

                int textColor = hovered ? 0xFFFFFFFF : 0xFF8B5CF6;
                graphics.text(
                        Minecraft.getInstance().font,
                        this.getMessage(),
                        x + w - Minecraft.getInstance().font.width(this.getMessage()) - 6,
                        y + (h - 8) / 2,
                        textColor
                );
            }
        };

        this.addRenderableWidget(button);
        this.currentTabOptions.add(new OptionEntry(button, Component.translatable("xeno.options." + key + ".desc"), impact, Component.translatable("xeno.options." + key)));
    }

    private void addDirectToggle(
            String key,
            PerformanceImpact impact,
            java.util.function.BooleanSupplier getter,
            java.util.function.Consumer<Boolean> setter
    ) {
        addDirectToggle(key, impact, getter, setter, null);
    }

    private void addDirectToggle(
            String key,
            PerformanceImpact impact,
            java.util.function.BooleanSupplier getter,
            java.util.function.Consumer<Boolean> setter,
            java.util.function.BooleanSupplier activeCondition
    ) {
        int index = this.currentTabOptions.size();
        int y = 40 + index * ROW_HEIGHT;
        boolean current = getter.getAsBoolean();
        Component msg = Component.translatable(current ? "xeno.options.value.on" : "xeno.options.value.off");

        XenoButton button = new XenoButton(0, y, 120, 20, msg, btn -> {
            boolean next = !getter.getAsBoolean();
            setter.accept(next);
            btn.setMessage(Component.translatable(next ? "xeno.options.value.on" : "xeno.options.value.off"));
        }) {
            @Override
            protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
                int x = this.getX();
                int y = this.getY();
                int w = this.getWidth();
                int h = this.getHeight();
                boolean hovered = this.isHoveredOrFocused();

                int textColor = !this.active ? 0xFF6B7280 : (hovered ? 0xFFFFFFFF : 0xFF8B5CF6);
                graphics.text(
                        Minecraft.getInstance().font,
                        this.getMessage(),
                        x + w - Minecraft.getInstance().font.width(this.getMessage()) - 6,
                        y + (h - 8) / 2,
                        textColor
                );
            }
        };

        this.addRenderableWidget(button);
        this.currentTabOptions.add(new OptionEntry(button, Component.translatable("xeno.options." + key + ".desc"), impact, Component.translatable("xeno.options." + key), activeCondition));
    }

    private void addToggle(OptionInstance<Boolean> option, String key, PerformanceImpact impact) {
        int index = this.currentTabOptions.size();
        int y = 40 + index * ROW_HEIGHT;
        boolean current = getOptionValue(option);
        Component msg = getOptionValueText(option, current);

        XenoButton button = new XenoButton(0, y, 120, 20, msg, btn -> {
            boolean val = getOptionValue(option);
            markOptionChanged(option, !val);
            btn.setMessage(getOptionValueText(option, !val));
        }) {
            @Override
            protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
                int x = this.getX();
                int y = this.getY();
                int w = this.getWidth();
                int h = this.getHeight();
                boolean hovered = this.isHoveredOrFocused();

                int textColor = hovered ? 0xFFFFFFFF : 0xFF8B5CF6;
                graphics.text(
                        Minecraft.getInstance().font,
                        this.getMessage(),
                        x + w - Minecraft.getInstance().font.width(this.getMessage()) - 6,
                        y + (h - 8) / 2,
                        textColor
                );
            }
        };

        this.addRenderableWidget(button);
        this.currentTabOptions.add(new OptionEntry(button, Component.translatable("xeno.options." + key + ".desc"), impact, Component.translatable("xeno.options." + key)));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void addCycle(OptionInstance option, String key, PerformanceImpact impact) {
        int index = this.currentTabOptions.size();
        int y = 40 + index * ROW_HEIGHT;
        Object current = getOptionValue(option);

        Component msg = getOptionValueText(option, current);

        XenoButton button = new XenoButton(0, y, 120, 20, msg, btn -> {
            Object val = getOptionValue(option);
            Object nextVal;
            switch (val) {
                case Enum<?> anEnum -> {
                    Object[] constants = val.getClass().getEnumConstants();
                    int next = (anEnum.ordinal() + 1) % constants.length;
                    nextVal = constants[next];
                    if (nextVal == GraphicsPreset.CUSTOM) {
                        nextVal = GraphicsPreset.FAST;
                    }
                }
                case Boolean b -> nextVal = !b;
                case Integer intVal -> {
                    if (option == this.options.biomeBlendRadius()) {
                        nextVal = (intVal + 1) % 8;
                    } else if (option == this.options.maxAnisotropyBit()) {
                        if (option.values() instanceof OptionInstance.IntRangeBase range) {
                            nextVal = intVal >= range.maxInclusive() ? range.minInclusive() : intVal + 1;
                        } else {
                            nextVal = (intVal + 1) % 4;
                        }
                    } else if (option == this.options.mipmapLevels()) {
                        nextVal = (intVal + 1) % 5;
                    } else if (option == this.options.guiScale()) {
                        int maxScale = Math.max(1, this.minecraft.getWindow().calculateScale(0, this.minecraft.isEnforceUnicode()));
                        nextVal = intVal >= maxScale ? 0 : intVal + 1;
                    } else {
                        nextVal = intVal + 1;
                    }
                }
                case null, default -> nextVal = val;
            }

            if (option == this.options.graphicsPreset()) {
                applyPresetToPending((GraphicsPreset) nextVal);
            } else {
                markOptionChanged(option, nextVal);
                btn.setMessage(getOptionValueText(option, nextVal));
            }
        }) {
            @Override
            protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
                int x = this.getX();
                int y = this.getY();
                int w = this.getWidth();
                int h = this.getHeight();
                boolean hovered = this.isHoveredOrFocused();

                int textColor = hovered ? 0xFFFFFFFF : 0xFFD8B4FE;
                graphics.text(
                        Minecraft.getInstance().font,
                        this.getMessage(),
                        x + w - Minecraft.getInstance().font.width(this.getMessage()) - 6,
                        y + (h - 8) / 2,
                        textColor
                );
            }
        };

        this.addRenderableWidget(button);
        this.currentTabOptions.add(new OptionEntry(button, Component.translatable("xeno.options." + key + ".desc"), impact, Component.translatable("xeno.options." + key)));
    }

    private Component getOptionValueText(OptionInstance<?> option, Object value) {
        if (option == this.options.chunkSectionFadeInTime()) {
            return Component.translatable((Double) value > 0.0 ? "xeno.options.value.on" : "xeno.options.value.off");
        }
        if (value instanceof Boolean) {
            return Component.translatable((Boolean) value ? "xeno.options.value.on" : "xeno.options.value.off");
        }
        if (option == this.options.gamma()) {
            int progress = (int) (((Double) value) * 100.0);
            if (progress == 0) {
                return Component.translatable("xeno.options.value.moody");
            } else if (progress == 50) {
                return Component.translatable("xeno.options.value.default");
            } else if (progress == 100) {
                return Component.translatable("xeno.options.value.bright");
            }
            return Component.literal(String.valueOf(progress));
        }
        if (value instanceof PreferredGraphicsApi) {
            return ((PreferredGraphicsApi) value).caption();
        }
        if (value instanceof TextureFilteringMethod) {
            if (value == TextureFilteringMethod.NONE) return Component.translatable("xeno.options.value.none");
            if (value == TextureFilteringMethod.RGSS) return Component.translatable("xeno.options.value.rgss");
            if (value == TextureFilteringMethod.ANISOTROPIC) return Component.translatable("xeno.options.value.anisotropic");
        }
        if (value instanceof AttackIndicatorStatus) {
            switch (value) {
                case AttackIndicatorStatus.OFF -> {
                    return Component.translatable("xeno.options.value.off");
                }
                case AttackIndicatorStatus.CROSSHAIR -> {
                    return Component.translatable("xeno.options.value.crosshair");
                }
                case AttackIndicatorStatus.HOTBAR -> {
                    return Component.translatable("xeno.options.value.hotbar");
                }
                default -> throw new IllegalStateException("Unexpected value: " + value);
            }
        }
        if (value instanceof InactivityFpsLimit) {
            return ((InactivityFpsLimit) value).caption();
        }
        if (value instanceof PrioritizeChunkUpdates) {
            return ((PrioritizeChunkUpdates) value).caption();
        }
        if (value instanceof Enum<?>) {
            return Component.literal(capitalize(((Enum<?>) value).name()));
        }
        if (value instanceof Integer) {
            int val = (Integer) value;
            if (option == this.options.biomeBlendRadius()) {
                return val == 0
                        ? Component.translatable("xeno.options.value.off")
                        : Component.literal((val * 2 + 1) + "x" + (val * 2 + 1));
            }
            if (option == this.options.maxAnisotropyBit()) {
                return Component.literal((1 << val) + "x");
            }
            if (option == this.options.mipmapLevels()) {
                return val == 0 ? Component.translatable("xeno.options.value.off_title") : Component.literal(val + "x");
            }
            if (option == this.options.guiScale()) {
                return val == 0 ? Component.translatable("xeno.options.value.auto") : Component.literal(val + "x");
            }
            return Component.literal(String.valueOf(val));
        }
        return Component.literal(value.toString());
    }

    private Component getSliderValueText(OptionInstance<Integer> option, int value) {
        if (option == this.options.framerateLimit() && value == 260) {
            return Component.translatable("xeno.options.value.unlimited");
        }
        if (option == this.options.renderDistance()
                || option == this.options.simulationDistance()
                || option == this.options.cloudRange()) {
            return Component.translatable("xeno.options.value.chunks", value);
        }
        if (option == this.options.weatherRadius()) {
            return Component.translatable("xeno.options.value.blocks", value);
        }
        return Component.literal(String.valueOf(value));
    }

    private static String capitalize(String s) {
        if (s == null || s.isEmpty()) return s;
        return Character.toUpperCase(s.charAt(0)) + s.substring(1).toLowerCase();
    }

    private void applyOptions() {
        boolean restartWantedBefore = this.options.isRestartRequiredToApplyVideoSettings();

        boolean backendChanged = false;
        if (this.pendingChanges.containsKey(this.options.preferredGraphicsBackend())) {
            Object newVal = this.pendingChanges.get(this.options.preferredGraphicsBackend());
            if (newVal != this.options.preferredGraphicsBackend().get()) {
                backendChanged = true;
            }
        }

        boolean fullscreenChanged = this.pendingChanges.containsKey(this.options.fullscreen())
                || this.pendingChanges.containsKey(this.options.exclusiveFullscreen());
        boolean resolutionChanged = this.resolutionMonitor != null && this.pendingResolution != this.initialResolution;

        boolean glNoErrorChanged = this.pendingGlNoError != XenoConfig.isGlNoErrorContext();
        if (this.pendingAnimationCulling != XenoConfig.isAnimationCulling()) {
            XenoConfig.setAnimationCulling(this.pendingAnimationCulling);
        }
        if (this.pendingNativeOcclusion != XenoConfig.isNativeOcclusionCulling()) {
            XenoConfig.setNativeOcclusionCulling(this.pendingNativeOcclusion);
        }
        if (glNoErrorChanged) {
            XenoConfig.setGlNoErrorContext(this.pendingGlNoError);
        }

        for (Map.Entry<OptionInstance<?>, Object> entry : this.pendingChanges.entrySet()) {
            OptionInstance option = entry.getKey();
            Object value = entry.getValue();
            option.set(value);
        }

        this.pendingChanges.clear();
        this.minecraft.options.save();

        if (resolutionChanged) {
            Window window = this.minecraft.getWindow();
            window.setPreferredFullscreenVideoMode(
                    this.pendingResolution == -1
                            ? Optional.empty()
                            : Optional.of(this.resolutionMonitor.mode(this.pendingResolution))
            );
            this.initialResolution = this.pendingResolution;
        }
        this.resolutionEdited = false;
        if (resolutionChanged || fullscreenChanged) {
            this.minecraft.getWindow().changeFullscreenVideoMode();
        }

        int currentMip = this.options.mipmapLevels().get();
        int currentAniso = this.options.maxAnisotropyBit().get();
        TextureFilteringMethod currentFilter = this.options.textureFiltering().get();

        if (currentMip != this.oldMipmaps || currentAniso != this.oldAnisotropyBit || currentFilter != this.oldTextureFiltering) {
            this.oldMipmaps = currentMip;
            this.oldAnisotropyBit = currentAniso;
            this.oldTextureFiltering = currentFilter;
            this.minecraft.updateMaxMipLevel(currentMip);
            this.minecraft.delayTextureReload();
        }

        boolean restartWantedAfter = this.options.isRestartRequiredToApplyVideoSettings();
        if (backendChanged || glNoErrorChanged || (!restartWantedBefore && restartWantedAfter)) {
            this.warningBannerTime = System.currentTimeMillis() + 5000;
        }
    }

    private void updateScrollerRange() {
        float contentHeight = this.currentTabOptions.size() * ROW_HEIGHT;
        float visibleHeight = this.height - 40 - 35;
        this.scroller.setScrollRange(contentHeight, visibleHeight);
    }

    private void updateWidgetPositions() {
        int visibleMinY = 40;
        int visibleMaxY = this.height - 35;

        for (int i = 0; i < this.currentTabOptions.size(); i++) {
            OptionEntry entry = this.currentTabOptions.get(i);
            AbstractWidget widget = entry.widget();

            int yPos = 40 + i * ROW_HEIGHT - (int) this.scrollOffset;
            int controlHeight = widget.getHeight();

            int widgetX = (widget instanceof XenoSlider) ? (this.width - 30 - 80) : (this.width - 30 - 120);
            int widgetY = yPos + (ROW_HEIGHT - controlHeight) / 2;

            boolean inBounds = (yPos >= visibleMinY - 2 && yPos + ROW_HEIGHT <= visibleMaxY + 2);
            widget.visible = inBounds;
            widget.active = inBounds && (entry.activeCondition() == null || entry.activeCondition().getAsBoolean());
            if (inBounds) {
                widget.setPosition(widgetX, widgetY);
            }
        }
    }

    private OptionEntry findHoveredOption(double mouseX, double mouseY) {
        int visibleMinY = 40;
        int visibleMaxY = this.height - 35;

        for (int i = 0; i < this.currentTabOptions.size(); i++) {
            OptionEntry entry = this.currentTabOptions.get(i);
            int yPos = 40 + i * ROW_HEIGHT - (int) this.scrollOffset;

            if (yPos >= visibleMinY - 2 && yPos + ROW_HEIGHT <= visibleMaxY + 2) {
                if (mouseX >= 130 && mouseX <= this.width - 30 && mouseY >= yPos && mouseY <= yPos + ROW_HEIGHT - 2) {
                    return entry;
                }
            }
        }
        return null;
    }

    @Override
    public void extractBackground(@NonNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (this.minecraft.level == null) {
            this.extractPanorama(graphics, partialTick);
        }
        graphics.blurBeforeThisStratum();
        graphics.fillGradient(0, 0, this.width, this.height, 0x8A08080D, 0xAE0D0C14);
        graphics.fillGradient(0, 0, this.width, 40, 0x168B5CF6, 0x008B5CF6);
    }

    private static int withAlpha(int rgb, float alpha) {
        int a = Math.max(0, Math.min(255, Math.round(alpha * 255.0F)));
        return (a << 24) | (rgb & 0x00FFFFFF);
    }

    private static void drawOptionSlider(GuiGraphicsExtractor graphics, XenoSlider slider) {
        int x = slider.getX();
        int y = slider.getY();
        int w = slider.getWidth();
        int h = slider.getHeight();
        boolean hovered = slider.isHoveredOrFocused();
        int trackY = y + h / 2 - 2;

        graphics.fill(x, trackY, x + w, trackY + 4, 0x5512121A);
        graphics.outline(x, trackY, w, 4, 0x22FFFFFF);

        int handleWidth = 6;
        int fillEnd = x + (int) (slider.getDoubleValue() * (w - handleWidth)) + handleWidth / 2;
        if (fillEnd > x + 1) {
            graphics.fillGradient(x + 1, trackY + 1, fillEnd, trackY + 3, 0xAA8B5CF6, 0x777C3AED);
        }

        int handleX = x + (int) (slider.getDoubleValue() * (w - handleWidth));
        int handleY = y + 3;
        int handleH = h - 6;
        graphics.fill(handleX, handleY, handleX + handleWidth, handleY + handleH, hovered ? 0xFFFFFFFF : 0xFFE4E4E7);
        graphics.outline(handleX, handleY, handleWidth, handleH, hovered ? 0xFFC084FC : 0x668B5CF6);
    }

    @Override
    public void extractRenderState(@NonNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        long nowNanos = System.nanoTime();
        float dt = this.lastFrameNanos == 0L ? 0.016F : Math.min(0.05F, (nowNanos - this.lastFrameNanos) * 1.0E-9F);
        this.lastFrameNanos = nowNanos;
        float smooth = 1.0F - (float) Math.exp(-dt * 18.0F);
        float fastSmooth = 1.0F - (float) Math.exp(-dt * 24.0F);

        if (this.scroller != null) {
            this.targetScrollOffset = this.scroller.getScrollAmount();
        }
        this.scrollOffset += (this.targetScrollOffset - this.scrollOffset) * smooth;

        float targetTabY = 40.0F + this.currentTab * 24.0F;
        this.activeTabY += (targetTabY - this.activeTabY) * smooth;

        updateWidgetPositions();

        graphics.fillGradient(0, 0, 112, this.height, 0xBE07070B, 0xCC0B0B11);
        graphics.fill(112, 0, 113, this.height, 0x1EFFFFFF);
        graphics.text(this.font, Component.literal("XENO"), 14, 14, 0xFFF4F4F5);
        graphics.fill(14, 25, 34, 26, 0xAA8B5CF6);
        graphics.fill(34, 25, 98, 26, 0x18FFFFFF);

        int tabBarY = Math.round(this.activeTabY);
        graphics.fill(4, tabBarY + 2, 6, tabBarY + 18, 0xFF8B5CF6);

        int panelLeft = 124;
        int panelTop = 36;
        int panelRight = this.width - 20;
        int panelBottom = this.height - 34;
        graphics.fillGradient(panelLeft, panelTop, panelRight, panelBottom, 0x550A0A10, 0x700E0D15);
        graphics.fill(panelLeft + 1, panelTop + 1, panelRight - 1, panelTop + 2, 0x1AFFFFFF);
        graphics.outline(panelLeft, panelTop, panelRight - panelLeft, panelBottom - panelTop, 0x20FFFFFF);

        graphics.text(this.font, this.getTitle(), 130, 14, 0xFFF4F4F5);

        int visibleMinY = 40;
        int visibleMaxY = this.height - 35;

        OptionEntry hovered = findHoveredOption(mouseX, mouseY);
        int hoveredIndex = hovered != null ? this.currentTabOptions.indexOf(hovered) : -1;
        if (hoveredIndex >= 0) {
            float targetHoverY = 40.0F + hoveredIndex * ROW_HEIGHT - this.scrollOffset;
            if (this.hoverRowY < 0.0F || this.hoverRowAlpha < 0.02F) {
                this.hoverRowY = targetHoverY;
            } else {
                this.hoverRowY += (targetHoverY - this.hoverRowY) * fastSmooth;
            }
            this.hoverRowAlpha += (1.0F - this.hoverRowAlpha) * fastSmooth;
        } else {
            this.hoverRowAlpha += (0.0F - this.hoverRowAlpha) * fastSmooth;
        }

        if (this.hoverRowAlpha > 0.01F) {
            int hy = Math.round(this.hoverRowY);
            if (hy + ROW_HEIGHT > visibleMinY && hy < visibleMaxY) {
                graphics.fillGradient(128, hy, this.width - 24, hy + ROW_HEIGHT - 2,
                        withAlpha(0x8B5CF6, 0.14F * this.hoverRowAlpha),
                        withAlpha(0xFFFFFF, 0.05F * this.hoverRowAlpha));
                graphics.fill(128, hy + 2, 130, hy + ROW_HEIGHT - 4, withAlpha(0x8B5CF6, 0.85F * this.hoverRowAlpha));
                graphics.outline(128, hy, this.width - 24 - 128, ROW_HEIGHT - 2, withAlpha(0xFFFFFF, 0.14F * this.hoverRowAlpha));
            }
        }

        for (int i = 0; i < this.currentTabOptions.size(); i++) {
            OptionEntry entry = this.currentTabOptions.get(i);
            int yPos = 40 + i * ROW_HEIGHT - (int) this.scrollOffset;

            if (yPos >= visibleMinY - 2 && yPos + ROW_HEIGHT <= visibleMaxY + 2) {
                if ((i & 1) == 0) {
                    graphics.fill(128, yPos, this.width - 24, yPos + ROW_HEIGHT - 2, 0x06FFFFFF);
                }

                int nameColor = entry.widget().active ? (hovered == entry ? 0xFFFFFFFF : 0xFFE4E4E7) : 0xFF6B7280;
                graphics.text(this.font, entry.name(), 140, yPos + (ROW_HEIGHT - 8) / 2, nameColor);

                if (entry.widget() instanceof XenoSlider) {
                    Component valMsg = entry.widget().getMessage();
                    int textWidth = this.font.width(valMsg);
                    int textColor = (hovered == entry) ? 0xFFFFFFFF : 0xFFC4B5FD;
                    graphics.text(this.font, valMsg, this.width - 115 - textWidth, yPos + (ROW_HEIGHT - 8) / 2, textColor);
                }
            }
        }

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        if (hovered != this.lastHoveredOption) {
            this.lastHoveredOption = hovered;
            if (hovered != null) {
                this.hoverStartTime = System.currentTimeMillis();
            } else {
                this.hoverStartTime = 0;
            }
        }

        boolean showTooltip = hovered != null && this.hoverStartTime > 0 && System.currentTimeMillis() - this.hoverStartTime >= 420;
        this.tooltipAlpha += ((showTooltip ? 1.0F : 0.0F) - this.tooltipAlpha) * smooth;
        if (hovered != null && this.tooltipAlpha > 0.02F) {
            renderTooltip(graphics, mouseX, mouseY, hovered);
        }

        if (System.currentTimeMillis() < this.warningBannerTime) {
            graphics.fill(0, 0, this.width, 14, 0xDDDC2626);
            Component msg = Component.translatable("options.restartRequired");
            graphics.centeredText(this.font, msg, this.width / 2, 3, 0xFFFFFFFF);
        }
    }

    private void renderTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY, OptionEntry entry) {
        Component desc = entry.description();
        Component impactLabel = Component.translatable("xeno.options.performance_impact");
        Component impactValue = entry.impact().getText();
        int impactColor = entry.impact().getColor();

        int maxWidth = 220;
        List<FormattedCharSequence> lines = this.font.split(desc, maxWidth);

        int labelWidth = this.font.width(impactLabel);
        int valueWidth = this.font.width(impactValue);

        int maxLineWidth = labelWidth + valueWidth;
        for (FormattedCharSequence line : lines) {
            maxLineWidth = Math.max(maxLineWidth, this.font.width(line));
        }

        int boxWidth = maxLineWidth + 12;
        int boxHeight = (lines.size() + 1) * 10 + 14;

        int boxX = mouseX + 12;
        int boxY = mouseY - boxHeight - 4;

        if (boxX + boxWidth > this.width) {
            boxX = mouseX - boxWidth - 4;
        }
        if (boxX < 4) {
            boxX = 4;
        }
        if (boxY < 4) {
            boxY = mouseY + 12;
        }
        if (boxY + boxHeight > this.height - 4) {
            boxY = Math.max(4, this.height - boxHeight - 4);
        }

        graphics.fill(boxX + 2, boxY + 2, boxX + boxWidth + 2, boxY + boxHeight + 2, withAlpha(0x000000, 0.32F * this.tooltipAlpha));
        graphics.fillGradient(boxX, boxY, boxX + boxWidth, boxY + boxHeight,
                withAlpha(0x0A0A10, 0.92F * this.tooltipAlpha),
                withAlpha(0x11101A, 0.95F * this.tooltipAlpha));
        graphics.fill(boxX + 1, boxY + 1, boxX + boxWidth - 1, boxY + 2, withAlpha(0xFFFFFF, 0.14F * this.tooltipAlpha));
        graphics.outline(boxX, boxY, boxWidth, boxHeight, withAlpha(0x8B5CF6, 0.55F * this.tooltipAlpha));

        int textY = boxY + 6;
        int bodyColor = withAlpha(0xF4F4F5, this.tooltipAlpha);
        for (FormattedCharSequence line : lines) {
            graphics.text(this.font, line, boxX + 6, textY, bodyColor);
            textY += 10;
        }

        textY += 2;
        graphics.text(this.font, impactLabel, boxX + 6, textY, withAlpha(0xA1A1AA, this.tooltipAlpha));
        graphics.text(this.font, impactValue, boxX + 6 + labelWidth, textY, withAlpha(impactColor, this.tooltipAlpha));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x();
        double my = event.y();

        if (event.button() == 1 || event.button() == 0) {
            if (mx >= 0 && mx <= 110) {
                for (int i = 0; i < this.tabs.size(); i++) {
                    int minY = 40 + i * 24;
                    int maxY = minY + 20;
                    if (my >= minY && my <= maxY) {
                        if (this.currentTab != i) {
                            this.currentTab = i;
                            this.scrollOffset = 0;
                            if (this.scroller != null) {
                                this.scroller.setScrollAmount(0);
                            }
                            this.rebuildWidgets();
                        }
                        return true;
                    }
                }
            }
        }

        if (this.scroller != null) {
            if (mx >= this.width - 16 && mx <= this.width && my >= 40 && my <= this.height - 35) {
                if (this.scroller.mouseClicked(event, doubleClick)) {
                    this.setFocused(this.scroller);
                    if (event.button() == 1 || event.button() == 0) {
                        this.setDragging(true);
                    }
                    return true;
                }
            }
        }

        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (this.scroller != null) {
            this.scroller.applyScrollDelta(scrollY);
            return true;
        }
        return false;
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(this.lastScreen);
    }
}
