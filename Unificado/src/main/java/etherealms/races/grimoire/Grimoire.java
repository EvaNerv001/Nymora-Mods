package etherealms.races.grimoire;

import java.util.List;

/** Cada volume tem sua própria chave de progresso, escrita, capa e capítulos. */
public enum Grimoire {
    PROFANE("grimoire_profane", "demon", "Demoníaco", 0xff541929, List.of(
        new Chapter("História dos demônios", "Os primeiros pactos nasceram junto às fendas. Para atravessar o véu sem perder o caminho de volta, cada demônio confiava seu nome a uma testemunha do outro lado."),
        new Chapter("Alfabeto demoníaco", "Nos pactos, a escrita identifica quem chama e quem responde. O trecho que ensinava a traçar os sinais se perdeu. Restam os nomes dos contratos, traduzidos na margem."),
        new Chapter("Correntes Profanas", "O primeiro elo prende a vontade de quem chama. O último procura o alvo. Entre os dois, os antigos gravavam o nome daquilo que temiam libertar."),
        new Chapter("Portal Profano", "O círculo se acende antes da travessia. Quando a terra cede, a criatura sobe pelo centro. A última brasa se apaga assim que o véu volta a se fechar."),
        new Chapter("Diabrete Original", "Contrato Original\n\nEu te ofereço passagem e abrigo. Em troca, guarda meu nome enquanto eu caminhar entre mundos. Que o primeiro chamado nos encontre aliados.", "original", 0),
        new Chapter("Diabrete Cute", "Contrato Arcano\n\nAo pequeno guardião das centelhas concedo um lugar junto à minha chama. Se meu caminho escurecer, guia-me de volta pelo brilho do pacto.", "cute", 1),
        new Chapter("Shadow", "Contrato Abissal\n\nÀ sombra que ri entre os ossos confio meu rastro. Caminha atrás de mim, oculta meus passos e retorna quando a chama violeta se apagar.", "shadow", 2)
    ));

    public record Chapter(String title, String text, String contract, int page) {
        Chapter(String title, String text) { this(title, text, "", 0); }
    }
    public final String id, race, alphabet;
    public final int cover;
    public final List<Chapter> chapters;

    Grimoire(String id, String race, String alphabet, int cover, List<Chapter> chapters) {
        this.id = id;
        this.race = race;
        this.alphabet = alphabet;
        this.cover = cover;
        this.chapters = List.copyOf(chapters);
    }
}
