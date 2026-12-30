package dev.riserecode.util;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;

/** Display stacks that also work on the title screen, where items have no components until a world is joined. */
public final class ItemIcons {
    private static final int SAMPLE_DURABILITY = 100;
    private ItemIcons() { }
    private static boolean bound(Item item) { return BuiltInRegistries.ITEM.wrapAsHolder(item).areComponentsBound(); }
    private static DataComponentMap.Builder model(Item item) {
        return DataComponentMap.builder().set(DataComponents.ITEM_MODEL, BuiltInRegistries.ITEM.getKey(item));
    }
    public static ItemStack of(Item item) {
        return bound(item) ? new ItemStack(item) : new ItemStack(Holder.direct(item, model(item).build()), 1);
    }
    /** The mob's spawn egg. Before a world is joined eggs do not know their mob yet, so they are found by name. */
    public static java.util.Optional<Item> spawnEgg(EntityType<?> type) {
        return bound(Items.EGG) ? SpawnEggItem.byId(type).map(Holder::value)
                : BuiltInRegistries.ITEM.getOptional(BuiltInRegistries.ENTITY_TYPE.getKey(type).withSuffix("_spawn_egg"));
    }
    /** An example piece of equipment with the given share of its durability used up. */
    public static ItemStack worn(Item item, double share) {
        var stack = bound(item) ? new ItemStack(item)
                : new ItemStack(Holder.direct(item, model(item).set(DataComponents.MAX_STACK_SIZE, 1).set(DataComponents.MAX_DAMAGE, SAMPLE_DURABILITY).set(DataComponents.DAMAGE, 0).build()), 1);
        stack.setDamageValue((int) (stack.getMaxDamage() * share));
        return stack;
    }
}
