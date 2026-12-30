package dev.cinder.visuals;

public final class OtherPlayerNameChangerModule extends VisualModule {
    public String customReplacementName = "cinder_victim";
    public IdentityCosmetics.Scope applyTo = IdentityCosmetics.Scope.AllPlayers;
    public String selectedPlayers = "";
    public boolean includeFriends = true;
    public boolean includeSelf = false;
    public boolean nametags = true, tabList = true, chat = true, hud = true, scoreboards = true;

    @Override public String id() { return "other_player_name_changer"; }
}
