package com.wheelislands.logic;

import com.wheelislands.config.WIConfig;
import com.wheelislands.data.BuildingType;
import com.wheelislands.data.Kingdom;
import com.wheelislands.data.WIState;
import com.wheelislands.entity.ShipEntity;
import com.wheelislands.registry.ModSounds;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/**
 * Server-side gun laying and firing for the coastal batteries.
 *
 * <p>Rule set: a cannon only shoots for the kingdom that owns the plot it stands on, only while that
 * kingdom has an Arsenal, and only at kingdoms it is at war with (troops, players, warships). It never
 * hits allies or its own side, and it never damages blocks - the shot is aimed at ships, not at walls.
 */
public final class CannonManager {
	private CannonManager() {
	}

	/** Targets a cannon may shoot at. */
	private interface Target {
		Vec3d pos();

		void hit(float damage, Vec3d from);
	}

	/** Fires one volley if there is a valid target. Returns true when a shot was actually fired. */
	public static boolean fire(ServerWorld world, BlockPos pos, WIConfig cfg) {
		WIState s = G.state(world.getServer());
		int owner = TerritoryManager.ownerAt(s, pos);
		if (owner == 0) return false;
		Kingdom k = s.kingdoms.get(owner);
		if (k == null) return false;
		// Gunpowder is a state monopoly: without an Arsenal the battery is silent.
		if (EconomyManager.countBuildings(s, owner, BuildingType.ARSENAL) < 1) return false;

		int range = Math.max(8, cfg.cannonRange);
		Box box = new Box(pos).expand(range, range / 2.0 + 8, range);
		Vec3d muzzle = new Vec3d(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5);

		Target best = null;
		double bestDist = Double.MAX_VALUE;

		for (LivingEntity e : world.getEntitiesByClass(LivingEntity.class, box,
				e -> e.isAlive() && !(e instanceof HostileEntity) && ArmyManager.isEnemyOf(s, owner, e))) {
			double d = e.squaredDistanceTo(muzzle.x, muzzle.y, muzzle.z);
			if (d < bestDist && SiegeMath.inRange(Math.sqrt(d), range)) {
				bestDist = d;
				LivingEntity target = e;
				best = new Target() {
					@Override
					public Vec3d pos() {
						return new Vec3d(target.getX(), target.getBodyY(0.5), target.getZ());
					}

					@Override
					public void hit(float damage, Vec3d from) {
						target.damage(world.getDamageSources().magic(), damage);
						target.takeKnockback(0.4, from.x - target.getX(), from.z - target.getZ());
					}
				};
			}
		}

		for (ShipEntity ship : world.getEntitiesByClass(ShipEntity.class, box,
				sh -> sh.isAlive() && sh.getKingdomId() != 0 && sh.getKingdomId() != owner && s.atWar(owner, sh.getKingdomId()))) {
			double d = ship.squaredDistanceTo(muzzle.x, muzzle.y, muzzle.z);
			if (d < bestDist && SiegeMath.inRange(Math.sqrt(d), range)) {
				bestDist = d;
				ShipEntity target = ship;
				best = new Target() {
					@Override
					public Vec3d pos() {
						return new Vec3d(target.getX(), target.getY() + 0.4, target.getZ());
					}

					@Override
					public void hit(float damage, Vec3d from) {
						target.damage(world.getDamageSources().magic(), damage);
					}
				};
			}
		}

		if (best == null) return false;

		double distance = Math.sqrt(bestDist);
		float damage = SiegeMath.damageAt(distance, (float) cfg.cannonDamage, range);
		Vec3d target = best.pos();

		// Visual cannonball: a thin smoke trail from the muzzle to the impact point.
		Vec3d dir = target.subtract(muzzle);
		int steps = 14;
		for (int i = 1; i <= steps; i++) {
			Vec3d p = muzzle.add(dir.multiply(i / (double) steps));
			world.spawnParticles(ParticleTypes.SMOKE, p.x, p.y, p.z, 1, 0.0, 0.0, 0.0, 0.0);
		}
		world.spawnParticles(ParticleTypes.EXPLOSION, target.x, target.y, target.z, 2, 0.2, 0.2, 0.2, 0.0);
		world.playSound(null, pos, ModSounds.CANNON_FIRE, SoundCategory.BLOCKS, 3.0f, 0.9f + world.getRandom().nextFloat() * 0.2f);

		best.hit(damage, muzzle);
		return true;
	}

	/** True if an enemy warship currently blockades the given port (used by trade deliveries). */
	public static boolean blockaded(ServerWorld world, WIState s, BlockPos port, int portKingdom) {
		Box box = new Box(port).expand(48, 16, 48);
		for (ShipEntity sh : world.getEntitiesByClass(ShipEntity.class, box, e -> e.getKingdomId() != 0)) {
			int k = sh.getKingdomId();
			if (k != portKingdom && s.atWar(k, portKingdom)) return true;
		}
		return false;
	}

	/** Distance from an entity to the muzzle of a cannon, used for falloff. */
	public static double distanceTo(BlockPos pos, Entity e) {
		return Math.sqrt(pos.getSquaredDistance(new Vec3d(e.getX(), e.getBodyY(0.5), e.getZ())));
	}
}
