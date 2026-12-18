package cpw.mods.fml.common;

public class DummyModContainer {

    public DummyModContainer(ModMetadata metadata) {
    }

    public boolean registerBus(com.google.common.eventbus.EventBus bus, LoadController controller) {
        return false;
    }

    public ModMetadata getMetadata() {
        return null;
    }
}
