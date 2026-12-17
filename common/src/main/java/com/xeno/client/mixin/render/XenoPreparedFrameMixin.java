package com.xeno.client.mixin.render;

import com.mojang.renderpearl.api.commands.RenderPass;
import com.xeno.client.common.render.XenoPreparedGroupAccess;
import net.minecraft.client.renderer.feature.FeatureFrameContext;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.feature.FeatureRendererMap;
import net.minecraft.client.renderer.feature.FeatureRendererType;
import net.minecraft.client.renderer.feature.phase.FeatureRenderPhase;
import net.minecraft.client.renderer.feature.submit.SubmitNode;
import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.util.profiling.Profiler;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

@Mixin(targets = "net.minecraft.client.renderer.feature.FeatureRenderDispatcher$PreparedFrame")
public abstract class XenoPreparedFrameMixin {
    @Unique
    private static final IdentityHashMap<FeatureRendererType<?>, String> XENO$DEBUG_NAMES = new IdentityHashMap<>();
    @Unique
    private static final IdentityHashMap<FeatureRendererType<?>, Supplier<String>> XENO$DEBUG_SUPPLIERS = new IdentityHashMap<>();

    @Shadow @Final FeatureRenderDispatcher this$0;
    @Shadow @Final private List<SubmitNode> allSubmits;
    @Shadow @Final private Map<FeatureRenderPhase<?>, List<?>> groupsByPhase;

    /**
     * @author ExodusCoder9
     * @reason executePhase
     */
    @Overwrite
    private void executePhase(
            FeatureRenderPhase<?> phase,
            FeatureFrameContext context,
            @Nullable OitStage oitStage,
            RenderPass renderPass
    ) {
        List<?> groups = this.groupsByPhase.get(phase);
        if (groups == null || groups.isEmpty()) {
            return;
        }
        ProfilerFiller profiler = Profiler.get();
        FeatureRendererMap featureRenderers = ((XenoFeatureRenderDispatcherAccessor) this.this$0).xeno$getFeatureRenderers();
        for (int i = 0, len = groups.size(); i < len; i++) {
            XenoPreparedGroupAccess group = (XenoPreparedGroupAccess) groups.get(i);
            FeatureRendererType<?> type = group.xeno$featureType();
            String name = XENO$DEBUG_NAMES.get(type);
            Supplier<String> supplier;
            if (name == null) {
                name = type.toString();
                XENO$DEBUG_NAMES.put(type, name);
                String fixed = name;
                supplier = () -> fixed;
                XENO$DEBUG_SUPPLIERS.put(type, supplier);
            } else {
                supplier = XENO$DEBUG_SUPPLIERS.get(type);
            }
            profiler.push(name);
            renderPass.pushDebugGroup(supplier);
            group.xeno$execute(context, oitStage, renderPass, featureRenderers, this.allSubmits);
            renderPass.popDebugGroup();
            profiler.pop();
        }
    }
}
