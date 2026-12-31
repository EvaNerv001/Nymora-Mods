import com.lowdragmc.lowdraglib2.math.GradientColor;
import com.lowdragmc.lowdraglib2.registry.AutoRegistry;
import com.lowdragmc.lowdraglib2.registry.LDLRegistry;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.syncdata.AccessorRegistries;
import com.lowdragmc.photon.PhotonRegistries;
import com.lowdragmc.photon.client.fx.FX;
import com.lowdragmc.photon.client.fx.FXHelper;
import com.lowdragmc.photon.client.gameobject.FXObjectType;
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
import com.lowdragmc.photon.integration.PhotonLDLibPlugin;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.jar.JarFile;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.neoforged.fml.loading.FMLEnvironment;

/** Writes the five Oni mask .fx files with Photon's own serializer. */
public final class GenerateOniFx {
    private static final Path OUT = Path.of("src/main/resources/assets/etherealms_races/fx/oni");

    public static void main(String[] args) throws Exception {
        boot();
        Files.createDirectories(OUT);
        write("kar_break", karBreak());
        write("mask_lock", maskLock());
        write("roar", roar());
        write("mask_off", maskOff());
        write("kar_seal", karSeal());
    }

    private static FX karBreak() {
        FX fx = new FX();
        fx.getFxData().objects().add(burst("kar_flash", "photon:textures/kila/glow.png", 0xFFFF2A22, 10, 6, 0.55f, 0.02f, sphere(0.08f), true, 0));
        fx.getFxData().objects().add(burst("kar_runes", "photon:textures/kila/rune_circle.png", 0xFFE01818, 14, 8, 0.28f, 0.18f, sphere(0.16f), true, 1));
        fx.getFxData().objects().add(burst("kar_shards", "photon:textures/kila/spark.png", 0xFFFF6A3A, 12, 10, 0.16f, 0.35f, sphere(0.12f), true, 0));
        fx.getFxData().objects().add(smoke("kar_smoke", 14, 8, 0.34f, 0.04f, sphere(0.14f)));
        return fx;
    }

    private static FX maskLock() {
        FX fx = new FX();
        fx.getFxData().objects().add(burst("lock_flash", "photon:textures/kila/glow.png", 0xFFFF3030, 8, 4, 0.32f, 0.01f, sphere(0.06f), true, 0));
        ParticleEmitter bolt = burst("lock_bolt", "photon:textures/kila/spark.png", 0xFFFF4A3A, 8, 6, 0.12f, 0.22f, cone(0.08f, 18f), true, 0);
        bolt.config.renderer.setRenderMode(ParticleRendererSetting.Mode.StretchedBillboard);
        bolt.config.renderer.setLengthScale(1.6f);
        bolt.config.renderer.setVelocityScale(0.15f);
        fx.getFxData().objects().add(bolt);
        fx.getFxData().objects().add(burst("lock_wisps", "photon:textures/particle/smoke.png", 0xAA6A1848, 12, 5, 0.22f, 0.05f, sphere(0.1f), false, 0));
        return fx;
    }

    private static FX roar() {
        FX fx = new FX();
        ParticleEmitter rings = burst("roar_rings", "photon:textures/particle/ring.png", 0xCCF4F7FF, 18, 3, 0.95f, 0.02f, circle(0.25f), false, 0);
        rings.config.setSimulationSpace(ParticleConfig.Space.World);
        rings.config.renderer.setRenderMode(ParticleRendererSetting.Mode.Horizontal);
        rings.config.velocityOverLifetime.setEnable(true);
        rings.config.velocityOverLifetime.setRadial(NumberFunction.constant(1.35f));
        rings.config.sizeOverLifetime.setEnable(true);
        rings.config.sizeOverLifetime.setSize(new NumberFunction3(2.4f, 2.4f, 2.4f));
        rings.config.emission.setBursts(List.of(burstAt(0f, 1), burstAt(3f, 1), burstAt(6f, 1)));
        fx.getFxData().objects().add(rings);
        ParticleEmitter wind = burst("roar_wind", "photon:textures/particle/smoke.png", 0x88E8EEF5, 16, 16, 0.42f, 0.55f, circle(0.2f), false, 0);
        wind.config.setSimulationSpace(ParticleConfig.Space.World);
        wind.config.velocityOverLifetime.setEnable(true);
        wind.config.velocityOverLifetime.setRadial(NumberFunction.constant(1.8f));
        fx.getFxData().objects().add(wind);
        ParticleEmitter dust = burst("roar_dust", "photon:textures/particle/smoke.png", 0x997A6248, 18, 14, 0.38f, 0.28f, circle(0.35f), false, 0);
        dust.config.renderer.setRenderMode(ParticleRendererSetting.Mode.Horizontal);
        dust.transform().localPosition(new org.joml.Vector3f(0f, -1.45f, 0f));
        dust.config.setSimulationSpace(ParticleConfig.Space.World);
        dust.config.velocityOverLifetime.setEnable(true);
        dust.config.velocityOverLifetime.setRadial(NumberFunction.constant(1.1f));
        fx.getFxData().objects().add(dust);
        fx.getFxData().objects().add(burst("roar_crimson", "photon:textures/kila/spark.png", 0xDDFF2A22, 12, 8, 0.14f, 0.4f, cone(0.12f, 28f), true, 0));
        return fx;
    }

    private static FX maskOff() {
        FX fx = new FX();
        fx.getFxData().objects().add(burst("off_glow", "photon:textures/kila/soft_circle.png", 0xCCFF2430, 12, 6, 0.26f, 0.08f, sphere(0.1f), true, 0));
        ParticleEmitter peel = burst("off_peel", "photon:textures/particle/smoke.png", 0xBB3A1020, 16, 8, 0.3f, 0.12f, sphere(0.12f), false, 0);
        peel.config.velocityOverLifetime.setEnable(true);
        peel.config.velocityOverLifetime.setLinear(new NumberFunction3(0f, -0.18f, 0f));
        fx.getFxData().objects().add(peel);
        fx.getFxData().objects().add(burst("off_sparks", "photon:textures/kila/spark.png", 0xEEFF5533, 10, 6, 0.1f, 0.2f, sphere(0.08f), true, 0));
        return fx;
    }

    private static FX karSeal() {
        FX fx = new FX();
        ParticleEmitter gather = burst("seal_gather", "photon:textures/kila/glow.png", 0xDDFF2C24, 14, 10, 0.18f, 0.16f, circle(0.42f), true, 0);
        gather.config.velocityOverLifetime.setEnable(true);
        gather.config.velocityOverLifetime.setRadial(NumberFunction.constant(-0.55f));
        fx.getFxData().objects().add(gather);
        fx.getFxData().objects().add(burst("seal_rune", "photon:textures/kila/rune_circle.png", 0xFFFF3A28, 16, 2, 0.46f, 0.01f, sphere(0.02f), true, 0));
        fx.getFxData().objects().add(smoke("seal_smoke", 12, 5, 0.24f, 0.03f, sphere(0.1f)));
        return fx;
    }

    private static ParticleEmitter smoke(String name, int life, int count, float size, float speed, IShape shape) {
        return burst(name, "photon:textures/particle/smoke.png", 0xCC141014, life, count, size, speed, shape, false, 0);
    }

    private static ParticleEmitter burst(String name, String texture, int argb, int life, int count, float size, float speed,
                                         IShape shape, boolean additive, int delay) {
        ParticleEmitter emitter = new ParticleEmitter();
        emitter.setName(name);
        var config = emitter.config;
        config.setDuration(Math.max(8, life + 2));
        config.setLooping(false);
        config.setMaxParticles(Math.max(count + 2, 8));
        config.setStartDelay(NumberFunction.constant(delay));
        config.setStartLifetime(NumberFunction.constant(life));
        config.setStartSpeed(NumberFunction.constant(speed));
        config.setStartSize(new NumberFunction3(size, size, size));
        config.setStartColor(NumberFunction.color(argb));
        config.lights.setEnable(false);
        config.emission.setEmissionRate(NumberFunction.constant(0));
        config.emission.setBursts(List.of(burstAt(0f, count)));
        config.shape.setShape(shape);
        fade(config, argb);
        material(emitter, texture, additive);
        return emitter;
    }

    private static void fade(ParticleConfig config, int argb) {
        float r = ((argb >> 16) & 255) / 255f, g = ((argb >> 8) & 255) / 255f, b = (argb & 255) / 255f;
        float a = ((argb >>> 24) & 255) / 255f;
        GradientColor color = new GradientColor();
        color.addRGB(0f, r, g, b);
        color.addRGB(1f, r * 0.45f, g * 0.2f, b * 0.2f);
        color.addAlpha(0f, a);
        color.addAlpha(0.65f, a * 0.7f);
        color.addAlpha(1f, 0f);
        config.colorOverLifetime.setEnable(true);
        config.colorOverLifetime.setColor(new Gradient(color));
    }

    private static void material(ParticleEmitter emitter, String texture, boolean additive) {
        TextureMaterial material = new TextureMaterial(ResourceLocation.parse(texture));
        MaterialSetting slot = new MaterialSetting(material);
        slot.setBlend(additive ? BlendMode.Preset.ADDITIVE.create() : BlendMode.Preset.ALPHA.create());
        slot.setDepthTest(true);
        slot.setDepthMask(false);
        emitter.config.renderer.setMaterials(List.of(slot));
    }

    private static EmissionSetting.Burst burstAt(float time, int count) {
        EmissionSetting.Burst burst = new EmissionSetting.Burst();
        burst.time = time;
        burst.cycles = 1;
        burst.interval = 0f;
        burst.probability = 1f;
        burst.setCount(NumberFunction.constant(count));
        return burst;
    }

    private static Sphere sphere(float radius) {
        Sphere shape = new Sphere();
        shape.setRadius(radius);
        shape.setRadiusThickness(1f);
        return shape;
    }

    private static Circle circle(float radius) {
        Circle shape = new Circle();
        shape.setRadius(radius);
        shape.setRadiusThickness(0.15f);
        return shape;
    }

    private static Cone cone(float radius, float angle) {
        Cone shape = new Cone();
        shape.setRadius(radius);
        shape.setAngle(angle);
        shape.setLength(0.4f);
        return shape;
    }

    private static void write(String name, FX fx) throws Exception {
        CompoundTag tag = fx.serializeNBT(null);
        tag.putInt("version", FXProject.VERSION);
        Path file = OUT.resolve(name + ".fx");
        NbtIo.writeCompressed(tag, file);
        CompoundTag read = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
        if (read.getInt("version") != FXProject.VERSION) throw new IllegalStateException(name + " version");
        CompoundTag fixed = FXHelper.applyVersionFixes(read);
        FX back = new FX();
        back.deserializeNBT(null, fixed);
        int objects = back.getFxData().objects().size();
        if (objects != fx.getFxData().objects().size()) throw new IllegalStateException(name + " lost objects");
        int particles = 0;
        int longest = 0;
        for (IFXObject object : back.getFxData().objects()) {
            if (object instanceof ParticleEmitter emitter) {
                particles += emitter.config.getMaxParticles();
                longest = Math.max(longest, emitter.config.getDuration());
                if (emitter.config.isLooping()) throw new IllegalStateException(name + " looping");
                if (emitter.config.lights.isEnable()) throw new IllegalStateException(name + " lights");
                if (emitter.config.getMaxParticles() > 24) throw new IllegalStateException(name + " particle cap");
            }
        }
        System.out.println(name + ".fx objects=" + objects + " maxParticles=" + particles + " durationTicks=" + longest + " bytes=" + Files.size(file));
    }

    private static void boot() throws Exception {
        Class.forName("net.neoforged.fml.loading.FMLEnvironment");
        var dist = FMLEnvironment.class.getDeclaredField("dist");
        var unsafeField = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
        unsafeField.setAccessible(true);
        var unsafe = (sun.misc.Unsafe) unsafeField.get(null);
        unsafe.putObject(unsafe.staticFieldBase(dist), unsafe.staticFieldOffset(dist), net.neoforged.api.distmarker.Dist.CLIENT);
        var game = Path.of("run").toAbsolutePath();
        net.neoforged.fml.loading.FMLPaths.loadAbsolutePaths(game);
        Class.forName("net.neoforged.fml.loading.FMLLoader");
        var gamePath = net.neoforged.fml.loading.FMLLoader.class.getDeclaredField("gamePath");
        unsafe.putObject(unsafe.staticFieldBase(gamePath), unsafe.staticFieldOffset(gamePath), game);
        net.neoforged.fml.loading.LoadingModList.of(List.of(), List.of(), List.of(), List.of(), java.util.Map.of());
        net.neoforged.fml.ModList.of(List.of(), List.of());
        var loaded = net.neoforged.fml.ModList.class.getDeclaredMethod("setLoadedMods", List.class);
        loaded.setAccessible(true);
        loaded.invoke(net.neoforged.fml.ModList.get(), List.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        AccessorRegistries.init();
        new PhotonLDLibPlugin().onLoad();
        registerPhotonTypes();
    }

    private static void registerPhotonTypes() throws Exception {
        try (JarFile jar = new JarFile("run/mods/photon-neoforge-1.21.1-2.2.14-all.jar")) {
            var entries = jar.entries();
            while (entries.hasMoreElements()) {
                var entry = entries.nextElement();
                if (!entry.getName().endsWith(".class") || entry.getName().contains("$")) continue;
                String className = entry.getName().substring(0, entry.getName().length() - 6).replace('/', '.');
                Class<?> type;
                try { type = Class.forName(className, false, GenerateOniFx.class.getClassLoader()); }
                catch (Throwable ignored) { continue; }
                java.lang.reflect.Field[] fields;
                try { fields = type.getDeclaredFields(); }
                catch (Throwable ignored) { continue; }
                for (var field : fields) {
                    var ann = field.getAnnotation(LDLRegisterClient.class);
                    if (ann == null || !java.lang.reflect.Modifier.isStatic(field.getModifiers())) continue;
                    field.setAccessible(true);
                    Object value = field.get(null);
                    if (value instanceof FXObjectType fxType) PhotonRegistries.FX_OBJECTS.registerOrOverride(ann.name(), fxType);
                }
                var classAnn = type.getAnnotation(LDLRegisterClient.class);
                if (classAnn == null) continue;
                try {
                    var ctor = type.getDeclaredConstructor();
                    ctor.setAccessible(true);
                    java.util.function.Supplier<Object> supplier = () -> {
                        try { return ctor.newInstance(); }
                        catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
                    };
                    var holder = AutoRegistry.Holder.of(classAnn, type, supplier);
                    LDLRegistry registry = switch (classAnn.registry()) {
                        case "photon:number_function" -> PhotonRegistries.NUMBER_FUNCTIONS;
                        case "photon:shape" -> PhotonRegistries.SHAPES;
                        case "photon:material" -> PhotonRegistries.MATERIALS;
                        case "photon:model_source" -> PhotonRegistries.MODEL_SOURCES;
                        default -> null;
                    };
                    if (registry != null) registry.registerOrOverride(classAnn.name(), holder);
                } catch (Throwable ignored) {}
            }
        }
    }

    private GenerateOniFx() {}
}
