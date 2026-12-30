package dev.cinder.fabric;

import dev.cinder.visuals.ModuleDescriptions;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Documentation coverage report for registered modules and their exposed settings.
 * Reports totals, meaningful-description coverage and placeholder suspects. Run via
 * the docsCheck Gradle task; exit code stays zero while coverage is growing so the
 * report itself drives the remaining work.
 */
public final class DocumentationCheck {
    private static final String[] PLACEHOLDERS = {"todo", "fixme", "placeholder", "tbd", "...", "description"};

    public static void main(String[] arguments) throws Exception {
        var core = new CinderCore();
        int modules = 0;
        int modulesDocumented = 0;
        int settings = 0;
        int settingsDocumented = 0;
        List<String> missingModules = new ArrayList<>();
        List<String> missingSettings = new ArrayList<>();
        List<String> placeholders = new ArrayList<>();

        for (var entry : core.getModules().entrySet().stream().sorted(java.util.Map.Entry.comparingByKey()).toList()) {
            String id = entry.getKey();
            ModuleSettings moduleSettings = entry.getValue();
            modules++;
            String moduleDescription = ModuleDescriptions.module(id);
            if (isMeaningful(moduleDescription)) modulesDocumented++;
            else missingModules.add(id);
            if (isPlaceholder(moduleDescription)) placeholders.add(id + " (module)");

            for (String key : moduleSettings.getKeys().stream().sorted().toList()) {
                settings++;
                String text = ModuleDescriptions.setting(id, key);
                if (isMeaningful(text)) settingsDocumented++;
                else missingSettings.add(id + "." + key);
                if (isPlaceholder(text)) placeholders.add(id + "." + key);
            }
        }

        double modulePercent = modules == 0 ? 100.0 : 100.0 * modulesDocumented / modules;
        double settingPercent = settings == 0 ? 100.0 : 100.0 * settingsDocumented / settings;
        List<String> report = new ArrayList<>();
        report.add("Cinder documentation coverage");
        report.add("modules: " + modules + " total, " + modulesDocumented
            + " documented (" + String.format(java.util.Locale.ROOT, "%.1f", modulePercent) + "%)");
        report.add("settings: " + settings + " total, " + settingsDocumented
            + " documented (" + String.format(java.util.Locale.ROOT, "%.1f", settingPercent) + "%)");
        report.add("placeholder suspects: " + placeholders.size() + (placeholders.isEmpty() ? "" : " -> " + placeholders));
        report.add("modules missing descriptions (" + missingModules.size() + "): " + missingModules);
        report.add("settings missing descriptions (" + missingSettings.size() + "): " + missingSettings);

        String text = String.join(System.lineSeparator(), report) + System.lineSeparator();
        System.out.println(text);
        if (arguments.length > 0) {
            Path output = Path.of(arguments[0]);
            if (output.getParent() != null) Files.createDirectories(output.getParent());
            Files.writeString(output, text);
        }
        System.out.println("Coverage target is 100% meaningful descriptions; missing entries are listed above.");
    }

    private static boolean isMeaningful(String text) {
        return text != null && !text.isBlank() && text.strip().length() >= 8 && !isPlaceholder(text);
    }

    private static boolean isPlaceholder(String text) {
        if (text == null) return false;
        String lower = text.strip().toLowerCase(java.util.Locale.ROOT);
        if (lower.equals(text.strip().toLowerCase(java.util.Locale.ROOT)) && lower.length() < 8 && !lower.isEmpty())
            return false;
        for (String marker : PLACEHOLDERS) if (lower.equals(marker)) return true;
        return false;
    }
}
