package dev.villagelink.quest;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;

/** As receitas que contam como fabricar. As das máquinas de mods ficam de fora, porque o jogo não registra o que elas fazem. */
public final class Recipes {
    private static final Set<RecipeType<?>> TYPES = Set.of(RecipeType.CRAFTING, RecipeType.SMELTING, RecipeType.BLASTING,
            RecipeType.SMOKING, RecipeType.STONECUTTING, RecipeType.SMITHING);

    private final MinecraftServer server;
    /** O jogo cria outro a cada recarga dos dados. */
    private RecipeManager indexed;
    private Map<Item, List<Recipe<?>>> byResult = Map.of();

    public Recipes(MinecraftServer server) {
        this.server = server;
    }

    public boolean makes(Item item) {
        return index().containsKey(item);
    }

    Map<Item, List<Recipe<?>>> index() {
        RecipeManager manager = server.getRecipeManager();
        if (manager != indexed) {
            Map<Item, List<Recipe<?>>> next = new IdentityHashMap<>();
            HolderLookup.Provider registries = server.registryAccess();
            for (RecipeHolder<?> holder : manager.getRecipes()) {
                if (TYPES.contains(holder.value().getType())) {
                    ItemStack result = result(holder.value(), registries);
                    if (!result.isEmpty()) {
                        next.computeIfAbsent(result.getItem(), item -> new ArrayList<>()).add(holder.value());
                    }
                }
            }
            byResult = next;
            indexed = manager;
        }
        return byResult;
    }

    /** Uma receita de mod com defeito só fica de fora. */
    private static ItemStack result(Recipe<?> recipe, HolderLookup.Provider registries) {
        try {
            ItemStack result = recipe.getResultItem(registries);
            return result == null ? ItemStack.EMPTY : result;
        } catch (RuntimeException e) {
            return ItemStack.EMPTY;
        }
    }
}
