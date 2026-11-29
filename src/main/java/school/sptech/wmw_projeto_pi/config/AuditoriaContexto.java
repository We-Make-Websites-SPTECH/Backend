package school.sptech.wmw_projeto_pi.config;

public final class AuditoriaContexto {
    private static final ThreadLocal<DadosContexto> ATUAL = new ThreadLocal<>();

    private AuditoriaContexto() {
    }

    public static void definir(DadosContexto dados) {
        ATUAL.set(dados);
    }

    public static DadosContexto atual() {
        return ATUAL.get();
    }

    public static void limpar() {
        ATUAL.remove();
    }

    public record DadosContexto(Integer usuarioId, String usuarioNome, String usuarioEmail) {
    }
}
