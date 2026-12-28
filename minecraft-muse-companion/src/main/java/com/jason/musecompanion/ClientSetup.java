package com.jason.musecompanion;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.event.EntityRenderersEvent;

public class ClientSetup {
    public static void onRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(MuseCompanionMod.DIANA.get(), DianaRenderer::new);
    }

    public static class DianaRenderer extends MobRenderer<DianaEntity, PlayerModel<DianaEntity>> {
        private static final ResourceLocation TEXTURE =
                new ResourceLocation("minecraft", "textures/entity/steve.png");

        public DianaRenderer(EntityRendererProvider.Context context) {
            super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
        }

        @Override
        public ResourceLocation getTextureLocation(DianaEntity entity) {
            return TEXTURE;
        }
    }
}
