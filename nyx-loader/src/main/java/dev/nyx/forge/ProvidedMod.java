package dev.nyx.forge;

import com.google.common.eventbus.EventBus;
import cpw.mods.fml.common.DummyModContainer;
import cpw.mods.fml.common.LoadController;
import cpw.mods.fml.common.ModMetadata;
import java.util.Collections;

public class ProvidedMod extends DummyModContainer {

    protected ProvidedMod(String id, String name, String version, String parent) {
        super(metadata(id, name, version, parent));
    }

    private static ModMetadata metadata(String id, String name, String version, String parent) {
        ModMetadata metadata = new ModMetadata();
        metadata.modId = id;
        metadata.name = name;
        metadata.version = version;
        metadata.parent = parent;
        metadata.description = "Built into Nyx Loader: Forge mods that need " + name + " work without installing it.";
        metadata.url = "https://github.com/WandersTest3/Nyx-Loader";
        metadata.credits = "Nyx Loader";
        metadata.authorList = Collections.singletonList("Wanders_Test3");
        return metadata;
    }

    @Override
    public boolean registerBus(EventBus bus, LoadController controller) {
        return true;
    }
}
