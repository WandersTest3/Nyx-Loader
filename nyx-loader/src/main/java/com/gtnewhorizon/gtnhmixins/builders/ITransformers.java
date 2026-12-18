package com.gtnewhorizon.gtnhmixins.builders;

import java.util.ArrayList;
import java.util.List;

public interface ITransformers extends IBaseTransformer {

    TransformerBuilder getBuilder();

    static <E extends Enum<E> & ITransformers> String[] getTransformers(Class<E> type) {
        List<String> load = new ArrayList<>();
        List<String> skipped = new ArrayList<>();
        TransformerBuilder.loadTransformers(type, load, skipped);
        return load.toArray(new String[0]);
    }
}
