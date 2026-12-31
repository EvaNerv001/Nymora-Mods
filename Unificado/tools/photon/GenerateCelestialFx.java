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
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.Circle;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.Cone;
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
import org.joml.Vector3f;

/**
 * Gera os .fx da SOBRECARGA CRÍTICA do Celestial (assets/etherealms_races/fx/celestial) com o serializador do próprio Photon,
 * igual ao GenerateOniFx. Nenhum efeito usa raio/feixe (as variantes B e C são "sem raios").
 *
 * Cada variante (a..e) tem:
 *   <v>_carga         pulso curto, disparado a cada 8 ticks enquanto segura (respiros/fumaça/anéis em volta)
 *   <v>_nucleo_fraco  pulso no núcleo do peito (Q4-Q5)
 *   <v>_nucleo_forte  pulso no núcleo no ponto crítico (Q6, enquanto segura)
 *   <v>_clarao        impact frame (Q7)
 *   <v>_descarga      a descarga (Q8); o código escala pelo tanto de carga
 *   <v>_residuo       recuperação (Q9)
 * D tem dois finais: d1_descarga (anel horizontal de fumaça preta) e d2_descarga (nuvem densa).
 *
 * Rodar (da raiz do projeto): ver tools/photon/README-celestial.txt.
 */
public final class GenerateCelestialFx {
    /** Ganho global sobre os tamanhos e quantidades escritos abaixo. */
    private static final float SIZE = 2.2F, COUNT = 1.6F;
    private static final Path OUT = Path.of("src/main/resources/assets/etherealms_races/fx/celestial");
    private static final String SMOKE = "photon:textures/particle/smoke.png", RING = "photon:textures/particle/ring.png",
        SOFT = "photon:textures/kila/soft_circle.png", GLOW = "photon:textures/kila/glow.png", SPARK = "photon:textures/kila/spark.png",
        RUNE = "photon:textures/kila/rune_circle.png";

    public static void main(String[] args) throws Exception {
        GenerateOniFxBoot.boot();
        Files.createDirectories(OUT);
        // ---------------- A — núcleo a vapor (branco-azulado)
        write("a_carga", fx(
            wisp("a_wisp", 0x99EAF6FF, 22, 4, .16F, .05F, .03F),
            gather("a_condensa", SOFT, 0x88BFEFFF, 12, 10, .07F, .55F, -.6F)));
        write("a_nucleo_fraco", fx(core("a_core", 0xAA6FE0FF, .45F, 10), core("a_core_in", 0xCCFFFFFF, .18F, 8)));
        write("a_nucleo_forte", fx(core("a_core", 0xDD8FEAFF, .75F, 8), core("a_core_in", 0xFFFFFFFF, .30F, 7),
            gather("a_aneis", SOFT, 0xAAD8F4FF, 10, 14, .06F, .75F, -1.1F)));
        write("a_clarao", fx(flash("a_flash", 0xFFE8FBFF, 1.6F), core("a_halo", 0xCC7FE6FF, 2.4F, 5), sparks("a_sparks", 0xFFBFEFFF, 14)));
        write("a_descarga", fx(
            cloud("a_vapor", 0xCCF2F8FF, 40, 32, .9F, .55F, false),
            shock("a_onda", 0xBBE0F4FF, 1.7F),
            ground("a_poeira", 0x99F4F7FA, 1.1F)));
        write("a_residuo", fx(mist("a_nevoa", 0x66EEF4FF)));
        // ---------------- B — magnética (ciano → violeta, SEM raios)
        write("b_carga", fx(
            gather("b_campo_ciano", SOFT, 0xAA58E0FF, 12, 12, .06F, .8F, -1.0F),
            gather("b_campo_violeta", SOFT, 0x999A78FF, 14, 10, .05F, 1.05F, -1.2F),
            orbitRing("b_anel", 0x7758E0FF, 1.3F, 14)));
        write("b_nucleo_fraco", fx(core("b_core", 0xAA4FD8FF, .45F, 10), core("b_core_in", 0xCCE0FAFF, .18F, 8)));
        write("b_nucleo_forte", fx(core("b_core", 0xDD6A8CFF, .7F, 8), core("b_core_in", 0xFFFFFFFF, .28F, 7), orbitRing("b_anel_forte", 0x999A78FF, 1.0F, 10)));
        write("b_clarao", fx(flash("b_flash", 0xFFD8F6FF, 1.4F), core("b_halo", 0xCC58E0FF, 2.2F, 5)));
        write("b_descarga", fx(
            shock("b_onda_ciano", 0xCC58E0FF, 1.8F),
            shockDelayed("b_onda_violeta", 0xAA9A78FF, 1.5F, 3),
            cloud("b_poeira_magnetica", 0xAA7FE8FF, 30, 16, .16F, .6F, true)));
        write("b_residuo", fx(gather("b_residuo", SOFT, 0x669A78FF, 20, 10, .05F, .9F, .25F)));
        // ---------------- C — giroscópio / halo (azul-esverdeado, SEM raios)
        write("c_carga", fx(
            rune("c_selo", 0x6658E8D8, 1.5F, 12),
            gather("c_cascas", SOFT, 0x9958E8D8, 12, 12, .06F, .9F, -1.0F)));
        write("c_nucleo_fraco", fx(core("c_core", 0xAA58E8D8, .45F, 10), core("c_core_in", 0xCCEFFFFF, .18F, 8)));
        write("c_nucleo_forte", fx(core("c_core", 0xDD7FF0E6, .7F, 8), core("c_core_in", 0xFFFFFFFF, .28F, 7), rune("c_selo_forte", 0x887F9CFF, 1.1F, 9)));
        write("c_clarao", fx(flash("c_flash", 0xFFE6FFFB, 1.5F), rune("c_selo_flash", 0xCC7FF0E6, 2.2F, 6)));
        write("c_descarga", fx(
            core("c_esfera", 0x5560D0FF, 7F, 12),
            shock("c_onda", 0xBB7FF0E6, 1.6F),
            cloud("c_vapor_chamines", 0x99E8F4F4, 14, 22, .45F, .35F, false)));
        write("c_residuo", fx(groundRing("c_anel_chao", 0x777F9CFF)));
        // ---------------- D — veterano enferrujado (fumaça preta + faíscas âmbar)
        write("d_carga", fx(
            wisp("d_fumaca", 0xCC1A1816, 26, 3, .34F, .07F, .04F),
            sparks("d_faiscas", 0xFFFFA030, 4)));
        write("d_nucleo_fraco", fx(core("d_core", 0xAAFF9A30, .4F, 9)));
        write("d_nucleo_forte", fx(core("d_core", 0xDDFFB040, .6F, 7), sparks("d_faiscas_forte", 0xFFFFB84A, 6)));
        write("d_clarao", fx(flash("d_flash", 0xFFFFD27A, 1.3F), sparks("d_estouro", 0xFFFFA030, 16)));
        write("d1_descarga", fx(
            smokeRing("d1_anel", 0xDD141210, 44, 1.7F),
            ground("d1_poeira", 0xAA2A2622, 1.2F)));
        write("d2_descarga", fx(
            cloud("d2_nuvem", 0xDD141210, 44, 40, 1.0F, .35F, false),
            sparks("d2_brasas", 0xFFFF9A30, 12)));
        write("d_residuo", fx(mist("d_fumaca_chao", 0x881A1816)));
        // ---------------- E — exaustão dourada (vapor + calor âmbar)
        write("e_carga", fx(
            core("e_calor", 0x66FFB040, .35F, 10),
            wisp("e_vapor", 0x99F4F0E8, 20, 3, .14F, .05F, .03F)));
        write("e_nucleo_fraco", fx(core("e_core", 0xAAFFD070, .45F, 10), core("e_core_in", 0xCCFFFFFF, .18F, 8)));
        write("e_nucleo_forte", fx(core("e_core", 0xDDFFE08A, .7F, 8), core("e_core_in", 0xFFFFFFFF, .3F, 7),
            gather("e_brilho", SOFT, 0xAAFFC860, 10, 12, .06F, .7F, -.9F)));
        write("e_clarao", fx(flash("e_flash", 0xFFFFF2C8, 1.6F), core("e_halo", 0xCCFFC860, 2.3F, 5), sparks("e_sparks", 0xFFFFE08A, 12)));
        write("e_descarga", fx(
            jets("e_jatos", 0xCCF4F0E8),
            cloud("e_vapor", 0xBBF4F0E8, 30, 30, .8F, .45F, false),
            shock("e_onda", 0xAAFFD27A, 1.5F)));
        write("e_residuo", fx(mist("e_nevoa", 0x66F4F0E8)));
    }

    // ================================================================== blocos de efeito
    private static FX fx(ParticleEmitter... parts) { FX fx = new FX(); for (ParticleEmitter p : parts) fx.getFxData().objects().add(p); return fx; }

    /** Fiapos que sobem (vapor/fumaça): cone para cima, alfa. */
    private static ParticleEmitter wisp(String name, int argb, int life, int count, float size, float speed, float rise) {
        ParticleEmitter e = burst(name, SMOKE, argb, life, count, size, speed, cone(.05F, 22F), false, 0);
        e.config.velocityOverLifetime.setEnable(true);
        e.config.velocityOverLifetime.setLinear(new NumberFunction3(0F, rise, 0F));
        e.config.sizeOverLifetime.setEnable(true);
        e.config.sizeOverLifetime.setSize(new NumberFunction3(1.8F, 1.8F, 1.8F));
        e.config.setSimulationSpace(ParticleConfig.Space.World);
        return e;
    }
    /** Pontinhos que nascem num anel e são PUXADOS para o núcleo (radial < 0) ou se afastam (radial > 0). */
    private static ParticleEmitter gather(String name, String tex, int argb, int life, int count, float size, float radius, float radial) {
        ParticleEmitter e = burst(name, tex, argb, life, count, size, .0F, sphere(radius), true, 0);
        e.config.velocityOverLifetime.setEnable(true);
        e.config.velocityOverLifetime.setRadial(NumberFunction.constant(radial));
        return e;
    }
    /** Brilho do núcleo: um disco suave aditivo. */
    private static ParticleEmitter core(String name, int argb, float size, int life) {
        return burst(name, SOFT, argb, life, 1, size, 0F, sphere(.01F), true, 0);
    }
    /** Clarão do impact frame. */
    private static ParticleEmitter flash(String name, int argb, float size) {
        return burst(name, GLOW, argb, 6, 2, size, 0F, sphere(.01F), true, 0);
    }
    /** Faíscas curtas (pontos esticados pela velocidade; não são raios). */
    private static ParticleEmitter sparks(String name, int argb, int count) {
        ParticleEmitter e = burst(name, SPARK, argb, 7, count, .07F, .32F, sphere(.08F), true, 0);
        e.config.renderer.setRenderMode(ParticleRendererSetting.Mode.StretchedBillboard);
        e.config.renderer.setLengthScale(1.2F);
        e.config.renderer.setVelocityScale(.08F);
        e.config.velocityOverLifetime.setEnable(true);
        e.config.velocityOverLifetime.setLinear(new NumberFunction3(0F, -.04F, 0F));
        return e;
    }
    /** Anel deitado girando em volta do tronco. */
    private static ParticleEmitter orbitRing(String name, int argb, float size, int life) {
        ParticleEmitter e = burst(name, RING, argb, life, 1, size, 0F, sphere(.01F), true, 0);
        e.config.renderer.setRenderMode(ParticleRendererSetting.Mode.Horizontal);
        return e;
    }
    /** Selo/halo de runas virado para a câmera (giroscópio). */
    private static ParticleEmitter rune(String name, int argb, float size, int life) {
        return burst(name, RUNE, argb, life, 1, size, 0F, sphere(.01F), true, 0);
    }
    /** Onda de choque: anel deitado que se expande pelo chão (World, para ficar onde explodiu). */
    private static ParticleEmitter shock(String name, int argb, float speed) { return shockDelayed(name, argb, speed, 0); }
    private static ParticleEmitter shockDelayed(String name, int argb, float speed, int delay) {
        ParticleEmitter e = burst(name, RING, argb, 16, 3, .9F, .02F, circle(.25F), true, delay);
        e.config.setSimulationSpace(ParticleConfig.Space.World);
        e.config.renderer.setRenderMode(ParticleRendererSetting.Mode.Horizontal);
        e.config.emission.setBursts(List.of(burstAt(0F, 1), burstAt(2F, 1), burstAt(5F, 1)));
        e.config.velocityOverLifetime.setEnable(true);
        e.config.velocityOverLifetime.setRadial(NumberFunction.constant(speed));
        e.config.sizeOverLifetime.setEnable(true);
        e.config.sizeOverLifetime.setSize(new NumberFunction3(5F, 5F, 5F));
        return e;
    }
    /** Nuvem que estoura em esfera (vapor/fumaça); additive = poeira brilhante. */
    private static ParticleEmitter cloud(String name, int argb, int count, int life, float size, float speed, boolean additive) {
        ParticleEmitter e = burst(name, additive ? SOFT : SMOKE, argb, life, count, size, speed, sphere(.3F), additive, 0);
        e.config.setSimulationSpace(ParticleConfig.Space.World);
        e.config.sizeOverLifetime.setEnable(true);
        e.config.sizeOverLifetime.setSize(new NumberFunction3(2.2F, 2.2F, 2.2F));
        e.config.velocityOverLifetime.setEnable(true);
        e.config.velocityOverLifetime.setLinear(new NumberFunction3(0F, .02F, 0F));
        return e;
    }
    /** Anel HORIZONTAL de fumaça (D1): sai de um círculo e corre para fora rente ao corpo. */
    private static ParticleEmitter smokeRing(String name, int argb, int count, float speed) {
        ParticleEmitter e = burst(name, SMOKE, argb, 34, count, .9F, .02F, circle(.3F), false, 0);
        e.config.setSimulationSpace(ParticleConfig.Space.World);
        e.config.velocityOverLifetime.setEnable(true);
        e.config.velocityOverLifetime.setRadial(NumberFunction.constant(speed));
        e.config.sizeOverLifetime.setEnable(true);
        e.config.sizeOverLifetime.setSize(new NumberFunction3(2.4F, 2.4F, 2.4F));
        return e;
    }
    /** Poeira/neve levantada no chão (fica 1,1 bloco abaixo do ponto de disparo, que é o peito). */
    private static ParticleEmitter ground(String name, int argb, float speed) {
        ParticleEmitter e = burst(name, SMOKE, argb, 26, 24, .55F, .02F, circle(.35F), false, 0);
        e.transform().localPosition(new Vector3f(0F, -1.1F, 0F));
        e.config.setSimulationSpace(ParticleConfig.Space.World);
        e.config.velocityOverLifetime.setEnable(true);
        e.config.velocityOverLifetime.setRadial(NumberFunction.constant(speed));
        return e;
    }
    /** Anel no chão que apaga devagar (C, recuperação). */
    private static ParticleEmitter groundRing(String name, int argb) {
        ParticleEmitter e = burst(name, RING, argb, 24, 1, 2.2F, 0F, sphere(.01F), true, 0);
        e.config.renderer.setRenderMode(ParticleRendererSetting.Mode.Horizontal);
        e.config.setSimulationSpace(ParticleConfig.Space.World);
        return e;
    }
    /** Névoa baixa que se espalha e some (recuperação). */
    private static ParticleEmitter mist(String name, int argb) {
        ParticleEmitter e = burst(name, SMOKE, argb, 40, 14, .9F, .03F, circle(1.1F), false, 0);
        e.config.setSimulationSpace(ParticleConfig.Space.World);
        e.config.sizeOverLifetime.setEnable(true);
        e.config.sizeOverLifetime.setSize(new NumberFunction3(1.6F, 1.6F, 1.6F));
        return e;
    }
    /** Jatos de vapor pressurizado para cima (cilindros dorsais da E). */
    private static ParticleEmitter jets(String name, int argb) {
        ParticleEmitter e = burst(name, SMOKE, argb, 18, 26, .35F, .7F, cone(.06F, 10F), false, 0);
        e.config.setSimulationSpace(ParticleConfig.Space.World);
        e.config.sizeOverLifetime.setEnable(true);
        e.config.sizeOverLifetime.setSize(new NumberFunction3(2.6F, 2.6F, 2.6F));
        return e;
    }

    // ================================================================== base (mesma do GenerateOniFx)
    private static ParticleEmitter burst(String name, String texture, int argb, int life, int count, float size, float speed,
                                         IShape shape, boolean additive, int delay) {
        size *= additive ? SIZE * 1.4F : SIZE; count = Math.min(60, Math.round(count * COUNT));                  // tudo maior e mais cheio (a 1ª versão ficou fraca demais no jogo)
        argb = (Math.max((argb >>> 24) & 255, 230) << 24) | (argb & 0xFFFFFF);              // quase opaco: a cor some só no fim da vida (fade)
        ParticleEmitter emitter = new ParticleEmitter();
        emitter.setName(name);
        var config = emitter.config;
        config.setDuration(Math.max(8, life + delay + 8));
        config.setLooping(false);
        config.setMaxParticles(Math.max(count + 2, 8));
        config.setStartDelay(NumberFunction.constant(delay));
        config.setStartLifetime(NumberFunction.constant(life));
        config.setStartSpeed(NumberFunction.constant(speed));
        config.setStartSize(new NumberFunction3(size, size, size));
        config.setStartColor(NumberFunction.color(argb));
        config.lights.setEnable(false);
        config.emission.setEmissionRate(NumberFunction.constant(0));
        config.emission.setBursts(List.of(burstAt(0F, count)));
        config.shape.setShape(shape);
        fade(config, argb);
        TextureMaterial material = new TextureMaterial(ResourceLocation.parse(texture));
        MaterialSetting slot = new MaterialSetting(material);
        slot.setBlend(additive ? BlendMode.Preset.ADDITIVE.create() : BlendMode.Preset.ALPHA.create());
        slot.setDepthTest(false);                                                       // sem teste de profundidade: com ele o efeito sumia na frente do chão (só aparecia com o céu atrás)
        slot.setDepthMask(false);
        config.renderer.setMaterials(List.of(slot));
        return emitter;
    }
    /** Cor ao longo da vida: entra rápido, segura, apaga no fim (sem escurecer a cor, para o vapor não ficar sujo). */
    private static void fade(ParticleConfig config, int argb) {
        float r = ((argb >> 16) & 255) / 255F, g = ((argb >> 8) & 255) / 255F, b = (argb & 255) / 255F, a = ((argb >>> 24) & 255) / 255F;
        GradientColor color = new GradientColor();
        color.addRGB(0F, r, g, b);
        color.addRGB(1F, r * .85F, g * .85F, b * .9F);
        color.addAlpha(0F, 0F);
        color.addAlpha(.08F, a);
        color.addAlpha(.7F, a * .85F);
        color.addAlpha(1F, 0F);
        config.colorOverLifetime.setEnable(true);
        config.colorOverLifetime.setColor(new Gradient(color));
    }
    private static EmissionSetting.Burst burstAt(float time, int count) {
        EmissionSetting.Burst burst = new EmissionSetting.Burst();
        burst.time = time; burst.cycles = 1; burst.interval = 0F; burst.probability = 1F;
        burst.setCount(NumberFunction.constant(count));
        return burst;
    }
    private static Sphere sphere(float radius) { Sphere s = new Sphere(); s.setRadius(radius); s.setRadiusThickness(1F); return s; }
    private static Circle circle(float radius) { Circle s = new Circle(); s.setRadius(radius); s.setRadiusThickness(.15F); return s; }
    private static Cone cone(float radius, float angle) { Cone s = new Cone(); s.setRadius(radius); s.setAngle(angle); s.setLength(.4F); return s; }

    /** Cor de destaque de cada variante (a, b, c, d/d1/d2, e). */
    private static int accent(String name) {
        return switch (name.charAt(0)) { case 'a' -> 0xFF9FEAFF; case 'b' -> 0xFFB08CFF; case 'c' -> 0xFF7FF0E6; case 'd' -> 0xFFFFA040; default -> 0xFFFFD27A; };
    }
    private static void write(String name, FX fx) throws Exception {
        if (name.endsWith("_descarga")) {                                             // explosão mais cheia: clarão grande, faíscas para todo lado e um anel deitado extra
            int c = accent(name);
            fx.getFxData().objects().add(flash(name + "_flash_grande", c, 3.2F));
            fx.getFxData().objects().add(sparks(name + "_faiscas", c, 22));
            fx.getFxData().objects().add(shockDelayed(name + "_anel2", (0xBB << 24) | (c & 0xFFFFFF), 2.4F, 4));
        }
        CompoundTag tag = fx.serializeNBT(null);
        tag.putInt("version", FXProject.VERSION);
        Path file = OUT.resolve(name + ".fx");
        NbtIo.writeCompressed(tag, file);
        CompoundTag read = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
        FX back = new FX();
        back.deserializeNBT(null, FXHelper.applyVersionFixes(read));
        if (back.getFxData().objects().size() != fx.getFxData().objects().size()) throw new IllegalStateException(name + " lost objects");
        int particles = 0, longest = 0;
        for (IFXObject o : back.getFxData().objects()) if (o instanceof ParticleEmitter e) {
            particles += e.config.getMaxParticles(); longest = Math.max(longest, e.config.getDuration());
            if (e.config.isLooping()) throw new IllegalStateException(name + " looping");
            if (e.config.getMaxParticles() > 64) throw new IllegalStateException(name + " particle cap");
        }
        System.out.println(name + ".fx objects=" + back.getFxData().objects().size() + " maxParticles=" + particles + " durationTicks=" + longest + " bytes=" + Files.size(file));
    }

    private GenerateCelestialFx() {}
}
