package com.zionic.core.client.model;

import com.mojang.logging.LogUtils;
import com.zionic.core.model.ObjMeshParser;
import com.zionic.core.model.ObjSubMesh;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.Reader;
import java.util.HashMap;
import java.util.Map;

/** Client cache of every {@code assets/<ns>/zionic_mesh/**.obj}, rebuilt on each resource reload (F3 + T). */
@EventBusSubscriber(modid = "zioniccore", value = Dist.CLIENT)
public final class ZionicObjRegistry {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static volatile Map<Identifier, Map<String, ObjSubMesh>> meshes = Map.of();

    private ZionicObjRegistry() {}

    /** Sub-meshes of a model keyed by bone name; empty when the file is missing or invalid. */
    public static Map<String, ObjSubMesh> get(Identifier mesh) {
        return meshes.getOrDefault(mesh, Map.of());
    }

    @SubscribeEvent
    public static void onAddReloadListeners(AddClientReloadListenersEvent event) {
        event.addListener(Identifier.fromNamespaceAndPath("zioniccore", "obj_meshes"),
            (net.minecraft.server.packs.resources.ResourceManagerReloadListener) ZionicObjRegistry::reload);
    }

    private static void reload(ResourceManager manager) {
        Map<Identifier, Map<String, ObjSubMesh>> loaded = new HashMap<>();
        manager.listResources("zionic_mesh", id -> id.getPath().endsWith(".obj")).forEach((id, resource) -> {
            try (Reader reader = resource.openAsReader()) {
                loaded.put(id, ObjMeshParser.parse(reader));
            } catch (IOException | IllegalArgumentException e) {
                LOGGER.error("[ZioNic Core] Could not load mesh {}", id, e);
            }
        });
        meshes = Map.copyOf(loaded);
        LOGGER.info("[ZioNic Core] Loaded {} hybrid meshes.", loaded.size());
    }
}
