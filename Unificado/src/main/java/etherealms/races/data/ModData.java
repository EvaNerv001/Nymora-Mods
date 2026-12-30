package etherealms.races.data;
import etherealms.races.EtherealmsRaces;

import com.mojang.serialization.Codec;
import java.util.function.Supplier;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Dados do jogador (salvos com ele, mantidos na morte), todos sincronizados com o cliente.
 * ids no jogo: etherealms_races:customization · etherealms_races:profile · etherealms_races:signature
 * (o mod de Economia/Cartão de ID lê esses três por esse id, se este mod estiver instalado).
 */
public final class ModData {
    private static final DeferredRegister<AttachmentType<?>> REG = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, EtherealmsRaces.ID);
    // Derived on the server. Only the visible state is sent to tracking clients.
    public static final Supplier<AttachmentType<Long>> LUTE_POSE = REG.register("lute_pose", () ->
        AttachmentType.builder(() -> 0L).sync(net.minecraft.network.codec.ByteBufCodecs.VAR_LONG).build());

    /** Raça + aparência. Raça vazia = personagem ainda não criado. */
    public static final Supplier<AttachmentType<Customization.Data>> CUSTOM = REG.register("customization", () ->
        AttachmentType.builder(() -> Customization.Data.DEFAULT)
            .serialize(Customization.Data.CODEC)
            .sync(Customization.Data.STREAM_CODEC)
            .copyOnDeath()
            .build());
    /** Kitsune: estado das nove caudas = (tick de início << 2) | estado (0 NINE_TAILS, 1 FOLDING, 2 ONE_TAIL, 3 UNFOLDING). Sincronizado a todos; o servidor valida. */
    public static final Supplier<AttachmentType<Long>> TAILS = REG.register("kitsune_tails", () ->
        AttachmentType.builder(() -> 0L)
            .serialize(com.mojang.serialization.Codec.LONG)
            .sync(net.minecraft.network.codec.ByteBufCodecs.VAR_LONG)
            .copyOnDeath()
            .build());
    /** Nome, idade, profissão, história e rank. */
    public static final Supplier<AttachmentType<Profile>> PROFILE = REG.register("profile", () ->
        AttachmentType.builder(() -> Profile.EMPTY)
            .serialize(Profile.CODEC)
            .sync(Profile.STREAM_CODEC)
            .copyOnDeath()
            .build());
    /** Assinatura desenhada (Base64, ver Signature). */
    public static final Supplier<AttachmentType<String>> SIGNATURE = REG.register("signature", () ->
        AttachmentType.builder(() -> "")
            .serialize(Codec.STRING)
            .sync(net.minecraft.network.codec.ByteBufCodecs.stringUtf8(Signature.MAX_TEXT))
            .copyOnDeath()
            .build());

    /** Já criou o personagem? (= tem raça escolhida) */
    public static boolean created(Player p) { return p != null && p.hasData(CUSTOM) && !p.getData(CUSTOM).race().isEmpty(); }
    /** Raça do jogador (\"\" = nenhuma). Funciona no cliente e no servidor. */
    public static String race(Player p) { return p != null && p.hasData(CUSTOM) ? p.getData(CUSTOM).race() : ""; }

    public static void register(IEventBus bus) { REG.register(bus); }
    private ModData() {}
}
