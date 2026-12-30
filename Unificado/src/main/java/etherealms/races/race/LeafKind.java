package etherealms.races.race;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Tipo de folha do elfo: vem da árvore ao redor (carvalho, cerejeira...). Usado pelas folhas da Bênção (Z) e das Flechas Astrais (X). */
public final class LeafKind {
    /** Cores (RGB) por tipo: 0 carvalho, 1 pinheiro, 2 bétula, 3 selva, 4 acácia, 5 carvalho escuro, 6 cerejeira, 7 azaleia, 8 mangue. */
    private static final int[] RGB = { 0x7CDC4A, 0x2E9C86, 0xDDE84A, 0x18D84F, 0xB8E02A, 0x2F7A1F, 0xFF8FC8, 0xC86BE8, 0x3FA864 };
    public static int of(BlockState s) {
        var b = s.getBlock();
        if (b == Blocks.SPRUCE_LEAVES) return 1;
        if (b == Blocks.BIRCH_LEAVES) return 2;
        if (b == Blocks.JUNGLE_LEAVES) return 3;
        if (b == Blocks.ACACIA_LEAVES) return 4;
        if (b == Blocks.DARK_OAK_LEAVES) return 5;
        if (b == Blocks.CHERRY_LEAVES) return 6;
        if (b == Blocks.AZALEA_LEAVES || b == Blocks.FLOWERING_AZALEA_LEAVES) return 7;
        if (b == Blocks.MANGROVE_LEAVES) return 8;
        return 0;
    }
    public static int rgb(int kind) { return RGB[Math.floorMod(kind, RGB.length)]; }
    private LeafKind() {}
}
