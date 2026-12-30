package etherealms.races.client.render;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** Positional cues on the same world clock as the rift, including late tracking. */
final class ShadowSounds {
    private record Cue(int tick, SoundEvent sound, float volume, float pitch) {}
    private static final Cue[] CUES = {
        new Cue(1, SoundEvents.WITHER_AMBIENT, .34f, .57f),
        new Cue(12, SoundEvents.WARDEN_TENDRIL_CLICKS, .42f, .65f),
        new Cue(30, SoundEvents.DEEPSLATE_BREAK, .68f, .58f),
        new Cue(32, SoundEvents.WARDEN_SONIC_CHARGE, .52f, .78f),
        new Cue(60, SoundEvents.WARDEN_HEARTBEAT, .83f, .76f),
        new Cue(76, SoundEvents.WARDEN_HEARTBEAT, .87f, .86f),
        new Cue(90, SoundEvents.WARDEN_HEARTBEAT, .91f, .98f),
        new Cue(94, SoundEvents.WARDEN_TENDRIL_CLICKS, .46f, .81f),
        new Cue(106, SoundEvents.WARDEN_AMBIENT, .49f, 1.35f),
        new Cue(121, SoundEvents.WARDEN_ROAR, .42f, 1.62f),
        new Cue(132, SoundEvents.ENDERMAN_TELEPORT, .38f, .64f),
        new Cue(160, SoundEvents.WARDEN_TENDRIL_CLICKS, .36f, .55f),
        new Cue(180, SoundEvents.PLAYER_BIG_FALL, .72f, .73f),
        new Cue(181, SoundEvents.RAVAGER_STEP, .56f, .77f),
        new Cue(185, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), .69f, 1.18f),
        new Cue(195, SoundEvents.DEEPSLATE_BREAK, .29f, 1.22f)
    };

    private static final Cue[] QUICK = {
        new Cue(2, SoundEvents.DEEPSLATE_BREAK, .49f, .82f),
        new Cue(5, SoundEvents.ENDERMAN_TELEPORT, .42f, .83f),
        new Cue(10, SoundEvents.WARDEN_TENDRIL_CLICKS, .38f, 1.24f),
        new Cue(22, SoundEvents.RAVAGER_STEP, .55f, .92f),
        new Cue(23, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), .42f, 1.48f)
    };
    private final Cue[] cues;
    private final Vec3 center, landing;
    private final List<SimpleSoundInstance> playing = new ArrayList<>();
    private final RandomSource random = RandomSource.create();
    private int next;

    ShadowSounds(Vec3 center, Vec3 landing, int age, boolean quick) {
        cues = quick ? QUICK : CUES;
        this.center = center;
        this.landing = landing;
        while (next < cues.length && cues[next].tick < age-2) next++;
    }

    void tick(int age) {
        while (next < cues.length && cues[next].tick <= age) {
            Cue cue = cues[next++];
            if (age-cue.tick > 3) continue;
            Vec3 at = cue.sound == SoundEvents.PLAYER_BIG_FALL || cue.sound == SoundEvents.RAVAGER_STEP ? landing : center;
            var sound = new SimpleSoundInstance(cue.sound, SoundSource.PLAYERS, cue.volume, cue.pitch,
                random, at.x, at.y, at.z);
            playing.add(sound);
            Minecraft.getInstance().getSoundManager().play(sound);
        }
    }

    void stop() {
        var manager = Minecraft.getInstance().getSoundManager();
        for (var sound : playing) manager.stop(sound);
        playing.clear();
    }
}
