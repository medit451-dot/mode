package com.wheelislands.logic;

import com.wheelislands.registry.ModBlocks;
import net.minecraft.block.Block;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

/**
 * The mod's own tiny mechanical power network (no Create dependency):
 * a Windmill Generator (needs open sky) powers every Cogwheel connected to it (6-neighbour, max 48 blocks);
 * industrial buildings next to a powered cogwheel (or next to a generator) are "powered".
 */
public final class PowerNet {
	public static final int MAX_NODES = 48;

	private PowerNet() {
	}

	public static boolean isGenerating(World w, BlockPos pos) {
		return w.getBlockState(pos).isOf(ModBlocks.WINDMILL) && w.isSkyVisible(pos.up());
	}

	/** True if the cogwheel network containing {@code start} (a cogwheel) reaches a working generator. */
	public static boolean hasSource(World w, BlockPos start) {
		Set<Long> seen = new HashSet<>();
		ArrayDeque<BlockPos> q = new ArrayDeque<>();
		q.add(start);
		seen.add(start.asLong());
		while (!q.isEmpty() && seen.size() <= MAX_NODES) {
			BlockPos p = q.poll();
			for (Direction d : Direction.values()) {
				BlockPos n = p.offset(d);
				Block b = w.getBlockState(n).getBlock();
				if (b == ModBlocks.WINDMILL) {
					if (isGenerating(w, n)) return true;
				} else if (b == ModBlocks.COGWHEEL) {
					// Only cogwheels count toward the node budget; other neighbours are not queued.
					if (!seen.add(n.asLong())) continue;
					q.add(n);
				}
			}
		}
		return false;
	}

	/** Used for industrial buildings: any adjacent generator or cogwheel connected to one. */
	public static boolean hasAdjacentSource(World w, BlockPos pos) {
		for (Direction d : Direction.values()) {
			BlockPos n = pos.offset(d);
			Block b = w.getBlockState(n).getBlock();
			if (b == ModBlocks.WINDMILL && isGenerating(w, n)) return true;
			if (b == ModBlocks.COGWHEEL && hasSource(w, n)) return true;
		}
		return false;
	}
}
