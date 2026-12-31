package etherealms.races.client.render;

import java.lang.reflect.Method;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Ponte opcional com o Photon 2.2.14 já instalado em run/mods.
 * API real usada: FXHelper.getFX(ResourceLocation), EntityEffectExecutor(FX, Level, Entity, AutoRotate),
 * FXEffectExecutor.setOffset(Vector3f), setAllowMulti(boolean), setForcedDeath(boolean), start().
 * O id etherealms_races:oni/kar resolve assets/etherealms_races/fx/oni/kar.fx.
 * Usado pela máscara Oni (MaskFxRenderer) e pela Sobrecarga do Celestial. Sem o arquivo .fx, getFX devolve null e quem chamou decide o que fazer.
 */
final class PhotonFx {
    private static final boolean READY;
    private static final Method GET_FX, SET_OFFSET, SET_ALLOW, SET_DEATH, SET_SCALE, START;
    private static final Object ROT_NONE, ROT_LOOK;
    private static final java.lang.reflect.Constructor<?> EXEC;

    private static final org.slf4j.Logger LOG = com.mojang.logging.LogUtils.getLogger();
    static {
        boolean ok = false;
        Method getFx = null, setOffset = null, setAllow = null, setDeath = null, setScale = null, start = null;
        Object none = null, look = null;
        java.lang.reflect.Constructor<?> exec = null;
        try {
            Class<?> helper = Class.forName("com.lowdragmc.photon.client.fx.FXHelper");
            Class<?> fx = Class.forName("com.lowdragmc.photon.client.fx.FX");
            Class<?> executor = Class.forName("com.lowdragmc.photon.client.fx.EntityEffectExecutor");
            Class<?> base = Class.forName("com.lowdragmc.photon.client.fx.FXEffectExecutor");
            Class<?> rot = Class.forName("com.lowdragmc.photon.client.fx.EntityEffectExecutor$AutoRotate");
            getFx = helper.getMethod("getFX", ResourceLocation.class);
            exec = executor.getConstructor(fx, Level.class, net.minecraft.world.entity.Entity.class, rot);
            setOffset = base.getMethod("setOffset", Vector3f.class);
            setAllow = base.getMethod("setAllowMulti", boolean.class);
            setDeath = base.getMethod("setForcedDeath", boolean.class);
            setScale = base.getMethod("setScale", Vector3f.class);
            start = executor.getMethod("start");
            none = Enum.valueOf(rot.asSubclass(Enum.class), "NONE");
            look = Enum.valueOf(rot.asSubclass(Enum.class), "LOOK");
            ok = true;
        } catch (Throwable t) { ok = false; LOG.warn("[Photon] ponte desligada: {}", t.toString()); }
        READY = ok; GET_FX = getFx; EXEC = exec; SET_OFFSET = setOffset; SET_ALLOW = setAllow; SET_DEATH = setDeath; SET_SCALE = setScale; START = start; ROT_NONE = none; ROT_LOOK = look;
    }

    private static final java.util.Set<String> WARNED = new java.util.HashSet<>();
    /** Avisa no log UMA vez por efeito quando ele não toca (arquivo não achado ou erro do Photon). */
    private static boolean fail(String path, String why) { if (WARNED.add(path)) LOG.warn("[Photon] efeito {} não tocou: {}", path, why); return false; }
    static boolean play(AbstractClientPlayer p, String path, Vec3 offset, boolean look) { return play(p, path, offset, look, false, 1F); }
    /** multi = deixa o mesmo efeito tocar várias vezes ao mesmo tempo no jogador (pulsos repetidos); scale = tamanho do efeito inteiro. */
    static boolean play(AbstractClientPlayer p, String path, Vec3 offset, boolean look, boolean multi, float scale) {
        if (!READY) return fail(path, "Photon não carregou");
        if (p == null || p.level() == null) return false;
        try {
            Object fx = GET_FX.invoke(null, ResourceLocation.fromNamespaceAndPath("etherealms_races", path));
            if (fx == null) return fail(path, "arquivo .fx não encontrado");
            Object ex = EXEC.newInstance(fx, p.level(), p, look ? ROT_LOOK : ROT_NONE);
            SET_OFFSET.invoke(ex, new Vector3f((float) offset.x, (float) offset.y, (float) offset.z));
            SET_ALLOW.invoke(ex, multi);
            if (scale != 1F) SET_SCALE.invoke(ex, new Vector3f(scale, scale, scale));
            SET_DEATH.invoke(ex, true);
            START.invoke(ex);
            if (WARNED.add("ok:" + path)) LOG.info("[Photon] efeito {} tocou", path);
            return true;
        } catch (Throwable t) { return fail(path, String.valueOf(t.getCause() != null ? t.getCause() : t)); }
    }

    // ---------------- efeito preso num PONTO do mundo (BlockEffectExecutor: centro do bloco + offset) ----------------
    private static final java.lang.reflect.Constructor<?> BLOCK_EXEC;
    private static final Method BLOCK_START, BLOCK_CHECK;
    static {
        java.lang.reflect.Constructor<?> c = null; Method st = null, ck = null;
        try {
            Class<?> be = Class.forName("com.lowdragmc.photon.client.fx.BlockEffectExecutor");
            c = be.getConstructor(Class.forName("com.lowdragmc.photon.client.fx.FX"), Level.class, net.minecraft.core.BlockPos.class);
            st = be.getMethod("start"); ck = be.getMethod("setCheckState", boolean.class);
        } catch (Throwable t) { LOG.warn("[Photon] efeito no mundo desligado: {}", t.toString()); }
        BLOCK_EXEC = c; BLOCK_START = st; BLOCK_CHECK = ck;
    }
    /** Toca o efeito no ponto `at` do mundo (não segue ninguém). false = não tocou (sem Photon ou sem o arquivo). */
    static boolean playAt(Level level, String path, Vec3 at, float scale) {
        if (!READY || BLOCK_EXEC == null) return fail(path, "Photon não carregou");
        if (level == null) return false;
        try {
            Object fx = GET_FX.invoke(null, ResourceLocation.fromNamespaceAndPath("etherealms_races", path));
            if (fx == null) return fail(path, "arquivo .fx não encontrado");
            net.minecraft.core.BlockPos bp = net.minecraft.core.BlockPos.containing(at);
            Object ex = BLOCK_EXEC.newInstance(fx, level, bp);
            BLOCK_CHECK.invoke(ex, false);                                                 // não morre se o bloco do ponto mudar (é ar quase sempre)
            SET_OFFSET.invoke(ex, new Vector3f((float) (at.x - bp.getX() - .5), (float) (at.y - bp.getY() - .5), (float) (at.z - bp.getZ() - .5)));
            SET_ALLOW.invoke(ex, true);
            if (scale != 1F) SET_SCALE.invoke(ex, new Vector3f(scale, scale, scale));
            SET_DEATH.invoke(ex, true);
            BLOCK_START.invoke(ex);
            if (WARNED.add("ok:" + path)) LOG.info("[Photon] efeito {} tocou", path);
            return true;
        } catch (Throwable t) { return fail(path, String.valueOf(t.getCause() != null ? t.getCause() : t)); }
    }

    private PhotonFx() {}
}
