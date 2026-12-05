package com.zionic.cosmic.fusion;

import com.zionic.core.energy.ZioTier;
import net.minecraft.resources.Identifier;
import java.util.function.Predicate;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Immutable ZioNic Fusion Crafting recipe definition.
 */
public record FusionRecipe(
    Identifier id,
    Predicate<ItemStack> catalyst,
    List<Predicate<ItemStack>> pedestalIngredients,
    ZioTier minimumTier,
    long totalEnergyFe,
    int durationTicks,
    java.util.function.Supplier<ItemStack> resultFactory
) {
    public ItemStack result() { return resultFactory.get(); }
    /**
     * Attempts to match a central catalyst item and a pool of nearby FusionInjectorBlockEntities.
     * Returns the exact matched injectors (one per pedestal ingredient) if both items and injector tiers satisfy the recipe,
     * or null if not matched.
     */
    public List<FusionInjectorBlockEntity> matchInjectors(ItemStack centerStack, List<FusionInjectorBlockEntity> candidates) {
        if (centerStack.isEmpty() || !catalyst.test(centerStack)) {
            return null;
        }
        if (candidates.size() < pedestalIngredients.size()) {
            return null;
        }

        List<FusionInjectorBlockEntity> remaining = new ArrayList<>(candidates);
        List<FusionInjectorBlockEntity> matched = new ArrayList<>(pedestalIngredients.size());

        for (Predicate<ItemStack> required : pedestalIngredients) {
            FusionInjectorBlockEntity found = null;
            for (FusionInjectorBlockEntity inj : remaining) {
                if (inj.getTier().isAtLeast(minimumTier) && !inj.getHeldStack().isEmpty() && required.test(inj.getHeldStack())) {
                    found = inj;
                    break;
                }
            }
            if (found == null) {
                return null;
            }
            remaining.remove(found);
            matched.add(found);
        }

        return matched;
    }
}
