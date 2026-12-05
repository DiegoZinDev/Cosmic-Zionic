package com.zionic.core.model;

import net.minecraft.resources.Identifier;

import java.util.Set;

/**
 * Binds a hybrid asset to its polygon mesh, textures and the bones whose cubes the mesh replaces.
 * {@code assetId} is also the GeckoLib asset id, so the GeoModel resolves skeleton and animations from it.
 */
public record HybridGeoConfig(Identifier assetId, Identifier mesh, Identifier baseTexture, Identifier glowTexture,
                              Set<String> meshBones) {
    public HybridGeoConfig {
        meshBones = Set.copyOf(meshBones);
    }

    /** Standard item layout under {@code zionic_mesh/item} and {@code textures/item}. */
    public static HybridGeoConfig item(Identifier assetId, String... meshBones) {
        String ns = assetId.getNamespace();
        String name = assetId.getPath();
        return new HybridGeoConfig(
            assetId,
            Identifier.fromNamespaceAndPath(ns, "zionic_mesh/item/" + name + ".obj"),
            Identifier.fromNamespaceAndPath(ns, "textures/item/" + name + ".png"),
            Identifier.fromNamespaceAndPath(ns, "textures/item/" + name + "_glowmask.png"),
            Set.of(meshBones));
    }
}
