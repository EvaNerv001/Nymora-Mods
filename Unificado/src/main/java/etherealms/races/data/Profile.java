package etherealms.races.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Arrays;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Ficha do personagem (parte de RP): nome, idade e profissão. A raça e a aparência ficam em Customization.Data. */
public record Profile(String name, int age, String job, String bio, String rank) {
    public static final int NAME_MAX = 24, AGE_DEFAULT = 25, BIO_MAX = 600, RANK_MAX = 8;
    public static final String RANK_DEFAULT = "F";   // rank inicial (sistema de rank futuro: troque aqui)
    // ===== EDITE AQUI: profissões (ids; nomes/textos no lang: etherealms.jobname.<id> / job.<id>.desc / jobdo / jobfit) =====
    public static final String[] JOBS = {"adventurer", "scholar", "warrior", "mage", "guardian",
                                         "hunter", "blacksmith", "merchant", "healer", "bard"};
    public static final Profile EMPTY = new Profile("", AGE_DEFAULT, "", "", RANK_DEFAULT);

    public static final Codec<Profile> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.STRING.optionalFieldOf("name", "").forGetter(Profile::name),
        Codec.INT.optionalFieldOf("age", AGE_DEFAULT).forGetter(Profile::age),
        Codec.STRING.optionalFieldOf("job", "").forGetter(Profile::job),
        Codec.STRING.optionalFieldOf("bio", "").forGetter(Profile::bio),
        Codec.STRING.optionalFieldOf("rank", RANK_DEFAULT).forGetter(Profile::rank)).apply(i, Profile::new));
    public static final StreamCodec<ByteBuf, Profile> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.stringUtf8(NAME_MAX), Profile::name,
        ByteBufCodecs.VAR_INT, Profile::age,
        ByteBufCodecs.stringUtf8(16), Profile::job,
        ByteBufCodecs.stringUtf8(BIO_MAX * 4), Profile::bio,
        ByteBufCodecs.stringUtf8(RANK_MAX * 4), Profile::rank,
        Profile::new);

    /** Nome: pelo menos 2 letras, até NAME_MAX caracteres, sem caracteres de controle e sem espaços nas pontas. */
    public static boolean validName(String s) {
        return s.length() <= NAME_MAX && s.equals(s.trim()) && s.codePoints().noneMatch(Character::isISOControl)
            && s.codePoints().filter(Character::isLetter).count() >= 2;
    }
    /** Validação do servidor. */
    public boolean valid() { return validName(name) && age >= 1 && age <= 200 && Arrays.asList(JOBS).contains(job)
        && bio.length() <= BIO_MAX && bio.codePoints().noneMatch(Character::isISOControl) && !rank.isEmpty() && rank.length() <= RANK_MAX; }
}
