package com.wheelislands;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.wheelislands.config.WIConfig;
import com.wheelislands.data.Kingdom;
import com.wheelislands.data.WIState;
import com.wheelislands.logic.ArmyManager;
import com.wheelislands.logic.CombatEvents;
import com.wheelislands.logic.DiplomacyManager;
import com.wheelislands.logic.EconomyManager;
import com.wheelislands.logic.G;
import com.wheelislands.logic.KingdomManager;
import com.wheelislands.logic.Protection;
import com.wheelislands.logic.TerritoryManager;
import com.wheelislands.logic.WheelManager;
import com.wheelislands.net.Net;
import com.wheelislands.registry.ModBlockEntities;
import com.wheelislands.registry.ModBlocks;
import com.wheelislands.registry.ModEntities;
import com.wheelislands.registry.ModItems;
import com.wheelislands.registry.ModSounds;
import com.wheelislands.world.IslandLayout;
import com.wheelislands.world.WheelBiomeSource;
import com.wheelislands.world.WheelChunkGenerator;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerWorldEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameRules;
import net.minecraft.world.World;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class WheelIslands implements ModInitializer {
	public static final String MOD_ID = "wheelislands";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		WIConfig.load();
		ModSounds.register();
		ModBlocks.register();
		ModBlockEntities.register();
		ModItems.register();
		ModEntities.register();

		Registry.register(Registries.CHUNK_GENERATOR, new Identifier(MOD_ID, "wheel_islands"), WheelChunkGenerator.CODEC);
		Registry.register(Registries.BIOME_SOURCE, new Identifier(MOD_ID, "wheel_islands"), WheelBiomeSource.CODEC);

		Protection.register();
		CombatEvents.register();
		ArmyManager.register();
		Net.registerServer();
		registerCommands();

		ServerWorldEvents.LOAD.register((server, world) -> {
			if (world.getRegistryKey() == World.OVERWORLD) {
				ChunkGenerator g = world.getChunkManager().getChunkGenerator();
				if (g instanceof WheelChunkGenerator w) w.holder.init(world.getSeed());
			}
		});

		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			IslandLayout L = G.layout(server);
			WIState s = G.state(server);
			if (L != null) {
				var p = L.params;
				s.genInfo = "central=" + p.central + " ring=" + p.ring + " sizes=" + java.util.Arrays.toString(p.sizes) + " seed=" + L.seed;
				if (!s.spawnPlaced) {
					BlockPos sp = new BlockPos(L.wheelX(), IslandLayout.PLAZA_Y + 1, L.wheelZ() + 20);
					server.getOverworld().setSpawnPos(sp, 0f);
					server.getGameRules().get(GameRules.SPAWN_RADIUS).set(3, server);
					s.spawnPlaced = true;
				}
				LOGGER.info("Wheel Islands world: {}", s.genInfo);
				for (IslandLayout.Island i : L.islands) LOGGER.info("  island {} ({}) at {},{} radius {}", i.index(), i.key(), i.cx(), i.cz(), i.radius());
				for (String line : asciiMap(L)) LOGGER.info(line);
			}
			s.markDirty();
		});

		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			ServerPlayerEntity p = handler.getPlayer();
			WIState s = G.state(server);
			Kingdom k = s.kingdomOf(p.getUuid());
			if (k != null) {
				Kingdom.Member m = k.members.get(p.getUuid());
				if (m != null) m.name = p.getName().getString();
				G.chat(p, "msg.wheelislands.welcome_back", k.name);
			} else {
				G.chat(p, "msg.wheelislands.welcome");
			}
			if (!KingdomManager.invitesFor(s, p.getUuid(), G.now(server)).isEmpty()) G.chat(p, "msg.wheelislands.has_invites");
		});

		ServerTickEvents.END_SERVER_TICK.register(WheelIslands::tick);
		LOGGER.info("Create: Wheel Islands loaded (standalone - no Create mod required).");
	}

	/** Coarse ASCII overview of the archipelago (digits = island index, '.' = shallow sea, ' ' = deep sea). */
	public static java.util.List<String> asciiMap(IslandLayout L) {
		java.util.List<String> out = new java.util.ArrayList<>();
		int lim = L.params.ring + 400, step = 40;
		for (int z = -lim; z <= lim; z += step * 2) {
			StringBuilder sb = new StringBuilder();
			for (int x = -lim; x <= lim; x += step) {
				IslandLayout.Col c = L.sample(x, z);
				sb.append(c.land() ? (char) ('0' + c.island()) : c.height() > IslandLayout.SEA - 12 ? '.' : ' ');
			}
			out.add(sb.toString());
		}
		return out;
	}

	private static void tick(MinecraftServer server) {
		int t = server.getTicks();
		WIConfig cfg = WIConfig.get();
		WheelManager.tick(server);
		if (t % 20 == 0) {
			TerritoryManager.tick(server);
			ArmyManager.tickQueues(server);
			ArmyManager.tickEngineers(server);
		}
		if (t % 100 == 0) DiplomacyManager.tick(server);
		int interval = cfg.economyIntervalSeconds * 20;
		if (t > 0 && t % interval == 0) EconomyManager.cycle(server);
	}

	private static void registerCommands() {
		CommandRegistrationCallback.EVENT.register((dispatcher, access, env) -> {
			dispatcher.register(CommandManager.literal("wi")
					.executes(ctx -> {
						ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
						Net.openScreen(p, 0);
						return 1;
					})
					.then(CommandManager.literal("accept").then(CommandManager.argument("id", IntegerArgumentType.integer(1)).executes(ctx -> {
						ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
						String err = KingdomManager.acceptInvite(p, IntegerArgumentType.getInteger(ctx, "id"));
						if (err != null) G.tell(p, err);
						else Net.openScreen(p, 0);
						return err == null ? 1 : 0;
					})))
					.then(CommandManager.literal("islands").requires(src -> src.hasPermissionLevel(2)).executes(ctx -> {
						IslandLayout L = G.layout(ctx.getSource().getServer());
						if (L == null) {
							ctx.getSource().sendError(Text.literal("Not a Wheel Islands world"));
							return 0;
						}
						for (IslandLayout.Island i : L.islands) {
							ctx.getSource().sendFeedback(() -> Text.literal(i.index() + " " + i.key() + " center " + i.cx() + ", " + i.cz() + " radius " + i.radius()), false);
						}
						return 1;
					}))
					.then(CommandManager.literal("tp").requires(src -> src.hasPermissionLevel(2))
							.then(CommandManager.argument("island", IntegerArgumentType.integer(0, 6)).executes(ctx -> {
								ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
								IslandLayout L = G.layout(ctx.getSource().getServer());
								if (L == null) return 0;
								IslandLayout.Island i = L.islands[IntegerArgumentType.getInteger(ctx, "island")];
								var w = ctx.getSource().getServer().getOverworld();
								int y = TerritoryManager.topY(w, i.cx(), i.cz());
								p.teleport(w, i.cx() + 0.5, y + 1, i.cz() + 0.5, p.getYaw(), p.getPitch());
								return 1;
							}))));
		});
	}
}
