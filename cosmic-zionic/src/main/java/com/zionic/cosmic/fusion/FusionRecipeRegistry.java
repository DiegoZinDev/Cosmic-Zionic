package com.zionic.cosmic.fusion;

import com.zionic.core.energy.ZioTier;
import com.zionic.cosmic.CosmicZionicMod;
import com.zionic.cosmic.registry.ZioItems;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Thread-safe registry for ZioNic Fusion Crafting recipes (extensible by KubeGroovy / addons).
 */
public final class FusionRecipeRegistry {
    private static final Map<Identifier, FusionRecipe> RECIPES = new LinkedHashMap<>();
    private static boolean bootstrapped = false;

    private FusionRecipeRegistry() {}

    public static synchronized void register(FusionRecipe recipe) {
        RECIPES.put(recipe.id(), recipe);
    }

    public static FusionRecipe getById(Identifier id) {
        return RECIPES.get(id);
    }

    public static Collection<FusionRecipe> getAll() {
        return Collections.unmodifiableCollection(RECIPES.values());
    }

    public static synchronized void bootstrap() {
        if (bootstrapped) return;

        // 1. Solaris Ingot x2 (Proto-Zio Fusion)
        registerSimple(
            "solaris_ingot_fusion",
            ZioItems.ZIONITE_BLOCK.get(),
            List.of(Items.GOLD_BLOCK, Items.BLAZE_ROD, ZioItems.ZIONITE_INGOT.get(), ZioItems.ZIONITE_INGOT.get()),
            ZioTier.PROTO_ZIO,
            4_000_000L,
            100,
            () -> new ItemStack(ZioItems.SOLARIS_INGOT.get(), 2)
        );

        // 2. Solaris Core (Proto-Zio -> Solaris)
        registerSimple(
            "solaris_core_fusion",
            ZioItems.PROTO_ZIO_CORE.get(),
            List.of(ZioItems.SOLARIS_INGOT.get(), ZioItems.SOLARIS_INGOT.get(), Items.NETHER_STAR, Items.DIAMOND_BLOCK),
            ZioTier.PROTO_ZIO,
            16_000_000L,
            140,
            () -> new ItemStack(ZioItems.SOLARIS_CORE.get())
        );

        // 3. Entropic Ingot x2 (Solaris Fusion)
        registerSimple(
            "entropic_ingot_fusion",
            ZioItems.SOLARIS_BLOCK.get(),
            List.of(ZioItems.ENTROPIC_SHARD.get(), ZioItems.ENTROPIC_SHARD.get(), Items.NETHERITE_INGOT, Items.END_CRYSTAL),
            ZioTier.SOLARIS,
            64_000_000L,
            140,
            () -> new ItemStack(ZioItems.ENTROPIC_INGOT.get(), 2)
        );

        // 4. Entropic Core (Solaris -> Entropic)
        registerSimple(
            "entropic_core_fusion",
            ZioItems.SOLARIS_CORE.get(),
            List.of(ZioItems.ENTROPIC_INGOT.get(), ZioItems.ENTROPIC_INGOT.get(), Items.DRAGON_BREATH, ZioItems.SOLARIS_BLOCK.get()),
            ZioTier.SOLARIS,
            128_000_000L,
            180,
            () -> new ItemStack(ZioItems.ENTROPIC_CORE.get())
        );

        // 5. Sgardian Ingot x2 (Entropic Fusion)
        registerSimple(
            "sgardian_ingot_fusion",
            ZioItems.SGARDIAN_HEART.get(),
            List.of(ZioItems.ENTROPIC_BLOCK.get(), ZioItems.ENTROPIC_INGOT.get(), ZioItems.ENTROPIC_INGOT.get(), Items.NETHER_STAR),
            ZioTier.ENTROPIC,
            1_000_000_000L,
            200,
            () -> new ItemStack(ZioItems.SGARDIAN_INGOT.get(), 2)
        );

        // 6. Sgardian ZioNic Core (Entropic -> Sgardian)
        registerSimple(
            "sgardian_core_fusion",
            ZioItems.ENTROPIC_CORE.get(),
            List.of(ZioItems.SGARDIAN_INGOT.get(), ZioItems.SGARDIAN_INGOT.get(), ZioItems.SGARDIAN_HEART.get(), ZioItems.ENTROPIC_BLOCK.get()),
            ZioTier.ENTROPIC,
            2_000_000_000L,
            240,
            () -> new ItemStack(ZioItems.SGARDIAN_CORE.get())
        );

        // 7. Sword Ascension: Proto-Zio -> Solaris -> Entropic -> Sgardian -> Hell Annihilator
        registerSimple(
            "solaris_sword_fusion",
            ZioItems.PROTO_ZIO_SWORD.get(),
            List.of(ZioItems.SOLARIS_CORE.get(), ZioItems.SOLARIS_INGOT.get(), ZioItems.SOLARIS_INGOT.get(), Items.BLAZE_ROD),
            ZioTier.PROTO_ZIO,
            32_000_000L,
            140,
            () -> new ItemStack(ZioItems.SOLARIS_SWORD.get())
        );

        registerSimple(
            "entropic_sword_fusion",
            ZioItems.SOLARIS_SWORD.get(),
            List.of(ZioItems.ENTROPIC_CORE.get(), ZioItems.ENTROPIC_INGOT.get(), ZioItems.ENTROPIC_INGOT.get(), Items.END_CRYSTAL),
            ZioTier.SOLARIS,
            256_000_000L,
            180,
            () -> new ItemStack(ZioItems.ENTROPIC_SWORD.get())
        );

        registerSimple(
            "sgardian_sword_fusion",
            ZioItems.ENTROPIC_SWORD.get(),
            List.of(ZioItems.SGARDIAN_CORE.get(), ZioItems.SGARDIAN_INGOT.get(), ZioItems.SGARDIAN_INGOT.get(), ZioItems.SGARDIAN_BLOCK.get()),
            ZioTier.ENTROPIC,
            4_000_000_000L,
            240,
            () -> new ItemStack(ZioItems.SGARDIAN_SWORD.get())
        );

        registerSimple(
            "hell_annihilator_fusion",
            ZioItems.SGARDIAN_SWORD.get(),
            List.of(ZioItems.SGARDIAN_HEART.get(), ZioItems.SGARDIAN_CORE.get(), ZioItems.SGARDIAN_BLOCK.get(), ZioItems.SGARDIAN_BLOCK.get()),
            ZioTier.SGARDIAN,
            25_000_000_000L,
            300,
            () -> new ItemStack(ZioItems.HELL_ANNIHILATOR.get())
        );

        // 8. Modular Armor Ascension: Proto-Zio -> Solaris -> Entropic -> Sgardian
        registerArmorUpgrades("solaris_chestplate_fusion", ZioItems.PROTO_ZIO_CHESTPLATE.get(), ZioItems.SOLARIS_CHESTPLATE.get(),
            ZioItems.SOLARIS_CORE.get(), ZioItems.SOLARIS_INGOT.get(), Items.BLAZE_ROD, ZioTier.PROTO_ZIO, 32_000_000L, 140);

        registerArmorUpgrades("entropic_chestplate_fusion", ZioItems.SOLARIS_CHESTPLATE.get(), ZioItems.ENTROPIC_CHESTPLATE.get(),
            ZioItems.ENTROPIC_CORE.get(), ZioItems.ENTROPIC_INGOT.get(), Items.END_CRYSTAL, ZioTier.SOLARIS, 256_000_000L, 180);

        registerArmorUpgrades("sgardian_chestplate_fusion", ZioItems.ENTROPIC_CHESTPLATE.get(), ZioItems.SGARDIAN_CHESTPLATE.get(),
            ZioItems.SGARDIAN_CORE.get(), ZioItems.SGARDIAN_INGOT.get(), ZioItems.SGARDIAN_BLOCK.get(), ZioTier.ENTROPIC, 4_000_000_000L, 240);

        CosmicZionicMod.LOGGER.info("[Cosmic Zionic] Registered {} built-in Cosmic Fusion recipes.", RECIPES.size());
        bootstrapped = true;
    }

    private static void registerArmorUpgrades(
        String name,
        Item baseArmor,
        Item upgradedArmor,
        Item core,
        Item ingot,
        Item catalystExtra,
        ZioTier minTier,
        long energyFe,
        int ticks
    ) {
        registerSimple(
            name,
            baseArmor,
            List.of(core, ingot, ingot, catalystExtra),
            minTier,
            energyFe,
            ticks,
            () -> new ItemStack(upgradedArmor)
        );
    }

    private static java.util.function.Predicate<ItemStack> ingredient(Item item) {
        var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item);
        String tag = switch (id.toString()) {
            case "minecraft:gold_block" -> "storage_blocks/gold";
            case "minecraft:diamond_block" -> "storage_blocks/diamond";
            case "minecraft:netherite_ingot" -> "ingots/netherite";
            case "cosmiczionic:zionite_ingot" -> "ingots/zionite";
            case "cosmiczionic:solaris_ingot" -> "ingots/solaris";
            case "cosmiczionic:entropic_ingot" -> "ingots/entropic";
            case "cosmiczionic:sgardian_ingot" -> "ingots/sgardian";
            default -> null;
        };
        return tag == null ? stack -> stack.is(item)
            : stack -> stack.is(net.minecraft.tags.TagKey.create(
                net.minecraft.core.registries.Registries.ITEM, Identifier.fromNamespaceAndPath("c", tag)));
    }

    private static void registerSimple(
        String name,
        Item catalyst,
        List<Item> pedestals,
        ZioTier minTier,
        long energyFe,
        int ticks,
        java.util.function.Supplier<ItemStack> result
    ) {
        register(new FusionRecipe(
            Identifier.fromNamespaceAndPath(CosmicZionicMod.MOD_ID, name),
            ingredient(catalyst),
            pedestals.stream().map(FusionRecipeRegistry::ingredient).toList(),
            minTier,
            energyFe,
            ticks,
            result
        ));
    }
}
