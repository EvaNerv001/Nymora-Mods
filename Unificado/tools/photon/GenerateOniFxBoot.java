/** Shared headless Photon bootstrap used by the dump tool. */
public final class GenerateOniFxBoot {
    static void boot() throws Exception {
        var method = GenerateOniFx.class.getDeclaredMethod("boot");
        method.setAccessible(true);
        method.invoke(null);
    }
}
