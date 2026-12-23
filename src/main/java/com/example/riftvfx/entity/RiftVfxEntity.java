package com.example.riftvfx.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

public class RiftVfxEntity extends Entity implements GeoEntity {
    // 0.96s mo (~19 ticks) + ~8.0s do buc tuong xu lien tuc = 180 ticks (9.0s)
    public static final int AUTO_CLOSE_AFTER_TICKS = 180;
    // 0.80s khep vet nut + ~2.6s cho dot xu cuoi roi & nay het = 68 ticks (3.4s)
    private static final int REMOVE_AFTER_CLOSE_TICKS = 68;

    private static final TrackedData<Boolean> CLOSING =
            DataTracker.registerData(RiftVfxEntity.class, TrackedDataHandlerRegistry.BOOLEAN);

    private static final RawAnimation SPAWN_THEN_IDLE = RawAnimation.begin()
            .thenPlay("animation.rift.spawn")
            .thenLoop("animation.rift.idle");

    private static final RawAnimation CLOSE_ANIM = RawAnimation.begin()
            .thenPlayAndHold("animation.rift.close");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private int openTicks = 0;
    private int closeTicks = 0;

    private boolean groundChecked = false;
    private int groundCheckAttempts = 0;
    private float groundOffsetY = 0.0f;

    public RiftVfxEntity(EntityType<? extends RiftVfxEntity> type, World world) {
        super(type, world);
        this.noClip = true;
        this.ignoreCameraFrustum = true;
    }

    public float getGroundOffsetY() {
        return this.groundOffsetY;
    }

    @Override
    protected void initDataTracker() {
        this.dataTracker.startTracking(CLOSING, false);
    }

    public boolean isClosing() {
        return this.dataTracker.get(CLOSING);
    }

    public void triggerClose() {
        if (!this.isClosing()) {
            this.dataTracker.set(CLOSING, true);
            this.closeTicks = 0;
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (this.getWorld().isClient()) {
            if (!this.groundChecked && this.groundCheckAttempts < 20) {
                if (this.getWorld().isChunkLoaded(this.getBlockPos())) {
                    this.groundCheckAttempts++;
                    Vec3d start = this.getPos().add(0.0, 1.0, 0.0);
                    Vec3d end = this.getPos().add(0.0, -64.0, 0.0);
                    HitResult hit = this.getWorld().raycast(new RaycastContext(
                            start, end,
                            RaycastContext.ShapeType.COLLIDER,
                            RaycastContext.FluidHandling.NONE,
                            this
                    ));
                    if (hit.getType() == HitResult.Type.BLOCK) {
                        this.groundOffsetY = (float) (hit.getPos().y - this.getY());
                        this.groundChecked = true;
                    }
                }
            }
        } else {
            if (this.isClosing()) {
                if (++this.closeTicks >= REMOVE_AFTER_CLOSE_TICKS) {
                    this.discard();
                }
            } else if (++this.openTicks >= AUTO_CLOSE_AFTER_TICKS) {
                this.triggerClose();
            }
        }
    }

    @Override
    public boolean hasNoGravity() { return true; }

    @Override
    public boolean isInvulnerable() { return true; }

    @Override
    public boolean isCollidable() { return false; }

    @Override
    public boolean isPushable() { return false; }

    @Override
    public boolean canHit() { return false; }

    @Override
    public boolean isAttackable() { return false; }

    @Override
    public Box getVisibilityBoundingBox() {
        double minY = Math.min(this.getY() - 2.0, this.getY() + this.groundOffsetY - 2.0);
        return new Box(
                this.getX() - 18.0, minY, this.getZ() - 18.0,
                this.getX() + 18.0, this.getY() + 28.0, this.getZ() + 18.0
        );
    }

    @Override
    protected void readCustomDataFromNbt(NbtCompound nbt) {
        this.dataTracker.set(CLOSING, nbt.getBoolean("Closing"));
        this.openTicks = nbt.getInt("OpenTicks");
        this.closeTicks = nbt.getInt("CloseTicks");
    }

    @Override
    protected void writeCustomDataToNbt(NbtCompound nbt) {
        nbt.putBoolean("Closing", this.isClosing());
        nbt.putInt("OpenTicks", this.openTicks);
        nbt.putInt("CloseTicks", this.closeTicks);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 0, this::animationPredicate));
    }

    private PlayState animationPredicate(AnimationState<RiftVfxEntity> state) {
        if (this.isClosing()) {
            return state.setAndContinue(CLOSE_ANIM);
        }
        return state.setAndContinue(SPAWN_THEN_IDLE);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }
}
