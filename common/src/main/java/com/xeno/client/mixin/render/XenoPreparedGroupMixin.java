package com.xeno.client.mixin.render;

import com.mojang.renderpearl.api.commands.RenderPass;
import com.xeno.client.common.render.XenoPreparedGroupAccess;
import net.minecraft.client.renderer.feature.FeatureFrameContext;
import net.minecraft.client.renderer.feature.FeatureRendererMap;
import net.minecraft.client.renderer.feature.FeatureRendererType;
import net.minecraft.client.renderer.feature.submit.SubmitNode;
import net.minecraft.client.renderer.oit.OitStage;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.List;

@Mixin(targets = "net.minecraft.client.renderer.feature.FeatureRenderDispatcher$PreparedGroup")
public abstract class XenoPreparedGroupMixin implements XenoPreparedGroupAccess {
    @Shadow @Final private FeatureRendererType<?> featureType;

    @Shadow
    public abstract void execute(
            FeatureFrameContext context,
            @Nullable OitStage stage,
            RenderPass renderPass,
            FeatureRendererMap featureRenderers,
            List<SubmitNode> submits
    );

    @Override
    public FeatureRendererType<?> xeno$featureType() {
        return this.featureType;
    }

    @Override
    public void xeno$execute(
            FeatureFrameContext context,
            @Nullable OitStage oitStage,
            RenderPass renderPass,
            FeatureRendererMap featureRenderers,
            List<SubmitNode> allSubmits
    ) {
        this.execute(context, oitStage, renderPass, featureRenderers, allSubmits);
    }
}
