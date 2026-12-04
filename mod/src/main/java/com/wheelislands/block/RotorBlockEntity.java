package com.wheelislands.block;

import com.wheelislands.registry.ModBlockEntities;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.util.math.BlockPos;

/** Data-less block entity whose renderer draws the spinning gear of cogwheels and windmills. */
public class RotorBlockEntity extends BlockEntity {
	public RotorBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.ROTOR, pos, state);
	}
}
