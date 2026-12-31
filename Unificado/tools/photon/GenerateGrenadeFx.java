import com.lowdragmc.lowdraglib2.math.GradientColor;
import com.lowdragmc.photon.client.fx.FX;
import com.lowdragmc.photon.client.fx.FXHelper;
import com.lowdragmc.photon.client.gameobject.IFXObject;
import com.lowdragmc.photon.client.gameobject.emitter.data.EmissionSetting;
import com.lowdragmc.photon.client.gameobject.emitter.data.MaterialSetting;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.BlendMode;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.TextureMaterial;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction3;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.color.Gradient;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.IShape;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.Sphere;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleConfig;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleEmitter;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleRendererSetting;
import com.lowdragmc.photon.gui.editor.FXProject;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.ResourceLocation;

/**
 * Gera fx/humano/granada_explosao.fx (Granada de Redstone, Z do Humano) com o serializador do Photon, como o GenerateCelestialFx.
 * Só a parte LUMINOSA (aditiva): clarão, miolo, faíscas, raios curtos e brasas de redstone.
 * Cúpula, anel no chão, fumaça e o pó pixelado ficam no CelestialVfx.redstoneBlast (precisam esconder atrás do chão).
 * Tamanho pensado para raio 4 (o dano). Rodar: ver tools/photon/README-celestial.txt, trocando a classe por GenerateGrenadeFx.
 */
public final class GenerateGrenadeFx {
    private static final Path OUT = Path.of("src/main/resources/assets/etherealms_races/fx/humano");
    private static final String SOFT = "photon:textures/kila/soft_circle.png", GLOW = "photon:textures/kila/glow.png", SPARK = "photon:textures/kila/spark.png";

    public static void main(String[] args) throws Exception {
        GenerateOniFxBoot.boot();
        Files.createDirectories(OUT);
        write("granada_explosao", fx(
            glow("clarao", GLOW, 0xFFFFD8D0, 5, 7.0F),                                    // clarão branco-rosado
            glow("bola", GLOW, 0xFFFF2A14, 12, 9.0F),                                      // bola de luz vermelha
            glow("miolo", SOFT, 0xFFFF6A40, 8, 3.2F),                                      // miolo quente
            sparks("faiscas", 0xFFFF3A22, 48, 10, .7F, .10F, 1.6F, -.05F),                 // faíscas que caem
            sparks("raios", 0xFFFFB4A0, 16, 5, 1.5F, .07F, 4.0F, 0F),                      // traços longos e rápidos (os "raios" em volta)
            embers("brasas", 0xFFFF2814, 40, 30),                                          // pontinhos acesos que sobem e apagam
            embers("brasas_quentes", 0xFFFF8A50, 16, 20)));
    }

    private static FX fx(ParticleEmitter... parts) { FX fx = new FX(); for (ParticleEmitter p : parts) fx.getFxData().objects().add(p); return fx; }

    private static ParticleEmitter glow(String name, String tex, int argb, int life, float size) {
        return burst(name, tex, argb, life, 1, size, 0F, sphere(.01F));
    }
    private static ParticleEmitter sparks(String name, int argb, int count, int life, float speed, float size, float length, float gravity) {
        ParticleEmitter e = burst(name, SPARK, argb, life, count, size, speed, sphere(.15F));
        e.config.renderer.setRenderMode(ParticleRendererSetting.Mode.StretchedBillboard);
        e.config.renderer.setLengthScale(length);
        e.config.renderer.setVelocityScale(.12F);
        e.config.velocityOverLifetime.setEnable(true);
        e.config.velocityOverLifetime.setLinear(new NumberFunction3(0F, gravity, 0F));
        e.config.setStartSpeed(NumberFunction.constant(speed));
        return e;
    }
    private static ParticleEmitter embers(String name, int argb, int count, int life) {
        ParticleEmitter e = burst(name, SOFT, argb, life, count, .16F, .18F, sphere(1.2F));
        e.config.velocityOverLifetime.setEnable(true);
        e.config.velocityOverLifetime.setLinear(new NumberFunction3(0F, .03F, 0F));
        e.config.sizeOverLifetime.setEnable(true);
        e.config.sizeOverLifetime.setSize(new NumberFunction3(.4F, .4F, .4F));
        return e;
    }

    private static ParticleEmitter burst(String name, String texture, int argb, int life, int count, float size, float speed, IShape shape) {
        ParticleEmitter emitter = new ParticleEmitter();
        emitter.setName(name);
        var config = emitter.config;
        config.setDuration(life + 8);
        config.setLooping(false);
        config.setMaxParticles(Math.max(count + 2, 8));
        config.setStartDelay(NumberFunction.constant(0));
        config.setStartLifetime(NumberFunction.constant(life));
        config.setStartSpeed(NumberFunction.constant(speed));
        config.setStartSize(new NumberFunction3(size, size, size));
        config.setStartColor(NumberFunction.color(argb));
        config.setSimulationSpace(ParticleConfig.Space.World);
        config.lights.setEnable(false);
        config.emission.setEmissionRate(NumberFunction.constant(0));
        EmissionSetting.Burst b = new EmissionSetting.Burst();
        b.time = 0F; b.cycles = 1; b.interval = 0F; b.probability = 1F; b.setCount(NumberFunction.constant(count));
        config.emission.setBursts(List.of(b));
        config.shape.setShape(shape);
        float r = ((argb >> 16) & 255) / 255F, g = ((argb >> 8) & 255) / 255F, bl = (argb & 255) / 255F;
        GradientColor color = new GradientColor();
        color.addRGB(0F, r, g, bl); color.addRGB(1F, r * .8F, g * .5F, bl * .5F);          // esfria para um vermelho mais escuro
        color.addAlpha(0F, 1F); color.addAlpha(.6F, .85F); color.addAlpha(1F, 0F);
        config.colorOverLifetime.setEnable(true);
        config.colorOverLifetime.setColor(new Gradient(color));
        MaterialSetting slot = new MaterialSetting(new TextureMaterial(ResourceLocation.parse(texture)));
        slot.setBlend(BlendMode.Preset.ADDITIVE.create());
        slot.setDepthTest(false);                                                         // igual ao Celestial: com teste de profundidade o Photon sumia na frente do chão
        slot.setDepthMask(false);
        config.renderer.setMaterials(List.of(slot));
        return emitter;
    }
    private static Sphere sphere(float radius) { Sphere s = new Sphere(); s.setRadius(radius); s.setRadiusThickness(1F); return s; }

    private static void write(String name, FX fx) throws Exception {
        CompoundTag tag = fx.serializeNBT(null);
        tag.putInt("version", FXProject.VERSION);
        Path file = OUT.resolve(name + ".fx");
        NbtIo.writeCompressed(tag, file);
        FX back = new FX();
        back.deserializeNBT(null, FXHelper.applyVersionFixes(NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap())));
        if (back.getFxData().objects().size() != fx.getFxData().objects().size()) throw new IllegalStateException(name + " lost objects");
        for (IFXObject o : back.getFxData().objects()) if (o instanceof ParticleEmitter e && e.config.getMaxParticles() > 64) throw new IllegalStateException(name + " particle cap");
        System.out.println(name + ".fx objects=" + back.getFxData().objects().size() + " bytes=" + Files.size(file));
    }

    private GenerateGrenadeFx() {}
}
