package com.zionic.cosmic.datagen;

import com.zionic.cosmic.CosmicZionicMod;
import com.zionic.cosmic.worldgen.ZioWorldgenData;
import net.neoforged.neoforge.data.event.GatherDataEvent;
import java.util.Set;

public class ZionicDataGenerators {

    public static void gatherServerData(GatherDataEvent.Server event) {
        event.createDatapackRegistryObjects(ZioWorldgenData.createBuilder(), Set.of(CosmicZionicMod.MOD_ID));
    }

    public static void gatherClientData(GatherDataEvent.Client event) {
        event.createDatapackRegistryObjects(ZioWorldgenData.createBuilder(), Set.of(CosmicZionicMod.MOD_ID));
    }
}
