package com.example.riftvfx.client;

import com.example.riftvfx.RiftVfxMod;
import com.example.riftvfx.entity.RiftVfxEntity;
import net.minecraft.util.Identifier;
import software.bernie.geckolib.model.GeoModel;

public class RiftVfxModel extends GeoModel<RiftVfxEntity> {
    @Override
    public Identifier getModelResource(RiftVfxEntity animatable) {
        return new Identifier(RiftVfxMod.MOD_ID, "geo/rift_vfx.geo.json");
    }

    @Override
    public Identifier getTextureResource(RiftVfxEntity animatable) {
        return new Identifier(RiftVfxMod.MOD_ID, "textures/entity/rift_vfx.png");
    }

    @Override
    public Identifier getAnimationResource(RiftVfxEntity animatable) {
        return new Identifier(RiftVfxMod.MOD_ID, "animations/rift_vfx.animation.json");
    }
}
