package com.wheelislands.entity;

import com.wheelislands.config.WIConfig;
import com.wheelislands.data.ShipType;
import com.wheelislands.data.WIState;
import com.wheelislands.logic.G;
import com.wheelislands.registry.ModItems;
import com.wheelislands.registry.ModSounds;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.SmallFireballEntity;
import net.minecraft.entity.vehicle.BoatEntity;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.screen.SimpleNamedScreenHandlerFactory;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.ItemScatterer;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * A real boat-physics ship (extends BoatEntity so water physics, steering and networking are vanilla and
 * synchronised between players). Adds ship classes, seats, a cargo hold, kingdom ownership and trade delivery.
 */
public class ShipEntity extends BoatEntity {
	private static final TrackedData<Integer> SHIP_TYPE = DataTracker.registerData(ShipEntity.class, TrackedDataHandlerRegistry.INTEGER);
	private static final TrackedData<Integer> KINGDOM = DataTracker.registerData(ShipEntity.class, TrackedDataHandlerRegistry.INTEGER);

	public final SimpleInventory cargo = new SimpleInventory(27);
	private int fireCooldown;

	public ShipEntity(EntityType<? extends ShipEntity> type, World world) {
		super(type, world);
	}

	@Override
	protected void initDataTracker() {
		super.initDataTracker();
		dataTracker.startTracking(SHIP_TYPE, 0);
		dataTracker.startTracking(KINGDOM, 0);
	}

	public ShipType getShipType() {
		return ShipType.of(dataTracker.get(SHIP_TYPE));
	}

	public void setShipType(ShipType t) {
		dataTracker.set(SHIP_TYPE, t.ordinal());
	}

	public int getKingdomId() {
		return dataTracker.get(KINGDOM);
	}

	public void setKingdomId(int id) {
		dataTracker.set(KINGDOM, id);
	}

	@Override
	public void onTrackedDataSet(net.minecraft.entity.data.TrackedData<?> data) {
		super.onTrackedDataSet(data);
		if (SHIP_TYPE.equals(data)) calculateDimensions();
	}

	@Override
	public EntityDimensions getDimensions(EntityPose pose) {
		return EntityDimensions.fixed(1.375f * getShipType().scale, 0.5625f);
	}

	@Override
	protected int getMaxPassengers() {
		return getShipType().seats;
	}

	@Override
	protected boolean canAddPassenger(Entity passenger) {
		return getPassengerList().size() < getMaxPassengers() && !isSubmergedIn(net.minecraft.registry.tag.FluidTags.WATER);
	}

	@Override
	protected void updatePassengerPosition(Entity passenger, Entity.PositionUpdater positionUpdater) {
		if (!hasPassenger(passenger)) return;
		int i = getPassengerList().indexOf(passenger);
		float s = getShipType().scale;
		double fwd = i == 0 ? 0.25 * s : -0.35 * s * ((i + 1) / 2);
		double side = i >= 2 ? ((i % 2 == 0) ? 0.45 : -0.45) * s : 0.0;
		if (i == 1) side = 0.0;
		Vec3d v = new Vec3d(fwd, 0.0, side).rotateY(-getYaw() * ((float) Math.PI / 180f) - ((float) Math.PI / 2f));
		positionUpdater.accept(passenger, getX() + v.x, getY() + getMountedHeightOffset() + passenger.getHeightOffset(), getZ() + v.z);
		passenger.setBodyYaw(passenger.getBodyYaw() + 0.0f);
	}

	@Override
	public void tick() {
		super.tick();
		ShipType t = getShipType();
		LivingEntity c = getControllingPassenger();
		if (c instanceof PlayerEntity p && isTouchingWater() && p.forwardSpeed > 0) {
			double extra = 0.04 * (t.thrust - 1.0);
			double yaw = getYaw() * Math.PI / 180.0;
			Vec3d vel = getVelocity();
			Vec3d nv = vel.add(-Math.sin(yaw) * extra, 0, Math.cos(yaw) * extra);
			double horizontal = Math.sqrt(nv.x * nv.x + nv.z * nv.z);
			double max = 0.45 + 0.1 * t.thrust;
			if (horizontal > max) nv = new Vec3d(nv.x / horizontal * max, nv.y, nv.z / horizontal * max);
			setVelocity(nv);
		}
		if (getWorld().isClient) return;
		if (t == ShipType.TRADE && age % 40 == 0 && !cargo.isEmpty()) ShipTrade.tryDeliver(this);
		if (t == ShipType.WAR && WIConfig.get().enableShips) warshipFire();
	}

	/**
	 * Warship broadside: three fireballs per volley, aimed at enemy troops, enemy players and enemy ships.
	 * A crew is required, so empty hulls do not turn into floating gun platforms.
	 */
	private void warshipFire() {
		if (fireCooldown-- > 0 || getPassengerList().isEmpty() || getServer() == null || getKingdomId() == 0) return;
		WIState s = G.state(getServer());
		Entity best = null;
		double bd = 32 * 32;

		for (LivingEntity e : getWorld().getEntitiesByClass(LivingEntity.class, getBoundingBox().expand(32, 12, 32),
				e -> e.isAlive() && com.wheelislands.logic.ArmyManager.isEnemyOf(s, getKingdomId(), e) && !(e instanceof net.minecraft.entity.mob.HostileEntity))) {
			double d = squaredDistanceTo(e);
			if (d < bd) {
				bd = d;
				best = e;
			}
		}
		// Naval battles: enemy hulls are valid targets, otherwise fleets would never fight each other.
		for (ShipEntity sh : getWorld().getEntitiesByClass(ShipEntity.class, getBoundingBox().expand(32, 12, 32),
				sh -> sh != this && sh.getKingdomId() != 0 && s.atWar(getKingdomId(), sh.getKingdomId()))) {
			double d = squaredDistanceTo(sh);
			if (d < bd) {
				bd = d;
				best = sh;
			}
		}
		if (best == null) return;
		fireCooldown = 80;

		double targetY = best instanceof LivingEntity le ? le.getBodyY(0.5) : best.getY() + 0.5;
		Vec3d dir = new Vec3d(best.getX() - getX(), targetY - (getY() + 1.0), best.getZ() - getZ());
		double baseYaw = Math.atan2(dir.z, dir.x);
		double horizontal = Math.sqrt(dir.x * dir.x + dir.z * dir.z);
		int shots = 3;
		for (int i = 0; i < shots; i++) {
			double spread = Math.toRadians(com.wheelislands.logic.SiegeMath.broadsideOffset(i, shots, 12));
			double yaw = baseYaw + spread;
			Vec3d v = new Vec3d(Math.cos(yaw) * horizontal, dir.y, Math.sin(yaw) * horizontal);
			SmallFireballEntity f = new SmallFireballEntity(getWorld(), getX(), getY() + 1.0, getZ(), v.x, v.y, v.z);
			if (getControllingPassenger() != null) f.setOwner(getControllingPassenger());
			getWorld().spawnEntity(f);
		}
		if (getWorld() instanceof net.minecraft.server.world.ServerWorld sw) {
			sw.spawnParticles(net.minecraft.particle.ParticleTypes.LARGE_SMOKE, getX(), getY() + 1.2, getZ(), 12, 0.6, 0.3, 0.6, 0.02);
			sw.playSound(null, getX(), getY(), getZ(), ModSounds.CANNON_FIRE, net.minecraft.sound.SoundCategory.NEUTRAL, 2.0f, 1.1f);
		}
	}

	public boolean mayUse(ServerPlayerEntity p) {
		if (getKingdomId() == 0 || p.getServer() == null) return true;
		WIState s = G.state(p.getServer());
		int pk = s.kingdomId(p.getUuid());
		return pk == getKingdomId() || s.friendly(pk, getKingdomId()) || (p.isCreative() && p.hasPermissionLevel(2));
	}

	@Override
	public ActionResult interact(PlayerEntity player, Hand hand) {
		if (player instanceof ServerPlayerEntity sp) {
			if (!mayUse(sp)) {
				G.tell(sp, "err.wheelislands.ship_locked");
				return ActionResult.FAIL;
			}
			if (player.shouldCancelInteraction() && getShipType().cargoSlots > 0) {
				int rows = getShipType().cargoSlots >= 27 ? 3 : 1;
				sp.openHandledScreen(new SimpleNamedScreenHandlerFactory((syncId, inv, pl) -> new GenericContainerScreenHandler(
						rows == 3 ? ScreenHandlerType.GENERIC_9X3 : ScreenHandlerType.GENERIC_9X1, syncId, inv, cargo, rows),
						Text.translatable(getShipType().key())));
				return ActionResult.SUCCESS;
			}
		}
		return super.interact(player, hand);
	}

	@Override
	public Item asItem() {
		return switch (getShipType()) {
			case SCOUT -> ModItems.SHIP_SCOUT;
			case TRANSPORT -> ModItems.SHIP_TRANSPORT;
			case TRADE -> ModItems.SHIP_TRADE;
			case WAR -> ModItems.SHIP_WAR;
		};
	}

	@Override
	protected void dropItems(DamageSource source) {
		dropStack(new ItemStack(asItem()));
		ItemScatterer.spawn(getWorld(), getBlockPos(), cargo);
	}

	@Override
	public boolean damage(DamageSource source, float amount) {
		// ships of one kingdom (and allies) cannot be wrecked by their own side
		if (source.getAttacker() instanceof ServerPlayerEntity sp && getServer() != null && getKingdomId() != 0) {
			WIState s = G.state(getServer());
			int pk = s.kingdomId(sp.getUuid());
			if (pk != 0 && (pk == getKingdomId() || s.friendly(pk, getKingdomId()))) return false;
		}
		return super.damage(source, amount * (float) (1.0 / Math.max(1.0, getShipType().maxHealth / 40.0)));
	}

	@Override
	protected void writeCustomDataToNbt(NbtCompound nbt) {
		super.writeCustomDataToNbt(nbt);
		nbt.putInt("ShipType", getShipType().ordinal());
		nbt.putInt("Kingdom", getKingdomId());
		nbt.put("Cargo", cargo.toNbtList());
	}

	@Override
	protected void readCustomDataFromNbt(NbtCompound nbt) {
		super.readCustomDataFromNbt(nbt);
		dataTracker.set(SHIP_TYPE, nbt.getInt("ShipType"));
		dataTracker.set(KINGDOM, nbt.getInt("Kingdom"));
		cargo.readNbtList(nbt.getList("Cargo", 10));
	}

}
