package com.zionic.cosmic.client;

import com.zionic.cosmic.CosmicZionicMod;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.resources.Identifier;

@JeiPlugin
public final class ZionicJeiPlugin implements IModPlugin {
    @Override
    public Identifier getPluginUid() {
        return Identifier.fromNamespaceAndPath(CosmicZionicMod.MOD_ID, "presentation");
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        var ingredients = runtime.getIngredientManager();
        var legacyArmor = ingredients.getAllItemStacks().stream()
            .filter(ZionicItemPresentation::isLegacyArmor).toList();
        if (!legacyArmor.isEmpty()) ingredients.removeIngredientsAtRuntime(VanillaTypes.ITEM_STACK, legacyArmor);
    }
}
