package com.zionic.cosmic.registry;

import com.zionic.cosmic.CosmicZionicMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ToolMaterial;

/**
 * Custom 26.1.2 ToolMaterial records for all 4 ZioNic tiers plus Sgardios's Hell Annihilator.
 */
public final class ZioToolMaterials {
    private ZioToolMaterials() {}

    public static final TagKey<Item> PROTO_ZIO_REPAIR = itemTag("repairs_proto_zio");
    public static final TagKey<Item> SOLARIS_REPAIR = itemTag("repairs_solaris");
    public static final TagKey<Item> ENTROPIC_REPAIR = itemTag("repairs_entropic");
    public static final TagKey<Item> SGARDIAN_REPAIR = itemTag("repairs_sgardian");

    public static final ToolMaterial PROTO_ZIO = new ToolMaterial(
        BlockTags.INCORRECT_FOR_NETHERITE_TOOL,
        4096,
        14.0f,
        11.0f,
        22,
        PROTO_ZIO_REPAIR
    );

    public static final ToolMaterial SOLARIS = new ToolMaterial(
        BlockTags.INCORRECT_FOR_NETHERITE_TOOL,
        8192,
        20.0f,
        23.0f,
        28,
        SOLARIS_REPAIR
    );

    public static final ToolMaterial ENTROPIC = new ToolMaterial(
        BlockTags.INCORRECT_FOR_NETHERITE_TOOL,
        16384,
        32.0f,
        47.0f,
        35,
        ENTROPIC_REPAIR
    );

    public static final ToolMaterial SGARDIAN = new ToolMaterial(
        BlockTags.INCORRECT_FOR_NETHERITE_TOOL,
        65536,
        64.0f,
        95.0f,
        50,
        SGARDIAN_REPAIR
    );

    public static final ToolMaterial HELL_ANNIHILATOR = new ToolMaterial(
        BlockTags.INCORRECT_FOR_NETHERITE_TOOL,
        999999,
        128.0f,
        245.0f,
        75,
        SGARDIAN_REPAIR
    );

    private static TagKey<Item> itemTag(String path) {
        return TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(CosmicZionicMod.MOD_ID, path));
    }
}
