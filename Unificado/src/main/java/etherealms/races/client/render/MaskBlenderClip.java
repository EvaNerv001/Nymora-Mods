package etherealms.races.client.render;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import etherealms.races.EtherealmsRaces;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.fml.loading.FMLPaths;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Lê o clipe exportado do Blender. O jogo não abre .blend: este JSON é a animação que substitui a V3.2.
 */
public final class MaskBlenderClip {
    private static final Logger LOG = LoggerFactory.getLogger("etherealms_races");
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "anim/oni_mask_v22.json");
    private static Frame[] FRAMES;
    private static float LENGTH = 4.60F;
    private static boolean TRIED;

    public static final class Frame {
        public final float t, crouch, scale;
        public final float[] body, head, rarm, larm, rleg, lleg, mask;
        /** Ombro, cotovelo, pulso, quadril, joelho e tornozelo do esqueleto Blender, em pixels do Blockbench. Nulo no clipe antigo. */
        public final float[] rua, rub, rfa, rfb, lua, lub, lfa, lfb, rta, rtb, rsa, rsb, lta, ltb, lsa, lsb;
        Frame(float t, float crouch, float scale, float[] body, float[] head, float[] rarm, float[] larm, float[] rleg, float[] lleg, float[] mask,
              float[] rua, float[] rub, float[] rfa, float[] rfb, float[] lua, float[] lub, float[] lfa, float[] lfb,
              float[] rta, float[] rtb, float[] rsa, float[] rsb, float[] lta, float[] ltb, float[] lsa, float[] lsb) {
            this.t = t; this.crouch = crouch; this.scale = scale;
            this.body = body; this.head = head; this.rarm = rarm; this.larm = larm; this.rleg = rleg; this.lleg = lleg; this.mask = mask;
            this.rua = rua; this.rub = rub; this.rfa = rfa; this.rfb = rfb;
            this.lua = lua; this.lub = lub; this.lfa = lfa; this.lfb = lfb;
            this.rta = rta; this.rtb = rtb; this.rsa = rsa; this.rsb = rsb;
            this.lta = lta; this.ltb = ltb; this.lsa = lsa; this.lsb = lsb;
        }
        public boolean articulated() { return rua != null && rfb != null && lsb != null; }
    }

    public static boolean ready() {
        load();
        return FRAMES != null && FRAMES.length > 1;
    }

    public static float length() { load(); return LENGTH; }

    public static Frame at(float time) {
        load();
        if (FRAMES == null || FRAMES.length == 0) return null;
        float t = Mth.clamp(time, 0F, LENGTH);
        if (t <= FRAMES[0].t) return FRAMES[0];
        if (t >= FRAMES[FRAMES.length - 1].t) return FRAMES[FRAMES.length - 1];
        int i = 0;
        while (i < FRAMES.length - 2 && FRAMES[i + 1].t < t) i++;
        Frame a = FRAMES[i], b = FRAMES[i + 1];
        float u = (t - a.t) / Math.max(1e-4F, b.t - a.t);
        return new Frame(t, lerp(a.crouch, b.crouch, u), lerp(a.scale, b.scale, u),
            mix(a.body, b.body, u), mix(a.head, b.head, u), mix(a.rarm, b.rarm, u), mix(a.larm, b.larm, u),
            mix(a.rleg, b.rleg, u), mix(a.lleg, b.lleg, u), mix(a.mask, b.mask, u),
            mix(a.rua, b.rua, u), mix(a.rub, b.rub, u), mix(a.rfa, b.rfa, u), mix(a.rfb, b.rfb, u),
            mix(a.lua, b.lua, u), mix(a.lub, b.lub, u), mix(a.lfa, b.lfa, u), mix(a.lfb, b.lfb, u),
            mix(a.rta, b.rta, u), mix(a.rtb, b.rtb, u), mix(a.rsa, b.rsa, u), mix(a.rsb, b.rsb, u),
            mix(a.lta, b.lta, u), mix(a.ltb, b.ltb, u), mix(a.lsa, b.lsa, u), mix(a.lsb, b.lsb, u));
    }

    private static void load() {
        if (TRIED || FRAMES != null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getResourceManager() == null) return;
        TRIED = true;
        try (InputStream in = open();
             var rd = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            JsonObject root = JsonParser.parseReader(rd).getAsJsonObject();
            LENGTH = root.has("length") ? root.get("length").getAsFloat() : 4.60F;
            JsonArray arr = root.getAsJsonArray("frames");
            Frame[] out = new Frame[arr.size()];
            for (int i = 0; i < arr.size(); i++) {
                JsonObject o = arr.get(i).getAsJsonObject();
                out[i] = new Frame(o.get("t").getAsFloat(), o.get("crouch").getAsFloat(), o.get("scale").getAsFloat(),
                    vec(o, "body", 3), vec(o, "head", 3), vec(o, "rarm", 3), vec(o, "larm", 3),
                    vec(o, "rleg", 2), vec(o, "lleg", 2), vec(o, "mask", 3),
                    opt(o, "rua"), opt(o, "rub"), opt(o, "rfa"), opt(o, "rfb"),
                    opt(o, "lua"), opt(o, "lub"), opt(o, "lfa"), opt(o, "lfb"),
                    opt(o, "rta"), opt(o, "rtb"), opt(o, "rsa"), opt(o, "rsb"),
                    opt(o, "lta"), opt(o, "ltb"), opt(o, "lsa"), opt(o, "lsb"));
            }
            FRAMES = out;
            LOG.info("[etherealms_races] clipe Blender da mascara Oni carregado: {} quadros, {} s", FRAMES.length, LENGTH);
        } catch (Throwable ex) {
            FRAMES = null;
            LOG.error("[etherealms_races] não consegui ler o clipe Blender {}: {}", ID, ex.toString());
        }
    }

    private static InputStream open() throws Exception {
        try { return Minecraft.getInstance().getResourceManager().open(ID); }
        catch (Exception missing) {
            Path game = FMLPaths.GAMEDIR.get().toAbsolutePath().normalize();
            Path proj = game.getParent();
            Path disk = proj == null ? null : proj.resolve("src/main/resources/assets/etherealms_races/anim/oni_mask_v22.json");
            if (disk != null && Files.isRegularFile(disk)) return Files.newInputStream(disk);
            throw missing;
        }
    }

    private static float[] vec(JsonObject o, String key, int n) {
        JsonArray a = o.getAsJsonArray(key);
        float[] v = new float[n];
        for (int i = 0; i < n; i++) v[i] = a.get(i).getAsFloat();
        return v;
    }
    private static float[] opt(JsonObject o, String key) { return o.has(key) ? vec(o, key, 3) : null; }
    private static float lerp(float a, float b, float u) { return a + (b - a) * u; }
    private static float[] mix(float[] a, float[] b, float u) {
        if (a == null || b == null) return a;
        float[] o = new float[a.length];
        for (int i = 0; i < a.length; i++) o[i] = lerp(a[i], b[i], u);
        return o;
    }
    public static boolean articulated() {
        load();
        return FRAMES != null && FRAMES.length > 0 && FRAMES[0].articulated();
    }
    private MaskBlenderClip() {}
}
