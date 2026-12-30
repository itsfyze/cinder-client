package dev.cinder.visuals;

public final class SkinChangerModule extends VisualModule {
    public enum Source { Username, LocalPng }

    public String skinUsername = "";
    public Source skinSource = Source.Username;
    public String skinFile = "";
    public IdentityCosmetics.Model model = IdentityCosmetics.Model.Auto;

    @Override public String id() { return "skin_changer"; }
}
