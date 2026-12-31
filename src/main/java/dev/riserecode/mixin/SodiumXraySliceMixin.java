package dev.riserecode.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.riserecode.module.modules.XrayModule;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Sodium's counterpart of XrayRegionMixin. Its other block and fluid lookups all go through this method. */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.world.LevelSlice", remap = false)
public abstract class SodiumXraySliceMixin {
    @ModifyReturnValue(method = "getBlockState(III)Lnet/minecraft/world/level/block/state/BlockState;", at = @At("RETURN"))
    private BlockState riserecode$block(BlockState state) { return XrayModule.filter(state); }
}
