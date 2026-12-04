package com.wheelislands.client.render;

import com.wheelislands.block.CogwheelBlock;
import com.wheelislands.block.RotorBlockEntity;
import com.wheelislands.registry.ModBlocks;
import com.wheelislands.registry.ModItems;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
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

/** Spinning gear of powered cogwheels and the rotor of windmill generators. */
public class RotorRenderer implements BlockEntityRenderer<RotorBlockEntity> {
	private static final Identifier WHITE = new Identifier("wheelislands", "textures/misc/white.png");
	private ItemStack gear;

	public RotorRenderer(BlockEntityRendererFactory.Context ctx) {
	}

	@Override
	public void render(RotorBlockEntity be, float tickDelta, MatrixStack m, VertexConsumerProvider vcp, int light, int overlay) {
		World world = be.getWorld();
		if (world == null) return;
		BlockState st = be.getCachedState();
		float t = world.getTime() + tickDelta;
		if (st.isOf(ModBlocks.COGWHEEL)) {
			boolean powered = st.get(CogwheelBlock.POWERED);
			if (gear == null) gear = new ItemStack(ModItems.GEAR_ICON);
			m.push();
			m.translate(0.5, 0.16, 0.5);
			m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(90f));
			m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(powered ? t * 4.0f : 0f));
			m.scale(1.9f, 1.9f, 1.9f);
			MinecraftClient.getInstance().getItemRenderer().renderItem(gear, ModelTransformationMode.FIXED, light, OverlayTexture.DEFAULT_UV, m, vcp, world, 0);
			m.pop();
		} else {
			boolean on = world.isSkyVisible(be.getPos().up());
			VertexConsumer vc = vcp.getBuffer(RenderLayer.getEntityCutoutNoCull(WHITE));
			m.push();
			m.translate(0.5, 0.88, 0.5);
			m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(on ? t * 6.0f : 0f));
			for (int i = 0; i < 4; i++) {
				m.push();
				m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(i * 90f));
				blade(m, vc, light);
				m.pop();
			}
			m.pop();
		}
	}

	private static void blade(MatrixStack m, VertexConsumer vc, int light) {
		Matrix4f pm = m.peek().getPositionMatrix();
		Matrix3f nm = m.peek().getNormalMatrix();
		float[][] p = {{0.1f, 0.4f, -0.12f}, {1.15f, 0.4f, -0.12f}, {1.15f, 0.4f, 0.12f}, {0.1f, 0.4f, 0.12f}};
		for (int side = 0; side < 2; side++) {
			for (int k = 0; k < 4; k++) {
				float[] q = p[side == 0 ? k : 3 - k];
				vc.vertex(pm, q[0], q[1], q[2]).color(235, 225, 195, 255).texture(0.5f, 0.5f)
						.overlay(OverlayTexture.DEFAULT_UV).light(light).normal(nm, 0f, side == 0 ? 1f : -1f, 0f).next();
			}
		}
	}
}
