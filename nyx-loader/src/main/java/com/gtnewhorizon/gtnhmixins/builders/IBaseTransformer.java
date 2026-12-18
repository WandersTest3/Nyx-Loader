package com.gtnewhorizon.gtnhmixins.builders;

public interface IBaseTransformer {

    enum Side {
        COMMON,
        CLIENT,
        SERVER
    }

    enum Phase {
        EARLY,
        LATE
    }
}
