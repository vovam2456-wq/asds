package com.example.whisper.entity;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public final class ModEntities {

    public static final EntityType<StalkerEntity> STALKER = Registry.register(
            Registries.ENTITY_TYPE,
            new Identifier("whisper", "stalker"),
            FabricEntityTypeBuilder.create(SpawnGroup.MISC, StalkerEntity::new)
                    .dimensions(EntityDimensions.fixed(0.6f, 2.9f))
                    .trackRangeBlocks(128)
                    .build());

    public static final EntityType<DoubleEntity> DOUBLE = Registry.register(
            Registries.ENTITY_TYPE,
            new Identifier("whisper", "double"),
            FabricEntityTypeBuilder.create(SpawnGroup.MISC, DoubleEntity::new)
                    .dimensions(EntityDimensions.fixed(0.6f, 1.8f))
                    .trackRangeBlocks(128)
                    .build());

    private ModEntities() {}

    public static void register() {
        FabricDefaultAttributeRegistry.register(STALKER, StalkerEntity.createStalkerAttributes());
        FabricDefaultAttributeRegistry.register(DOUBLE, StalkerEntity.createStalkerAttributes());
    }
}
