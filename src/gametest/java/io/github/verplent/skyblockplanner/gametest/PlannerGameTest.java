package io.github.verplent.skyblockplanner.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.verplent.skyblockplanner.client.Inventory;
import io.github.verplent.skyblockplanner.client.PlannerClient;
import io.github.verplent.skyblockplanner.client.PlannerScreen;
import java.util.Map;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

/** Uses the planner in the real game, in a world of its own. */
public final class PlannerGameTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (var world = context.worldBuilder().create()) {
			world.getServer().runCommand("give @a diamond[custom_data={id:\"ENCHANTED_DIAMOND\"}] 64");
			context.waitFor(client -> !client.player.getInventory().isEmpty());
			Map<String, Long> carried = context.computeOnClient(client -> Inventory.count(PlannerClient.data()));
			if (!carried.equals(Map.of("Enchanted Diamond", 64L))) throw new AssertionError("Counted " + carried);

			// The new diamonds unlock recipes, and the pop-ups about that would cover the planner.
			context.waitTicks(20);
			context.runOnClient(client -> client.gui.toastManager().clear());
			context.getInput().resizeWindow(1920, 1080);
			context.getInput().pressKey(InputConstants.KEY_RSHIFT);
			context.waitForScreen(PlannerScreen.class);
			context.waitTicks(2);
			context.takeScreenshot("empty");

			// Without the planner's font, the game falls back to its own and only writes that to the log.
			int width = context.computeOnClient(client -> client.font.width(Component.literal("SkyBlock").withStyle(
					Style.EMPTY.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath("skyblock-planner", "regular_42"))))));
			if (width < 150) throw new AssertionError("The planner's font was not loaded");

			context.getInput().typeChars("diamond");
			context.waitTicks(2);
			context.takeScreenshot("search");
			context.getInput().typeChars(" refined");
			context.getInput().pressKey(InputConstants.KEY_RETURN);
			context.waitTicks(2);
			context.takeScreenshot("recipe");

			// Pins with a real click on the button, wherever the size of the window puts it.
			click(context, "Pin recipe");
			context.runOnClient(client -> ((PlannerScreen) client.gui.screen()).openItem("Titanium Drill DR-X555"));
			click(context, "Pin recipe");
			click(context, "Overview");
			context.takeScreenshot("overview");
			click(context, "Item library");
			context.takeScreenshot("library");
			click(context, "Catacombs");
			context.takeScreenshot("catacombs");
			context.runOnClient(client -> ((PlannerScreen) client.gui.screen()).openItem("Titanium Drill DR-X555"));
			context.waitTicks(2);
			context.takeScreenshot("drill");
			context.getInput().resizeWindow(854, 480);
			context.waitTicks(2);
			context.takeScreenshot("small-window");
			context.getInput().resizeWindow(1920, 1080);

			context.getInput().pressKey(InputConstants.KEY_ESCAPE);
			context.waitTicks(20);
			context.takeScreenshot("pinned");
			if (!PlannerClient.pins().has("Refined Diamond")) throw new AssertionError("The recipe was not pinned");
		}
	}

	private static void click(ClientGameTestContext context, String label) {
		context.waitTicks(2);
		double[] at = context.computeOnClient(client -> ((PlannerScreen) client.gui.screen()).find(label));
		if (at == null) throw new AssertionError("There is no " + label);
		context.getInput().setCursorPos(at[0], at[1]);
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
	}
}
