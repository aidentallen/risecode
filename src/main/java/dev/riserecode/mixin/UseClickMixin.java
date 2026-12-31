package dev.riserecode.mixin;

import dev.riserecode.Client;
import dev.riserecode.event.UseClickEvent;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The key state alone misses a press that starts and ends between two ticks. */
@Mixin(Minecraft.class)
public abstract class UseClickMixin {
    @Inject(method = "startUseItem", at = @At("HEAD"))
    private void riserecode$useClick(CallbackInfo callback) {
        if (Client.INSTANCE.isInitialized()) { Client.INSTANCE.getEventBus().post(new UseClickEvent()); }
    }
}
