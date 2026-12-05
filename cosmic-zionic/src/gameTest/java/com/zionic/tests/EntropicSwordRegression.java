package com.zionic.tests;

import com.google.gson.JsonParser;
import com.zionic.core.color.ZioPalette;
import com.zionic.core.model.ObjMeshParser;
import com.zionic.cosmic.item.HybridZioSwordItem;
import com.zionic.cosmic.registry.ZioItems;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

final class EntropicSwordRegression {
    private EntropicSwordRegression() {}

    static void run(GameTestHelper test) {
        HybridZioSwordItem sword = ZioItems.ENTROPIC_SWORD.get();
        Set<String> registered = Set.copyOf(sword.getMeshBones());
        test.assertTrue(registered.size() == sword.getMeshBones().size(), "Duplicate Entropic mesh bone");
        try (var obj = resource("zionic_mesh/item/entropic_sword.obj");
             var geo = resource("geckolib/models/item/entropic_sword.geo.json")) {
            test.assertTrue(ObjMeshParser.parse(obj).keySet().equals(registered), "Every OBJ group must be registered");
            Set<String> children = new HashSet<>();
            var geometry = JsonParser.parseReader(geo).getAsJsonObject().getAsJsonArray("minecraft:geometry")
                .get(0).getAsJsonObject();
            for (var entry : geometry.getAsJsonArray("bones")) {
                var bone = entry.getAsJsonObject();
                if (bone.has("parent") && bone.get("parent").getAsString().equals("blade_core")) {
                    String name = bone.get("name").getAsString();
                    if (!name.equals("tip_vfx")) children.add(name);
                }
            }
            // manual edit 2026-12-04: 9 fio shards, 8 plates, 4 chips
            test.assertTrue(children.size() == 21 && registered.containsAll(children), "Every blade piece must render");
        } catch (IOException e) {
            throw new IllegalStateException("Could not read Entropic mesh or skeleton", e);
        }
        ItemStack stack = new ItemStack(sword);
        var tint = stack.getHoverName().getStyle().getColor();
        test.assertTrue(tint != null && tint.getValue() == (ZioPalette.ENTROPIC_PRIMARY & 0xffffff),
            "Default Entropic name uses the tier color");
        test.assertTrue(stack.getRarity() == Rarity.RARE, "Entropic gameplay rarity must stay rare");
        test.succeed();
    }

    private static Reader resource(String name) {
        var stream = HybridZioSwordItem.class.getResourceAsStream("/assets/cosmiczionic/" + name);
        return new InputStreamReader(Objects.requireNonNull(stream, name), StandardCharsets.UTF_8);
    }
}
