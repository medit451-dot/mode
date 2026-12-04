package com.wheelislands.world;

import com.wheelislands.registry.ModBlocks;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.LootableContainerBlockEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.StructureWorldAccess;

/**
 * Procedural, chunk-clipped structures: the physical Wheel on the central plaza and island landmarks.
 * Everything is evaluated per chunk and only writes inside the chunk that is being generated.
 */
public final class Structures {
	public static final Identifier TREASURE = new Identifier("wheelislands", "chests/island_treasure");
	public static final Identifier RARE_TREASURE = new Identifier("wheelislands", "chests/island_rare");

	private Structures() {
	}

	public static void generate(StructureWorldAccess world, ChunkPos cp, IslandLayout L) {
		placeWheel(world, cp, L);
		IslandLayout.Landmark lm = L.landmarkAt(cp.x, cp.z);
		if (lm != null) placeLandmark(world, cp, L, lm);
	}

	private static void set(StructureWorldAccess w, int x, int y, int z, BlockState s) {
		w.setBlockState(new BlockPos(x, y, z), s, Block.NOTIFY_LISTENERS);
	}

	private static BlockState st(Block b) {
		return b.getDefaultState();
	}

	// ------------------------------------------------------------------ the Wheel

	private static void placeWheel(StructureWorldAccess w, ChunkPos cp, IslandLayout L) {
		int wx = L.wheelX(), wz = L.wheelZ();
		int x0 = cp.getStartX(), z0 = cp.getStartZ();
		if (x0 + 15 < wx - 12 || x0 > wx + 12 || z0 + 15 < wz - 20 || z0 > wz + 20) return;
		int gy = IslandLayout.PLAZA_Y;
		int hub = IslandLayout.WHEEL_HUB_Y;
		for (int x = Math.max(x0, wx - 12); x <= Math.min(x0 + 15, wx + 12); x++) {
			for (int z = Math.max(z0, wz - 20); z <= Math.min(z0 + 15, wz + 20); z++) {
				int dx = x - wx, dz = z - wz;
				// sector indicator lamps (ring on the plaza floor)
				for (int i = 0; i < 16; i++) {
					int[] o = L.lampOffset(i);
					if (o[0] == dx && o[1] == dz) set(w, x, gy, z, st(ModBlocks.WHEEL_LAMP));
				}
				// two pylons carrying the axle (the disc itself spins between them, at dz = 0)
				for (int sz = -1; sz <= 1; sz += 2) {
					int pz = dz - sz * 4;
					if (Math.abs(dx) <= 2 && Math.abs(pz) <= 1) {
						boolean corner = Math.abs(dx) == 2 && Math.abs(pz) == 1;
						for (int y = gy + 1; y <= hub; y++) {
							BlockState s = st(Blocks.STONE_BRICKS);
							if (corner || y == hub || y == gy + 1) s = st(ModBlocks.BRONZE_BLOCK);
							else if (dx == 0 && pz == -sz && (y == gy + 6 || y == gy + 12 || y == gy + 18)) s = st(Blocks.SEA_LANTERN);
							else if ((y - gy) % 5 == 0 && (Math.abs(dx) == 2 || Math.abs(pz) == 1)) s = st(Blocks.CUT_COPPER);
							set(w, x, y, z, s);
						}
					}
					if (Math.abs(dx) <= 3 && Math.abs(pz) <= 2 && !(Math.abs(dx) <= 2 && Math.abs(pz) <= 1)) {
						set(w, x, gy + 1, z, st(Blocks.STONE_BRICK_SLAB));
					}
				}
				if (dx == 0 && (Math.abs(dz) == 1 || Math.abs(dz) == 2)) set(w, x, hub, z, st(ModBlocks.BRONZE_BLOCK));
				if (dx == 0 && dz == 0) set(w, x, hub, z, st(ModBlocks.WHEEL_CORE));
				// control console + bench
				if (dx == 0 && dz == 9) set(w, x, gy + 1, z, st(ModBlocks.WHEEL_CONSOLE));
				if (Math.abs(dx) == 1 && dz == 9) set(w, x, gy + 1, z, st(ModBlocks.BRONZE_BLOCK));
				if (Math.abs(dx) <= 1 && dz == 10) set(w, x, gy + 1, z, st(Blocks.STONE_BRICK_SLAB));
				// decorative gear blocks at the corners
				if (Math.abs(dx) == 6 && Math.abs(dz) == 6) set(w, x, gy + 1, z, st(ModBlocks.COGWHEEL));
				if (Math.abs(dx) == 7 && Math.abs(dz) == 6) set(w, x, gy + 1, z, st(ModBlocks.BRONZE_BLOCK));
			}
		}
	}

	// ------------------------------------------------------------------ landmarks

	private static BlockState[] palette(int island) {
		return switch (island) {
			case 1 -> new BlockState[]{st(Blocks.STONE_BRICKS), st(Blocks.SNOW_BLOCK), st(Blocks.BLUE_ICE)};
			case 2 -> new BlockState[]{st(Blocks.MOSSY_STONE_BRICKS), st(Blocks.MOSSY_COBBLESTONE), st(Blocks.CHISELED_STONE_BRICKS)};
			case 3 -> new BlockState[]{st(Blocks.SANDSTONE), st(Blocks.CUT_SANDSTONE), st(Blocks.CHISELED_SANDSTONE)};
			case 4 -> new BlockState[]{st(Blocks.MUSHROOM_STEM), st(Blocks.RED_MUSHROOM_BLOCK), st(Blocks.BROWN_MUSHROOM_BLOCK)};
			case 5 -> new BlockState[]{st(Blocks.OAK_LOG), st(Blocks.MOSSY_COBBLESTONE), st(Blocks.OAK_PLANKS)};
			case 6 -> new BlockState[]{st(Blocks.DEEPSLATE_BRICKS), st(Blocks.POLISHED_ANDESITE), st(Blocks.CHISELED_DEEPSLATE)};
			default -> new BlockState[]{st(Blocks.STONE_BRICKS), st(ModBlocks.BRONZE_BLOCK), st(Blocks.CHISELED_STONE_BRICKS)};
		};
	}

	private static void chest(StructureWorldAccess w, int x, int y, int z, boolean rare) {
		BlockPos pos = new BlockPos(x, y, z);
		w.setBlockState(pos, st(Blocks.CHEST), Block.NOTIFY_LISTENERS);
		BlockEntity be = w.getBlockEntity(pos);
		if (be instanceof LootableContainerBlockEntity) {
			LootableContainerBlockEntity.setLootTable(w, w.getRandom(), pos, rare ? RARE_TREASURE : TREASURE);
		}
	}

	private static void placeLandmark(StructureWorldAccess w, ChunkPos cp, IslandLayout L, IslandLayout.Landmark lm) {
		BlockState[] pal = palette(lm.island());
		BlockState wall = pal[0], floor = pal[1], accent = pal[2];
		int cx = lm.x(), cz = lm.z();
		int gy = L.sample(cx, cz).height();
		int r = lm.kind() == 2 ? 3 : lm.kind() == 1 ? 4 : 5;
		for (int x = cx - r; x <= cx + r; x++) {
			for (int z = cz - r; z <= cz + r; z++) {
				if (x < cp.getStartX() || x > cp.getEndX() || z < cp.getStartZ() || z > cp.getEndZ()) continue;
				int colH = L.sample(x, z).height();
				for (int y = colH + 1; y <= gy; y++) set(w, x, y, z, st(Blocks.COBBLESTONE));
				for (int y = gy + 1; y <= gy + 14; y++) set(w, x, y, z, st(Blocks.AIR));
				set(w, x, gy, z, floor);
			}
		}
		for (int x = cx - r; x <= cx + r; x++) {
			for (int z = cz - r; z <= cz + r; z++) {
				if (x < cp.getStartX() || x > cp.getEndX() || z < cp.getStartZ() || z > cp.getEndZ()) continue;
				int dx = x - cx, dz = z - cz;
				int h = (x * 7349 + z * 9151) & 7;
				switch (lm.kind()) {
					case 0 -> { // ruined hall
						boolean edge = Math.abs(dx) == r || Math.abs(dz) == r;
						boolean corner = Math.abs(dx) == r && Math.abs(dz) == r;
						if (corner) {
							for (int y = 1; y <= 5; y++) set(w, x, gy + y, z, y == 5 ? accent : wall);
						} else if (edge && !(dz == r && Math.abs(dx) <= 1)) {
							int top = 1 + (h % 4);
							for (int y = 1; y <= top; y++) set(w, x, gy + y, z, wall);
						}
					}
					case 1 -> { // stepped obelisk
						int d = Math.max(Math.abs(dx), Math.abs(dz));
						if (d <= 3) for (int y = 1; y <= 4 - d; y++) set(w, x, gy + y, z, d == 3 ? floor : wall);
						if (d == 0) for (int y = 5; y <= 10; y++) set(w, x, gy + y, z, y == 10 ? accent : wall);
					}
					default -> { // watch tower
						boolean edge = Math.abs(dx) == r || Math.abs(dz) == r;
						if (edge && !(dz == r && dx == 0 && true)) {
							for (int y = 1; y <= 10; y++) {
								boolean window = (y == 5 || y == 8) && (Math.abs(dx) == 0 || Math.abs(dz) == 0);
								if (!window) set(w, x, gy + y, z, (y >= 9 && (Math.abs(dx) + Math.abs(dz)) % 2 == 0) ? accent : wall);
							}
						}
						if (!edge) set(w, x, gy + 5, z, floor);
						if (edge && dz == r && dx == 0) {
							set(w, x, gy + 1, z, st(Blocks.AIR));
							set(w, x, gy + 2, z, st(Blocks.AIR));
						}
					}
				}
			}
		}
		// loot
		int ly = lm.kind() == 1 ? gy - 2 : lm.kind() == 2 ? gy + 6 : gy + 1;
		if (cx >= cp.getStartX() && cx <= cp.getEndX() && cz >= cp.getStartZ() && cz <= cp.getEndZ()) {
			if (lm.kind() == 1) {
				set(w, cx, gy - 1, cz, st(Blocks.AIR));
				set(w, cx, gy - 2, cz, st(Blocks.AIR));
				set(w, cx + 1, gy - 2, cz, wall);
				set(w, cx - 1, gy - 2, cz, wall);
				set(w, cx, gy - 3, cz, wall);
				set(w, cx, gy, cz, floor);
				// entrance shaft next to the pillar base so players can find it
				set(w, cx + 1, gy - 1, cz, st(Blocks.AIR));
				set(w, cx + 1, gy, cz, st(Blocks.AIR));
			}
			chest(w, cx, ly, cz, lm.rare());
		}
	}
}
