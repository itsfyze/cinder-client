package dev.cinder.visuals;

import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardObjective;
import java.util.*;
import java.util.regex.*;

/** BedWars sidebar parser. A missing bed status is unknown, never guessed. */
public final class BedwarsTeamHudModule extends VisualModule {
    public int x = 8, y = 95;
    public float scale = .8f;
    public boolean onlyBedwars = true, showTeamCount = true, showBedStatus = true, background = true;
    private static final Pattern ROW = Pattern.compile("^([RBGYAWPS])\\s+(Red|Blue|Green|Yellow|Aqua|White|Pink|Gray):\\s*(✓|✗|\\d+)\\s*$", Pattern.CASE_INSENSITIVE);
    public record TeamRow(String color, String name, String bed, int players) {}
    @Override public String id() { return "bedwars_team_hud"; }

    public static boolean matchesBedwars(String title) {
        return title != null && title.replaceAll("§.", "").replace(" ", "").toUpperCase(Locale.ROOT).contains("BEDWARS");
    }
    public static String bedFromLine(String line) {
        if (line == null) return "?";
        var match = ROW.matcher(line.replaceAll("§.", "").trim());
        if (!match.matches()) return "?";
        return match.group(3).equals("✓") ? "✓" : "✗";
    }
    public static List<TeamRow> rows(Scoreboard board, ScoreboardObjective sidebar) {
        var result = new LinkedHashMap<String, TeamRow>();
        for (var entry : board.getScoreboardEntries(sidebar)) {
            if (entry.hidden()) continue;
            String raw = entry.name().getString().replaceAll("§.", "").trim();
            Matcher m = ROW.matcher(raw);
            if (!m.matches()) {
                var team = board.getScoreHolderTeam(entry.owner());
                if (team == null) continue;
                raw = team.decorateName(net.minecraft.text.Text.literal(entry.owner())).getString().replaceAll("§.", "").trim();
                m = ROW.matcher(raw);
                if (!m.matches()) continue;
            }
            String status = m.group(3);
            int count = status.equals("✓") || status.equals("✗") ? -1 : Math.max(0, Integer.parseInt(status) - 1);
            result.put(m.group(1).toUpperCase(Locale.ROOT),
                new TeamRow(m.group(1).toUpperCase(Locale.ROOT), m.group(2), status.equals("✓") ? "✓" : "✗", count));
        }
        if (!result.isEmpty()) return new ArrayList<>(result.values());
        // No explicit bed rows: show real team population without inventing bed states.
        for (var team : board.getTeams()) {
            if (team.getPlayerList().isEmpty()) continue;
            var name = team.getDisplayName().getString();
            if (name.isBlank()) name = team.getName();
            result.put(team.getName(), new TeamRow("•", name, "?", team.getPlayerList().size()));
            if (result.size() >= 10) break;
        }
        return new ArrayList<>(result.values());
    }
}
