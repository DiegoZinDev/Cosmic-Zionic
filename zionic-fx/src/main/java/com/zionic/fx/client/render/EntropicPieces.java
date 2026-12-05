package com.zionic.fx.client.render;

import java.util.List;

/** Piece names shared by the item registration and the generated VFX geometry. */
public final class EntropicPieces {
    private EntropicPieces() {}

    public static List<String> bones() {
        return List.of(EntropicGeometryData.PIECES);
    }
}
