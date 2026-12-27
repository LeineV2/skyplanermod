package io.github.verplent.skyblockplanner.client;

import java.lang.management.ManagementFactory;
import java.util.concurrent.TimeUnit;
import net.fabricmc.api.ClientModInitializer;

/** Ends a game that has frozen, and shows what it was doing. Without this, GitHub waits for it until the job times out. */
public final class Watchdog implements ClientModInitializer {
	private static final int MINUTES = 12;

	@Override
	public void onInitializeClient() {
		Thread.ofPlatform().daemon().name("Watchdog").start(() -> {
			try {
				TimeUnit.MINUTES.sleep(MINUTES);
			} catch (InterruptedException e) {
				return;
			}
			var text = new StringBuilder("The game test was not done after " + MINUTES + " minutes. All threads:\n");
			for (var thread : ManagementFactory.getThreadMXBean().dumpAllThreads(true, true)) {
				text.append('"').append(thread.getThreadName()).append("\" ").append(thread.getThreadState());
				if (thread.isInNative()) text.append(" in native code");
				if (thread.getLockName() != null) text.append(", waits for ").append(thread.getLockName());
				if (thread.getLockOwnerName() != null) text.append(" of \"").append(thread.getLockOwnerName()).append('"');
				text.append('\n');
				for (var line : thread.getStackTrace()) text.append("\tat ").append(line).append('\n');
			}
			System.err.println(text);
			System.err.flush();
			Runtime.getRuntime().halt(3);
		});
	}
}
