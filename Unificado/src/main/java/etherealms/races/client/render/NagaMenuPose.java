package etherealms.races.client.render;

import org.joml.Quaternionf;

/** Pose exclusiva do avatar da seleção racial. Nenhum estado da trilha do jogador. */
final class NagaMenuPose {
    private static GroundMotion.Trail rig;
    private static BbModel.Anim pose;

    static BbModel.Anim of(BbModel model) {
        // Apenas dimensões e juntas, nunca a trilha viva nem o solver do mundo.
        if (rig == null || rig.model != model) {
            rig = new GroundMotion.Trail(model);
            pose = BbModel.Anim.clip("", 0, false).race("naga");
            pose.joints = rig.joints;
        }
        double phase = net.minecraft.Util.getMillis() % 4800L * (2*Math.PI/4800);
        var parent = new Quaternionf();
        var frame = new Quaternionf();
        double x = 0, y = 12, z = 0, heading = 0;
        for (int i = 0; i < rig.count; i++) {
            double length = rig.body.length[i];
            // Primeiro osso vertical na cintura. Depois a linha central segue o raio ventral.
            // Ondulação baixa sem acumular deslocamento ou mudar o comprimento dos elos.
            double wave = .16 * (1 + Math.sin(phase - i*.47)) * Math.min(1, rig.body.radius[i]);
            double dy = i < 3 ? -length * Math.cos(i * .40) : rig.body.radius[i] + .09 + wave - y;
            dy = Math.clamp(dy, -length, length);
            double run = Math.sqrt(Math.max(0, length*length - dy*dy));
            if (i >= 3) {
                // Tangente à espiral no centro da corda, com curva limitada na saída da cintura.
                double target = Math.atan2(x, z) + Math.PI/2
                        - Math.atan2(.75 - run/2, Math.max(1, Math.hypot(x, z)));
                double turn = Math.atan2(Math.sin(target-heading), Math.cos(target-heading));
                double limit = i == 3 ? .29 : i == 4 ? .26 : .48;
                heading += Math.clamp(turn, -limit, limit);
            }
            // -Y segue a tangente. -Z (ventre) aponta para a projeção da gravidade.
            frame.rotationY((float)heading).rotateX((float)-Math.atan2(run, -dy));
            rig.local[i].set(parent).conjugate().mul(frame).normalize();
            parent.set(frame);
            x += run * Math.sin(heading);
            z += run * Math.cos(heading);
            y += dy;
        }
        return pose;
    }

    private NagaMenuPose() {}
}