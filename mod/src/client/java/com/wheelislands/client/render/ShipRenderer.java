package com.wheelislands.client.render;

import com.wheelislands.client.ClientState;
import com.wheelislands.data.ShipType;
import com.wheelislands.entity.ShipEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.model.BoatEntityModel;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.vehicle.BoatEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** Draws the vanilla boat hull scaled per ship class, plus a mast and a sail in the kingdom colour. */
public class ShipRenderer extends EntityRenderer<ShipEntity> {
	private static final Identifier HULL = new Identifier("textures/entity/boat/dark_oak.png");
	private static final Identifier WHITE = new Identifier("wheelislands", "textures/misc/white.png");
	private final BoatEntityModel model;

	public ShipRenderer(EntityRendererFactory.Context ctx) {
		super(ctx);
		this.shadowRadius = 0.9f;
		this.model = new BoatEntityModel(ctx.getPart(EntityModelLayers.createBoat(BoatEntity.Type.DARK_OAK)));
	}

	@Override
	public Identifier getTexture(ShipEntity e) {
		return HULL;
	}

	@Override
	public void render(ShipEntity e, float yaw, float tickDelta, MatrixStack matrices, VertexConsumerProvider vcp, int light) {
		ShipType type = e.getShipType();
		float s = type.scale;
		matrices.push();
		matrices.translate(0.0, 0.375, 0.0);
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180.0f - yaw));
		float wobble = e.getDamageWobbleTicks() - tickDelta;
		float strength = Math.max(0f, e.getDamageWobbleStrength() - tickDelta);
		if (wobble > 0.0f) matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(MathHelper.sin(wobble) * wobble * strength / 10.0f * e.getDamageWobbleSide()));

		// sail + mast (entity frame: long axis = Z)
		matrices.push();
		matrices.scale(s, s, s);
		int color = e.getKingdomId() == 0 ? 0xF0F0F0 : ClientState.kingdomColor(e.getKingdomId());
		drawRig(matrices, vcp.getBuffer(RenderLayer.getEntityCutoutNoCull(WHITE)), light, color, type == ShipType.WAR);
		matrices.pop();

		matrices.scale(s, s, s);
		matrices.scale(-1.0f, -1.0f, 1.0f);
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(90.0f));
		model.setAngles(e, tickDelta, 0.0f, -0.1f, 0.0f, 0.0f);
		VertexConsumer vc = vcp.getBuffer(model.getLayer(HULL));
		model.render(matrices, vc, light, OverlayTexture.DEFAULT_UV, 1.0f, 1.0f, 1.0f, 1.0f);
		if (!e.isSubmergedInWater()) {
			VertexConsumer water = vcp.getBuffer(RenderLayer.getWaterMask());
			model.getWaterPatch().render(matrices, water, light, OverlayTexture.DEFAULT_UV);
		}
		matrices.pop();
		super.render(e, yaw, tickDelta, matrices, vcp, light);
	}

	private static void drawRig(MatrixStack m, VertexConsumer vc, int light, int rgb, boolean war) {
		int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
		// mast
		box(m, vc, light, -0.05f, 0.0f, -0.05f, 0.05f, 1.75f, 0.05f, 105, 70, 35);
		// boom
		box(m, vc, light, -0.04f, 0.45f, -0.55f, 0.04f, 0.5f, 0.55f, 90, 60, 30);
		// sail (two sided)
		quad(m, vc, light, 0f, 0.5f, -0.55f, 0f, 1.7f, -0.45f, 0f, 1.7f, 0.45f, 0f, 0.5f, 0.55f, r, g, b);
		quad(m, vc, light, 0f, 0.5f, 0.55f, 0f, 1.7f, 0.45f, 0f, 1.7f, -0.45f, 0f, 0.5f, -0.55f, r, g, b);
		if (war) {
			box(m, vc, light, -0.2f, 0.12f, 0.55f, 0.2f, 0.4f, 0.75f, 70, 70, 75);
			box(m, vc, light, -0.2f, 0.12f, -0.75f, 0.2f, 0.4f, -0.55f, 70, 70, 75);
		}
	}

	private static void box(MatrixStack m, VertexConsumer vc, int light, float x0, float y0, float z0, float x1, float y1, float z1, int r, int g, int b) {
		quad(m, vc, light, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0, r, g, b);
		quad(m, vc, light, x1, y0, z1, x1, y1, z1, x0, y1, z1, x0, y0, z1, r, g, b);
		quad(m, vc, light, x0, y0, z1, x0, y1, z1, x0, y1, z0, x0, y0, z0, r, g, b);
		quad(m, vc, light, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1, r, g, b);
		quad(m, vc, light, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, r, g, b);
		quad(m, vc, light, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, r, g, b);
	}

	private static void quad(MatrixStack m, VertexConsumer vc, int light,
	                         float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz,
	                         int r, int g, int b) {
		Matrix4f pm = m.peek().getPositionMatrix();
		Matrix3f nm = m.peek().getNormalMatrix();
		float[][] p = {{ax, ay, az}, {bx, by, bz}, {cx, cy, cz}, {dx, dy, dz}};
		float[][] uv = {{0, 1}, {0, 0}, {1, 0}, {1, 1}};
		for (int i = 0; i < 4; i++) {
			vc.vertex(pm, p[i][0], p[i][1], p[i][2]).color(r, g, b, 255).texture(uv[i][0], uv[i][1])
					.overlay(OverlayTexture.DEFAULT_UV).light(light).normal(nm, 0f, 1f, 0f).next();
		}
	}
}
