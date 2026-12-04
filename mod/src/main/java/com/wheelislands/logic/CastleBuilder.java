package com.wheelislands.logic;

import com.wheelislands.data.BuildingType;
import com.wheelislands.data.Kingdom;
import com.wheelislands.data.Territory;
import com.wheelislands.data.WIState;
import com.wheelislands.registry.ModBlocks;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.Registries;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.DyeColor;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

/** Builds the Royal Castle (keep, walls, towers, gate) of a new capital. */
public final class CastleBuilder {
	private CastleBuilder() {
	}

	public static DyeColor nearestDye(int rgb) {
		int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
		DyeColor best = DyeColor.RED;
		double bd = Double.MAX_VALUE;
		for (DyeColor d : DyeColor.values()) {
			float[] c = d.getColorComponents();
			double dist = Math.pow(c[0] * 255 - r, 2) + Math.pow(c[1] * 255 - g, 2) + Math.pow(c[2] * 255 - b, 2);
			if (dist < bd) {
				bd = dist;
				best = d;
			}
		}
		return best;
	}


	/** True if a registered building owned by another kingdom sits inside the castle footprint. */
	private static boolean foreignBuildingIn(WIState state, int cx, int cz, int r, int kingdomId) {
		for (Long key : state.buildings.keySet()) {
			BlockPos p = BlockPos.fromLong(key);
			if (Math.abs(p.getX() - cx) > r || Math.abs(p.getZ() - cz) > r) continue;
			int owner = TerritoryManager.ownerAt(state, p);
			if (owner != 0 && owner != kingdomId) return true;
		}
		return false;
	}

	private static void set(ServerWorld w, int x, int y, int z, BlockState s) {
		w.setBlockState(new BlockPos(x, y, z), s, Block.NOTIFY_LISTENERS);
	}

	public static boolean build(ServerWorld w, WIState state, Territory cap, Kingdom k) {
		int cx = TerritoryManager.centerX(cap), cz = TerritoryManager.centerZ(cap);
		// Never bulldoze a build that already belongs to someone else.
		if (foreignBuildingIn(state, cx, cz, 12, k.id)) return false;
		// Load every affected chunk once up front instead of once per column.
		for (int chx = (cx - 12) >> 4; chx <= (cx + 12) >> 4; chx++)
			for (int chz = (cz - 12) >> 4; chz <= (cz + 12) >> 4; chz++) w.getChunk(chx, chz);
		int fy = TerritoryManager.topY(w, cx, cz);
		BlockState brick = Blocks.STONE_BRICKS.getDefaultState();
		BlockState air = Blocks.AIR.getDefaultState();
		for (int dx = -12; dx <= 12; dx++) {
			for (int dz = -12; dz <= 12; dz++) {
				int x = cx + dx, z = cz + dz;
				// foundation
				for (int y = fy - 1; y >= fy - 10; y--) {
					BlockState cur = w.getBlockState(new BlockPos(x, y, z));
					if (cur.isSolidBlock(w, new BlockPos(x, y, z)) && !cur.isOf(Blocks.OAK_LEAVES)) break;
					set(w, x, y, z, Blocks.COBBLESTONE.getDefaultState());
				}
				for (int y = fy; y <= fy + 16; y++) set(w, x, y, z, air);
				if (Math.max(Math.abs(dx), Math.abs(dz)) <= 11) set(w, x, fy - 1, z, (dx + dz) % 5 == 0 ? Blocks.MOSSY_STONE_BRICKS.getDefaultState() : brick);
			}
		}
		// outer wall
		for (int dx = -10; dx <= 10; dx++) {
			for (int dz = -10; dz <= 10; dz++) {
				if (Math.max(Math.abs(dx), Math.abs(dz)) != 10) continue;
				for (int y = 0; y <= 4; y++) set(w, cx + dx, fy + y, cz + dz, brick);
				if ((dx + dz) % 2 == 0) set(w, cx + dx, fy + 5, cz + dz, brick);
			}
		}
		// gate (south)
		for (int dx = -1; dx <= 1; dx++) {
			for (int y = 0; y <= 3; y++) set(w, cx + dx, fy + y, cz + 10, air);
			set(w, cx + dx, fy + 4, cz + 10, Blocks.STONE_BRICK_SLAB.getDefaultState());
			set(w, cx + dx, fy, cz + 10, ModBlocks.FORTRESS_GATE.getDefaultState());
		}
		// corner towers
		for (int sx = -1; sx <= 1; sx += 2) {
			for (int sz = -1; sz <= 1; sz += 2) {
				int tx = cx + sx * 10, tz = cz + sz * 10;
				for (int ex = -2; ex <= 2; ex++) {
					for (int ez = -2; ez <= 2; ez++) {
						boolean edge = Math.max(Math.abs(ex), Math.abs(ez)) == 2;
						for (int y = 0; y <= 9; y++) {
							boolean window = y == 6 && (ex == 0 || ez == 0) && edge;
							set(w, tx + ex, fy + y, tz + ez, edge && !window ? brick : air);
						}
						if (!edge) set(w, tx + ex, fy + 4, tz + ez, Blocks.OAK_PLANKS.getDefaultState());
						if (edge && (ex + ez) % 2 == 0) set(w, tx + ex, fy + 10, tz + ez, brick);
					}
				}
				set(w, tx, fy + 9, tz, Blocks.LANTERN.getDefaultState());
			}
		}
		// keep
		for (int dx = -4; dx <= 4; dx++) {
			for (int dz = -4; dz <= 4; dz++) {
				boolean edge = Math.max(Math.abs(dx), Math.abs(dz)) == 4;
				set(w, cx + dx, fy - 1, cz + dz, Blocks.POLISHED_ANDESITE.getDefaultState());
				for (int y = 0; y <= 7; y++) {
					boolean window = (y == 3 || y == 4) && edge && (Math.abs(dx) == 2 || Math.abs(dz) == 2);
					set(w, cx + dx, fy + y, cz + dz, edge && !window ? brick : air);
				}
				set(w, cx + dx, fy + 8, cz + dz, brick);
				if (edge && (dx + dz) % 2 == 0) set(w, cx + dx, fy + 9, cz + dz, brick);
			}
		}
		for (int y = 0; y <= 2; y++) set(w, cx, fy + y, cz + 4, air);
		set(w, cx, fy, cz, ModBlocks.KINGDOM_CORE.getDefaultState());
		set(w, cx + 2, fy, cz + 2, ModBlocks.TOWN_HALL.getDefaultState());
		set(w, cx - 2, fy, cz + 2, ModBlocks.WAREHOUSE.getDefaultState());
		state.buildings.put(new BlockPos(cx + 2, fy, cz + 2).asLong(), BuildingType.TOWN_HALL.ordinal());
		state.buildings.put(new BlockPos(cx - 2, fy, cz + 2).asLong(), BuildingType.WAREHOUSE.ordinal());
		for (int sx = -1; sx <= 1; sx += 2) for (int sz = -1; sz <= 1; sz += 2) set(w, cx + sx * 3, fy, cz + sz * 3, Blocks.LANTERN.getDefaultState());
		// banner on the roof
		DyeColor dye = nearestDye(k.color);
		for (int y = 9; y <= 12; y++) set(w, cx, fy + y, cz, Blocks.OAK_FENCE.getDefaultState());
		Block banner = Registries.BLOCK.get(new Identifier("minecraft", dye.getName() + "_banner"));
		set(w, cx, fy + 13, cz, banner.getDefaultState());
		state.markDirty();
		return true;
	}
}
