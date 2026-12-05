package com.wheelislands.registry;

import com.wheelislands.WheelIslands;
import com.wheelislands.data.ShipType;
import com.wheelislands.item.BronzeMaterial;
import com.wheelislands.item.CharterItem;
import com.wheelislands.item.CommandStaffItem;
import com.wheelislands.item.ShipItem;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.item.SwordItem;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

public final class ModItems {
	public static Item CHARTER, COMMAND_STAFF, SPEAR, BRONZE_SWORD, GEAR_ICON, WHEEL_ICON, CANNONBALL;
	public static Item SHIP_SCOUT, SHIP_TRANSPORT, SHIP_TRADE, SHIP_WAR;
	private static final List<Item> GROUP_ITEMS = new ArrayList<>();

	private ModItems() {
	}

	private static Item reg(String id, Item item, boolean inGroup) {
		Registry.register(Registries.ITEM, new Identifier(WheelIslands.MOD_ID, id), item);
		if (inGroup) GROUP_ITEMS.add(item);
		return item;
	}

	public static void register() {
		CHARTER = reg("royal_charter", new CharterItem(new Item.Settings().maxCount(1)), true);
		COMMAND_STAFF = reg("command_staff", new CommandStaffItem(new Item.Settings().maxCount(1)), true);
		SPEAR = reg("spear", new SwordItem(BronzeMaterial.INSTANCE, 4, -2.8f, new Item.Settings()), true);
		BRONZE_SWORD = reg("bronze_sword", new SwordItem(BronzeMaterial.INSTANCE, 3, -2.4f, new Item.Settings()), true);
		SHIP_SCOUT = reg("scout_ship", new ShipItem(new Item.Settings().maxCount(1), ShipType.SCOUT), true);
		SHIP_TRANSPORT = reg("transport_ship", new ShipItem(new Item.Settings().maxCount(1), ShipType.TRANSPORT), true);
		SHIP_TRADE = reg("trade_ship", new ShipItem(new Item.Settings().maxCount(1), ShipType.TRADE), true);
		SHIP_WAR = reg("war_ship", new ShipItem(new Item.Settings().maxCount(1), ShipType.WAR), true);
		CANNONBALL = reg("cannonball", new Item(new Item.Settings()), true);
		GEAR_ICON = reg("gear_icon", new Item(new Item.Settings()), false);
		WHEEL_ICON = reg("wheel_icon", new Item(new Item.Settings()), false);

		ItemGroup group = FabricItemGroup.builder()
				.icon(() -> new ItemStack(ModBlocks.WHEEL_CONSOLE))
				.displayName(Text.translatable("itemGroup.wheelislands.main"))
				.entries((ctx, entries) -> {
					for (Item i : GROUP_ITEMS) entries.add(i);
					for (var b : ModBlocks.ALL.values()) entries.add(b);
				})
				.build();
		Registry.register(Registries.ITEM_GROUP, new Identifier(WheelIslands.MOD_ID, "main"), group);
	}
}
