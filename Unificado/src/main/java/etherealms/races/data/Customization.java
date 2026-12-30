package etherealms.races.data;
import etherealms.races.race.Races;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Personalização do personagem + paletas rápidas (qualquer cor RGB também vale: vem do campo Hex). */
public final class Customization {
    public static final int[] SKIN = {0xFFFBE0C8, 0xFFF1C27D, 0xFFE0AC69, 0xFFC68642, 0xFF8D5524, 0xFF5C3A21, 0xFFE8A64C, 0xFFB9B9B9, 0xFF6B6B6B, 0xFF3A3A3A};
    public static final int[] HAIR = {0xFF1A1A1A, 0xFF4A2C17, 0xFF8B5A2B, 0xFFE6C27A, 0xFFB5382C, 0xFFD9D9D9, 0xFF3B5BDB, 0xFF7C3AED, 0xFF2FA866, 0xFFE86AB0};
    public static final int[] EYES = {0xFF7CE04A, 0xFFE6B422, 0xFF4AA3E0, 0xFFA06BE8, 0xFFE0504A, 0xFF3FD1C4, 0xFFE8E8E8, 0xFF8B5A2B};
    public static final int[] HORN = {0xFFB5382C, 0xFF2B2B33, 0xFFE6E0C8, 0xFFD9B44A, 0xFF3B5BDB, 0xFF7C3AED, 0xFF2FA866, 0xFFE86AB0, 0xFF6B6B6B, 0xFFF08A30};   // cor do chifre (Oni)
    public static final int[] SCALE = {0xFFB5382C, 0xFFD9742A, 0xFFD9B44A, 0xFF2FA866, 0xFF2FA8A0, 0xFF3B5BDB, 0xFF7C3AED, 0xFFE86AB0, 0xFFB9B9B9, 0xFF3A3A3A};   // cor das escamas do Draconato
    public static final int TAILS = 5;   // rabo: 0 nenhum, 1..4 = variante (nas raças de modelo por estilo, o rabo acompanha o estilo 1..4 do Demônio)

    /** gender 0 masc/1 fem | cores ARGB | tail rabo | style cabelo 0 careca/1 curto/2 longo | ears 0 sem/1 normais/2 grandes | race = id da raça (Races.java; "" = personagem ainda não criado) */
    public record Data(int gender, int skin, int hair, int tail, int eyes, int style, int ears, String race, boolean modSkin, int horn) {
        public static final Data DEFAULT = new Data(0, SKIN[1], HAIR[0], 1, EYES[0], 1, 1, "", true, HORN[0]);
        public static final Codec<Data> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("gender").forGetter(Data::gender),
            Codec.INT.fieldOf("skin").forGetter(Data::skin),
            Codec.INT.fieldOf("hair").forGetter(Data::hair),
            Codec.INT.optionalFieldOf("tail", 1).forGetter(Data::tail),
            Codec.INT.optionalFieldOf("eyes", EYES[0]).forGetter(Data::eyes),
            Codec.INT.optionalFieldOf("style", 1).forGetter(Data::style),
            Codec.INT.optionalFieldOf("ears", 1).forGetter(Data::ears),
            Codec.STRING.optionalFieldOf("race", "").forGetter(Data::race),
            Codec.BOOL.optionalFieldOf("modskin", true).forGetter(Data::modSkin),
            Codec.INT.optionalFieldOf("horn", HORN[0]).forGetter(Data::horn)).apply(i, Data::new));
        public static final StreamCodec<ByteBuf, Data> STREAM_CODEC = StreamCodec.of(
            (b, d) -> { VarInt.write(b, d.gender); VarInt.write(b, d.skin); VarInt.write(b, d.hair); VarInt.write(b, d.tail);
                        VarInt.write(b, d.eyes); VarInt.write(b, d.style); VarInt.write(b, d.ears); ByteBufCodecs.stringUtf8(32).encode(b, d.race); b.writeBoolean(d.modSkin); VarInt.write(b, d.horn); },
            b -> new Data(VarInt.read(b), VarInt.read(b), VarInt.read(b), VarInt.read(b), VarInt.read(b), VarInt.read(b), VarInt.read(b), ByteBufCodecs.stringUtf8(32).decode(b), b.readBoolean(), VarInt.read(b)));

        public Data withRace(String r) { return new Data(gender, skin, hair, tail, eyes, style, ears, r, modSkin, horn); }

        /** Validação do servidor: cores opacas quaisquer (hex livre) e opções dentro do limite. */
        public boolean valid() {
            return (gender == 0 || gender == 1) && opaque(skin) && opaque(hair) && opaque(eyes) && opaque(horn)
                && tail >= 0 && tail < TAILS && style >= 0 && style < 7 && ears >= 0 && ears < 7
                && race.length() <= 32 && (race.isEmpty() || Races.known(race));   // raça tem que existir na lista do mod (Races.java)
        }
        private static boolean opaque(int c) { return (c >>> 24) == 0xFF; }
    }
    private Customization() {}
}
