package io.github.verplent.skyblockplanner.client.mixin;

import java.util.Arrays;
import net.dimaskama.mcef.impl.MCEFApiImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** MCEF has no setting for the options that the browser starts with. */
@Mixin(value = MCEFApiImpl.class, remap = false)
abstract class BrowserStartMixin {
	/**
	 * On a Wayland desktop the browser connects to Wayland, although it never opens a window there, and crashes when the
	 * game quits. Through X11, which nearly all of these desktops have too, it does not.
	 */
	@ModifyArg(method = "<init>", at = @At(value = "INVOKE", target = "Lme/friwi/jcefmaven/CefAppBuilder;addJcefArgs([Ljava/lang/String;)V"))
	private String[] avoidWayland(String[] options) {
		String display = System.getenv("DISPLAY");
		if (!System.getProperty("os.name").equals("Linux") || display == null || display.isEmpty()) return options;
		String[] more = Arrays.copyOf(options, options.length + 1);
		more[options.length] = "--ozone-platform=x11";
		return more;
	}
}
