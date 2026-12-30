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
 * Sem o arquivo .fx, getFX devolve null e o MaskFxRenderer segue no fallback.
 */
final class MaskPhotonFx {
    private static final boolean READY;
    private static final Method GET_FX, SET_OFFSET, SET_ALLOW, SET_DEATH, START;
    private static final Object ROT_NONE, ROT_LOOK;
    private static final java.lang.reflect.Constructor<?> EXEC;

    static {
        boolean ok = false;
        Method getFx = null, setOffset = null, setAllow = null, setDeath = null, start = null;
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
            start = executor.getMethod("start");
            none = Enum.valueOf(rot.asSubclass(Enum.class), "NONE");
            look = Enum.valueOf(rot.asSubclass(Enum.class), "LOOK");
            ok = true;
        } catch (Throwable ignored) { ok = false; }
        READY = ok; GET_FX = getFx; EXEC = exec; SET_OFFSET = setOffset; SET_ALLOW = setAllow; SET_DEATH = setDeath; START = start; ROT_NONE = none; ROT_LOOK = look;
    }

    static boolean play(AbstractClientPlayer p, String path, Vec3 offset, boolean look) {
        if (!READY || p == null || p.level() == null) return false;
        try {
            Object fx = GET_FX.invoke(null, ResourceLocation.fromNamespaceAndPath("etherealms_races", path));
            if (fx == null) return false;
            Object ex = EXEC.newInstance(fx, p.level(), p, look ? ROT_LOOK : ROT_NONE);
            SET_OFFSET.invoke(ex, new Vector3f((float) offset.x, (float) offset.y, (float) offset.z));
            SET_ALLOW.invoke(ex, false);
            SET_DEATH.invoke(ex, true);
            START.invoke(ex);
            return true;
        } catch (Throwable ignored) { return false; }
    }

    private MaskPhotonFx() {}
}
