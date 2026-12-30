package etherealms.races.data;

import java.util.Base64;

/** Assinatura desenhada na criação: 256x96 pixels, 1 bit por pixel (3072 bytes), guardada como texto Base64. */
public final class Signature {
    public static final int WIDTH = 256, HEIGHT = 96, BYTES = WIDTH * HEIGHT / 8, MAX_TEXT = 4200;

    public static void pixel(byte[] b, int x, int y, boolean on) {
        int i = y * WIDTH + x;
        if (on) b[i >> 3] |= (byte) (1 << (i & 7)); else b[i >> 3] &= (byte) ~(1 << (i & 7));
    }
    public static boolean get(byte[] b, int x, int y) { int i = y * WIDTH + x; return (b[i >> 3] >> (i & 7) & 1) != 0; }
    public static String encode(byte[] ink) { return Base64.getEncoder().encodeToString(ink); }
    public static byte[] decode(String s) { try { return Base64.getDecoder().decode(s); } catch (IllegalArgumentException e) { return new byte[0]; } }
    /** Validação do servidor: vazio (sem assinatura) ou exatamente 3072 bytes. */
    public static boolean valid(String s) { return s.isEmpty() || (s.length() <= MAX_TEXT && decode(s).length == BYTES); }
    private Signature() {}
}
