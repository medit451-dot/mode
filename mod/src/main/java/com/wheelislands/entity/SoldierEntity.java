package com.wheelislands.entity;

import com.wheelislands.config.WIConfig;
import com.wheelislands.data.Kingdom;
import com.wheelislands.data.UnitType;
import com.wheelislands.data.WIState;
import com.wheelislands.logic.ArmyManager;
import com.wheelislands.logic.CommandType;
import com.wheelislands.logic.G;
import com.wheelislands.registry.ModItems;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.FireballEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.entity.ai.RangedAttackMob;
import net.minecraft.item.DyeableItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

/**
 * Military unit of a kingdom. One lightweight entity class for all eight unit types; behaviour is data driven
 * (UnitType) and AI work is throttled (target scans and path updates only every few ticks).
 */
public class SoldierEntity extends PathAwareEntity implements RangedAttackMob {
	private static final TrackedData<Integer> KINGDOM = DataTracker.registerData(SoldierEntity.class, TrackedDataHandlerRegistry.INTEGER);
	private static final TrackedData<Integer> UNIT = DataTracker.registerData(SoldierEntity.class, TrackedDataHandlerRegistry.INTEGER);
	private static final TrackedData<Integer> CMD = DataTracker.registerData(SoldierEntity.class, TrackedDataHandlerRegistry.INTEGER);

	public UUID owner;
	public UUID targetEnemy;
	public BlockPos guardPos, moveTarget, patrolA, patrolB, home;
	private boolean patrolToB = true;
	private boolean accounted;

	public SoldierEntity(EntityType<? extends SoldierEntity> type, World world) {
		super(type, world);
		this.experiencePoints = 0;
	}

	public static DefaultAttributeContainer.Builder createAttributes() {
		return MobEntity.createMobAttributes()
				.add(EntityAttributes.GENERIC_MAX_HEALTH, 30)
				.add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.3)
				.add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 5)
				.add(EntityAttributes.GENERIC_ARMOR, 0)
				.add(EntityAttributes.GENERIC_FOLLOW_RANGE, 32);
	}

	@Override
	protected void initDataTracker() {
		super.initDataTracker();
		dataTracker.startTracking(KINGDOM, 0);
		dataTracker.startTracking(UNIT, 0);
		dataTracker.startTracking(CMD, CommandType.GUARD.ordinal());
	}

	public int getKingdomId() {
		return dataTracker.get(KINGDOM);
	}

	public UnitType getUnitType() {
		return UnitType.of(dataTracker.get(UNIT));
	}

	public CommandType getCommand() {
		return CommandType.of(dataTracker.get(CMD));
	}

	public void markAccounted() {
		accounted = true;
	}

	// ------------------------------------------------------------------ setup

	public void setup(UnitType t, Kingdom k, UUID owner, BlockPos home) {
		dataTracker.set(KINGDOM, k.id);
		dataTracker.set(UNIT, t.ordinal());
		this.owner = owner;
		this.home = home;
		applyStats(t);
		equipFor(t, k.color);
		setPersistent();
		setCustomName(Text.translatable(t.key()));
		giveCommand(CommandType.FOLLOW, owner, getBlockPos(), null);
	}

	private void applyStats(UnitType t) {
		getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH).setBaseValue(t.health);
		getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED).setBaseValue(t.speed);
		getAttributeInstance(EntityAttributes.GENERIC_ATTACK_DAMAGE).setBaseValue(t.damage);
		getAttributeInstance(EntityAttributes.GENERIC_ARMOR).setBaseValue(t.armor * 0.6);
		if (t == UnitType.KNIGHT || t == UnitType.HEAVY || t == UnitType.SIEGE) {
			getAttributeInstance(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE).setBaseValue(t == UnitType.KNIGHT ? 0.6 : 0.4);
		}
		setHealth((float) t.health);
	}

	private static ItemStack dyed(Item item, int color) {
		ItemStack st = new ItemStack(item);
		if (item instanceof DyeableItem d) d.setColor(st, color);
		return st;
	}

	private void equipFor(UnitType t, int color) {
		for (EquipmentSlot s : EquipmentSlot.values()) {
			equipStack(s, ItemStack.EMPTY);
			setEquipmentDropChance(s, 0f);
		}
		ItemStack shield = new ItemStack(Items.SHIELD);
		switch (t) {
			case SWORDSMAN -> {
				equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
				equipStack(EquipmentSlot.OFFHAND, shield);
				equipStack(EquipmentSlot.HEAD, dyed(Items.LEATHER_HELMET, color));
				equipStack(EquipmentSlot.CHEST, dyed(Items.LEATHER_CHESTPLATE, color));
			}
			case ARCHER -> {
				equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
				equipStack(EquipmentSlot.HEAD, dyed(Items.LEATHER_HELMET, color));
				equipStack(EquipmentSlot.CHEST, dyed(Items.LEATHER_CHESTPLATE, color));
			}
			case SPEARMAN -> {
				equipStack(EquipmentSlot.MAINHAND, new ItemStack(ModItems.SPEAR));
				equipStack(EquipmentSlot.OFFHAND, shield);
				equipStack(EquipmentSlot.CHEST, dyed(Items.LEATHER_CHESTPLATE, color));
				equipStack(EquipmentSlot.LEGS, dyed(Items.LEATHER_LEGGINGS, color));
			}
			case HEAVY -> {
				equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
				equipStack(EquipmentSlot.OFFHAND, shield);
				equipStack(EquipmentSlot.HEAD, dyed(Items.LEATHER_HELMET, color));
				equipStack(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
				equipStack(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
				equipStack(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
			}
			case KNIGHT -> {
				equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
				equipStack(EquipmentSlot.OFFHAND, shield);
				equipStack(EquipmentSlot.HEAD, dyed(Items.LEATHER_HELMET, color));
				equipStack(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
				equipStack(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
				equipStack(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
			}
			case SCOUT -> {
				equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.STONE_SWORD));
				equipStack(EquipmentSlot.CHEST, dyed(Items.LEATHER_CHESTPLATE, color));
				equipStack(EquipmentSlot.FEET, dyed(Items.LEATHER_BOOTS, color));
			}
			case ENGINEER -> {
				equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_PICKAXE));
				equipStack(EquipmentSlot.HEAD, dyed(Items.LEATHER_HELMET, color));
				equipStack(EquipmentSlot.CHEST, dyed(Items.LEATHER_CHESTPLATE, color));
			}
			case SIEGE -> {
				equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.CROSSBOW));
				equipStack(EquipmentSlot.HEAD, dyed(Items.LEATHER_HELMET, color));
				equipStack(EquipmentSlot.CHEST, dyed(Items.LEATHER_CHESTPLATE, color));
				equipStack(EquipmentSlot.LEGS, dyed(Items.LEATHER_LEGGINGS, color));
			}
		}
	}

	// ------------------------------------------------------------------ commands

	public void giveCommand(CommandType c, UUID owner, BlockPos pos, UUID enemy) {
		dataTracker.set(CMD, c.ordinal());
		this.owner = owner;
		this.targetEnemy = enemy;
		switch (c) {
			case GUARD -> guardPos = pos;
			case PATROL -> {
				patrolA = getBlockPos();
				patrolB = pos;
				patrolToB = true;
			}
			case MOVE, ATTACK -> moveTarget = pos;
			default -> {
			}
		}
		if (c != CommandType.ATTACK) setTarget(null);
		getNavigation().stop();
	}

	@Override
	protected void initGoals() {
		goalSelector.add(0, new SwimGoal(this));
		goalSelector.add(1, new RetreatGoal(this));
		goalSelector.add(2, new SoldierRangedGoal(this));
		goalSelector.add(2, new SoldierMeleeGoal(this));
		goalSelector.add(4, new CommandGoal(this));
		goalSelector.add(8, new LookAtEntityGoal(this, PlayerEntity.class, 8.0f));
		goalSelector.add(9, new LookAroundGoal(this));
		targetSelector.add(1, new EnemyScanGoal(this));
	}

	@Override
	public boolean canImmediatelyDespawn(double distanceSquared) {
		return false;
	}

	@Override
	public void remove(RemovalReason reason) {
		if (!getWorld().isClient && reason.shouldDestroy() && !accounted) {
			accounted = true;
			ArmyManager.unitRemoved(this);
		}
		super.remove(reason);
	}

	// ------------------------------------------------------------------ ranged

	@Override
	public void attack(LivingEntity target, float pullProgress) {
		UnitType t = getUnitType();
		if (t == UnitType.SIEGE) {
			double dx = target.getX() - getX();
			double dy = target.getBodyY(0.5) - (getY() + 1.6);
			double dz = target.getZ() - getZ();
			FireballEntity f = new FireballEntity(getWorld(), this, dx, dy, dz, 1);
			f.setPosition(getX(), getY() + 1.6, getZ());
			getWorld().spawnEntity(f);
			playSound(SoundEvents.ENTITY_BLAZE_SHOOT, 1.0f, 0.6f);
			return;
		}
		ItemStack bow = getStackInHand(ProjectileUtil.getHandPossiblyHolding(this, Items.BOW));
		PersistentProjectileEntity arrow = ProjectileUtil.createArrowProjectile(this, new ItemStack(Items.ARROW), pullProgress);
		double dx = target.getX() - getX();
		double dy = target.getBodyY(0.3333) - arrow.getY();
		double dz = target.getZ() - getZ();
		double dist = Math.sqrt(dx * dx + dz * dz);
		arrow.setVelocity(dx, dy + dist * 0.2, dz, 1.6f, 6.0f);
		arrow.setDamage(Math.max(1.5, t.damage * 0.6));
		playSound(SoundEvents.ENTITY_SKELETON_SHOOT, 1.0f, 1.0f / (getRandom().nextFloat() * 0.4f + 0.8f));
		getWorld().spawnEntity(arrow);
	}

	// ------------------------------------------------------------------ persistence

	@Override
	public void writeCustomDataToNbt(NbtCompound n) {
		super.writeCustomDataToNbt(n);
		n.putInt("Kingdom", getKingdomId());
		n.putInt("Unit", getUnitType().ordinal());
		n.putInt("Cmd", getCommand().ordinal());
		if (owner != null) n.putUuid("Owner", owner);
		if (targetEnemy != null) n.putUuid("Enemy", targetEnemy);
		putPos(n, "Guard", guardPos);
		putPos(n, "Move", moveTarget);
		putPos(n, "PatA", patrolA);
		putPos(n, "PatB", patrolB);
		putPos(n, "Home", home);
	}

	@Override
	public void readCustomDataFromNbt(NbtCompound n) {
		super.readCustomDataFromNbt(n);
		dataTracker.set(KINGDOM, n.getInt("Kingdom"));
		dataTracker.set(UNIT, n.getInt("Unit"));
		dataTracker.set(CMD, n.getInt("Cmd"));
		owner = n.containsUuid("Owner") ? n.getUuid("Owner") : null;
		targetEnemy = n.containsUuid("Enemy") ? n.getUuid("Enemy") : null;
		guardPos = getPos(n, "Guard");
		moveTarget = getPos(n, "Move");
		patrolA = getPos(n, "PatA");
		patrolB = getPos(n, "PatB");
		home = getPos(n, "Home");
		setPersistent();
		UnitType t = getUnitType();
		applyStatsKeepHealth(t);
		if (!hasCustomName()) setCustomName(Text.translatable(t.key()));
	}

	private void applyStatsKeepHealth(UnitType t) {
		float hp = getHealth();
		getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH).setBaseValue(t.health);
		getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED).setBaseValue(t.speed);
		getAttributeInstance(EntityAttributes.GENERIC_ATTACK_DAMAGE).setBaseValue(t.damage);
		getAttributeInstance(EntityAttributes.GENERIC_ARMOR).setBaseValue(t.armor * 0.6);
		setHealth(Math.min(hp, (float) t.health));
	}

	private static void putPos(NbtCompound n, String k, BlockPos p) {
		if (p != null) n.putLong(k, p.asLong());
	}

	private static BlockPos getPos(NbtCompound n, String k) {
		return n.contains(k) ? BlockPos.fromLong(n.getLong(k)) : null;
	}

	// ------------------------------------------------------------------ goals

	private static boolean idle(SoldierEntity u) {
		return u.getTarget() == null || !u.getTarget().isAlive();
	}

	static final class RetreatGoal extends Goal {
		private final SoldierEntity u;

		RetreatGoal(SoldierEntity u) {
			this.u = u;
			setControls(EnumSet.of(Control.MOVE, Control.LOOK));
		}

		@Override
		public boolean canStart() {
			CommandType c = u.getCommand();
			return c == CommandType.RETREAT || c == CommandType.RETURN;
		}

		@Override
		public void start() {
			u.setTarget(null);
		}

		@Override
		public boolean shouldContinue() {
			return canStart();
		}

		@Override
		public void tick() {
			BlockPos h = u.home != null ? u.home : u.getBlockPos();
			u.setTarget(null);
			if (u.age % 10 == 0 || u.getNavigation().isIdle()) u.getNavigation().startMovingTo(h.getX() + 0.5, h.getY(), h.getZ() + 0.5, 1.4);
			if (u.squaredDistanceTo(h.getX() + 0.5, h.getY(), h.getZ() + 0.5) < 12) {
				if (u.getCommand() == CommandType.RETURN) {
					ArmyManager.store(u);
				} else {
					u.giveCommand(CommandType.GUARD, u.owner, h, null);
				}
			}
		}
	}

	static final class CommandGoal extends Goal {
		private final SoldierEntity u;
		private int cooldown;

		CommandGoal(SoldierEntity u) {
			this.u = u;
			setControls(EnumSet.of(Control.MOVE));
		}

		@Override
		public boolean canStart() {
			return idle(u);
		}

		@Override
		public boolean shouldContinue() {
			return idle(u);
		}

		@Override
		public void tick() {
			if (--cooldown > 0) return;
			cooldown = WIConfig.get().aiThinkInterval;
			CommandType c = u.getCommand();
			switch (c) {
				case FOLLOW, ESCORT -> {
					PlayerEntity p = u.owner == null ? null : u.getWorld().getPlayerByUuid(u.owner);
					if (p == null) return;
					double d = u.squaredDistanceTo(p);
					if (d > 48 * 48 && !u.getWorld().isClient) {
						u.refreshPositionAndAngles(p.getX() + 1.5, p.getY(), p.getZ() + 1.5, u.getYaw(), 0);
						u.getNavigation().stop();
					} else if (d > 16) {
						u.getNavigation().startMovingTo(p, 1.15);
					} else if (d < 6) {
						u.getNavigation().stop();
					}
				}
				case GUARD -> {
					BlockPos g = u.guardPos != null ? u.guardPos : u.getBlockPos();
					if (u.squaredDistanceTo(g.getX() + 0.5, g.getY(), g.getZ() + 0.5) > 16) u.getNavigation().startMovingTo(g.getX() + 0.5, g.getY(), g.getZ() + 0.5, 1.0);
				}
				case PATROL -> {
					if (u.patrolA == null || u.patrolB == null) return;
					BlockPos t = u.patrolToB ? u.patrolB : u.patrolA;
					if (u.squaredDistanceTo(t.getX() + 0.5, t.getY(), t.getZ() + 0.5) < 9) u.patrolToB = !u.patrolToB;
					else u.getNavigation().startMovingTo(t.getX() + 0.5, t.getY(), t.getZ() + 0.5, 0.9);
				}
				case MOVE, ATTACK -> {
					BlockPos t = u.moveTarget;
					if (t == null) return;
					if (c == CommandType.ATTACK && u.targetEnemy != null && u.getWorld() instanceof net.minecraft.server.world.ServerWorld sw) {
						Entity e = sw.getEntity(u.targetEnemy);
						if (e instanceof LivingEntity le && le.isAlive()) {
							u.setTarget(le);
							return;
						}
						u.targetEnemy = null;
					}
					if (u.squaredDistanceTo(t.getX() + 0.5, t.getY(), t.getZ() + 0.5) < 9) {
						u.giveCommand(CommandType.GUARD, u.owner, t, null);
					} else {
						u.getNavigation().startMovingTo(t.getX() + 0.5, t.getY(), t.getZ() + 0.5, 1.15);
					}
				}
				default -> {
				}
			}
		}
	}

	static final class SoldierMeleeGoal extends MeleeAttackGoal {
		private final SoldierEntity u;

		SoldierMeleeGoal(SoldierEntity u) {
			super(u, 1.2, true);
			this.u = u;
		}

		@Override
		public boolean canStart() {
			UnitType.Behavior b = u.getUnitType().behavior;
			return (b == UnitType.Behavior.MELEE || b == UnitType.Behavior.ENGINEER) && super.canStart();
		}
	}

	static final class SoldierRangedGoal extends Goal {
		private final SoldierEntity u;
		private int cooldown;

		SoldierRangedGoal(SoldierEntity u) {
			this.u = u;
			setControls(EnumSet.of(Control.MOVE, Control.LOOK));
		}

		private boolean ranged() {
			UnitType.Behavior b = u.getUnitType().behavior;
			return b == UnitType.Behavior.RANGED || b == UnitType.Behavior.SIEGE;
		}

		@Override
		public boolean canStart() {
			return ranged() && !idle(u);
		}

		@Override
		public boolean shouldContinue() {
			return canStart();
		}

		@Override
		public void tick() {
			LivingEntity t = u.getTarget();
			if (t == null) return;
			double range = u.getUnitType() == UnitType.SIEGE ? 26 : 18;
			double d = u.squaredDistanceTo(t);
			boolean see = u.getVisibilityCache().canSee(t);
			u.getLookControl().lookAt(t, 30, 30);
			if (see && d <= range * range) {
				u.getNavigation().stop();
				if (--cooldown <= 0) {
					u.attack(t, 1.0f);
					u.swingHand(Hand.MAIN_HAND);
					cooldown = u.getUnitType() == UnitType.SIEGE ? 80 : 30;
				}
			} else if (u.age % 10 == 0) {
				u.getNavigation().startMovingTo(t, 1.0);
			}
		}
	}

	/** Throttled scan for enemies: players/soldiers of kingdoms at war and monsters near the unit. */
	static final class EnemyScanGoal extends Goal {
		private final SoldierEntity u;
		private int cooldown;

		EnemyScanGoal(SoldierEntity u) {
			this.u = u;
			setControls(EnumSet.of(Control.TARGET));
		}

		@Override
		public boolean canStart() {
			if (!idle(u)) return false;
			CommandType c = u.getCommand();
			if (c == CommandType.RETREAT || c == CommandType.RETURN || c == CommandType.MOVE) return false;
			if (--cooldown > 0) return false;
			cooldown = WIConfig.get().aiThinkInterval * 2 + u.getRandom().nextInt(6);
			if (u.getServer() == null) return false;
			WIState s = G.state(u.getServer());
			int kid = u.getKingdomId();
			double r = u.getUnitType() == UnitType.SCOUT ? 30 : 20;
			List<LivingEntity> list = u.getWorld().getEntitiesByClass(LivingEntity.class, u.getBoundingBox().expand(r, 8, r),
					e -> e != u && e.isAlive() && !e.isInvulnerable() && ArmyManager.isEnemyOf(s, kid, e)
							&& !(e instanceof PlayerEntity pl && (pl.isCreative() || pl.isSpectator()))
							&& (e instanceof ServerPlayerEntity || e instanceof SoldierEntity || u.squaredDistanceTo(e) < 14 * 14));
			LivingEntity best = null;
			double bd = Double.MAX_VALUE;
			for (LivingEntity e : list) {
				double d = u.squaredDistanceTo(e);
				if (d < bd) {
					bd = d;
					best = e;
				}
			}
			if (best == null) return false;
			u.setTarget(best);
			return true;
		}

		@Override
		public boolean shouldContinue() {
			LivingEntity t = u.getTarget();
			return t != null && t.isAlive() && u.squaredDistanceTo(t) < 40 * 40;
		}

		@Override
		public void stop() {
			if (u.getTarget() != null && !u.getTarget().isAlive()) u.setTarget(null);
		}
	}
}
