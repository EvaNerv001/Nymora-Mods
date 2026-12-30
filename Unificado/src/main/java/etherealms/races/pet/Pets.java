package etherealms.races.pet;

import etherealms.races.data.ModData;
import etherealms.races.entity.ForestAuraEntity;
import etherealms.races.entity.ImpBond;
import etherealms.races.network.PhantomFxPacket;
import etherealms.races.race.PhantomReflex;
import etherealms.races.entity.UnholySummonEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import java.util.*;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * REGISTRO das criaturas interativas (menu radial da tecla V): o CENTRO da roda mostra o modelo da criatura e as FATIAS são as AÇÕES dela.
 * Nova Skill com bichinho: Pets.register(new Pets.Pet(id, nome, subtítulo, skill, tipo de modelo, available, ações...)).
 *   tipo de modelo: "imp" | "fox" | "fairy" (desenhado em client.render.PetPreview; para um novo, acrescente um case lá);
 *   Action: id, nome (pode depender do jogador), descrição curta, ícone (ver PetWheelScreen.ICONS), run (SÓ servidor).
 *   available roda nos dois lados (cliente mostra, servidor revalida).
 */
public final class Pets {
    public record Action(String id, Function<Player, String> name, String desc, String icon, Consumer<ServerPlayer> run) {}
    public record Pet(String id, String name, String sub, String skill, String kind, Predicate<Player> available, List<Action> actions) {}
    private static final List<Pet> ALL = new ArrayList<>();
    private static final Map<UUID, Long> LAST = new HashMap<>();
    public static void register(Pet p) { ALL.removeIf(x -> x.id().equals(p.id())); ALL.add(p); }
    public static List<Pet> all() { return Collections.unmodifiableList(ALL); }
    public static Pet get(String id) { for (Pet p : ALL) if (p.id().equals(id)) return p; return null; }

    /** Servidor: valida (criatura disponível e do jogador), impede toque repetido (0,75 s) e executa a ação. */
    public static void run(ServerPlayer sp, String petId, String actionId) {
        Pet p = get(petId);
        if (p == null || !p.available().test(sp)) { sp.displayClientMessage(Component.literal("§cEssa criatura não está disponível"), true); return; }
        long now = sp.level().getGameTime(); Long l = LAST.get(sp.getUUID());
        boolean cute = petId.equals("imp");
        if (l != null && (!cute || now >= l) && now - l < 15) return;
        for (Action a : p.actions()) if (a.id().equals(actionId)) {
            if (!cute) LAST.put(sp.getUUID(), now);
            a.run().accept(sp);
            return;
        }
    }
    private static List<UnholySummonEntity> imps(Player p) { return p.level().getEntitiesOfClass(UnholySummonEntity.class, p.getBoundingBox().inflate(96), e -> e.isAlive() && p.getUUID().equals(e.ownerId())); }
    private static boolean hasImp(Player p, int skin) { for (UnholySummonEntity i : imps(p)) if (i.skin() == skin) return true; return false; }
    private static void cuteAct(ServerPlayer sp, int act) {
        UnholySummonEntity cute = ImpBond.find(sp);
        if (cute != null && cute.skin() == 1 && cute.interact(sp, act))
            LAST.put(sp.getUUID(), sp.level().getGameTime());
    }
    private static void impAct(ServerPlayer sp, int act) { UnholySummonEntity i = ImpBond.find(sp); if (i != null) i.interact(sp, act); }
    private static List<ForestAuraEntity> fairies(Player p) {
        return p.level().getEntitiesOfClass(ForestAuraEntity.class, p.getBoundingBox().inflate(64), a -> a.isCaster() && a.fairyOn() && a.owner() != null && a.owner().getUUID().equals(p.getUUID()));
    }
    /** A raposa do Reflexo Fantasma (X) que já está no mundo: a roda NUNCA cria outra. */
    private static boolean foxOut(Player p) { return p.level().isClientSide ? etherealms.races.client.render.PhantomReflexFx.hasFox(p.getId()) : PhantomReflex.active(p.getUUID()); }

    static {
        register(new Pet("imp_original", "Varkhan", "Familiar infernal", "unholy_portal", "imp", p -> hasImp(p, 0), List.of(
            new Action("bump", p -> "Cumprimentar", "Bater os punhos com Varkhan", "bump", sp -> impAct(sp, UnholySummonEntity.ACT_BUMP)),
            new Action("pet", p -> "Acariciar", "Fazer carinho em Varkhan", "pet", sp -> impAct(sp, 0)),
            new Action("play", p -> "Brincar juntos", "Brincar com Varkhan", "play", sp -> impAct(sp, 1)),
            new Action("scare", p -> "Assustar", "Uma pequena travessura", "scare", sp -> impAct(sp, 2)),
            new Action("challenge", p -> "Desafiar", "Postura de combate: venha!", "challenge", sp -> impAct(sp, UnholySummonEntity.ACT_CHALLENGE)),
            new Action("cheer", p -> "Comemorar juntos", "Pular e comemorar com Varkhan", "cheer", sp -> impAct(sp, UnholySummonEntity.ACT_CHEER)))));
        register(new Pet("imp", "Marvin", "Familiar infernal", "unholy_portal", "imp", p -> hasImp(p, 1), List.of(
            new Action("interact", p -> "Acariciar", "Intera\u00e7\u00e3o exclusiva de Marvin", "pet", sp -> cuteAct(sp,0)),
            new Action("play", p -> "Brincar", "Saltos e giros", "play", sp -> cuteAct(sp, UnholySummonEntity.ACT_PLAY)),
            new Action("paw", p -> "Dar a patinha", "Pedir a patinha", "bump", sp -> cuteAct(sp, UnholySummonEntity.ACT_PAW)),
            new Action("tickle", p -> "C\u00f3cegas", "Fazer c\u00f3cegas", "cheer", sp -> cuteAct(sp, UnholySummonEntity.ACT_TICKLE)))));
        register(new Pet("imp_shadow", "Noxhar", "Familiar infernal", "unholy_portal", "imp", p -> hasImp(p, 2), List.of(
            new Action("intimidate", p -> "Intimidar", "Rosnado amea\u00e7ador", "challenge", sp -> impAct(sp,UnholySummonEntity.ACT_INTIMIDATE)),
            new Action("pet", p -> "Acariciar", "Acariciar Noxhar", "pet", sp -> impAct(sp,0)),
            new Action("touch", p -> "Toque", "Chamar a aten\u00e7\u00e3o de Noxhar", "bump", sp -> impAct(sp,UnholySummonEntity.ACT_TOUCH)))));
        register(new Pet("fairy", "Fadinha", "Bênção da Floresta", "forest_blessing", "fairy", p -> !fairies(p).isEmpty(), List.of(
            new Action("cheer", p -> "Alegrar", "Ela voa feliz ao seu redor", "play", sp -> { for (ForestAuraEntity a : fairies(sp)) { a.excite(); return; } }))));
        // ABA DA KITSUNE: a fatia de CIMA é exclusiva da animação de recolher/libertar as nove caudas; a de baixo é o carinho na Mini Kitsune (só se ela estiver fora)
        register(new Pet("mini_kitsune", "Kitsune", "Caudas e Mini Kitsune", "phantom_reflex", "fox", p -> "kitsune".equals(ModData.race(p)), List.of(
            new Action("tails", etherealms.races.race.KitsuneTails::label, "Recolhe as nove caudas em uma só (ou as liberta)", "recall", etherealms.races.race.KitsuneTails::toggle),
            new Action("pet", p -> "Acariciar", "Carinho na Mini Kitsune (precisa estar fora)", "pet", sp -> { if (PhantomReflex.active(sp.getUUID())) KitsuneInteraction.run(sp, "pet"); else sp.displayClientMessage(Component.literal("§7A Mini Kitsune não está fora"), true); }))));
    }
    private Pets() {}
}
