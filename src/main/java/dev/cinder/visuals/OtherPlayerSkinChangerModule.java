package dev.cinder.visuals;

public final class OtherPlayerSkinChangerModule extends VisualModule {
    public String replacementSkinUsername = "";
    public IdentityCosmetics.Scope applyTo = IdentityCosmetics.Scope.AllPlayers;
    public String selectedPlayers = "";
    public boolean includeFriends = true;
    public boolean includeSelf = false;
    public IdentityCosmetics.Model model = IdentityCosmetics.Model.Auto;

    @Override public String id() { return "other_player_skin_changer"; }
}
