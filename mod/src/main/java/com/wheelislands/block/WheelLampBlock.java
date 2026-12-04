package com.wheelislands.block;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;

/** Indicator lamp of one wheel sector (lit by the server after the wheel stops). */
public class WheelLampBlock extends Block {
	public static final BooleanProperty LIT = BooleanProperty.of("lit");

	public WheelLampBlock(Settings settings) {
		super(settings);
		setDefaultState(getDefaultState().with(LIT, false));
	}

	@Override
	protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
		builder.add(LIT);
	}
}
