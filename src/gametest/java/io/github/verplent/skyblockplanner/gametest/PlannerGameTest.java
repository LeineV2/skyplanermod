package io.github.verplent.skyblockplanner.gametest;

import io.github.verplent.skyblockplanner.client.Inventory;
import io.github.verplent.skyblockplanner.client.PlannerClient;
import io.github.verplent.skyblockplanner.client.PlannerScreen;
import java.util.Map;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import org.lwjgl.glfw.GLFW;

/** Uses the planner in the real game, in a world of its own. */
public final class PlannerGameTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (var world = context.worldBuilder().create()) {
			world.getServer().runCommand("give @a diamond[custom_data={id:\"ENCHANTED_DIAMOND\"}] 64");
			context.waitFor(client -> !client.player.getInventory().isEmpty());
			Map<String, Long> carried = context.computeOnClient(client -> Inventory.count(PlannerClient.data()));
			if (!carried.equals(Map.of("Enchanted Diamond", 64L))) throw new AssertionError("Counted " + carried);

			context.getInput().pressKey(GLFW.GLFW_KEY_O);
			context.waitForScreen(PlannerScreen.class);
			context.getInput().typeChars("refined diamond");
			context.runOnClient(client -> ((PlannerScreen) client.screen).select("Refined Diamond"));
			context.waitTicks(2);
			context.takeScreenshot("recipe");

			context.clickScreenButton("Pin");
			context.clickScreenButton("Catacombs");
			context.waitTicks(2);
			context.takeScreenshot("catacombs");

			context.setScreen(() -> null);
			context.waitTicks(20);
			context.takeScreenshot("pinned");
			if (!PlannerClient.pins().has("Refined Diamond")) throw new AssertionError("The recipe was not pinned");
		}
	}
}
