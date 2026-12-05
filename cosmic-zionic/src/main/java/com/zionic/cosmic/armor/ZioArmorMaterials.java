package com.zionic.cosmic.armor;

import com.zionic.cosmic.CosmicZionicMod;
import com.zionic.cosmic.registry.ZioToolMaterials;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAssets;

import java.util.Map;

/**
 * Custom 26.1.2 ArmorMaterial records for all 4 ZioNic modular armor tiers.
 */
public final class ZioArmorMaterials {
    private ZioArmorMaterials() {}

    public static final ArmorMaterial PROTO_ZIO = create(
        60, 5, 10, 8, 5, 22, 4.0f, 0.15f, ZioToolMaterials.PROTO_ZIO_REPAIR, "proto_zio"
    );

    public static final ArmorMaterial SOLARIS = create(
        120, 7, 14, 11, 7, 28, 6.0f, 0.25f, ZioToolMaterials.SOLARIS_REPAIR, "solaris"
    );

    public static final ArmorMaterial ENTROPIC = create(
        240, 10, 18, 15, 10, 35, 10.0f, 0.40f, ZioToolMaterials.ENTROPIC_REPAIR, "entropic"
    );

    public static final ArmorMaterial SGARDIAN = create(
        512, 15, 26, 22, 15, 50, 18.0f, 0.75f, ZioToolMaterials.SGARDIAN_REPAIR, "sgardian"
    );

    private static ArmorMaterial create(
        int durabilityMultiplier,
        int helmetDef,
        int chestDef,
        int legsDef,
        int bootsDef,
        int enchantability,
        float toughness,
        float knockbackResistance,
        TagKey<Item> repairTag,
        String tierKey
    ) {
        return new ArmorMaterial(
            durabilityMultiplier,
            Map.of(
                ArmorType.HELMET, helmetDef,
                ArmorType.CHESTPLATE, chestDef,
                ArmorType.LEGGINGS, legsDef,
                ArmorType.BOOTS, bootsDef
            ),
            enchantability,
            SoundEvents.ARMOR_EQUIP_NETHERITE,
            toughness,
            knockbackResistance,
            repairTag,
            ResourceKey.create(EquipmentAssets.ROOT_ID, Identifier.fromNamespaceAndPath(CosmicZionicMod.MOD_ID, tierKey))
        );
    }
}
