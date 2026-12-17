package com.xeno.client.mixin.particle;

import com.xeno.client.common.memory.MemoryAccess;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.List;

@Mixin(Particle.class)
public abstract class XenoParticleOptMixin {
    @Unique
    private static final ThreadLocal<BlockPos.MutableBlockPos> XENO_SCRATCH_POS =
            ThreadLocal.withInitial(BlockPos.MutableBlockPos::new);
    @Unique
    private static final ThreadLocal<Vec3> XENO_SCRATCH_VEC =
            ThreadLocal.withInitial(() -> new Vec3(0.0, 0.0, 0.0));

    @Unique
    private @Nullable AABB xeno$ownedBb;

    @Shadow @Final protected ClientLevel level;
    @Shadow protected double x;
    @Shadow protected double y;
    @Shadow protected double z;
    @Shadow protected double xd;
    @Shadow protected double zd;
    @Shadow protected boolean onGround;
    @Shadow protected boolean hasPhysics;
    @Shadow private boolean stoppedByCollision;
    @Shadow @Final private static double MAXIMUM_COLLISION_VELOCITY_SQUARED;

    @Shadow public abstract AABB getBoundingBox();
    @Shadow public abstract void setBoundingBox(AABB bb);
    @Shadow protected abstract void setLocationFromBoundingbox();

    /**
     * @author ExodusCoder9
     * @reason getLightCoords
     */
    @Overwrite
    protected int getLightCoords(float partialTick) {
        BlockPos.MutableBlockPos pos = XENO_SCRATCH_POS.get().set(this.x, this.y, this.z);
        return this.level.hasChunkAt(pos) ? LightCoordsUtil.getLightCoords(this.level, pos) : 15728640;
    }

    /**
     * @author ExodusCoder9
     * @reason move
     */
    @Overwrite
    public void move(double xa, double ya, double za) {
        if (this.stoppedByCollision) {
            return;
        }
        double origXa = xa;
        double origYa = ya;
        double origZa = za;
        if (this.hasPhysics && (xa != 0.0 || ya != 0.0 || za != 0.0) && xa * xa + ya * ya + za * za < MAXIMUM_COLLISION_VELOCITY_SQUARED) {
            Vec3 motion = XENO_SCRATCH_VEC.get();
            MemoryAccess.setVec3(motion, xa, ya, za);
            Vec3 collided = Entity.collideBoundingBox(
                    CollisionContext.positionContext(this.y),
                    motion,
                    this.getBoundingBox(),
                    this.level,
                    List.of()
            );
            xa = collided.x;
            ya = collided.y;
            za = collided.z;
        }
        if (xa != 0.0 || ya != 0.0 || za != 0.0) {
            AABB bb = this.getBoundingBox();
            if (bb == this.xeno$ownedBb) {
                MemoryAccess.moveAabb(bb, xa, ya, za);
            } else {
                AABB owned = this.xeno$ownedBb;
                if (owned == null) {
                    owned = new AABB(bb.minX + xa, bb.minY + ya, bb.minZ + za, bb.maxX + xa, bb.maxY + ya, bb.maxZ + za);
                    this.xeno$ownedBb = owned;
                } else {
                    MemoryAccess.setAabb(owned, bb.minX + xa, bb.minY + ya, bb.minZ + za, bb.maxX + xa, bb.maxY + ya, bb.maxZ + za);
                }
                this.setBoundingBox(owned);
            }
            this.setLocationFromBoundingbox();
        }
        if (Math.abs(origYa) >= 9.999999747378752E-6 && Math.abs(ya) < 9.999999747378752E-6) {
            this.stoppedByCollision = true;
        }
        this.onGround = origYa != ya && origYa < 0.0;
        if (origXa != xa) {
            this.xd = 0.0;
        }
        if (origZa != za) {
            this.zd = 0.0;
        }
    }
}
