package io.github.verplent.skyblockplanner.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import io.github.verplent.skyblockplanner.PlannerData;
import java.io.IOException;
import java.io.UncheckedIOException;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.resources.Identifier;

public final class PlannerClient implements ClientModInitializer {
	private static final String ID = "skyblock-planner";
	private static PlannerData data;
	private static PlannerApp app;

	private static KeyMapping key;
	/** The key went down while playing, since the last tick. */
	private static boolean tapped;
	private boolean wasDown;
	private boolean wasPlaying;
	private boolean wasInControls;
	private boolean wasUnbound;
	/** The search text to open the planner with on the next tick, or null. */
	private String open;

	@Override
	public void onInitializeClient() {
		data = PlannerData.load();
		try {
			app = new PlannerApp(FabricLoader.getInstance().getConfigDir().resolve(ID));
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		ClientLifecycleEvents.CLIENT_STARTED.register(client -> app.start());
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> app.stop());

		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(ID, "main"));
		key = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.skyblock-planner.toggle", InputConstants.Type.KEYBOARD, InputConstants.KEY_RSHIFT, category));

		// The chat closes after a command and would close the planner with it, so it opens a tick later.
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registries) -> {
			for (String name : new String[] {"sp", "skyplanner"}) {
				dispatcher.register(LiteralArgumentBuilder.<FabricClientCommandSource>literal(name)
						.executes(context -> openNextTick(""))
						.then(RequiredArgumentBuilder.<FabricClientCommandSource, String>argument("item", StringArgumentType.greedyString())
								.executes(context -> openNextTick(StringArgumentType.getString(context, "item")))));
			}
		});

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			watchControls(client);
			if (keyPressed(client)) open = "";
			if (open != null) {
				client.gui.setScreen(new PlannerScreen(app));
				app.search(open);
				open = null;
			}
			wasPlaying = client.gui.screen() == null;
		});

		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(ID, "pins"), new PinHud(data, app)::draw);
	}

	/**
	 * Some mods take the key away from others while the game starts, for example OneConfig if its own menu has the same
	 * one. That looks as if the user had removed it, so this remembers if they really did that in the controls.
	 */
	private void watchControls(Minecraft client) {
		boolean inControls = client.gui.screen() instanceof KeyBindsScreen;
		if (inControls && wasInControls && key.isUnbound() != wasUnbound) app.setWithoutKey(key.isUnbound());
		wasInControls = inControls;
		wasUnbound = key.isUnbound();
	}

	/**
	 * Other mods can open their own menu with the same key, or keep the game from hearing about it. So this also looks
	 * at the key itself, and the planner then opens in place of the other menu.
	 */
	private boolean keyPressed(Minecraft client) {
		boolean pressed = tapped;
		tapped = false;
		while (key.consumeClick()) pressed = true;
		boolean down = keyboardKey() != null && InputConstants.isKeyDown(keyboardKey());
		pressed |= down && !wasDown && wasPlaying;
		wasDown = down;
		return pressed && !(client.gui.screen() instanceof PlannerScreen);
	}

	/** The key of the keyboard that opens the planner, or null. */
	private static Integer keyboardKey() {
		if (key.isUnbound() && app.isWithoutKey()) return null;
		InputConstants.Key bound = key.isUnbound() ? key.getDefaultKey() : KeyMappingHelper.getBoundKeyOf(key);
		return bound.getType() == InputConstants.Type.KEYBOARD ? bound.getValue() : null;
	}

	/** Called for every key that goes down. */
	public static void keyDown(int code) {
		if (key != null && Minecraft.getInstance().gui.screen() == null && Integer.valueOf(code).equals(keyboardKey())) tapped = true;
	}

	private int openNextTick(String search) {
		open = search;
		return 1;
	}

	public static PlannerData data() {
		return data;
	}

	public static PlannerApp app() {
		return app;
	}
}
