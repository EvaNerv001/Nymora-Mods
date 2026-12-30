package etherealms.races.race;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Varredura contínua da caixa do Sátiro. O primeiro obstáculo vence, com prioridade para sólidos. */
public final class RamSweep {
    private static final double EPS = 1e-7;
    // Margem para a quantização da velocidade de rede (1/8000 de bloco por eixo).
    public static final double TOUCH = .0003;
    public static final double RANGE = 4.0;
    public record Contact(double fraction, LivingEntity target) {}

    // Intervalos de sobreposição por eixo. Componentes paralelas exigem sobreposição real.
    static double entry(double lo, double hi, double min, double max, double d) {
        if (Math.abs(d)<EPS) return hi<=min+EPS || lo>=max-EPS ? Double.POSITIVE_INFINITY : Double.NEGATIVE_INFINITY;
        return d>0 ? (min-hi)/d : (max-lo)/d;
    }

    static double time(AABB a, Vec3 d, AABB b) {
        double x=entry(a.minX,a.maxX,b.minX,b.maxX,d.x);
        double y=entry(a.minY,a.maxY,b.minY,b.maxY,d.y);
        double z=entry(a.minZ,a.maxZ,b.minZ,b.maxZ,d.z);
        double start=Math.max(y,Math.max(x,z));
        // O primeiro contato pela base ou pelo topo não é um choque frontal.
        if (start>1+EPS || (y>=-EPS && y>=Math.max(x,z)-EPS)) return Double.POSITIVE_INFINITY;
        double end=Math.min(-entry(a.minX,a.maxX,b.minX,b.maxX,-d.x),
                Math.min(-entry(a.minY,a.maxY,b.minY,b.maxY,-d.y),
                         -entry(a.minZ,a.maxZ,b.minZ,b.maxZ,-d.z)));
        if (end<=Math.max(0,start)+EPS) return Double.POSITIVE_INFINITY;
        return Math.clamp(start,0.0,1.0);
    }

    static boolean canStep(double rise,double dy,double stepHeight,boolean grounded) {
        return rise<=Math.max(0,dy)+EPS || (grounded && rise<=stepHeight+EPS);
    }

    public static Contact first(Player p,AABB box,Vec3 delta,Vec3 forward) {
        if (delta.horizontalDistanceSqr()<EPS*EPS || delta.dot(forward)<=0) return null;
        AABB area=box.expandTowards(delta).inflate(.001);
        double best=Double.POSITIVE_INFINITY;
        LivingEntity victim=null;
        for (var shape:p.level().getBlockCollisions(p,area)) {
            for (AABB part:shape.toAabbs()) {
                // Piso e teto ficam com a colisão vertical vanilla.
                if (part.maxY<=box.minY+EPS || part.minY>=box.maxY-EPS) continue;
                double t=approach(box,delta,forward,part);
                if (t>=best) continue;
                double rise=part.maxY-box.minY;
                // Um degrau só é transitável se a caixa inteira couber acima dele.
                if (canStep(rise,delta.y,p.maxUpStep(),p.onGround())) {
                    double past=Math.min(1,t+.001/delta.horizontalDistance());
                    AABB raised=box.move(delta.x*past,rise+EPS,delta.z*past);
                    if (p.level().noCollision(p,raised)) continue;
                }
                best=t;
            }
        }
        for (LivingEntity e:p.level().getEntitiesOfClass(LivingEntity.class,area)) {
            if (e==p || e.noPhysics || !e.isPickable() || !e.isPushable() || !e.isAlive() || e.isSpectator() || p.isAlliedTo(e)) continue;
            if (p instanceof ServerPlayer server) {
                if (!SkillEffects.canTarget(server,e)) continue;
            } else if (e instanceof net.minecraft.world.entity.decoration.ArmorStand
                    || e instanceof net.minecraft.world.entity.OwnableEntity pet && p.getUUID().equals(pet.getOwnerUUID())) continue;
            double t=approach(box,delta,forward,e.getBoundingBox());
            if (t+EPS<best) { best=t; victim=e; }
        }
        return best<=1 ? new Contact(best,victim) : null;
    }

    private static double approach(AABB box,Vec3 delta,Vec3 forward,AABB part) {
        Vec3 offset=part.getCenter().subtract(box.getCenter());
        if (box.intersects(part) && offset.dot(forward)<=0) return Double.POSITIVE_INFINITY;
        return time(box,delta,part);
    }
    private RamSweep() {}
}
