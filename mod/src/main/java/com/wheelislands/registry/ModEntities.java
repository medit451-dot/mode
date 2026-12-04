package com.wheelislands.registry;

import com.wheelislands.WheelIslands;
import com.wheelislands.entity.ShipEntity;
import com.wheelislands.entity.SoldierEntity;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public final class ModEntities {
	public static EntityType<SoldierEntity> SOLDIER;
	public static EntityType<ShipEntity> SHIP;

	private ModEntities() {
	}

	public static void register() {
		SOLDIER = Registry.register(Registries.ENTITY_TYPE, new Identifier(WheelIslands.MOD_ID, "soldier"),
				FabricEntityTypeBuilder.create(SpawnGroup.MISC, SoldierEntity::new)
						.dimensions(EntityDimensions.fixed(0.6f, 1.95f)).trackRangeBlocks(64).build());
		FabricDefaultAttributeRegistry.register(SOLDIER, SoldierEntity.createAttributes());
		SHIP = Registry.register(Registries.ENTITY_TYPE, new Identifier(WheelIslands.MOD_ID, "ship"),
				FabricEntityTypeBuilder.<ShipEntity>create(SpawnGroup.MISC, ShipEntity::new)
						.dimensions(EntityDimensions.fixed(1.375f, 0.5625f)).trackRangeBlocks(96).build());
	}
}
