package pl.fatechaos.gui.config;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Optional;

/** Składnik przepisu: konkretny przedmiot albo tag przedmiotów (np. forge:ingots/iron). */
public record ItemMatcher(ResourceLocation id, boolean isTag, int count) {

    public boolean matches(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (isTag) {
            return stack.is(TagKey.create(Registries.ITEM, id));
        }
        return id.equals(ForgeRegistries.ITEMS.getKey(stack.getItem()));
    }

    /** Ikona do wyświetlenia w GUI (dla tagu - pierwszy przedmiot z tagu). Liczone w runtime, bo tagi ładują się z datapacków. */
    public ItemStack displayStack() {
        if (!isTag) {
            return new ItemStack(ForgeRegistries.ITEMS.getValue(id));
        }
        var tags = ForgeRegistries.ITEMS.tags();
        if (tags != null) {
            Optional<Item> first = tags.getTag(TagKey.create(Registries.ITEM, id)).stream().findFirst();
            if (first.isPresent()) return new ItemStack(first.get());
        }
        return new ItemStack(Items.BARRIER);
    }
}
