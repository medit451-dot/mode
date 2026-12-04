package com.wheelislands.client.render;

import com.wheelislands.block.WheelCoreBlockEntity;
import com.wheelislands.data.WheelEvent;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactory;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.world.World;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Draws the giant Wheel: 16 coloured sectors with item icons, bronze rim with gear teeth, spokes, hub, pointer and
 * indicator lights. The rotation is derived from the server-provided spin parameters, so it is identical for all players.
 */
public class WheelCoreRenderer implements BlockEntityRenderer<WheelCoreBlockEntity> {
	private static final Identifier WHITE = new Identifier("wheelislands", "textures/misc/white.png");
	private static final float R_HUB = 4.0f, R_IN = 4.5f, R_OUT = 15.5f, R_RIM = 17.2f, R_TEETH = 18.4f;
	private static final int FULL = LightmapTextureManager.MAX_LIGHT_COORDINATE;
	private static final ItemStack[] ICONS = new ItemStack[16];

	public WheelCoreRenderer(BlockEntityRendererFactory.Context ctx) {
	}

	@Override
	public boolean rendersOutsideBoundingBox(WheelCoreBlockEntity be) {
		return true;
	}

	@Override
	public int getRenderDistance() {
		return 160;
	}

	@Override
	public void render(WheelCoreBlockEntity be, float tickDelta, MatrixStack m, VertexConsumerProvider vcp, int light, int overlay) {
		World world = be.getWorld();
		if (world == null) return;
		long time = world.getTime();
		float ang = be.angleAt(time, tickDelta);
		boolean spinning = be.spinning(time);
		int selected = be.selected;
		VertexConsumer vc = vcp.getBuffer(RenderLayer.getEntityCutoutNoCull(WHITE));

		m.push();
		m.translate(0.5, 0.5, 0.5);
		float z = 0.32f;
		int lampSector = spinning ? Math.floorMod((int) Math.floor((90.0 - ang) / 22.5), 16) : selected;

		for (int i = 0; i < 16; i++) {
			float a0 = ang + i * 22.5f, a1 = a0 + 22.5f;
			int rgb = WheelEvent.of(i).color;
			boolean hot = !spinning && i == selected;
			int lt = hot ? FULL : light;
			float zz = hot ? z + 0.1f : z;
			float k = hot ? 1.15f : 0.85f;
			int r = Math.min(255, (int) (((rgb >> 16) & 255) * k)), g = Math.min(255, (int) (((rgb >> 8) & 255) * k)), b = Math.min(255, (int) ((rgb & 255) * k));
			ring(m, vc, lt, R_IN, R_OUT, a0 + 0.8f, a1 - 0.8f, zz, r, g, b, 3);
			// divider strip
			ring(m, vc, light, R_IN, R_OUT, a0 - 0.6f, a0 + 0.6f, z + 0.05f, 150, 100, 45, 1);
		}
		// rim with gear teeth
		for (int i = 0; i < 64; i++) {
			float a0 = ang + i * 5.625f, a1 = a0 + 5.625f;
			boolean tooth = i % 2 == 0;
			ring(m, vc, light, R_OUT, R_RIM, a0, a1, z + 0.12f, tooth ? 176 : 150, tooth ? 118 : 98, tooth ? 52 : 44, 1);
			if (tooth) ring(m, vc, light, R_RIM, R_TEETH, a0 + 0.6f, a1 - 0.6f, z + 0.12f, 205, 120, 75, 1);
		}
		// hub + spokes
		ring(m, vc, light, 0f, R_HUB, 0f, 360f, z + 0.18f, 200, 110, 70, 16);
		ring(m, vc, light, 0f, 1.3f, 0f, 360f, z + 0.24f, 235, 190, 80, 8);
		for (int i = 0; i < 8; i++) {
			float a = ang * 1.0f + i * 45f;
			ring(m, vc, light, R_HUB, R_IN, a - 3f, a + 3f, z + 0.2f, 176, 118, 52, 1);
		}
		// pointer (static) and indicator lights (static) on the rim
		m.push();
		ring(m, vc, FULL, R_TEETH - 0.3f, R_TEETH + 2.4f, 86f, 94f, z + 0.3f, 240, 70, 50, 1);
		for (int i = 0; i < 16; i++) {
			float a = 90f - (i + 0.5f) * 22.5f + 360f;
			boolean on = i == lampSector;
			ring(m, vc, on ? FULL : light, R_TEETH + 0.4f, R_TEETH + 1.2f, a - 2f, a + 2f, z + 0.1f, on ? 255 : 70, on ? 240 : 60, on ? 120 : 40, 1);
		}
		m.pop();

		icons(m, vcp, light, ang, spinning, selected, world);
		m.push();
		m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180f));
		icons(m, vcp, light, ang, spinning, selected, world);
		m.pop();
		m.pop();
	}

	private void icons(MatrixStack m, VertexConsumerProvider vcp, int light, float ang, boolean spinning, int selected, World world) {
		var ir = MinecraftClient.getInstance().getItemRenderer();
		for (int i = 0; i < 16; i++) {
			if (ICONS[i] == null) ICONS[i] = new ItemStack(WheelEvent.of(i).icon);
			double a = Math.toRadians(ang + (i + 0.5) * 22.5);
			m.push();
			m.translate(Math.cos(a) * 10.0, Math.sin(a) * 10.0, 0.32 + 0.45);
			m.multiply(RotationAxis.POSITIVE_Z.rotation((float) (a - Math.PI / 2)));
			m.scale(4.2f, 4.2f, 0.4f);
			ir.renderItem(ICONS[i], ModelTransformationMode.FIXED, !spinning && i == selected ? FULL : light, OverlayTexture.DEFAULT_UV, m, vcp, world, i);
			m.pop();
		}
	}

	/** Flat ring segment in the XY plane at depth z, visible from both sides. */
	private static void ring(MatrixStack m, VertexConsumer vc, int light, float r0, float r1, float a0, float a1, float z, int r, int g, int b, int steps) {
		Matrix4f pm = m.peek().getPositionMatrix();
		Matrix3f nm = m.peek().getNormalMatrix();
		for (int s = 0; s < steps; s++) {
			double t0 = Math.toRadians(a0 + (a1 - a0) * s / steps), t1 = Math.toRadians(a0 + (a1 - a0) * (s + 1) / steps);
			float c0 = (float) Math.cos(t0), s0 = (float) Math.sin(t0), c1 = (float) Math.cos(t1), s1 = (float) Math.sin(t1);
			float[][] p = {{c0 * r0, s0 * r0}, {c0 * r1, s0 * r1}, {c1 * r1, s1 * r1}, {c1 * r0, s1 * r0}};
			for (int side = 0; side < 2; side++) {
				for (int k = 0; k < 4; k++) {
					int idx = side == 0 ? k : 3 - k;
					vc.vertex(pm, p[idx][0], p[idx][1], side == 0 ? z : -z).color(r, g, b, 255).texture(0.5f, 0.5f)
							.overlay(OverlayTexture.DEFAULT_UV).light(light).normal(nm, 0f, 0f, side == 0 ? 1f : -1f).next();
				}
			}
		}
	}
}
