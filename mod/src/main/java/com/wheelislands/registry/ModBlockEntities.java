package com.wheelislands.registry;

import com.wheelislands.WheelIslands;
import com.wheelislands.block.RotorBlockEntity;
import com.wheelislands.block.WheelCoreBlockEntity;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public final class ModBlockEntities {
	public static BlockEntityType<WheelCoreBlockEntity> WHEEL_CORE;
	public static BlockEntityType<RotorBlockEntity> ROTOR;

	private ModBlockEntities() {
	}

	public static void register() {
		WHEEL_CORE = Registry.register(Registries.BLOCK_ENTITY_TYPE, new Identifier(WheelIslands.MOD_ID, "wheel_core"),
				FabricBlockEntityTypeBuilder.create(WheelCoreBlockEntity::new, ModBlocks.WHEEL_CORE).build());
		ROTOR = Registry.register(Registries.BLOCK_ENTITY_TYPE, new Identifier(WheelIslands.MOD_ID, "rotor"),
				FabricBlockEntityTypeBuilder.create(RotorBlockEntity::new, ModBlocks.COGWHEEL, ModBlocks.WINDMILL).build());
	}
}
