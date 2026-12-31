package etherealms.races.client.render;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Uma configuração por cliente, lida apenas na recarga de recursos ou por comando. */
public record NagaTuning(double gravity, double rise, double sway, int delay, double idle) {
    private static final String TEMPLATE = """
        # Naga - salve e use /racas_recarregar ou F3+T. Use ponto decimal.
        # Aceleracao da cauda ao descer (0.01 a 0.09)
        gravidade=0.045
        # Quanto a barriga cede entre quinas (0.76 a 0.98)
        apoio=0.94
        # Reducao da onda lateral em escadas (0 a 1)
        estabilidade=0.83
        # Espera em ticks antes da animacao extra (1 a 200, 20 por segundo)
        espera=40
        # Intensidade da animacao extra em repouso (0 a 2)
        repouso=1.0
        """;
    private static volatile NagaTuning current = new NagaTuning(.045,.94,.83,40,1);
    static NagaTuning current() { return current; }

    public static void reload(Path file) throws IOException {
        if (Files.notExists(file)) {
            Files.createDirectories(file.getParent());
            Files.writeString(file, TEMPLATE, java.nio.file.StandardOpenOption.CREATE_NEW);
        }
        Properties p = new Properties();
        try (var reader = Files.newBufferedReader(file)) { p.load(reader); }
        if (p.size()!=5) throw new IllegalArgumentException("Use somente as cinco opções da Naga");
        double ticks = value(p,"espera",1,200);
        if (ticks!=Math.rint(ticks)) throw new IllegalArgumentException("espera deve ser inteira");
        current = new NagaTuning(value(p,"gravidade",.01,.09), value(p,"apoio",.76,.98),
            value(p,"estabilidade",0,1), (int)ticks, value(p,"repouso",0,2));
    }

    private static double value(Properties p, String key, double min, double max) {
        try {
            double v=Double.parseDouble(p.getProperty(key,""));
            if (v>=min && v<=max) return v;
        } catch (NumberFormatException ignored) {}
        throw new IllegalArgumentException(key+" deve ficar entre "+min+" e "+max);
    }
}
