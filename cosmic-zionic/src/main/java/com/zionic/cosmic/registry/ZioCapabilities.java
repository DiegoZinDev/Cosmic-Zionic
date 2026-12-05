package com.zionic.cosmic.registry;

import com.zionic.cosmic.armor.ZioModularArmorItem;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

/**
 * Wires NeoForge 26.1.2 Capabilities (64-bit/BigInteger EnergyHandler) onto ZioNic BlockEntities and Modular Armor.
 */
public final class ZioCapabilities {
    private ZioCapabilities() {}

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.Energy.BLOCK, ZioBlockEntities.ENERGY_RELAY.get(), (be, side) -> be.handler());
        event.registerBlockEntity(Capabilities.Item.BLOCK, ZioBlockEntities.FUSION_CORE.get(), (be, side) -> be.getItemHandler());
        event.registerBlockEntity(Capabilities.Item.BLOCK, ZioBlockEntities.FUSION_INJECTOR.get(), (be, side) -> be.getItemHandler());
        event.registerBlockEntity(
            Capabilities.Energy.BLOCK,
            ZioBlockEntities.FUSION_INJECTOR.get(),
            (be, side) -> be.getEnergyStorage()
        );
        event.registerBlockEntity(
            Capabilities.Energy.BLOCK,
            ZioBlockEntities.SINGULARITY_REACTOR_CORE.get(),
            (be, side) -> be.getEnergyStorage()
        );

        event.registerItem(
            Capabilities.Energy.ITEM,
            (stack, access) -> ZioModularArmorItem.createItemEnergyHandler(access),
            ZioItems.PROTO_ZIO_HELMET.get(), ZioItems.PROTO_ZIO_CHESTPLATE.get(), ZioItems.PROTO_ZIO_LEGGINGS.get(), ZioItems.PROTO_ZIO_BOOTS.get(),
            ZioItems.SOLARIS_HELMET.get(), ZioItems.SOLARIS_CHESTPLATE.get(), ZioItems.SOLARIS_LEGGINGS.get(), ZioItems.SOLARIS_BOOTS.get(),
            ZioItems.ENTROPIC_HELMET.get(), ZioItems.ENTROPIC_CHESTPLATE.get(), ZioItems.ENTROPIC_LEGGINGS.get(), ZioItems.ENTROPIC_BOOTS.get(),
            ZioItems.SGARDIAN_HELMET.get(), ZioItems.SGARDIAN_CHESTPLATE.get(), ZioItems.SGARDIAN_LEGGINGS.get(), ZioItems.SGARDIAN_BOOTS.get()
        );
    }
}
