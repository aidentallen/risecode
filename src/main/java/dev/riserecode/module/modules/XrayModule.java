package dev.riserecode.module.modules;

import dev.riserecode.event.EventBus;
import dev.riserecode.event.UpdateEvent;
import dev.riserecode.module.Category;
import dev.riserecode.module.Module;
import dev.riserecode.setting.BlockListSetting;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

/** Hides every block that is not on the list, so ores and other picked blocks show through the rock. */
public final class XrayModule extends Module {
    private static volatile Set<Block> shown;
    private final BlockListSetting blocks;
    private final Minecraft minecraft;
    private List<String> applied;

    public XrayModule(EventBus bus, Minecraft minecraft) {
        super("Xray", "Hides everything except the blocks you pick, and lights them fully.", Category.RENDER, bus);
        this.minecraft = minecraft;
        blocks = register(new BlockListSetting("Blocks", "Blocks that stay visible", BuiltInRegistries.BLOCK.keySet().stream()
                .filter(id -> id.getNamespace().equals("minecraft") && (id.getPath().endsWith("_ore") || id.getPath().equals("ancient_debris")))
                .map(Object::toString).toList()));
    }

    /** True while the mesh builder should light every block fully. Safe to call from chunk builder threads. */
    public static boolean active() { return shown != null; }

    /**
     * What the mesh builder should see in place of a block: the block itself when it is picked, else air. A picked fluid
     * inside a hidden waterlogged block stays. Safe to call from chunk builder threads.
     */
    public static BlockState filter(BlockState state) {
        Set<Block> visible = shown;
        if (visible == null || state.isAir() || visible.contains(state.getBlock())) { return state; }
        BlockState fluid = state.getFluidState().createLegacyBlock();
        return visible.contains(fluid.getBlock()) ? fluid : Blocks.AIR.defaultBlockState();
    }
    public static FluidState filter(FluidState state) {
        Set<Block> visible = shown;
        return visible == null || state.isEmpty() || visible.contains(state.createLegacyBlock().getBlock()) ? state : Fluids.EMPTY.defaultFluidState();
    }

    @Override protected void onEnable() {
        apply();
        listen(UpdateEvent.class, ignored -> { if (!blocks.getValue().equals(applied)) { apply(); } });
    }
    @Override protected void onDisable() { shown = null; applied = null; rebuild(); }

    private void apply() {
        applied = List.copyOf(blocks.getValue());
        Set<Block> set = new HashSet<>();
        for (String id : applied) { BuiltInRegistries.BLOCK.getOptional(net.minecraft.resources.Identifier.parse(id)).ifPresent(set::add); }
        shown = set;
        rebuild();
    }
    private void rebuild() {
        if (minecraft.level != null) {
            minecraft.levelRenderer.invalidateCompiledGeometry(minecraft.level, minecraft.options, minecraft.gameRenderer.mainCamera(), minecraft.getBlockColors());
        }
    }
}
