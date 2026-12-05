package com.zionic.cosmic.registry;

import com.zionic.core.energy.ZioTier;
import com.zionic.fx.client.render.EntropicPieces;
import com.zionic.cosmic.CosmicZionicMod;
import com.zionic.cosmic.armor.ZioArmorMaterials;
import com.zionic.cosmic.armor.ZioModularArmorItem;
import com.zionic.cosmic.armor.ZioUpgradeModuleItem;
import com.zionic.cosmic.item.HellAnnihilatorItem;
import com.zionic.cosmic.item.HybridZioSwordItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;

/**
 * Item registry for Cosmic Zionic (BlockItems, 4-Tier Materials, Cores, Runic Swords, and Hell Annihilator).
 */
public final class ZioItems {
    private ZioItems() {}

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(CosmicZionicMod.MOD_ID);

    // BlockItems
    public static final DeferredItem<BlockItem> ZIONITE_ORE = ITEMS.registerSimpleBlockItem(ZioBlocks.ZIONITE_ORE);
    public static final DeferredItem<BlockItem> DEEPSLATE_ZIONITE_ORE = ITEMS.registerSimpleBlockItem(ZioBlocks.DEEPSLATE_ZIONITE_ORE);
    public static final DeferredItem<BlockItem> END_ZIONITE_ORE = ITEMS.registerSimpleBlockItem(ZioBlocks.END_ZIONITE_ORE);
    public static final DeferredItem<BlockItem> OVERSGARD_ZIONITE_ORE = ITEMS.registerSimpleBlockItem(ZioBlocks.OVERSGARD_ZIONITE_ORE, p -> p.rarity(Rarity.EPIC).fireResistant());

    public static final DeferredItem<BlockItem> ZIONITE_BLOCK = ITEMS.registerSimpleBlockItem(ZioBlocks.ZIONITE_BLOCK);
    public static final DeferredItem<BlockItem> SOLARIS_BLOCK = ITEMS.registerSimpleBlockItem(ZioBlocks.SOLARIS_BLOCK, p -> p.rarity(Rarity.UNCOMMON).fireResistant());
    public static final DeferredItem<BlockItem> ENTROPIC_BLOCK = ITEMS.registerSimpleBlockItem(ZioBlocks.ENTROPIC_BLOCK, p -> p.rarity(Rarity.RARE).fireResistant());
    public static final DeferredItem<BlockItem> SGARDIAN_BLOCK = ITEMS.registerSimpleBlockItem(ZioBlocks.SGARDIAN_BLOCK, p -> p.rarity(Rarity.EPIC).fireResistant());

    public static final DeferredItem<BlockItem> FUSION_CORE = ITEMS.registerSimpleBlockItem(ZioBlocks.FUSION_CORE, p -> p.rarity(Rarity.RARE).fireResistant());
    public static final DeferredItem<BlockItem> PROTO_ZIO_FUSION_INJECTOR = ITEMS.registerSimpleBlockItem(ZioBlocks.PROTO_ZIO_FUSION_INJECTOR);
    public static final DeferredItem<BlockItem> SOLARIS_FUSION_INJECTOR = ITEMS.registerSimpleBlockItem(ZioBlocks.SOLARIS_FUSION_INJECTOR, p -> p.rarity(Rarity.UNCOMMON).fireResistant());
    public static final DeferredItem<BlockItem> ENTROPIC_FUSION_INJECTOR = ITEMS.registerSimpleBlockItem(ZioBlocks.ENTROPIC_FUSION_INJECTOR, p -> p.rarity(Rarity.RARE).fireResistant());
    public static final DeferredItem<BlockItem> SGARDIAN_FUSION_INJECTOR = ITEMS.registerSimpleBlockItem(ZioBlocks.SGARDIAN_FUSION_INJECTOR, p -> p.rarity(Rarity.EPIC).fireResistant());

    // Raw & Refined Cosmic Materials
    public static final DeferredItem<Item> ZIONITE_DUST = ITEMS.registerSimpleItem("zionite_dust");
    public static final DeferredItem<Item> ZIONITE_INGOT = ITEMS.registerSimpleItem("zionite_ingot");
    public static final DeferredItem<Item> SOLARIS_INGOT = ITEMS.registerSimpleItem("solaris_ingot", p -> p.rarity(Rarity.UNCOMMON).fireResistant());
    public static final DeferredItem<Item> ENTROPIC_SHARD = ITEMS.registerSimpleItem("entropic_shard", p -> p.rarity(Rarity.RARE).fireResistant());
    public static final DeferredItem<Item> ENTROPIC_INGOT = ITEMS.registerSimpleItem("entropic_ingot", p -> p.rarity(Rarity.RARE).fireResistant());
    public static final DeferredItem<Item> SGARDIAN_HEART = ITEMS.registerSimpleItem("sgardian_heart", p -> p.rarity(Rarity.EPIC).fireResistant().stacksTo(16));
    public static final DeferredItem<Item> SGARDIAN_INGOT = ITEMS.registerSimpleItem("sgardian_ingot", p -> p.rarity(Rarity.EPIC).fireResistant());

    // 4-Tier ZioNic Cores
    public static final DeferredItem<Item> PROTO_ZIO_CORE = ITEMS.registerSimpleItem("proto_zio_core");
    public static final DeferredItem<Item> SOLARIS_CORE = ITEMS.registerSimpleItem("solaris_core", p -> p.rarity(Rarity.UNCOMMON).fireResistant());
    public static final DeferredItem<Item> ENTROPIC_CORE = ITEMS.registerSimpleItem("entropic_core", p -> p.rarity(Rarity.RARE).fireResistant());
    public static final DeferredItem<Item> SGARDIAN_CORE = ITEMS.registerSimpleItem("sgardian_core", p -> p.rarity(Rarity.EPIC).fireResistant());

    // 4-Tier Runic Blades + Sgardios's Hell Annihilator
    public static final DeferredItem<HybridZioSwordItem> PROTO_ZIO_SWORD = ITEMS.registerItem(
        "proto_zio_sword",
        props -> new HybridZioSwordItem(ZioTier.PROTO_ZIO, "proto_zio_sword",
            List.of("hilt_group", "guard_gem", "pommel_crystal", "blade_core", "blade_runes"), props),
        props -> props.sword(ZioToolMaterials.PROTO_ZIO, 3.0f, -2.2f).fireResistant()
    );

    public static final DeferredItem<HybridZioSwordItem> SOLARIS_SWORD = ITEMS.registerItem(
        "solaris_sword",
        props -> new HybridZioSwordItem(ZioTier.SOLARIS, "solaris_sword",
            List.of("hilt_group", "guard_gem", "blade_core", "blade_runes"), props),
        props -> props.sword(ZioToolMaterials.SOLARIS, 3.0f, -2.1f).rarity(Rarity.UNCOMMON).fireResistant()
    );

    private static List<String> entropicMeshBones() {
        var bones = new ArrayList<>(List.of("hilt_group", "pommel_plasma", "eye_iris", "eye_lid_top", "eye_lid_bottom", "blade_core"));
        bones.addAll(EntropicPieces.bones());
        return List.copyOf(bones);
    }

    public static final DeferredItem<HybridZioSwordItem> ENTROPIC_SWORD = ITEMS.registerItem(
        "entropic_sword",
        props -> new HybridZioSwordItem(ZioTier.ENTROPIC, "entropic_sword",
            entropicMeshBones(), props),
        props -> props.sword(ZioToolMaterials.ENTROPIC, 3.0f, -2.0f).rarity(Rarity.RARE).fireResistant()
    );

    public static final DeferredItem<HybridZioSwordItem> SGARDIAN_SWORD = ITEMS.registerItem(
        "sgardian_sword",
        props -> new HybridZioSwordItem(ZioTier.SGARDIAN, "sgardian_sword",
            List.of("hilt_group", "blade_core", "blade_void", "black_hole", "ring_amber", "ring_rose",
                "guard_shard_l", "guard_shard_r", "grip_helix_a", "grip_helix_b", "pommel_orb",
                "pommel_claws_l", "pommel_claws_r"), props),
        props -> props.sword(ZioToolMaterials.SGARDIAN, 3.0f, -1.8f).rarity(Rarity.EPIC).fireResistant()
    );

    public static final DeferredItem<HellAnnihilatorItem> HELL_ANNIHILATOR = ITEMS.registerItem(
        "hell_annihilator",
        HellAnnihilatorItem::new,
        props -> props.sword(ZioToolMaterials.HELL_ANNIHILATOR, 4.0f, -1.9f).rarity(Rarity.EPIC).fireResistant()
    );

    public static final java.util.List<DeferredItem<BlockItem>> ENERGY_CORES = ZioBlocks.ENERGY_CORES.stream()
        .map(block -> ITEMS.registerSimpleBlockItem(block, props -> props.stacksTo(1).fireResistant())).toList();
    public static final DeferredItem<BlockItem> ENERGY_PYLON = ITEMS.registerSimpleBlockItem(ZioBlocks.ENERGY_PYLON);
    public static final DeferredItem<BlockItem> WIRELESS_ENERGY_CRYSTAL = ITEMS.registerSimpleBlockItem(ZioBlocks.WIRELESS_ENERGY_CRYSTAL);
    public static final DeferredItem<com.zionic.cosmic.energy.EnergyLinkerItem> ENERGY_LINKER = ITEMS.registerItem(
        "energy_linker", com.zionic.cosmic.energy.EnergyLinkerItem::new, props -> props.stacksTo(1));

    // Sprint 3: Singularity Reactor BlockItems
    public static final DeferredItem<BlockItem> SINGULARITY_REACTOR_CORE = ITEMS.registerSimpleBlockItem(
        ZioBlocks.SINGULARITY_REACTOR_CORE, p -> p.rarity(Rarity.EPIC).fireResistant());
    public static final DeferredItem<BlockItem> REACTOR_STABILIZER = ITEMS.registerSimpleBlockItem(
        ZioBlocks.REACTOR_STABILIZER, p -> p.rarity(Rarity.RARE).fireResistant());

    // Sprint 3: Modular Armor Upgrade Modules
    public static final DeferredItem<ZioUpgradeModuleItem> ZIO_SHIELD_MODULE = ITEMS.registerItem(
        "zio_shield_module",
        props -> new ZioUpgradeModuleItem(ZioUpgradeModuleItem.ModuleType.SHIELD, props),
        props -> props.stacksTo(16).rarity(Rarity.UNCOMMON).fireResistant()
    );
    public static final DeferredItem<ZioUpgradeModuleItem> ZIO_FLIGHT_MODULE = ITEMS.registerItem(
        "zio_flight_module",
        props -> new ZioUpgradeModuleItem(ZioUpgradeModuleItem.ModuleType.FLIGHT, props),
        props -> props.stacksTo(16).rarity(Rarity.RARE).fireResistant()
    );
    public static final DeferredItem<ZioUpgradeModuleItem> ENTROPIC_LIGHTSPEED_MODULE = ITEMS.registerItem(
        "entropic_lightspeed_module",
        props -> new ZioUpgradeModuleItem(ZioUpgradeModuleItem.ModuleType.LIGHTSPEED, props),
        props -> props.stacksTo(16).rarity(Rarity.EPIC).fireResistant()
    );

    // Sprint 3: 4-Tier Modular Armor (16 items)
    public static final DeferredItem<ZioModularArmorItem> PROTO_ZIO_HELMET = registerArmor("proto_zio_helmet", ZioTier.PROTO_ZIO, ZioArmorMaterials.PROTO_ZIO, ArmorType.HELMET, Rarity.COMMON);
    public static final DeferredItem<ZioModularArmorItem> PROTO_ZIO_CHESTPLATE = registerArmor("proto_zio_chestplate", ZioTier.PROTO_ZIO, ZioArmorMaterials.PROTO_ZIO, ArmorType.CHESTPLATE, Rarity.COMMON);
    public static final DeferredItem<ZioModularArmorItem> PROTO_ZIO_LEGGINGS = registerArmor("proto_zio_leggings", ZioTier.PROTO_ZIO, ZioArmorMaterials.PROTO_ZIO, ArmorType.LEGGINGS, Rarity.COMMON);
    public static final DeferredItem<ZioModularArmorItem> PROTO_ZIO_BOOTS = registerArmor("proto_zio_boots", ZioTier.PROTO_ZIO, ZioArmorMaterials.PROTO_ZIO, ArmorType.BOOTS, Rarity.COMMON);

    public static final DeferredItem<ZioModularArmorItem> SOLARIS_HELMET = registerArmor("solaris_helmet", ZioTier.SOLARIS, ZioArmorMaterials.SOLARIS, ArmorType.HELMET, Rarity.UNCOMMON);
    public static final DeferredItem<ZioModularArmorItem> SOLARIS_CHESTPLATE = registerArmor("solaris_chestplate", ZioTier.SOLARIS, ZioArmorMaterials.SOLARIS, ArmorType.CHESTPLATE, Rarity.UNCOMMON);
    public static final DeferredItem<ZioModularArmorItem> SOLARIS_LEGGINGS = registerArmor("solaris_leggings", ZioTier.SOLARIS, ZioArmorMaterials.SOLARIS, ArmorType.LEGGINGS, Rarity.UNCOMMON);
    public static final DeferredItem<ZioModularArmorItem> SOLARIS_BOOTS = registerArmor("solaris_boots", ZioTier.SOLARIS, ZioArmorMaterials.SOLARIS, ArmorType.BOOTS, Rarity.UNCOMMON);

    public static final DeferredItem<ZioModularArmorItem> ENTROPIC_HELMET = registerArmor("entropic_helmet", ZioTier.ENTROPIC, ZioArmorMaterials.ENTROPIC, ArmorType.HELMET, Rarity.RARE);
    public static final DeferredItem<ZioModularArmorItem> ENTROPIC_CHESTPLATE = registerArmor("entropic_chestplate", ZioTier.ENTROPIC, ZioArmorMaterials.ENTROPIC, ArmorType.CHESTPLATE, Rarity.RARE);
    public static final DeferredItem<ZioModularArmorItem> ENTROPIC_LEGGINGS = registerArmor("entropic_leggings", ZioTier.ENTROPIC, ZioArmorMaterials.ENTROPIC, ArmorType.LEGGINGS, Rarity.RARE);
    public static final DeferredItem<ZioModularArmorItem> ENTROPIC_BOOTS = registerArmor("entropic_boots", ZioTier.ENTROPIC, ZioArmorMaterials.ENTROPIC, ArmorType.BOOTS, Rarity.RARE);

    public static final DeferredItem<ZioModularArmorItem> SGARDIAN_HELMET = registerArmor("sgardian_helmet", ZioTier.SGARDIAN, ZioArmorMaterials.SGARDIAN, ArmorType.HELMET, Rarity.EPIC);
    public static final DeferredItem<ZioModularArmorItem> SGARDIAN_CHESTPLATE = registerArmor("sgardian_chestplate", ZioTier.SGARDIAN, ZioArmorMaterials.SGARDIAN, ArmorType.CHESTPLATE, Rarity.EPIC);
    public static final DeferredItem<ZioModularArmorItem> SGARDIAN_LEGGINGS = registerArmor("sgardian_leggings", ZioTier.SGARDIAN, ZioArmorMaterials.SGARDIAN, ArmorType.LEGGINGS, Rarity.EPIC);
    public static final DeferredItem<ZioModularArmorItem> SGARDIAN_BOOTS = registerArmor("sgardian_boots", ZioTier.SGARDIAN, ZioArmorMaterials.SGARDIAN, ArmorType.BOOTS, Rarity.EPIC);

    // Sprint 4: Entropic Altar, Oversgard Key & Entropic Dragon Caller
    public static final DeferredItem<BlockItem> ENTROPIC_ALTAR = ITEMS.registerSimpleBlockItem(
        ZioBlocks.ENTROPIC_ALTAR, p -> p.rarity(Rarity.EPIC).fireResistant());
    public static final DeferredItem<com.zionic.cosmic.dimension.OversgardKeyItem> OVERSGARD_KEY = ITEMS.registerItem(
        "oversgard_key",
        com.zionic.cosmic.dimension.OversgardKeyItem::new,
        p -> p.stacksTo(1).rarity(Rarity.EPIC).fireResistant()
    );
    public static final DeferredItem<com.zionic.cosmic.boss.EntropicDragonCallerItem> ENTROPIC_DRAGON_CALLER = ITEMS.registerItem(
        "entropic_dragon_caller",
        com.zionic.cosmic.boss.EntropicDragonCallerItem::new,
        props -> props.stacksTo(1).rarity(Rarity.EPIC).fireResistant()
    );

    // Sprint 5: Oversgard Portal & Sgardios Pedestal BlockItems
    public static final DeferredItem<BlockItem> OVERSGARD_PORTAL = ITEMS.registerSimpleBlockItem(
        ZioBlocks.OVERSGARD_PORTAL, p -> p.rarity(Rarity.EPIC).fireResistant());
    public static final DeferredItem<BlockItem> SGARDIOS_PEDESTAL = ITEMS.registerSimpleBlockItem(
        ZioBlocks.SGARDIOS_PEDESTAL, p -> p.rarity(Rarity.EPIC).fireResistant());

    // Sprint 6: Sgardios Caller Relic
    public static final DeferredItem<com.zionic.cosmic.boss.SgardiosCallerItem> SGARDIOS_CALLER = ITEMS.registerItem(
        "sgardios_caller",
        com.zionic.cosmic.boss.SgardiosCallerItem::new,
        props -> props.stacksTo(1).rarity(Rarity.EPIC).fireResistant()
    );

    private static DeferredItem<ZioModularArmorItem> registerArmor(
        String name,
        ZioTier tier,
        ArmorMaterial mat,
        ArmorType type,
        Rarity rarity
    ) {
        return ITEMS.registerItem(
            name,
            props -> new ZioModularArmorItem(tier, type, props),
            props -> props.humanoidArmor(mat, type).rarity(rarity).fireResistant()
        );
    }
}
