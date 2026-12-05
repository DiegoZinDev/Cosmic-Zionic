package com.zionic.core;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

@Mod(ZionicCoreMod.MOD_ID)
public final class ZionicCoreMod {
    public static final String MOD_ID = "zioniccore";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ZionicCoreMod(IEventBus modBus) {
        LOGGER.info("[ZioNic Core] Loaded 64-bit/BigInteger Energy, O(1) Multiblock, and Boss FSM framework.");
    }
}
