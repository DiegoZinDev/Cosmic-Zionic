package com.zionic.cosmic.energy;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;

public final class EnergyLinkerItem extends Item {
    public EnergyLinkerItem(Properties props) { super(props); }
    @Override public InteractionResult useOn(UseOnContext context) {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        var be = level.getBlockEntity(pos);
        String message;
        if (be instanceof EnergyCoreBlockEntity) {
            CustomData.update(DataComponents.CUSTOM_DATA, context.getItemInHand(), tag -> {
                tag.putLong("core", pos.asLong()); tag.putString("dimension", level.dimension().identifier().toString());
            });
            message = "message.cosmiczionic.core_selected";
        } else if (be instanceof EnergyRelayBlockEntity relay) {
            var tag = context.getItemInHand().getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
            boolean linked = tag.getLong("core").isPresent()
                && tag.getStringOr("dimension", "").equals(level.dimension().identifier().toString())
                && relay.link(BlockPos.of(tag.getLongOr("core", 0)));
            message = linked ? "message.cosmiczionic.linked" : "message.cosmiczionic.link_failed";
        } else return InteractionResult.PASS;
        if (context.getPlayer() != null) context.getPlayer().sendOverlayMessage(Component.translatable(message));
        return InteractionResult.SUCCESS;
    }
}
