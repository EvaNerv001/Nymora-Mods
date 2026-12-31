import java.nio.file.Path;
import java.util.jar.JarFile;

public final class FindString {
    public static void main(String[] args) throws Exception {
        byte[] needle = "No payload found".getBytes();
        for (String jarPath : args) {
            try (JarFile jar = new JarFile(Path.of(jarPath).toFile())) {
                var entries = jar.entries();
                while (entries.hasMoreElements()) {
                    var entry = entries.nextElement();
                    if (!entry.getName().endsWith(".class")) continue;
                    byte[] data = jar.getInputStream(entry).readAllBytes();
                    if (contains(data, needle)) System.out.println(jarPath + " :: " + entry.getName());
                }
            }
        }
    }

    private static boolean contains(byte[] data, byte[] needle) {
        outer:
        for (int i = 0; i <= data.length - needle.length; i++) {
            for (int j = 0; j < needle.length; j++) if (data[i + j] != needle[j]) continue outer;
            return true;
        }
        return false;
    }
}
