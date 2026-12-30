package dev.cinder.visuals;

public final class NameChangerModule extends VisualModule {
    public String customName = "cinder_user";
    public boolean hideOriginalName = true;
    public boolean nametags = true, tabList = true, chat = true, hud = true, scoreboards = true;

    @Override public String id() { return "name_changer"; }
}
