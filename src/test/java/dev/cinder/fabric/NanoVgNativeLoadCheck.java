package dev.cinder.fabric;

/** Loads the bundled NanoVG native library without creating a graphics context. */
public final class NanoVgNativeLoadCheck {
    private NanoVgNativeLoadCheck() {}

    public static void main(String[] args) throws ClassNotFoundException {
        // Class.forName with initialize=true loads LibNanoVG without making GL calls.
        Class.forName("org.lwjgl.nanovg.NanoVGGL3", true,
                NanoVgNativeLoadCheck.class.getClassLoader());
        System.out.printf("NanoVG native load passed: os=%s arch=%s java=%s%n",
                System.getProperty("os.name"),
                System.getProperty("os.arch"),
                System.getProperty("java.version"));
    }
}
