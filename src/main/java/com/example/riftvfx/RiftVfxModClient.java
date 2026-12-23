package com.example.riftvfx;

import com.example.riftvfx.client.RiftVfxRenderer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

public class RiftVfxModClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EntityRendererRegistry.register(RiftVfxMod.RIFT_VFX_ENTITY, RiftVfxRenderer::new);
    }
}
