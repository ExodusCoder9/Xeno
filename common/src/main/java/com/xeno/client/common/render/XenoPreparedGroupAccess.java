package com.xeno.client.common.render;

import com.mojang.renderpearl.api.commands.RenderPass;
import net.minecraft.client.renderer.feature.FeatureFrameContext;
import net.minecraft.client.renderer.feature.FeatureRendererMap;
import net.minecraft.client.renderer.feature.FeatureRendererType;
import net.minecraft.client.renderer.feature.submit.SubmitNode;
import net.minecraft.client.renderer.oit.OitStage;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public interface XenoPreparedGroupAccess {
    FeatureRendererType<?> xeno$featureType();

    void xeno$execute(
            FeatureFrameContext context,
            @Nullable OitStage oitStage,
            RenderPass renderPass,
            FeatureRendererMap featureRenderers,
            List<SubmitNode> allSubmits
    );
}
