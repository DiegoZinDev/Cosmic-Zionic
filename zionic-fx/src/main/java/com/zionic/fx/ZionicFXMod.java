package com.zionic.fx;

import com.mojang.logging.LogUtils;
import com.zionic.fx.mesh.ProceduralMeshCache;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.slf4j.Logger;

@Mod(ZionicFXMod.MOD_ID)
public final class ZionicFXMod {
    public static final String MOD_ID = "zionicfx";
    public static final Logger LOGGER = LogUtils.getLogger();

    public static final ModConfigSpec.DoubleValue AURA_INTENSITY;
    private static final ModConfigSpec CLIENT_CONFIG;
    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        AURA_INTENSITY = builder.comment("Blade aura brightness. Zero disables the effect.")
            .defineInRange("bladeAuraIntensity", 1.0, 0.0, 2.0);
        CLIENT_CONFIG = builder.build();
    }

    public ZionicFXMod(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, CLIENT_CONFIG);
        ProceduralMeshCache.warmUp();
        LOGGER.info("[ZioNic FX] Initialized zero-GC procedural 3D mesh cache for Minecraft 26.1.2.");
    }
}
