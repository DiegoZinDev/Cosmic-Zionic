package com.zionic.cosmic.client.mixin;

import com.zionic.cosmic.client.ZionicItemPresentation;
import mezz.jei.api.ingredients.IIngredientHelper;
import mezz.jei.api.ingredients.IIngredientRenderer;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.common.gui.JeiTooltip;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "mezz.jei.gui.overlay.ingredients.IngredientGridTooltipHelper", remap = false)
abstract class JeiItemTooltipMixin {
    @Inject(method = "getIngredientTooltip", at = @At("HEAD"), cancellable = true, require = 0)
    private <T> void zionic$showNameOnly(JeiTooltip tooltip, ITypedIngredient<T> ingredient,
            IIngredientRenderer<T> renderer, IIngredientHelper<T> helper, CallbackInfo callback) {
        var stack = ingredient.getItemStack().orElse(null);
        if (stack != null && ZionicItemPresentation.belongsToZionic(stack)) {
            tooltip.add(stack.getStyledHoverName());
            callback.cancel();
        }
    }
}
