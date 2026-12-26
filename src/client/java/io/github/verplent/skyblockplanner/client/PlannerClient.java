package io.github.verplent.skyblockplanner.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import io.github.verplent.skyblockplanner.Pins;
import io.github.verplent.skyblockplanner.PlannerData;
import java.io.IOException;
import java.io.UncheckedIOException;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

public final class PlannerClient implements ClientModInitializer {
	private static final String ID = "skyblock-planner";
	private static PlannerData data;
	private static Pins pins;
	/** The search text to open the planner with on the next tick, or null. */
	private static String open;

	@Override
	public void onInitializeClient() {
		data = PlannerData.load();
		try {
			pins = new Pins(FabricLoader.getInstance().getConfigDir().resolve(ID).resolve("pins.json"));
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}

		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(ID, "main"));
		// The first version had O under another name. With a new name, right shift also applies where O was saved.
		KeyMapping key = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.skyblock-planner.toggle", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, category));

		// The chat closes after a command and would close the planner with it, so it opens a tick later.
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registries) -> dispatcher.register(
				LiteralArgumentBuilder.<FabricClientCommandSource>literal("skyplanner")
						.executes(context -> openNextTick(""))
						.then(RequiredArgumentBuilder.<FabricClientCommandSource, String>argument("item", StringArgumentType.greedyString())
								.executes(context -> openNextTick(StringArgumentType.getString(context, "item"))))));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (key.consumeClick()) open = "";
			if (open != null) {
				client.setScreen(new PlannerScreen(data, pins, open));
				open = null;
			}
		});

		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(ID, "pins"), new PinHud(data, pins)::draw);
	}

	private static int openNextTick(String search) {
		open = search;
		return 1;
	}

	public static PlannerData data() {
		return data;
	}

	public static Pins pins() {
		return pins;
	}
}
