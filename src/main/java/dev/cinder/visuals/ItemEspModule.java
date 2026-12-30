package dev.cinder.visuals;

public final class ItemEspModule extends VisualModule {
    public float scale = 1f, maxDistance = 64f;
    public int limit = 100;
    public boolean background = true;
    public int customColor = 0xffffffff;

    @Override
    public String id() {
        return "item_esp";
    }
}
