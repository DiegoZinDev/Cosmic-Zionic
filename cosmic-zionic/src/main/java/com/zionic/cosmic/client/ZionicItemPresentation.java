package com.zionic.cosmic.client;

import com.zionic.cosmic.CosmicZionicMod;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@EventBusSubscriber(modid = CosmicZionicMod.MOD_ID, value = Dist.CLIENT)
public final class ZionicItemPresentation {
    private ZionicItemPresentation() {}

    public static boolean belongsToZionic(ItemStack stack) {
        return !stack.isEmpty()
            && CosmicZionicMod.MOD_ID.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace());
    }

    public static boolean isLegacyArmor(ItemStack stack) {
        if (!belongsToZionic(stack)) return false;
        Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        String path = id.getPath();
        return path.endsWith("_helmet") || path.endsWith("_leggings") || path.endsWith("_boots");
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void showNameOnly(ItemTooltipEvent event) {
        var stack = event.getItemStack();
        if (!belongsToZionic(stack) || event.getToolTip().isEmpty()) return;
        event.getToolTip().clear();
        event.getToolTip().add(stack.getStyledHoverName());
    }
}
