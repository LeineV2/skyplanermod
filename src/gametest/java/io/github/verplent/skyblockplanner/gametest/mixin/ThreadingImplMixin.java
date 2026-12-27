package io.github.verplent.skyblockplanner.gametest.mixin;

import net.fabricmc.fabric.impl.client.gametest.threading.ThreadingImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fabric starts the test thread and lets the game go on at once. If the game then reaches the test phase before that
 * thread has registered, each waits for the other forever, which happens on Windows. So the game waits for it here.
 */
@Mixin(value = ThreadingImpl.class, remap = false)
abstract class ThreadingImplMixin {
	@Inject(method = "runTestThread", at = @At("TAIL"))
	private static void waitForTestThread(Runnable testRunner, CallbackInfo ci) throws InterruptedException {
		// The game itself is the first one
		while (ThreadingImpl.PHASER.getRegisteredParties() < 2) Thread.sleep(1);
	}
}
