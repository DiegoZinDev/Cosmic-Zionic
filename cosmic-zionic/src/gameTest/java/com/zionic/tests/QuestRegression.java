package com.zionic.tests;

import net.minecraft.gametest.framework.GameTestHelper;

final class QuestRegression {
    static void run(GameTestHelper helper) {
        if (!net.neoforged.fml.ModList.get().isLoaded("ftbquests")) { helper.succeed(); return; }
        try {
            Class<?> fileType = Class.forName("dev.ftb.mods.ftbquests.quest.ServerQuestFile");
            Object file = fileType.getMethod("getInstance").invoke(null);
            Class<?> base = fileType.getSuperclass();
            Object task = base.getMethod("getTask", long.class).invoke(file, Long.parseLong("2404040404040402", 16));
            helper.assertTrue(task != null, "Normalized altar task ID loaded without remapping");
            var output = java.nio.file.Path.of("quest-roundtrip");
            java.nio.file.Files.createDirectories(output);
            base.getMethod("writeDataFull", java.nio.file.Path.class, net.minecraft.core.HolderLookup.Provider.class)
                .invoke(file, output, helper.getLevel().registryAccess());
            String chapter = java.nio.file.Files.readString(output.resolve("chapters/cosmic_zionic.json5"));
            helper.assertTrue(chapter.contains("2404040404040402") && chapter.contains("cosmiczionic:entropic_altar") && !chapter.contains("questsadditions:item"), "Native altar task saved with valid item");
            fileType.getMethod("markDirty").invoke(file);
            fileType.getMethod("saveNow").invoke(file);
            helper.succeed();
        } catch (ReflectiveOperationException | java.io.IOException e) {
            throw new RuntimeException("FTB chapter load/save regression", e);
        }
    }
}
