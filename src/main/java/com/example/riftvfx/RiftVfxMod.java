package com.example.riftvfx;

import com.example.riftvfx.entity.RiftVfxEntity;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.command.argument.Vec3ArgumentType;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import software.bernie.geckolib.GeckoLib;

import java.util.List;

public class RiftVfxMod implements ModInitializer {
    public static final String MOD_ID = "riftvfx";

    public static final EntityType<RiftVfxEntity> RIFT_VFX_ENTITY = Registry.register(
            Registries.ENTITY_TYPE,
            new Identifier(MOD_ID, "rift_vfx"),
            FabricEntityTypeBuilder.create(SpawnGroup.MISC, RiftVfxEntity::new)
                    .dimensions(EntityDimensions.fixed(3.0f, 0.25f))
                    .trackRangeBlocks(128)
                    .trackedUpdateRate(1)
                    .fireImmune()
                    .build()
    );

    @Override
    public void onInitialize() {
        GeckoLib.initialize();

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                dispatcher.register(CommandManager.literal("riftvfx")
                        .requires(src -> src.hasPermissionLevel(2))
                        .then(CommandManager.literal("spawn")
                                .executes(ctx -> spawnRift(
                                        ctx.getSource().getWorld(),
                                        ctx.getSource().getPosition(),
                                        ctx.getSource().getRotation().y,
                                        ctx
                                ))
                                .then(CommandManager.argument("pos", Vec3ArgumentType.vec3())
                                        .executes(ctx -> spawnRift(
                                                ctx.getSource().getWorld(),
                                                Vec3ArgumentType.getVec3(ctx, "pos"),
                                                ctx.getSource().getRotation().y,
                                                ctx
                                        ))))
                        .then(CommandManager.literal("close")
                                .executes(ctx -> {
                                    ServerWorld world = ctx.getSource().getWorld();
                                    Vec3d origin = ctx.getSource().getPosition();
                                    Box searchBox = new Box(
                                            origin.x - 128.0, origin.y - 128.0, origin.z - 128.0,
                                            origin.x + 128.0, origin.y + 128.0, origin.z + 128.0
                                    );
                                    List<RiftVfxEntity> list = world.getEntitiesByClass(
                                            RiftVfxEntity.class,
                                            searchBox,
                                            e -> true
                                    );
                                    for (RiftVfxEntity rift : list) {
                                        rift.triggerClose();
                                    }
                                    ctx.getSource().sendFeedback(() -> Text.literal("Dang dong " + list.size() + " vet nut."), false);
                                    return list.size();
                                }))
                )
        );
    }

    private static int spawnRift(ServerWorld world, Vec3d pos, float yaw, CommandContext<ServerCommandSource> ctx) {
        RiftVfxEntity rift = RIFT_VFX_ENTITY.create(world);
        if (rift == null) {
            return 0;
        }
        rift.refreshPositionAndAngles(pos.x, pos.y, pos.z, yaw, 0.0f);
        world.spawnEntity(rift);
        ctx.getSource().sendFeedback(
                () -> Text.literal("Da tao vet nut VFX buc tuong xu (cao 25 block, dai 20 block)."),
                false
        );
        return 1;
    }
}
