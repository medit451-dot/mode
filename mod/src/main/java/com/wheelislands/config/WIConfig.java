package com.wheelislands.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.nbt.NbtCompound;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Mod configuration (config/wheelislands.json). Public primitive fields are automatically
 * exposed in the in-game settings tab (server operators only).
 * World generation values are copied into the world on creation (level.dat) and never change afterwards.
 */
public class WIConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static WIConfig instance = new WIConfig();

	// ---------- World generation (applies to NEW worlds only) ----------
	public int centralIslandSize = 700;
	public int snowIslandSize = 250;
	public int jungleIslandSize = 200;
	public int desertIslandSize = 250;
	public int mushroomIslandSize = 200;
	public int forestIslandSize = 250;
	public int mountainIslandSize = 250;
	public int islandRingRadius = 800;

	// ---------- Players / kingdoms ----------
	public int maxPlayers = 4;
	public int maxKingdoms = 4;
	public int kingdomMaxTerritories = 40;

	// ---------- Army ----------
	public int maxArmySize = 80;
	public int maxLiveUnits = 150;
	public double hireCostMultiplier = 1.0;
	public double trainingSpeed = 1.0;
	public double armyUpkeepMultiplier = 1.0;
	public int commandRange = 96;
	public int signalTowerRange = 192;
	public int aiThinkInterval = 10;

	// ---------- Territories / war ----------
	public int plotChunks = 2;
	public double captureSpeed = 1.0;
	public int captureRadius = 10;
	public double capitalCaptureFactor = 3.0;
	public boolean warBlockBreaking = true;
	public boolean pvpOnlyAtWar = true;
	// ---------- Siege guns ----------
	public boolean enableCannons = true;
	public int cannonRange = 32;
	public double cannonDamage = 9.0;
	public int cannonCooldownTicks = 40;

	public int claimCostGold = 8;
	public int claimCostWood = 16;
	public int claimCostStone = 16;

	// ---------- Economy ----------
	public int economyIntervalSeconds = 60;
	public double taxRate = 1.0;
	public double productionMultiplier = 1.0;

	// ---------- Wheel ----------
	public int wheelCooldownMinutes = 20;
	public int wheelSpinSeconds = 20;
	public int wheelCostGold = 32;
	public double eventDurationMultiplier = 1.0;
	public boolean wheelKingOrGeneralOnly = true;
	public int wheelUseRange = 16;

	// ---------- System toggles ----------
	public boolean enableKingdoms = true;
	public boolean enableTerritories = true;
	public boolean enableWar = true;
	public boolean enableArmies = true;
	public boolean enableEconomy = true;
	public boolean enableMechanics = true;
	public boolean enableShips = true;
	public boolean enableWheel = true;
	public boolean enableCastleBuilder = true;

	public static WIConfig get() {
		return instance;
	}

	private static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve("wheelislands.json");
	}

	public static void load() {
		Path p = path();
		boolean failed = false;
		try {
			if (Files.exists(p)) {
				WIConfig loaded = GSON.fromJson(Files.readString(p), WIConfig.class);
				if (loaded != null) instance = loaded;
			}
		} catch (Exception e) {
			failed = true;
			System.err.println("[WheelIslands] Failed to read config, using defaults: " + e);
			// Keep the broken file for manual repair instead of silently overwriting it with defaults.
			try {
				Path backup = p.resolveSibling("wheelislands.json.broken");
				Files.copy(p, backup, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
				System.err.println("[WheelIslands] Broken config backed up to " + backup);
			} catch (IOException backupError) {
				System.err.println("[WheelIslands] Failed to back up broken config: " + backupError);
			}
		}
		instance.sanitize();
		if (!failed) save();
	}

	public static void save() {
		try {
			Files.createDirectories(path().getParent());
			Files.writeString(path(), GSON.toJson(instance));
		} catch (IOException e) {
			System.err.println("[WheelIslands] Failed to write config: " + e);
		}
	}

	public void sanitize() {
		centralIslandSize = clamp(centralIslandSize, 200, 1400);
		snowIslandSize = clamp(snowIslandSize, 64, 700);
		jungleIslandSize = clamp(jungleIslandSize, 64, 700);
		desertIslandSize = clamp(desertIslandSize, 64, 700);
		mushroomIslandSize = clamp(mushroomIslandSize, 64, 700);
		forestIslandSize = clamp(forestIslandSize, 64, 700);
		mountainIslandSize = clamp(mountainIslandSize, 64, 700);
		islandRingRadius = clamp(islandRingRadius, 400, 3000);
		cannonRange = clamp(cannonRange, 8, 96);
		cannonDamage = clampD(cannonDamage, 1.0, 60.0);
		cannonCooldownTicks = clamp(cannonCooldownTicks, 10, 200);
		maxPlayers = clamp(maxPlayers, 1, 64);
		maxKingdoms = clamp(maxKingdoms, 1, 32);
		kingdomMaxTerritories = clamp(kingdomMaxTerritories, 1, 500);
		maxArmySize = clamp(maxArmySize, 1, 1000);
		maxLiveUnits = clamp(maxLiveUnits, 1, 1000);
		hireCostMultiplier = clampD(hireCostMultiplier, 0.0, 20.0);
		trainingSpeed = clampD(trainingSpeed, 0.05, 50.0);
		armyUpkeepMultiplier = clampD(armyUpkeepMultiplier, 0.0, 20.0);
		commandRange = clamp(commandRange, 8, 1024);
		signalTowerRange = clamp(signalTowerRange, 16, 4096);
		aiThinkInterval = clamp(aiThinkInterval, 2, 100);
		plotChunks = clamp(plotChunks, 1, 8);
		captureSpeed = clampD(captureSpeed, 0.05, 50.0);
		captureRadius = clamp(captureRadius, 3, 48);
		capitalCaptureFactor = clampD(capitalCaptureFactor, 1.0, 20.0);
		claimCostGold = clamp(claimCostGold, 0, 10000);
		claimCostWood = clamp(claimCostWood, 0, 10000);
		claimCostStone = clamp(claimCostStone, 0, 10000);
		economyIntervalSeconds = clamp(economyIntervalSeconds, 5, 3600);
		taxRate = clampD(taxRate, 0.0, 20.0);
		productionMultiplier = clampD(productionMultiplier, 0.0, 20.0);
		wheelCooldownMinutes = clamp(wheelCooldownMinutes, 0, 600);
		wheelSpinSeconds = clamp(wheelSpinSeconds, 5, 120);
		wheelCostGold = clamp(wheelCostGold, 0, 10000);
		eventDurationMultiplier = clampD(eventDurationMultiplier, 0.1, 50.0);
		wheelUseRange = clamp(wheelUseRange, 3, 64);
	}

	private static int clamp(int v, int lo, int hi) {
		return Math.max(lo, Math.min(hi, v));
	}

	private static double clampD(double v, double lo, double hi) {
		return Math.max(lo, Math.min(hi, v));
	}

	public int[] islandSizes() {
		return new int[]{snowIslandSize, jungleIslandSize, desertIslandSize, mushroomIslandSize, forestIslandSize, mountainIslandSize};
	}

	// ---------------- generic reflection based editing ----------------

	private static List<Field> editable() {
		List<Field> out = new ArrayList<>();
		for (Field f : WIConfig.class.getDeclaredFields()) {
			if (Modifier.isStatic(f.getModifiers())) continue;
			Class<?> t = f.getType();
			if (t == int.class || t == double.class || t == boolean.class) out.add(f);
		}
		return out;
	}

	public NbtCompound toNbt() {
		NbtCompound n = new NbtCompound();
		net.minecraft.nbt.NbtList order = new net.minecraft.nbt.NbtList();
		for (Field f : editable()) order.add(net.minecraft.nbt.NbtString.of(f.getName()));
		n.put("_order", order);
		try {
			for (Field f : editable()) {
				Class<?> t = f.getType();
				if (t == int.class) n.putString(f.getName(), "i:" + f.getInt(this));
				else if (t == double.class) n.putString(f.getName(), "d:" + f.getDouble(this));
				else n.putString(f.getName(), "b:" + f.getBoolean(this));
			}
		} catch (IllegalAccessException ignored) {
		}
		return n;
	}

	/** Applies a single value coming from the settings UI. Returns true if accepted. */
	public boolean apply(String key, String value) {
		try {
			for (Field f : editable()) {
				if (!f.getName().equals(key)) continue;
				Class<?> t = f.getType();
				if (t == int.class) f.setInt(this, Integer.parseInt(value.trim()));
				else if (t == double.class) f.setDouble(this, Double.parseDouble(value.trim()));
				else f.setBoolean(this, Boolean.parseBoolean(value.trim()));
				sanitize();
				return true;
			}
		} catch (NumberFormatException e) {
			System.err.println("[WheelIslands] Ignored invalid config value for " + key + ": " + value);
		} catch (Exception e) {
			System.err.println("[WheelIslands] Failed to apply config value for " + key + ": " + e);
		}
		return false;
	}
}
