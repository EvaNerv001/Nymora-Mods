package etherealms.races.mixin;

import etherealms.races.entity.ImpProgress;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Pseudo
@Mixin(targets="br.com.nymora.runas.client.Codex$Entry",remap=false)
public abstract class ProfaneNamesMixin {
    @ModifyVariable(method="<init>",at=@At(value="CTOR_HEAD",args="enforce=POST_DELEGATE",unsafe=true),argsOnly=true,ordinal=0,require=0)
    private String races$title(String value){return value==null?null:ImpProgress.contractTitle(value);}
    @ModifyVariable(method="<init>",at=@At(value="CTOR_HEAD",args="enforce=POST_DELEGATE",unsafe=true),argsOnly=true,ordinal=1,require=0)
    private String races$story(String value){return value==null?null:ImpProgress.contractTitle(value);}
}
