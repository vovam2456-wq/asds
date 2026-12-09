package com.example.whisper.client.render;

import com.example.whisper.entity.DoubleEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.util.Identifier;

/** Двойник: модель игрока со СКИНОМ локального игрока. */
public class DoubleRenderer extends LivingEntityRenderer<DoubleEntity, PlayerEntityModel<DoubleEntity>> {

    public DoubleRenderer(EntityRendererFactory.Context ctx) {
        super(ctx, new PlayerEntityModel<>(ctx.getPart(EntityModelLayers.PLAYER), false), 0.5f);
    }

    @Override
    public Identifier getTexture(DoubleEntity entity) {
        AbstractClientPlayerEntity p = MinecraftClient.getInstance().player;
        return p != null ? p.getSkinTexture() : DefaultSkinHelper.getTexture();
    }
}
