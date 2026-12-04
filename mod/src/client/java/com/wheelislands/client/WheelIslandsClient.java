package com.wheelislands.client;

import com.wheelislands.client.render.RotorRenderer;
import com.wheelislands.client.tabs.MapTab;
import com.wheelislands.client.render.ShipRenderer;
import com.wheelislands.client.render.SoldierRenderer;
import com.wheelislands.client.render.WheelCoreRenderer;
import com.wheelislands.data.WheelEvent;
import com.wheelislands.net.Net;
import com.wheelislands.registry.ModBlockEntities;
import com.wheelislands.registry.ModBlocks;
import com.wheelislands.registry.ModEntities;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactories;
import net.minecraft.client.util.InputUtil;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

public class WheelIslandsClient implements ClientModInitializer {
	private static KeyBinding openKey;
	private static int pollTimer;

	@Override
	public void onInitializeClient() {
		ClientPlayNetworking.registerGlobalReceiver(Net.SNAPSHOT, (client, handler, buf, sender) -> {
			NbtCompound n = buf.readNbt();
			client.execute(() -> {
				if (n != null) ClientState.onSnapshot(n);
			});
		});
		ClientPlayNetworking.registerGlobalReceiver(Net.MAP, (client, handler, buf, sender) -> {
			NbtCompound n = buf.readNbt();
			client.execute(() -> {
				if (n != null) ClientState.onMap(n);
			});
		});

		// Drop cached state and the dynamic map texture whenever the connection ends.
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			ClientState.reset();
			MapTab.closeTexture();
		});

		EntityRendererRegistry.register(ModEntities.SOLDIER, SoldierRenderer::new);
		EntityRendererRegistry.register(ModEntities.SHIP, ShipRenderer::new);
		BlockEntityRendererFactories.register(ModBlockEntities.WHEEL_CORE, WheelCoreRenderer::new);
		BlockEntityRendererFactories.register(ModBlockEntities.ROTOR, RotorRenderer::new);
		BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.CONTROL_POINT, RenderLayer.getCutout());
		BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.COGWHEEL, RenderLayer.getCutout());
		BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.WINDMILL, RenderLayer.getCutout());
		BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.FORTRESS_GATE, RenderLayer.getCutout());

		openKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.wheelislands.open", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_K, "key.categories.wheelislands"));
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (openKey.wasPressed()) {
				if (client.player != null && client.currentScreen == null && ClientPlayNetworking.canSend(Net.ACTION)) {
					NbtCompound n = ClientState.action("open");
					n.putInt("tab", 0);
					ClientState.send(n);
				}
			}
			// light polling so the HUD knows about active world events
			if (client.player != null && client.currentScreen == null && ++pollTimer >= 200) {
				pollTimer = 0;
				if (ClientPlayNetworking.canSend(Net.ACTION)) ClientState.request();
			}
		});

		HudRenderCallback.EVENT.register((ctx, tickDelta) -> {
			MinecraftClient mc = MinecraftClient.getInstance();
			if (mc.options.hudHidden || mc.currentScreen != null || mc.world == null) return;
			NbtList act = ClientState.snap.getCompound("wheel").getList("active", NbtElement.COMPOUND_TYPE);
			long now = mc.world.getTime();
			int y = 6;
			int x = ctx.getScaledWindowWidth() - 6;
			for (int i = 0; i < act.size() && i < 3; i++) {
				NbtCompound a = act.getCompound(i);
				long left = a.getLong("end") - now;
				if (left <= 0) continue;
				WheelEvent e = WheelEvent.of(a.getInt("event"));
				Text t = Text.translatable(e.key()).append(" " + Draw.time(left));
				int w = mc.textRenderer.getWidth(t);
				ctx.fill(x - w - 26, y - 2, x + 2, y + 18, 0x88000000);
				ctx.drawBorder(x - w - 26, y - 2, w + 28, 20, Draw.rgb(e.color));
				ctx.drawItem(new ItemStack(e.icon), x - w - 22, y);
				ctx.drawText(mc.textRenderer, t, x - w - 4, y + 5, 0xFFFFFFFF, true);
				y += 22;
			}
		});
	}
}
