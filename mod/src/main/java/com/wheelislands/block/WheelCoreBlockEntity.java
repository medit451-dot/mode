package com.wheelislands.block;

import com.wheelislands.registry.ModBlockEntities;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BlockEntityUpdateS2CPacket;
import net.minecraft.util.math.BlockPos;

/**
 * Hub of the Wheel. The server stores the spin parameters; every client derives the rotation from
 * (world time, start, end, startAngle, total) so all players see exactly the same animation.
 */
public class WheelCoreBlockEntity extends BlockEntity {
	public long startTime, endTime;
	public float startAngle, total;
	public int selected = -1;

	public WheelCoreBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.WHEEL_CORE, pos, state);
	}

	public void start(long st, long en, float sa, float tot, int sel) {
		this.startTime = st;
		this.endTime = en;
		this.startAngle = sa;
		this.total = tot;
		this.selected = sel;
		markDirty();
		if (world != null) world.updateListeners(pos, getCachedState(), getCachedState(), Block.NOTIFY_ALL);
	}

	/** Rotation of the wheel in degrees. */
	public float angleAt(long time, float tickDelta) {
		if (endTime <= startTime) return startAngle + total;
		float t = (float) ((time + tickDelta - startTime) / (double) (endTime - startTime));
		if (t >= 1f) return startAngle + total;
		if (t < 0f) t = 0f;
		float u = t * t * (3f - 2f * t); // smooth start-up (spin-up), then a long gradual slow-down
		float inv = 1f - u;
		return startAngle + total * (1f - inv * inv * inv);
	}

	public boolean spinning(long time) {
		return time < endTime;
	}

	@Override
	protected void writeNbt(NbtCompound n) {
		super.writeNbt(n);
		n.putLong("start", startTime);
		n.putLong("end", endTime);
		n.putFloat("startAngle", startAngle);
		n.putFloat("total", total);
		n.putInt("selected", selected);
	}

	@Override
	public void readNbt(NbtCompound n) {
		super.readNbt(n);
		startTime = n.getLong("start");
		endTime = n.getLong("end");
		startAngle = n.getFloat("startAngle");
		total = n.getFloat("total");
		selected = n.contains("selected") ? n.getInt("selected") : -1;
	}

	@Override
	public Packet<ClientPlayPacketListener> toUpdatePacket() {
		return BlockEntityUpdateS2CPacket.create(this);
	}

	@Override
	public NbtCompound toInitialChunkDataNbt() {
		return createNbt();
	}
}
