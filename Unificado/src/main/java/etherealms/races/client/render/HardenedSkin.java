package etherealms.races.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import etherealms.races.EtherealmsRaces;
import etherealms.races.race.CrystalState;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.zip.GZIPInputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.opengl.GL11;

/** Composição no getSkin existente. Nunca escreve na textura do SkinManager. */
public final class HardenedSkin {
    private static final int SIZE = 512, AREA = SIZE * SIZE, STEPS = 24;
    private static final Map<UUID, Entry> CACHE = new HashMap<>();
    private static final Map<UUID, Long> RETRY = new HashMap<>();
    private static byte[] field, owners;
    private static int[] pattern;
    private static long tick;

    private static ResourceLocation asset(String path) {
        return ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "textures/entity/draconian/" + path);
    }

    // Gerado por tools/draconian_reveal.cjs. Por texel: índice UV, cobertura, início, retorno.
    private static void load() throws IOException {
        if (field != null) return;
        var rm = Minecraft.getInstance().getResourceManager();
        try (var in = rm.open(asset("escamas.png")); var img = NativeImage.read(in);
             var mask = rm.open(asset("scale_ids.png")); var ids = NativeImage.read(mask);
             var raw = rm.open(asset("reveal.bin.gz")); var stream = new GZIPInputStream(raw)) {
            if (img.getWidth() != 128 || img.getHeight() != 80) throw new IOException("Escamas: esperado 128x80");
            pattern = new int[128 * 80];
            for (int i = 0; i < pattern.length; i++) pattern[i] = img.getPixelRGBA(i % 128, i / 128);
            if (ids.getWidth() != 128 || ids.getHeight() != 80) throw new IOException("Atlas de escamas inválido");
            owners = new byte[pattern.length];
            for (int i = 0; i < owners.length; i++) {
                owners[i] = (byte)ids.getPixelRGBA(i % 128, i / 128);
                if (owners[i] == 0 && pattern[i] >>> 24 != 0) throw new IOException("Escama sem máscara");
            }
            byte[] data = stream.readNBytes(10 * AREA);
            if (data.length != 10 * AREA) throw new IOException("Máscara incompleta");
            field = data;
        }
    }

    private static NativeImage readSkin(int texture) throws IOException {
        int old = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        try {
            RenderSystem.bindTexture(texture);
            int w = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
            int h = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
            if (w != h || w < 64 || w > SIZE || SIZE % w != 0) throw new IOException("Skin " + w + "x" + h);
            NativeImage img = new NativeImage(w, h, false);
            try { img.downloadTexture(0, false); return img; }
            catch (RuntimeException ex) { img.close(); throw ex; }
        } finally { RenderSystem.bindTexture(old); }
    }

    // Máscara opcional por textura original. Branco libera, preto ou transparente protege.
    private static NativeImage explicitMask(ResourceLocation source) throws IOException {
        var resource = Minecraft.getInstance().getResourceManager().getResource(
            asset("exposed/" + source.getNamespace() + "/" + source.getPath() + ".png"));
        if (resource.isEmpty()) return null;
        try (var in = resource.get().open()) { return NativeImage.read(in); }
    }

    private static int distance(int a, int b) {
        int d = 0;
        for (int shift = 0; shift <= 16; shift += 8)
            d = Math.max(d, Math.abs((a >> shift & 255) - (b >> shift & 255)));
        return d;
    }

    // Consenso das bochechas e ponte nasal. Não deduz pele a partir da cor da roupa.
    private static int complexion(NativeImage img) {
        int k = img.getWidth() / 64;
        int[] samples = {9,13, 10,13, 11,13, 12,13, 13,13, 14,13, 11,12, 12,12};
        int best = 0, votes = 0;
        for (int i = 0; i < samples.length; i += 2) {
            int c = img.getPixelRGBA(samples[i]*k+k/2, samples[i+1]*k+k/2);
            int count = 0;
            for (int j = 0; j < samples.length; j += 2)
                if (distance(c, img.getPixelRGBA(samples[j]*k+k/2, samples[j+1]*k+k/2)) <= 24) count++;
            if (count > votes) { votes = count; best = c; }
        }
        return votes >= 5 ? best : 0;
    }

    // UV da face inferior e das três últimas linhas do braço. A segunda camada fica intacta.
    private static boolean hand(int u, int v, int width) {
        int x = u - (v >= 48 ? 32 : 40), y = v - (v >= 48 ? 48 : 16);
        if (y >= 0 && y < 4) return x >= 4 + width && x < 4 + 2 * width;
        return y >= 13 && y < 16 && x >= 0 && x < 8 + 2 * width;
    }

    private static int light(int c) {
        return (3 * (c & 255) + 6 * (c >> 8 & 255) + (c >> 16 & 255)) / 10;
    }

    // Compara a cromaticidade após compensar a luz, sem alargar o limite RGB da roupa.
    private static boolean shade(int c, int tone) {
        int ref = light(tone), value = light(c);
        if (ref < 12 || value * 100 < ref * 42 || value * 10 > ref * 15) return false;
        for (int shift = 0; shift <= 16; shift += 8) {
            int expected = Math.min(255, (tone >> shift & 255) * value / ref);
            if (Math.abs((c >> shift & 255) - expected) > 19) return false;
        }
        return true;
    }

    // Exige pele reconhecida na palma ou na ponta dos dedos antes de aceitar sombras.
    private static boolean bareHand(NativeImage img, int tone, int width, int u, int v) {
        int k = img.getWidth() / 64, matches = 0;
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < 4; y++) {
                int c = img.getPixelRGBA((u+4+width+x)*k+k/2, (v+y)*k+k/2);
                if (distance(c, tone) <= 24) matches++;
            }
            int tip = img.getPixelRGBA((u+4+x)*k+k/2, (v+15)*k+k/2);
            if (distance(tip, tone) <= 24) matches++;
        }
        return tone != 0 && matches >= width;
    }

    // Uma faixa contínua ao redor do punho pode ser couro no mesmo matiz da pele.
    private static int wristBands(NativeImage img, int tone, int width, int u, int v) {
        int k = img.getWidth()/64, span = 8 + 2*width, bands = 0;
        for (int row = 13; row <= 14; row++) {
            int different = 0;
            for (int x = 0; x < span; x++) {
                int c = img.getPixelRGBA((u+x)*k+k/2, (v+row)*k+k/2);
                if (distance(c, tone) > 24) different++;
            }
            if (different*4 >= span*3) bands |= 1 << row;
        }
        return bands;
    }

    // Fecha lacunas pontuais entre texels de pele, sem atravessar faixas de roupa.
    private static boolean surrounded(NativeImage img, int x, int y, int tone) {
        if (x <= 0 || y <= 0 || x+1 >= img.getWidth() || y+1 >= img.getHeight()) return false;
        int hits = 0;
        if (distance(img.getPixelRGBA(x-1,y), tone) <= 24) hits++;
        if (distance(img.getPixelRGBA(x+1,y), tone) <= 24) hits++;
        if (distance(img.getPixelRGBA(x,y-1), tone) <= 24) hits++;
        if (distance(img.getPixelRGBA(x,y+1), tone) <= 24) hits++;
        return hits >= 3;
    }

    // O canal vermelho identifica a escama visível no atlas. Distingue as
    // repetições da mesma peça pela ilha UV e pela volta do padrão no braço.
    private static int scaleOrder(int index, int offset, int seed) {
        int f = (offset + index) * 5;
        int uv = (field[f] & 255) * 256 + (field[f+1] & 255);
        int x = index % SIZE, y = index / SIZE;
        int region;
        if (y < 128) region = 1; // rosto
        else if (y < 256 && x < 128) region = 2;
        else if (y < 256 && x < 320) region = 3;
        else if (y >= 384 && x < 256) region = 4;
        else {
            int h = y - (y >= 384 ? 416 : 160);
            region = (y >= 384 ? 10 : 5) + (h < 0 ? 0 : 1 + (h - uv/128)/28);
        }
        int hash = seed ^ (region * 0x45d9f3b) ^ (owners[uv] * 0x119de1f3);
        hash = (hash ^ (hash >>> 16)) * 0x45d9f3b;
        return 1 + ((hash ^ (hash >>> 16)) & 0x7fffffff) % CrystalState.WEAR_STEPS;
    }

    private static void fragments(AbstractClientPlayer p, int color) {
        var mc = Minecraft.getInstance();
        if (p.level() != mc.level || mc.player == null || p.distanceToSqr(mc.player) > 1024 || p.isInvisibleTo(mc.player)) return;
        double yaw = Math.toRadians(p.yBodyRot);
        for (int i = 0; i < 3; i++) {
            double side = (i == 1 ? -1 : 1) * (i == 2 ? .15 : .34);
            double dx = Math.cos(yaw)*side, dz = Math.sin(yaw)*side;
            var bit = mc.particleEngine.createParticle(net.minecraft.core.particles.ParticleTypes.ITEM_SNOWBALL,
                    p.getX()+dx, p.getY()+p.getBbHeight()*(.68-.19*i), p.getZ()+dz, 0, 0, 0);
            if (bit == null) continue;
            bit.setColor((color >> 16 & 255)/255f, (color >> 8 & 255)/255f, (color & 255)/255f);
            bit.scale(.42f);
            bit.setParticleSpeed(dx*.08, .015, dz*.08);
            bit.setLifetime(6+i);
        }
    }

    private static final class Entry {
        final PlayerSkin original, result;
        final DynamicTexture texture;
        final int sourceId, offset;
        final int[] pixels, base;
        final float[] relief;
        final byte[] chips;
        int lastFrame = -1, lastColor, lastWear;
        long used;

        Entry(UUID uuid, PlayerSkin skin, int source) throws IOException {
            load();
            original = skin;
            sourceId = source;
            offset = skin.model() == PlayerSkin.Model.SLIM ? AREA : 0;
            var id = ResourceLocation.fromNamespaceAndPath(EtherealmsRaces.ID, "hardened/" + uuid);
            result = new PlayerSkin(id, skin.textureUrl(), skin.capeTexture(), skin.elytraTexture(), skin.model(), skin.secure());
            try (var img = readSkin(source); var mask = explicitMask(skin.texture())) {
                int tone = complexion(img), k = SIZE / img.getWidth();
                int width = offset == 0 ? 4 : 3;
                boolean right = bareHand(img, tone, width, 40, 16);
                boolean left = bareHand(img, tone, width, 32, 48);
                int rightBands = wristBands(img, tone, width, 40, 16);
                int leftBands = wristBands(img, tone, width, 32, 48);
                int[] indices = new int[AREA];
                int count = 0;
                var out = new NativeImage(SIZE, SIZE, false);
                for (int i = 0; i < AREA; i++) {
                    int x = i % SIZE, y = i / SIZE, u = x / 8, v = y / 8;
                    int c = img.getPixelRGBA(x/k, y/k);
                    out.setPixelRGBA(x, y, c);
                    if (field[(offset+i)*5+2] == 0 || (c >>> 24) != 255) continue;
                    if (v == 12 && u >= 9 && u <= 14 || v >= 14 && v < 16 && u >= 11 && u <= 12) continue;
                    if (mask != null) {
                        int m = mask.getPixelRGBA(x*mask.getWidth()/SIZE, y*mask.getHeight()/SIZE);
                        if ((m >>> 24) < 128 || (m & 255) < 128) continue;
                    } else if (tone == 0) continue;
                    else if (distance(c, tone) > 24) {
                        if (!shade(c, tone)) continue;
                        boolean fingers = hand(u, v, width) && (v >= 48 ? left : right);
                        if (fingers && ((v >= 48 ? leftBands : rightBands) & (1 << (v % 16))) != 0) continue;
                        if (!fingers && (v < 16 || !surrounded(img, x/k, y/k, tone))) continue;
                    }
                    indices[count++] = i;
                }
                pixels = java.util.Arrays.copyOf(indices, count);
                base = new int[count];
                relief = new float[count];
                chips = new byte[count];
                for (int i = 0; i < count; i++) {
                    int x = pixels[i]%SIZE, y = pixels[i]/SIZE;
                    base[i] = out.getPixelRGBA(x, y);
                    chips[i] = (byte)scaleOrder(pixels[i], offset, uuid.hashCode());
                    // Mantém o contraste dos dedos sem misturar marrom ao HEX da cauda.
                    relief[i] = hand(x/8, y/8, width) && light(tone) > 0
                            ? Math.clamp(light(base[i]) / (float)light(tone), .5f, 1.18f) : 1f;
                }
                texture = new DynamicTexture(out);
                Minecraft.getInstance().getTextureManager().register(id, texture);
            }
        }

        void render(int frame, int color, int peak, int wear) {
            used = tick;
            if (lastFrame == frame && lastColor == color && lastWear == wear) return;
            var out = texture.getPixels();
            if (out == null) return;
            boolean reverse = frame > STEPS;
            float progress = (reverse ? 2*STEPS-frame : frame) / (float) STEPS;
            for (int i = 0; i < pixels.length; i++) {
                int index = pixels[i], f = (offset+index)*5;
                if (wear >= chips[i]) {
                    out.setPixelRGBA(index%SIZE, index/SIZE, base[i]);
                    continue;
                }
                int scale = pattern[(field[f]&255)*256+(field[f+1]&255)];
                float start = (field[f+3]&255)/255f;
                float coverage = smooth((progress-(reverse ? (field[f+4]&255)/255f : start))/.34f);
                if (reverse && peak < STEPS) coverage *= smooth((peak/(float)STEPS-start)/.34f);
                float alpha = (scale>>>24)*(field[f+2]&255)/65025f * coverage;
                float gray = scale & 255;
                gray += (202-gray)*(1-smooth(alpha))*.45f;
                gray = Math.min(255f, gray * relief[i]);
                // HEX ARGB da cauda, NativeImage em ABGR.
                int pixel = 0xff000000;
                for (int shift = 0; shift <= 16; shift += 8) {
                    int channel = color >> (16-shift) & 255;
                    pixel |= Math.round((base[i] >> shift & 255)*(1-alpha)+gray*channel/255f*alpha) << shift;
                }
                out.setPixelRGBA(index%SIZE, index/SIZE, pixel);
            }
            texture.upload();
            lastFrame = frame;
            lastColor = color;
            lastWear = wear;
        }
        void release() { Minecraft.getInstance().getTextureManager().release(result.texture()); }
    }

    private static float smooth(float x) {
        x = Math.max(0, Math.min(1, x));
        return x*x*(3-2*x);
    }

    static PlayerSkin apply(AbstractClientPlayer player, PlayerSkin skin, int color) {
        if (!RenderSystem.isOnRenderThread()) return null;
        var view = CrystalState.get(player.getId());
        if (view == null) return null;
        UUID uuid = player.getUUID();
        if (RETRY.containsKey(uuid)) return null;
        long now = System.currentTimeMillis();
        int peak = (int)Math.clamp(((view.endAt == 0 ? now : view.endAt)-view.begin)/50L, 0, STEPS);
        int frame = view.endAt == 0 ? peak : STEPS + (int)Math.clamp((now-view.endAt)/50L, 0, STEPS);
        if (peak == 0 || frame == 2*STEPS) return null;
        try {
            int source = Minecraft.getInstance().getTextureManager().getTexture(skin.texture()).getId();
            Entry entry = CACHE.get(uuid);
            if (entry == null || entry.sourceId != source || !skin.equals(entry.original)) {
                if (entry != null) { CACHE.remove(uuid); entry.release(); }
                entry = new Entry(uuid, skin, source);
                CACHE.put(uuid, entry);
            }
            entry.render(frame, color, peak, view.wear(now));
            if (!RaceLayer.SCREEN_PASS && view.takeFragments(now)) fragments(player, color);
            return entry.result;
        } catch (IOException | RuntimeException ex) {
            RETRY.put(uuid, tick+100);
            com.mojang.logging.LogUtils.getLogger().warn("Pele Endurecida indisponível para {}", uuid, ex);
            return null;
        }
    }

    public static void tick() {
        if (++tick % 20 != 0) return;
        RETRY.values().removeIf(expiry -> expiry <= tick);
        CACHE.values().removeIf(entry -> {
            if (tick-entry.used < 60) return false;
            entry.release();
            return true;
        });
    }

    public static void clear() {
        CACHE.values().forEach(Entry::release);
        CACHE.clear();
        RETRY.clear();
        field = owners = null;
        pattern = null;
    }

    private HardenedSkin() {}
}