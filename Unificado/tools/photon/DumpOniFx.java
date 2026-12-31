import com.lowdragmc.photon.client.fx.FX;
import com.lowdragmc.photon.client.fx.FXHelper;
import com.lowdragmc.photon.client.gameobject.IFXObject;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.TextureMaterial;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleEmitter;
import java.nio.file.Path;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;

/** Reads generated .fx files through the same NBT path Photon uses after the resource is opened. */
public final class DumpOniFx {
    public static void main(String[] args) throws Exception {
        GenerateOniFxBoot.boot();
        for (String name : new String[] {"kar_break", "mask_lock", "roar", "mask_off", "kar_seal"}) {
            Path file = Path.of("src/main/resources/assets/etherealms_races/fx/oni/" + name + ".fx");
            CompoundTag tag = FXHelper.applyVersionFixes(NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap()));
            FX fx = new FX();
            fx.deserializeNBT(null, tag);
            System.out.println(name + " version=" + tag.getInt("version") + " objects=" + fx.getFxData().objects().size());
            for (IFXObject object : fx.getFxData().objects()) {
                ParticleEmitter emitter = (ParticleEmitter) object;
                var material = emitter.config.renderer.getMaterials().get(0).getMaterial();
                String texture = material instanceof TextureMaterial tex
                        ? String.valueOf(tex.getTexture()) : material.getClass().getSimpleName();
                System.out.println("  " + emitter.getName() + " " + emitter.getFXObjectType().name()
                        + " dur=" + emitter.config.getDuration()
                        + " life=" + emitter.config.getStartLifetime()
                        + " max=" + emitter.config.getMaxParticles()
                        + " loop=" + emitter.config.isLooping()
                        + " lights=" + emitter.config.lights.isEnable()
                        + " mode=" + emitter.config.renderer.getRenderMode()
                        + " tex=" + texture);
            }
        }
    }
}
