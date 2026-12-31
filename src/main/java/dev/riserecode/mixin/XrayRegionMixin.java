package dev.riserecode.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.riserecode.module.modules.XrayModule;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Hidden blocks are air in the copy of the world the mesh builder reads, so faces, shading, fluids and occlusion all agree. */
@Mixin(RenderSectionRegion.class)
public abstract class XrayRegionMixin {
    @ModifyReturnValue(method = "getBlockState", at = @At("RETURN"))
    private BlockState riserecode$block(BlockState state) { return XrayModule.filter(state); }
    @ModifyReturnValue(method = "getFluidState", at = @At("RETURN"))
    private FluidState riserecode$fluid(FluidState state) { return XrayModule.filter(state); }
}
