package dev.cinder.fabric;

import dev.cinder.fabric.update.CinderUpdates;
import java.util.ArrayList;
import java.util.List;

/**
 * Self-check for the update checker's semantic version comparison. Exits non-zero
 * on any failed expectation so the check task fails loudly on regressions.
 */
public final class UpdateVersionCheck {
    private UpdateVersionCheck() {}

    public static void main(String[] arguments) {
        record Case(String candidate, String installed, boolean expected) {}
        List<Case> cases = new ArrayList<>(List.of(
            new Case("1.5.4", "1.5.3", true),
            new Case("1.5.3", "1.5.3", false),
            new Case("1.5.2", "1.5.3", false),
            new Case("1.6", "1.5.9", true),
            new Case("2.0", "1.9.9", true),
            new Case("1.5.3-patch-1", "1.5.3", true),
            new Case("1.5.3", "1.5.3-patch-1", false),
            new Case("1.5.4-patch-1", "1.5.3-patch-1", true),
            new Case("v1.6.0", "1.5.3", true),
            new Case("1.10.0", "1.9.0", true),
            new Case("1.5.10", "1.5.9", true),
            new Case("", "1.5.3", false),
            new Case("1.5.3", "", true),
            new Case("1.5.3-patch-10", "1.5.3-patch-2", true),
            new Case("1.5.3-patch-2", "1.5.3-patch-10", false),
            new Case("1.5.3-patch-10", "1.5.3-patch-9", true),
            new Case("1.5.3-patch-10", "1.5.3-patch-10", false),
            new Case("1.5.2-patch-10", "1.5.3-patch-1", false),
            new Case("1.5.3-patch-02", "1.5.3-patch-2", false)
        ));
        List<String> failures = new ArrayList<>();
        for (Case test : cases) {
            boolean actual = CinderUpdates.isNewer(test.candidate(), test.installed());
            if (actual != test.expected())
                failures.add("isNewer(" + test.candidate() + ", " + test.installed()
                    + ") expected " + test.expected() + " got " + actual);
        }
        System.out.println("Update version check: " + (cases.size() - failures.size())
            + "/" + cases.size() + " passed");
        if (!failures.isEmpty()) {
            failures.forEach(System.out::println);
            System.exit(1);
        }
    }
}
