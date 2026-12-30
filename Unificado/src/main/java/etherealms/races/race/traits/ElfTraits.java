package etherealms.races.race.traits;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;

/** Elfo: Harmonia Silvestre, Percepção Natural / Dependência Natural, Fragilidade Física. */
final class ElfTraits implements RacePassive {
    @Override public void tick(ServerPlayer p) {
        if (p.tickCount % 20 != 0) return;                       // ambiente reavaliado a cada 1 s
        var biome = p.level().getBiome(p.blockPosition());
        int green = Traits.scan(p, 6, 12, Traits::vegetation).size();
        // só folhas que nasceram em árvore (as colocadas por jogador são "persistent")
        boolean natural = p.level().dimension() == Level.OVERWORLD && green >= 12
            && Traits.scan(p, 6, 8, s -> s.is(BlockTags.LEAVES) && s.hasProperty(LeavesBlock.PERSISTENT) && !s.getValue(LeavesBlock.PERSISTENT)).size() >= 8
            && (biome.is(BiomeTags.IS_FOREST) || biome.is(BiomeTags.IS_JUNGLE) || biome.is(BiomeTags.IS_TAIGA));
        // degradado: sem nada verde e a céu aberto (minerar no subsolo não conta), ou fora do mundo normal sem plantas
        boolean barren = green == 0 && (p.level().dimension() != Level.OVERWORLD || p.level().canSeeSky(p.blockPosition().above()));
        int[] cnt = new int[9]; int best = -1;                                  // folha dominante em volta (guarda a última se não houver nenhuma)
        for (BlockPos lp : Traits.scan(p, 6, 40, st -> st.is(BlockTags.LEAVES))) { int k = etherealms.races.race.LeafKind.of(p.level().getBlockState(lp)); if (++cnt[k] > (best < 0 ? 0 : cnt[best])) best = k; }
        if (best >= 0) Traits.data(p).putInt("nym_leaf", best);
        Traits.data(p).putBoolean("nym_natural", natural);
        Traits.data(p).putBoolean("nym_barren", barren);
        Traits.status(p, "elf_natural", natural);
        Traits.status(p, "elf_barren", barren);
        if (barren || p.tickCount % 100 != 0) return;
        for (BlockPos pos : Traits.scan(p, 10, 10, s -> (s.getBlock() instanceof CropBlock c && c.isMaxAge(s)) || s.is(Blocks.SWEET_BERRY_BUSH)
                || s.is(Blocks.MELON) || s.is(Blocks.PUMPKIN) || s.is(Blocks.BROWN_MUSHROOM) || s.is(Blocks.RED_MUSHROOM) || s.is(Blocks.SUGAR_CANE)))
            Traits.sense(p, ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5);
    }
    @Override public float outgoing(ServerPlayer p, LivingEntity t, DamageSource s, float a) {
        // Harmonia Silvestre: só flecha disparada por arco (besta, tridente e habilidades ficam de fora)
        if (!Traits.skillDamage && Traits.data(p).getBoolean("nym_natural") && s.getDirectEntity() instanceof AbstractArrow arrow
                && arrow.getWeaponItem() != null && arrow.getWeaponItem().getItem() instanceof BowItem) return a * 1.20F;
        if (!Traits.arcane(s)) return a;
        return Traits.data(p).getBoolean("nym_barren") ? a * 0.85F : a;
    }
    @Override public float incoming(ServerPlayer p, DamageSource s, float a) { return Traits.physical(s) ? a * 1.12F : a; }
}
