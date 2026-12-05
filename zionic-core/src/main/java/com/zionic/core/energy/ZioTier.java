package com.zionic.core.energy;

import com.zionic.core.color.ZioPalette;
import net.minecraft.ChatFormatting;

/**
 * Official 4-Tier progression hierarchy of the ZioNic ecosystem.
 */
public enum ZioTier {
    PROTO_ZIO(
        0,
        "proto_zio",
        "Proto-Zio",
        64_000_000L,           // 64M FE injector / base buffer
        4_000_000,             // 4M FE/t per face
        ZioPalette.PROTO_ZIO_PRIMARY,
        ZioPalette.PROTO_ZIO_CORE,
        ChatFormatting.AQUA
    ),
    SOLARIS(
        1,
        "solaris",
        "Solaris",
        1_024_000_000L,        // 1.024B FE injector / base buffer
        32_000_000,            // 32M FE/t per face
        ZioPalette.SOLARIS_PRIMARY,
        ZioPalette.SOLARIS_CORE,
        ChatFormatting.GOLD
    ),
    ENTROPIC(
        2,
        "entropic",
        "Entropic",
        64_000_000_000L,       // 64B FE injector / base buffer
        256_000_000,           // 256M FE/t per face
        ZioPalette.ENTROPIC_PRIMARY,
        ZioPalette.ENTROPIC_CORE,
        ChatFormatting.RED
    ),
    SGARDIAN(
        3,
        "sgardian",
        "Sgardian ZioNic",
        1_000_000_000_000L,    // 1 Trillion FE injector / base buffer
        Integer.MAX_VALUE,     // 2.14B FE/t per face
        ZioPalette.SGARDIAN_MAGENTA,
        ZioPalette.SGARDIAN_STAR_WHITE,
        ChatFormatting.LIGHT_PURPLE
    );

    private final int level;
    private final String serializedName;
    private final String displayName;
    private final long baseBufferCapacity;
    private final int maxTransferPerTick;
    private final int primaryArgb;
    private final int coreArgb;
    private final ChatFormatting chatColor;

    ZioTier(
        int level,
        String serializedName,
        String displayName,
        long baseBufferCapacity,
        int maxTransferPerTick,
        int primaryArgb,
        int coreArgb,
        ChatFormatting chatColor
    ) {
        this.level = level;
        this.serializedName = serializedName;
        this.displayName = displayName;
        this.baseBufferCapacity = baseBufferCapacity;
        this.maxTransferPerTick = maxTransferPerTick;
        this.primaryArgb = primaryArgb;
        this.coreArgb = coreArgb;
        this.chatColor = chatColor;
    }

    public int level() { return level; }
    public String serializedName() { return serializedName; }
    public String displayName() { return displayName; }
    public long baseBufferCapacity() { return baseBufferCapacity; }
    public int maxTransferPerTick() { return maxTransferPerTick; }
    public int primaryArgb() { return primaryArgb; }
    public int coreArgb() { return coreArgb; }
    public ChatFormatting chatColor() { return chatColor; }

    public int getLevel() { return level; }
    public String getSerializedName() { return serializedName; }
    public String getDisplayName() { return displayName; }
    public long getBaseBufferCapacity() { return baseBufferCapacity; }
    public int getMaxTransferPerTick() { return maxTransferPerTick; }
    public int getPrimaryArgb() { return primaryArgb; }
    public int getCoreArgb() { return coreArgb; }
    public ChatFormatting getChatColor() { return chatColor; }

    public boolean isAtLeast(ZioTier minimum) {
        return this.level >= minimum.level;
    }

    public static ZioTier byLevel(int lvl) {
        for (ZioTier t : values()) {
            if (t.level == lvl) return t;
        }
        return PROTO_ZIO;
    }
}
