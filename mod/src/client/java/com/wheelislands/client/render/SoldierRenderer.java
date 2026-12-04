package com.wheelislands.client.render;

import com.wheelislands.data.UnitType;
import com.wheelislands.entity.SoldierEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.BipedEntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.feature.ArmorFeatureRenderer;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;

/** Soldiers use the vanilla biped rig (walk, attack swing, bow/crossbow/shield poses) with a skin per unit type. */
public class SoldierRenderer extends BipedEntityRenderer<SoldierEntity, BipedEntityModel<SoldierEntity>> {
	private static final Identifier[] TEX = new Identifier[UnitType.COUNT];

	static {
		for (UnitType t : UnitType.values()) TEX[t.ordinal()] = new Identifier("wheelislands", "textures/entity/soldier/" + t.name().toLowerCase() + ".png");
	}

	public SoldierRenderer(EntityRendererFactory.Context ctx) {
		super(ctx, new BipedEntityModel<>(ctx.getPart(EntityModelLayers.ZOMBIE)), 0.5f);
		addFeature(new ArmorFeatureRenderer<>(this,
				new BipedEntityModel<>(ctx.getPart(EntityModelLayers.ZOMBIE_INNER_ARMOR)),
				new BipedEntityModel<>(ctx.getPart(EntityModelLayers.ZOMBIE_OUTER_ARMOR)),
				ctx.getModelManager()));
	}

	@Override
	public Identifier getTexture(SoldierEntity e) {
		return TEX[e.getUnitType().ordinal()];
	}

	@Override
	public void render(SoldierEntity e, float yaw, float tickDelta, MatrixStack matrices, VertexConsumerProvider vcp, int light) {
		BipedEntityModel<SoldierEntity> m = getModel();
		boolean fighting = e.getTarget() != null;
		m.rightArmPose = BipedEntityModel.ArmPose.ITEM;
		m.leftArmPose = e.getOffHandStack().isOf(Items.SHIELD) ? (fighting ? BipedEntityModel.ArmPose.BLOCK : BipedEntityModel.ArmPose.ITEM) : BipedEntityModel.ArmPose.EMPTY;
		UnitType t = e.getUnitType();
		if (t == UnitType.ARCHER && fighting) {
			m.rightArmPose = BipedEntityModel.ArmPose.BOW_AND_ARROW;
			m.leftArmPose = BipedEntityModel.ArmPose.BOW_AND_ARROW;
		} else if (t == UnitType.SIEGE && fighting) {
			m.rightArmPose = BipedEntityModel.ArmPose.CROSSBOW_HOLD;
			m.leftArmPose = BipedEntityModel.ArmPose.CROSSBOW_HOLD;
		}
		super.render(e, yaw, tickDelta, matrices, vcp, light);
	}

	@Override
	protected void scale(SoldierEntity e, MatrixStack matrices, float amount) {
		float s = switch (e.getUnitType()) {
			case KNIGHT -> 1.12f;
			case HEAVY -> 1.06f;
			case SIEGE -> 1.15f;
			case SCOUT -> 0.95f;
			default -> 1.0f;
		};
		matrices.scale(s, s, s);
	}
}
