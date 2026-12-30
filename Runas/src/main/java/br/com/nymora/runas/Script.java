package br.com.nymora.runas;

import java.util.Arrays;

/** Stable semantic IDs. The manuscript supplies the localized names and explanations. */
public final class Script {
    public static final int COUNT=6, ALL=(1<<COUNT)-1;
    public static final int[] CROSSING={0,1,2,3,4,5};
    private static final String[] FAIL={
        "O círculo ficou vazio. O que deve despertar primeiro?",
        "A chama escapou. Falta uma borda fechada na origem.",
        "A energia está presa, mas ainda não alcança a memória.",
        "O caminho existe. Nenhum reflexo respondeu do outro lado.",
        "O reflexo voltou. Falta alimentar a abertura.",
        "A passagem treme e se desfaz. Falta estabilizá-la."};
    enum Energy { REST, AWAKE, CONTAINED, LINKED, ANSWERED, OPEN, SEALED }
    record Transition(Energy source,Energy result,String absent){}
    private static final Transition[] STEPS={
        new Transition(Energy.REST,Energy.AWAKE,"Uma segunda centelha dispersou a corrente."),
        new Transition(Energy.AWAKE,Energy.CONTAINED,"Sem uma chama livre, o recipiente permanece vazio."),
        new Transition(Energy.CONTAINED,Energy.LINKED,"Sem uma origem estável, o vínculo perdeu o apoio."),
        new Transition(Energy.LINKED,Energy.ANSWERED,"Sem vínculo, o chamado voltou sem resposta."),
        new Transition(Energy.ANSWERED,Energy.OPEN,"Sem resposta, a abertura entrou em colapso."),
        new Transition(Energy.OPEN,Energy.SEALED,"O selo fechou o caminho antes da passagem.")};
    public record Result(int reached,boolean success,String note){}
    public static Result simulate(int[] sequence,int understood){
        int i=0;Energy energy=Energy.REST;
        for(int r:sequence){
            if(i>=COUNT||r<0||r>=COUNT||(understood&(1<<r))==0)
                return new Result(i,false,"A tinta ainda não guarda esse conhecimento.");
            Transition step=STEPS[r];
            if(energy!=step.source){
                if(r==4&&i<3)return new Result(i,false,"A abertura desabou. Não há caminho até uma memória.");
                if(r==4&&i==3)return new Result(i,false,"A passagem recua. Aguarde a resposta do destino.");
                return new Result(i,false,step.absent);
            }
            energy=step.result;i++;
        }
        return energy==Energy.SEALED?new Result(i,true,"O selo reteve o caminho. Travessia registrada."):new Result(i,false,FAIL[i]);
    }
    public static boolean canWrite(int understood,int[] registered){
        return understood==ALL&&Arrays.equals(registered,CROSSING);
    }
}
