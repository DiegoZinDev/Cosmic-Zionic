package com.zionic.cosmic.registry;

import com.zionic.cosmic.CosmicZionicMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Creative Mode Tab for Cosmic Zionic.
 */
public final class ZioCreativeTabs {
    private ZioCreativeTabs() {}

    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
        DeferredRegister.create(Registries.CREATIVE_MODE_TAB, CosmicZionicMod.MOD_ID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> ZIONIC_TAB =
        CREATIVE_MODE_TABS.register("zionic_tab", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.cosmiczionic"))
            .icon(() -> new ItemStack(ZioItems.HELL_ANNIHILATOR.get()))
            .displayItems((params, output) -> {
                ZioItems.ENERGY_CORES.forEach(core -> output.accept(core.get()));
                output.accept(ZioItems.ENERGY_PYLON.get());
                output.accept(ZioItems.WIRELESS_ENERGY_CRYSTAL.get());
                output.accept(ZioItems.ENERGY_LINKER.get());
                output.accept(ZioItems.ZIONITE_ORE.get());
                output.accept(ZioItems.DEEPSLATE_ZIONITE_ORE.get());
                output.accept(ZioItems.END_ZIONITE_ORE.get());
                output.accept(ZioItems.OVERSGARD_ZIONITE_ORE.get());

                output.accept(ZioItems.ZIONITE_DUST.get());
                output.accept(ZioItems.ZIONITE_INGOT.get());
                output.accept(ZioItems.SOLARIS_INGOT.get());
                output.accept(ZioItems.ENTROPIC_SHARD.get());
                output.accept(ZioItems.ENTROPIC_INGOT.get());
                output.accept(ZioItems.SGARDIAN_HEART.get());
                output.accept(ZioItems.SGARDIAN_INGOT.get());

                output.accept(ZioItems.ZIONITE_BLOCK.get());
                output.accept(ZioItems.SOLARIS_BLOCK.get());
                output.accept(ZioItems.ENTROPIC_BLOCK.get());
                output.accept(ZioItems.SGARDIAN_BLOCK.get());

                output.accept(ZioItems.PROTO_ZIO_CORE.get());
                output.accept(ZioItems.SOLARIS_CORE.get());
                output.accept(ZioItems.ENTROPIC_CORE.get());
                output.accept(ZioItems.SGARDIAN_CORE.get());

                output.accept(ZioItems.FUSION_CORE.get());
                output.accept(ZioItems.PROTO_ZIO_FUSION_INJECTOR.get());
                output.accept(ZioItems.SOLARIS_FUSION_INJECTOR.get());
                output.accept(ZioItems.ENTROPIC_FUSION_INJECTOR.get());
                output.accept(ZioItems.SGARDIAN_FUSION_INJECTOR.get());

                output.accept(ZioItems.PROTO_ZIO_SWORD.get());
                output.accept(ZioItems.SOLARIS_SWORD.get());
                output.accept(ZioItems.ENTROPIC_SWORD.get());
                output.accept(ZioItems.SGARDIAN_SWORD.get());
                output.accept(ZioItems.HELL_ANNIHILATOR.get());

                // Sprint 3: Singularity Reactor + Modules + 4-Tier Modular Armor
                output.accept(ZioItems.SINGULARITY_REACTOR_CORE.get());
                output.accept(ZioItems.REACTOR_STABILIZER.get());

                output.accept(ZioItems.ZIO_SHIELD_MODULE.get());
                output.accept(ZioItems.ZIO_FLIGHT_MODULE.get());
                output.accept(ZioItems.ENTROPIC_LIGHTSPEED_MODULE.get());

                output.accept(ZioItems.PROTO_ZIO_CHESTPLATE.get());

                output.accept(ZioItems.SOLARIS_CHESTPLATE.get());

                output.accept(ZioItems.ENTROPIC_CHESTPLATE.get());

                output.accept(ZioItems.SGARDIAN_CHESTPLATE.get());

                // Sprint 4: Entropic Dragon Boss Ritual & Oversgard Key
                output.accept(ZioItems.ENTROPIC_ALTAR.get());
                output.accept(ZioItems.OVERSGARD_KEY.get());
                output.accept(ZioItems.ENTROPIC_DRAGON_CALLER.get());

                // Sprint 5: The Oversgard Portal & Sgardios Pedestal
                output.accept(ZioItems.OVERSGARD_PORTAL.get());
                output.accept(ZioItems.SGARDIOS_PEDESTAL.get());

                // Sprint 6: Sgardios Caller Relic
                output.accept(ZioItems.SGARDIOS_CALLER.get());
            })
            .build()
        );
}
