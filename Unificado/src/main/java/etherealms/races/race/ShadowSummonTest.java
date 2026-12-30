package etherealms.races.race;

import etherealms.races.EtherealmsRaces;
import etherealms.races.network.ShadowTestPacket;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Server-owned rehearsal. Never modifies the player's actual imp or bond. */
@EventBusSubscriber(modid = EtherealmsRaces.ID)
public final class ShadowSummonTest {
    private static final Map<Integer, ShadowTestPacket> ACTIVE = new HashMap<>();

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("shadow_summon_test")
            .requires(s -> s.hasPermission(2))
            .executes(c -> start(c.getSource().getPlayerOrException()))
            .then(Commands.literal("stop").executes(c -> {
                ServerPlayer p = c.getSource().getPlayerOrException();
                ACTIVE.remove(p.getId());
                PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,
                    new ShadowTestPacket(p.getId(), -1, 0, 0, 0, 0));
                return 1;
            })));
    }

    private static int start(ServerPlayer p) {
        var level = p.serverLevel();
        float yaw = p.getYRot();
        Vec3 forward = Vec3.directionFromRotation(0, yaw);
        Vec3 portal = p.position().add(forward.scale(4.6));
        Vec3 landing = portal.subtract(forward.scale(ShadowTestPacket.LANDING));
        var hit = level.clip(new ClipContext(landing.add(0, 1.25, 0), landing.add(0, -4, 0),
            ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        double floor = hit.getLocation().y;
        Vec3 base = new Vec3(portal.x, floor, portal.z);
        if (hit.getType() != HitResult.Type.BLOCK || !level.noCollision(
                new AABB(base, hit.getLocation().add(0, 3.65, 0)).inflate(.55, 0, .55).move(0,.001,0))) {
            p.sendSystemMessage(Component.literal("Escolha uma área livre com piso à frente."));
            return 0;
        }
        var packet = new ShadowTestPacket(p.getId(), level.getGameTime()+5, base.x, floor, base.z, yaw);
        ACTIVE.put(p.getId(), packet);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, packet);
        return 1;
    }

    @SubscribeEvent
    public static void track(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer viewer && event.getTarget() instanceof ServerPlayer owner) {
            var packet = ACTIVE.get(owner.getId());
            if (packet != null) PacketDistributor.sendToPlayer(viewer, packet);
        }
    }

    @SubscribeEvent
    public static void leave(PlayerEvent.PlayerLoggedOutEvent event) { ACTIVE.remove(event.getEntity().getId()); }
    @SubscribeEvent
    public static void change(PlayerEvent.PlayerChangedDimensionEvent event) { ACTIVE.remove(event.getEntity().getId()); }
    @SubscribeEvent
    public static void expire(ServerTickEvent.Post event) {
        if (ACTIVE.isEmpty()) return;
        long now = event.getServer().overworld().getGameTime();
        ACTIVE.values().removeIf(p -> now-p.start() >= ShadowTestPacket.DURATION);
    }
    @SubscribeEvent
    public static void stop(ServerStoppedEvent event) { ACTIVE.clear(); }
}
