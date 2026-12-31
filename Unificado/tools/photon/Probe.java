import com.lowdragmc.lowdraglib2.registry.AutoRegistry;
import com.lowdragmc.lowdraglib2.registry.LDLRegistry;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.syncdata.AccessorRegistries;
import com.lowdragmc.photon.PhotonRegistries;
import com.lowdragmc.photon.client.gameobject.FXObjectType;
import com.lowdragmc.photon.integration.PhotonLDLibPlugin;
import com.lowdragmc.photon.client.fx.FX;
import com.lowdragmc.photon.client.gameobject.IFXObject;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleEmitter;
import net.minecraft.nbt.NbtOps;
import com.lowdragmc.photon.gui.editor.FXProject;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.Bootstrap;
import net.minecraft.SharedConstants;
import net.neoforged.fml.loading.FMLEnvironment;

public final class Probe {
    public static void main(String[] args) throws Exception {
        Class.forName("net.neoforged.fml.loading.FMLEnvironment");
        var dist = FMLEnvironment.class.getDeclaredField("dist");
        var unsafeField = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
        unsafeField.setAccessible(true);
        var unsafe = (sun.misc.Unsafe) unsafeField.get(null);
        unsafe.putObject(unsafe.staticFieldBase(dist), unsafe.staticFieldOffset(dist), net.neoforged.api.distmarker.Dist.CLIENT);
        var game = java.nio.file.Path.of("run").toAbsolutePath();
        net.neoforged.fml.loading.FMLPaths.loadAbsolutePaths(game);
        Class.forName("net.neoforged.fml.loading.FMLLoader");
        var gamePath = net.neoforged.fml.loading.FMLLoader.class.getDeclaredField("gamePath");
        unsafe.putObject(unsafe.staticFieldBase(gamePath), unsafe.staticFieldOffset(gamePath), game);
        net.neoforged.fml.loading.LoadingModList.of(java.util.List.of(), java.util.List.of(), java.util.List.of(), java.util.List.of(), java.util.Map.of());
        System.out.println("dist=" + FMLEnvironment.dist);
        net.neoforged.fml.ModList.of(java.util.List.of(), java.util.List.of());
        var loaded = net.neoforged.fml.ModList.class.getDeclaredMethod("setLoadedMods", java.util.List.class);
        loaded.setAccessible(true);
        loaded.invoke(net.neoforged.fml.ModList.get(), java.util.List.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        AccessorRegistries.init();
        new PhotonLDLibPlugin().onLoad();
        System.out.println("fxObjects=" + (PhotonRegistries.FX_OBJECTS == null ? "null" : "ready"));
        registerPhotonTypes();
        PhotonRegistries.FX_OBJECTS.registerOrOverride("particle_emitter", ParticleEmitter.TYPE);
        ParticleEmitter emitter = new ParticleEmitter();
        emitter.setName("probe");
        System.out.println("typeName=" + emitter.getFXObjectType().name());
        System.out.println("keyCodec=" + PhotonRegistries.FX_OBJECTS.codec().encodeStart(NbtOps.INSTANCE, ParticleEmitter.TYPE));
        System.out.println("payload=" + ParticleEmitter.TYPE.codec().encodeStart(NbtOps.INSTANCE, emitter));
        var encoded = IFXObject.CODEC.encodeStart(NbtOps.INSTANCE, emitter);
        System.out.println("encode=" + encoded);
        CompoundTag wrapper = emitter.serializeWrapper();
        System.out.println("wrapper=" + (wrapper == null ? "null" : wrapper.getAllKeys()));
        if (wrapper != null) System.out.println(wrapper);
        FX fx = new FX();
        fx.getFxData().objects().add(emitter);
        CompoundTag tag = fx.serializeNBT(null);
        tag.putInt("version", FXProject.VERSION);
        System.out.println("root=" + tag.getAllKeys() + " version=" + tag.getInt("version"));
        FX back = new FX();
        back.deserializeNBT(null, tag);
        System.out.println("roundtrip=" + back.getFxData().objects().size());
        if (!back.getFxData().objects().isEmpty()) {
            var obj = back.getFxData().objects().get(0);
            System.out.println("name=" + obj.getName() + " type=" + obj.getFXObjectType().name());
        }
        System.out.println("objectsField=" + List.copyOf(fx.getFxData().objects()).size());
    }

    private static void registerPhotonTypes() throws Exception {
        var jar = new java.util.jar.JarFile("run/mods/photon-neoforge-1.21.1-2.2.14-all.jar");
        int objects = 0, autos = 0;
        var entries = jar.entries();
        while (entries.hasMoreElements()) {
            var entry = entries.nextElement();
            if (!entry.getName().endsWith(".class") || entry.getName().contains("$")) continue;
            String className = entry.getName().substring(0, entry.getName().length() - 6).replace('/', '.');
            Class<?> type;
            try { type = Class.forName(className, false, Probe.class.getClassLoader()); }
            catch (Throwable ignored) { continue; }
            java.lang.reflect.Field[] fields;
            try { fields = type.getDeclaredFields(); }
            catch (Throwable ignored) { continue; }
            for (var field : fields) {
                var ann = field.getAnnotation(LDLRegisterClient.class);
                if (ann == null || !java.lang.reflect.Modifier.isStatic(field.getModifiers())) continue;
                field.setAccessible(true);
                Object value = field.get(null);
                if (value instanceof FXObjectType fxType) {
                    PhotonRegistries.FX_OBJECTS.registerOrOverride(ann.name(), fxType);
                    objects++;
                }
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
                if (registry != null) {
                    registry.registerOrOverride(classAnn.name(), holder);
                    autos++;
                }
            } catch (Throwable ignored) {}
        }
        jar.close();
        System.out.println("registered objects=" + objects + " autos=" + autos);
    }
}
