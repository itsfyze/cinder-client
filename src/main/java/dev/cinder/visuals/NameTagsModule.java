package dev.cinder.visuals;

import dev.cinder.visuals.VisualContext.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.item.ItemStack;
import java.util.List;

/** Real player nametags with held items, health, armor and confirmed BedWars sidebar state. */
public final class NameTagsModule extends VisualModule {
    public float scale = 1f, fadeDistance = 200f, verticalOffset = 0f;
    public int limit = 100;
    public boolean hideVanillaNameTags = false;
    public boolean distance = true, healthNumber = true, totemPops = true;
    public boolean hands = true, armor = true, enchantments = true;
    public boolean showInvisible = true, scaleWithDistance = true, showBedStatus = false, showTeamCount = false;
    @Override public String id() { return "name_tags"; }

    @Override public void frame(VisualContext c, VisualRenderer r) {
        var client = MinecraftClient.getInstance();
        if (c.entities() == null || client.world == null || client.player == null) return;
        var board = client.world.getScoreboard();
        var sidebar = board.getObjectiveForSlot(ScoreboardDisplaySlot.SIDEBAR);
        List<BedwarsTeamHudModule.TeamRow> rows = sidebar != null && BedwarsTeamHudModule.matchesBedwars(sidebar.getDisplayName().getString()) &&
                (showBedStatus || showTeamCount) ? BedwarsTeamHudModule.rows(board, sidebar) : List.of();
        int displayed = 0;
        for (EntityState e : c.entities()) {
            if (e.kind() != Kind.PLAYER || e.position() == null || e.ownedBySelf()) continue;
            var entity = client.world.getEntityById(e.id());
            if (!(entity instanceof PlayerEntity player) || player == client.player || player.isRemoved() ||
                (!showInvisible && player.isInvisible())) continue;
            double meters = e.position().distance(c.camera());
            if (meters > Math.clamp(fadeDistance, 1f, 512f)) continue;
            float size = Math.clamp(scale, .5f, 3f) * (scaleWithDistance ? (float)Math.clamp(meters / 12f, 1f, 4f) : 1f);
            StringBuilder name = new StringBuilder(e.displayName() == null ? player.getName().getString() : e.displayName());
            if (healthNumber) name.append(String.format(java.util.Locale.ROOT, " %.1f HP", Math.max(0, e.health())));
            if (distance) name.append(" [").append(Math.round(meters)).append("m]");
            if (totemPops && e.totemPops() > 0) name.append(" x").append(e.totemPops());
            var team = player.getScoreboardTeam();
            if (team != null) for (var row : rows) {
                String teamName = team.getDisplayName().getString();
                if (!teamName.toLowerCase(java.util.Locale.ROOT).contains(row.name().toLowerCase(java.util.Locale.ROOT))) continue;
                if (showBedStatus && !row.bed().equals("?")) name.append(" Bed:").append(row.bed());
                if (showTeamCount && row.players() >= 0) name.append(" Players:").append(row.players());
                break;
            }
            int color = team != null && team.getColor().getColorValue() != null
                ? 0xFF000000 | team.getColor().getColorValue() : EffectMath.WHITE;
            double y = player.getHeight() + .45 + Math.clamp(verticalOffset, -2, 2);
            r.label(e.position().add(0, y, 0), name.toString(), size, color, true);

            String equipment = "";
            if (hands) {
                var main = player.getMainHandStack();
                var off = player.getOffHandStack();
                if (!main.isEmpty()) equipment = "Hand: " + itemLabel(main);
                if (!off.isEmpty()) equipment += (equipment.isEmpty() ? "" : "  ") + "Off: " + itemLabel(off);
            }
            if (!equipment.isEmpty()) r.label(e.position().add(0, y + .23 * Math.min(size, 5f), 0), equipment, size * .75f, EffectMath.WHITE, true);

            if (armor) {
                StringBuilder gear = new StringBuilder();
                for (var piece : java.util.List.of(net.minecraft.entity.EquipmentSlot.HEAD, net.minecraft.entity.EquipmentSlot.CHEST, net.minecraft.entity.EquipmentSlot.LEGS, net.minecraft.entity.EquipmentSlot.FEET).stream().map(player::getEquippedStack).toList()) if (!piece.isEmpty()) {
                    if (!gear.isEmpty()) gear.append(" | ");
                    gear.append(itemLabel(piece));
                    if (piece.isDamageable()) gear.append(' ').append(ArmorStatusModule.percent(piece.getMaxDamage(), piece.getDamage())).append('%');
                }
                if (!gear.isEmpty()) r.label(e.position().add(0, y + (equipment.isEmpty() ? .23 : .43) * Math.min(size, 5f), 0), gear.toString(), size * .7f, EffectMath.WHITE, true);
            }
            if (++displayed >= Math.clamp(limit, 1, 200)) break;
        }
    }
    private String itemLabel(ItemStack stack) {
        String name = stack.getName().getString();
        if (name.length() > 18) name = name.substring(0, 18);
        return name + (enchantments && stack.hasEnchantments() ? "*" : "");
    }
}
