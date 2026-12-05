package com.wheelislands.registry;

import com.wheelislands.WheelIslands;
import com.wheelislands.block.BuildingBlock;
import com.wheelislands.block.CannonBlock;
import com.wheelislands.block.CogwheelBlock;
import com.wheelislands.block.ControlPointBlock;
import com.wheelislands.block.KingdomCoreBlock;
import com.wheelislands.block.KingdomGateBlock;
import com.wheelislands.block.WheelConsoleBlock;
import com.wheelislands.block.WheelCoreBlock;
import com.wheelislands.block.WheelLampBlock;
import com.wheelislands.block.WindmillBlock;
import com.wheelislands.data.BuildingType;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.MapColor;
import net.minecraft.block.piston.PistonBehavior;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.util.Identifier;

import java.util.LinkedHashMap;
import java.util.Map;

public final class ModBlocks {
	public static final Map<String, Block> ALL = new LinkedHashMap<>();

	public static Block BRONZE_BLOCK, KINGDOM_CORE, CONTROL_POINT, WHEEL_CORE, WHEEL_CONSOLE, WHEEL_LAMP, COGWHEEL, WINDMILL;
	public static Block TOWN_HALL, BARRACKS, ARSENAL, WAREHOUSE, HOUSE, SAWMILL, FOUNDRY, FARM, PORT, SIGNAL_TOWER, WATCHTOWER;
	public static Block FORTRESS_WALL, FORTRESS_GATE, CANNON;

	private ModBlocks() {
	}

	private static AbstractBlock.Settings metal() {
		return AbstractBlock.Settings.create().mapColor(MapColor.ORANGE).strength(4.0f, 300.0f).requiresTool().sounds(BlockSoundGroup.COPPER);
	}

	private static AbstractBlock.Settings stone() {
		return AbstractBlock.Settings.create().mapColor(MapColor.STONE_GRAY).strength(3.0f, 300.0f).requiresTool().sounds(BlockSoundGroup.STONE);
	}

	private static AbstractBlock.Settings wood() {
		return AbstractBlock.Settings.create().mapColor(MapColor.OAK_TAN).strength(2.5f, 300.0f).sounds(BlockSoundGroup.WOOD);
	}

	private static AbstractBlock.Settings indestructible() {
		return AbstractBlock.Settings.create().mapColor(MapColor.GOLD).strength(-1.0f, 3600000.0f).dropsNothing().sounds(BlockSoundGroup.METAL);
	}

	private static Block reg(String id, Block block) {
		Identifier ident = new Identifier(WheelIslands.MOD_ID, id);
		Registry.register(Registries.BLOCK, ident, block);
		Registry.register(Registries.ITEM, ident, new BlockItem(block, new Item.Settings()));
		ALL.put(id, block);
		return block;
	}

	public static void register() {
		BRONZE_BLOCK = reg("bronze_block", new Block(metal()));
		KINGDOM_CORE = reg("kingdom_core", new KingdomCoreBlock(indestructible().luminance(s -> 12)));
		CONTROL_POINT = reg("control_point", new ControlPointBlock(indestructible().luminance(s -> 8).nonOpaque().pistonBehavior(PistonBehavior.BLOCK)));
		WHEEL_CORE = reg("wheel_core", new WheelCoreBlock(indestructible().luminance(s -> 6)));
		WHEEL_CONSOLE = reg("wheel_console", new WheelConsoleBlock(metal().strength(-1.0f, 3600000.0f).luminance(s -> 8)));
		WHEEL_LAMP = reg("wheel_lamp", new WheelLampBlock(metal().strength(-1.0f, 3600000.0f).luminance(s -> s.get(WheelLampBlock.LIT) ? 15 : 0)));
		COGWHEEL = reg("cogwheel", new CogwheelBlock(metal().nonOpaque()));
		WINDMILL = reg("windmill_generator", new WindmillBlock(wood().nonOpaque()));

		TOWN_HALL = reg("town_hall", new BuildingBlock(wood(), BuildingType.TOWN_HALL));
		BARRACKS = reg("barracks", new BuildingBlock(wood(), BuildingType.BARRACKS));
		ARSENAL = reg("arsenal", new BuildingBlock(metal(), BuildingType.ARSENAL));
		WAREHOUSE = reg("warehouse", new BuildingBlock(wood(), BuildingType.WAREHOUSE));
		HOUSE = reg("house", new BuildingBlock(wood(), BuildingType.HOUSE));
		SAWMILL = reg("sawmill", new BuildingBlock(wood(), BuildingType.SAWMILL));
		FOUNDRY = reg("foundry", new BuildingBlock(metal(), BuildingType.FOUNDRY));
		FARM = reg("mechanical_farm", new BuildingBlock(wood(), BuildingType.FARM));
		PORT = reg("port", new BuildingBlock(wood(), BuildingType.PORT));
		SIGNAL_TOWER = reg("signal_tower", new BuildingBlock(stone(), BuildingType.SIGNAL));
		WATCHTOWER = reg("watchtower", new BuildingBlock(stone(), BuildingType.TOWER));
		FORTRESS_WALL = reg("fortress_wall", new BuildingBlock(stone().strength(5.0f, 300.0f), BuildingType.WALL));
		FORTRESS_GATE = reg("fortress_gate", new KingdomGateBlock(metal().nonOpaque().strength(5.0f, 300.0f)));
		CANNON = reg("cannon", new CannonBlock(metal().strength(4.0f, 300.0f).pistonBehavior(PistonBehavior.BLOCK)));
	}
}
