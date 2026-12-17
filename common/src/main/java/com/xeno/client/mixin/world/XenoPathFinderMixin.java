package com.xeno.client.mixin.world;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathFinder;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Set;

@Mixin(PathFinder.class)
public abstract class XenoPathFinderMixin {

    @Mutable
    @Shadow
    @Final
    private Node[] neighbors;

    @ModifyConstant(method = "<init>", constant = @Constant(intValue = 32))
    private int xeno$deferNeighborsAlloc(int original) {
        return 0;
    }

    @Inject(
            method = "findPath(Lnet/minecraft/world/level/PathNavigationRegion;Lnet/minecraft/world/entity/Mob;Ljava/util/Set;FIF)Lnet/minecraft/world/level/pathfinder/Path;",
            at = @At("HEAD")
    )
    private void xeno$ensureNeighborsAllocated(PathNavigationRegion level, Mob entity, Set<BlockPos> targets,
                                               float maxPathLength, int reachRange, float maxVisitedNodesMultiplier,
                                               CallbackInfoReturnable<Path> cir) {
        if (this.neighbors.length == 0) {
            this.neighbors = new Node[32];
        }
    }
}
