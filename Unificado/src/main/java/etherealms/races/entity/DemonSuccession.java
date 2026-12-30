package etherealms.races.entity;

import etherealms.races.EtherealmsRaces;
import etherealms.races.data.ModData;
import etherealms.races.race.SkillEffects;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = EtherealmsRaces.ID)
public final class DemonSuccession {
    public static final int WRITE=1, DRAWN=2, BOOK=3, AWAKEN=4, MANIFEST=5;
    public static final int STROKES=320, LENGTH=360, QUICK=30;
    private static final ResourceLocation TOOL=ResourceLocation.fromNamespaceAndPath("nymora_runas","cinzel");
    private static final Map<UUID,UnholyPortalEntity> circles=new HashMap<>();

    private static boolean is(ItemStack stack,ResourceLocation id) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(id);
    }
    public static boolean tools(Player p) {
        return writingPair(p.getMainHandItem(),p.getOffhandItem());
    }
    public static boolean writingPair(ItemStack chisel,ItemStack book) {
        return is(chisel,TOOL) && is(book,ProfaneContracts.BOOK);
    }
    private static boolean eligible(ServerPlayer p) {
        return p.isAlive() && !p.isSpectator() && "demon".equals(ModData.race(p))
            && ProfaneContracts.installed() && !ImpProgress.pact(p) && !ImpProgress.read(p).getBoolean("shadowSuccession");
    }
    public static boolean active(ServerPlayer p) {
        var e=circles.get(p.getUUID());
        return e!=null && !e.isRemoved() && e.level()==p.level();
    }
    private static void hint(ServerPlayer p,String text) {
        p.displayClientMessage(Component.literal(text),true);
    }
    // Coordenadas comuns ao piso, ao desenho e aos efeitos das velas.
    public static final java.util.List<BlockPos> SOCKETS=java.util.List.of(
        new BlockPos(0,0,2),new BlockPos(2,0,1),new BlockPos(2,0,-1),
        new BlockPos(0,0,-2),new BlockPos(-2,0,-1),new BlockPos(-2,0,1));
    private static boolean floor(ServerLevel level,BlockPos center,int phase) {
        for(int x=-2;x<=2;x++) for(int z=-2;z<=2;z++) {
            BlockPos at=center.offset(x,0,z);
            if(!level.hasChunkAt(at) || !level.getWorldBorder().isWithinBounds(at)
                || !level.getBlockState(at.below()).isFaceSturdy(level,at.below(),Direction.UP)
                || !level.isEmptyBlock(at.above()) || !level.isEmptyBlock(at.above(2))) return false;
            if(phase==WRITE || !SOCKETS.contains(new BlockPos(x,0,z))) {
                if(!level.isEmptyBlock(at)) return false;
                continue;
            }
            var block=level.getBlockState(at);
            if(phase==DRAWN && block.isAir()) continue;
            if(!(block.getBlock() instanceof CandleBlock) || block.getValue(CandleBlock.CANDLES)!=1
                || !level.getFluidState(at).isEmpty()) return false;
            if(phase>=BOOK && block.getValue(CandleBlock.LIT)!=(phase==AWAKEN)) return false;
        }
        return true;
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void interact(PlayerInteractEvent.RightClickBlock event) {
        if(event.getHand()!=InteractionHand.MAIN_HAND || event.getFace()!=Direction.UP) return;
        Player actor=event.getEntity();
        if(!ProfaneContracts.installed() || !"demon".equals(ModData.race(actor))) return;
        BlockPos at=event.getPos().above();
        boolean write=tools(actor);
        if(!write && !actor.getMainHandItem().isEmpty() && !is(actor.getMainHandItem(),ProfaneContracts.BOOK)) return;
        if(!write && actor.level().getEntitiesOfClass(UnholyPortalEntity.class,new AABB(at),
            e->e.phase()>=DRAWN && e.phase()<=BOOK && e.blockPosition().equals(at) && e.caster()==actor.getId()).isEmpty()) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(actor.level().isClientSide));
        if(!(actor instanceof ServerPlayer p)) {
            if(write) actor.startUsingItem(InteractionHand.MAIN_HAND);
            return;
        }
        var level=p.serverLevel();
        if(!eligible(p) || p.distanceToSqr(Vec3.atBottomCenterOf(at))>25 || !level.mayInteract(p,at)
            || !p.mayUseItemAt(at,Direction.UP,p.getMainHandItem())) return;
        if(write) {
            if(p.isShiftKeyDown() || !p.onGround() || p.isPassenger() || Math.abs(p.getY()-at.getY())>.1)return;
            if(active(p) || ImpProgress.read(p).contains("ritualBook")) return;
            if((ProfaneContracts.pages(p.getOffhandItem())&1)==0) { hint(p,"Restaure o Contrato Arcano no Grimório Profano."); return; }
            ImpProgress.learnContracts(p,ProfaneContracts.pages(p.getOffhandItem()));
            if(ImpBond.has(p) || SkillEffects.hasImpPortal(p.getUUID())) { hint(p,"Desinvoque seu companheiro com X antes de demarcar."); return; }
            if(!floor(level,at,WRITE) || !level.getEntitiesOfClass(UnholyPortalEntity.class,new AABB(at).inflate(2.49)).isEmpty()) {
                hint(p,"Escolha um piso plano de 5×5 com espaço livre."); return;
            }
            var e=ModEntities.PORTAL.get().create(level);
            if(e==null)return;
            e.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,p.getZ()<at.getZ()+.5?180F:0F,0);
            e.start(p,false);
            e.phase(WRITE);
            if(!level.addFreshEntity(e))return;
            circles.put(p.getUUID(),e);
            p.startUsingItem(InteractionHand.MAIN_HAND);
            return;
        }
        var e=circles.get(p.getUUID());
        if(e==null || !active(p) || !e.blockPosition().equals(at))return;
        if(p.isShiftKeyDown() && p.getMainHandItem().isEmpty()) { abort(e,p); return; }
        if(e.phase()==DRAWN) {
            var book=p.getMainHandItem();
            if(!is(book,ProfaneContracts.BOOK) || book.getCount()!=1 || (ProfaneContracts.pages(book)&1)==0
                    || !floor(level,at,BOOK)) {
                hint(p,"Coloque as seis velas apagadas e use o Grimório Profano no centro."); return;
            }
            ImpProgress.learnContracts(p,ProfaneContracts.pages(book));
            var data=ImpProgress.read(p);
            if(data.contains("ritualBook"))return;
            data.put("ritualBook",book.save(p.registryAccess()));
            ImpProgress.write(p,data);
            p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            e.phase(BOOK);
            hint(p,"Acenda as seis velas e toque o selo com a mão vazia.");
        } else if(e.phase()==BOOK && p.getMainHandItem().isEmpty()) {
            Vec3 landing=e.position().add(0,0,e.getYRot()==0?1:-1);
            if(!level.noCollision(new AABB(landing.x-.3,landing.y,landing.z-.3,landing.x+.3,landing.y+1.3,landing.z+.3))
                    || p.distanceToSqr(landing)<.81 || !floor(level,at,AWAKEN) || p.distanceToSqr(e)<2.25 || p.distanceToSqr(e)>16) {
                hint(p,"Acenda as seis velas e fique a 1,5–4 blocos do centro."); return;
            }
            e.phase(AWAKEN);
        }
    }

    private static void refund(ServerPlayer p) {
        var data=ImpProgress.read(p);
        if(!data.contains("ritualBook") || !p.isAlive()) return;
        ItemStack.parse(p.registryAccess(),data.getCompound("ritualBook")).ifPresent(book->{
            data.remove("ritualBook");
            ImpProgress.write(p,data);
            p.getInventory().placeItemBackInInventory(book);
        });
    }
    private static void abort(UnholyPortalEntity e,ServerPlayer p) {
        if(!circles.values().remove(e)) { e.discard();return; }
        e.discard();
        if(p!=null) {
            if(e.phase()==WRITE && tools(p))p.stopUsingItem();
            refund(p);
            hint(p,"Ritual interrompido.");
        }
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if(event.getEntity() instanceof ServerPlayer p) {
            var e=circles.remove(p.getUUID());
            if(e!=null)e.discard();
        }
    }
    @SubscribeEvent public static void stop(ServerStoppedEvent event) { circles.clear(); }
    @SubscribeEvent public static void recover(PlayerTickEvent.Post event) {
        if(!(event.getEntity() instanceof ServerPlayer p) || p.tickCount%20!=1 || !ProfaneContracts.installed())return;
        if(!active(p)) {
            var old=circles.remove(p.getUUID());
            if(old!=null)old.discard();
            refund(p);
            if(tools(p) && eligible(p) && (ProfaneContracts.pages(p.getOffhandItem())&1)!=0)
                hint(p,"Demarcar Ritual de Sucessão • Segure o botão direito sobre o piso");
        }
    }

    private static void chime(ServerLevel level,UnholyPortalEntity e,String cue,float pitch) {
        BuiltInRegistries.SOUND_EVENT.getOptional(ResourceLocation.fromNamespaceAndPath("nymora_runas",cue))
            .ifPresent(sound->level.playSound(null,e.blockPosition(),sound,SoundSource.BLOCKS,.42F,pitch));
    }

    static void tick(UnholyPortalEntity e,ServerLevel level,UUID id) {
        ServerPlayer p=level.getServer().getPlayerList().getPlayer(id);
        int phase=e.phase(), t=(int)e.age(0);
        boolean fast=phase==MANIFEST;
        if(p==null || !p.isAlive() || p.isSpectator() || p.serverLevel()!=level || p.getId()!=e.caster()
                || !"demon".equals(ModData.race(p)) || ImpBond.has(p) || !ProfaneContracts.installed()) {
            if(fast)e.discard(); else abort(e,p);
            return;
        }
        if(fast) {
            if(!ImpProgress.pact(p) || ImpProgress.selected(p)!=1) { e.discard();return; }
            if(t==1)chime(level,e,"seal",1.12F);
            if(t>=QUICK)finish(e,p,false);
            return;
        }
        if(circles.get(id)!=e || !eligible(p) || p.distanceToSqr(e)>64 || t>6000 || p.hurtTime>0
            || phase>=BOOK && !ImpProgress.read(p).contains("ritualBook")
            || phase==AWAKEN && (p.isShiftKeyDown() || p.distanceToSqr(e)>20 || p.distanceToSqr(e)<1.44)
            || (t%5==0 || t>=LENGTH && phase==AWAKEN) && !floor(level,e.blockPosition(),
                phase==BOOK?DRAWN:phase)) {
            abort(e,p); return;
        }
        if(phase==WRITE) {
            if(!p.isUsingItem() || p.isShiftKeyDown() || p.isPassenger() || !p.onGround() || !tools(p) || (ProfaneContracts.pages(p.getOffhandItem())&1)==0
                    || p.distanceToSqr(e)>25) { abort(e,p);return; }
            if(t>=40 && t<290 && t%26==15)chime(level,e,"stroke",.84F+.025F*(t/26));
            if(t>=STROKES) {
                if(!floor(level,e.blockPosition(),WRITE)) { abort(e,p);return; }
                chime(level,e,"ink_end",.88F);
                e.phase(DRAWN);
                p.stopUsingItem();
                hint(p,"Coloque uma vela em cada marca. Use o grimório no centro.");
            }
        }
        if(phase!=AWAKEN)return;
        if(t==100 || t==105 || t==112 || t==122 || t==134)chime(level,e,"page",1.24F-(t-100)*.014F);
        if(t==42)chime(level,e,"gather",.72F);
        if(t==146)chime(level,e,"seal",.73F);
        if(t==175)chime(level,e,"resonance",.67F);
        if(t==209 || t==237)chime(level,e,"touch",t==209?1.1F:.82F);
        if(t==310)chime(level,e,"close",.83F);
        if(t==315)chime(level,e,"rise",.85F);
        var cue=switch(t){
            case 1, 51, 164, 186 -> SoundEvents.WARDEN_HEARTBEAT;
            case 79 -> SoundEvents.ENCHANTMENT_TABLE_USE;
            case 197 -> SoundEvents.SCULK_CATALYST_BLOOM;
            case 250 -> SoundEvents.BAT_TAKEOFF;
            case 276 -> SoundEvents.WOOL_STEP;
            case 327 -> SoundEvents.AMETHYST_BLOCK_CHIME;
            default -> null;
        };
        if(cue!=null)level.playSound(null,e.blockPosition(),cue,SoundSource.PLAYERS,.62F,t<200?.63F:1.18F);
        if(t>=LENGTH)finish(e,p,true);
    }

    private static void finish(UnholyPortalEntity e,ServerPlayer p,boolean ritual) {
        ServerLevel level=p.serverLevel();
        double dz=ritual?(e.getYRot()==0?1:-1):0;
        Vec3 at=e.position().add(0,0,dz);
        var cute=ModEntities.SUMMON.get().create(level);
        if(cute==null) { if(ritual)abort(e,p);else e.discard();return; }
        float yaw=(float)Math.toDegrees(Math.atan2(at.x-p.getX(),p.getZ()-at.z));
        cute.moveTo(at.x,at.y,at.z,yaw,0);
        cute.setYBodyRot(yaw);cute.setYHeadRot(yaw);
        cute.start(p.getUUID());
        cute.skipEmerge();
        if(!level.noCollision(cute,cute.getBoundingBox()) || ImpBond.has(p) || !level.addFreshEntity(cute)) {
            if(ritual)abort(e,p);else e.discard();
            return;
        }
        if(ritual) {
            ImpProgress.seal(p);
            circles.remove(p.getUUID());
            hint(p,"Pacto firmado com Marvin.");
        }
        cute.refresh(p,true);
        ImpBond.bind(p,cute);
        e.discard();
    }

    private DemonSuccession() {}
}
