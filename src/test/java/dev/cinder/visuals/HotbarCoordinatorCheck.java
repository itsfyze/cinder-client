package dev.cinder.visuals;

public final class HotbarCoordinatorCheck {
    public static void run() {
        Object tool = new Object();
        Object weapon = new Object();
        int[] slot = {0};
        int[] original = {0};
        boolean[] changed = {false};
        Runnable toolRelease = () -> {
            HotbarCoordinator.release(tool);
            if (!changed[0] && slot[0] == 2) slot[0] = original[0];
        };
        Runnable weaponRelease = () -> {
            HotbarCoordinator.release(weapon);
            if (!changed[0] && slot[0] == 5) slot[0] = original[0];
        };
        if (!HotbarCoordinator.acquire(tool, toolRelease, () -> changed[0])) throw new AssertionError();
        slot[0] = 2;
        if (!HotbarCoordinator.acquire(weapon, weaponRelease, () -> changed[0]) || slot[0] != 0)
            throw new AssertionError("handoff must restore the original slot");
        slot[0] = 5;
        changed[0] = true;
        slot[0] = 8;
        if (HotbarCoordinator.acquire(tool, toolRelease, () -> changed[0]) || slot[0] != 8)
            throw new AssertionError("manual selection must suppress handoff");
        if (HotbarCoordinator.acquire(tool, toolRelease, () -> changed[0])) throw new AssertionError();
        HotbarCoordinator.release(tool);
        changed[0] = false;
        if (!HotbarCoordinator.acquire(tool, toolRelease, () -> changed[0])) throw new AssertionError();
        HotbarCoordinator.release(tool);
        for (int start = 0; start < 9; start++) {
            final int expected = start;
            slot[0] = start;
            if (!HotbarCoordinator.acquire(tool, () -> {
                HotbarCoordinator.release(tool);
                slot[0] = expected;
            }, () -> false)) throw new AssertionError();
            slot[0] = (start + 1) % 9;
            if (!HotbarCoordinator.acquire(weapon, () -> HotbarCoordinator.release(weapon), () -> false)
                    || slot[0] != start) throw new AssertionError("slot " + start);
            HotbarCoordinator.release(weapon);
        }
        System.out.println("Hotbar ownership handoff and manual selection passed");
    }
}
