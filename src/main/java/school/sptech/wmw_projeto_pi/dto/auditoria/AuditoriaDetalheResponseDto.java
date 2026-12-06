package school.sptech.wmw_projeto_pi.dto.auditoria;

import school.sptech.wmw_projeto_pi.enums.AcaoAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.CategoriaAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.OrigemAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.ResultadoAuditoriaEnum;

import java.time.LocalDateTime;

public class AuditoriaDetalheResponseDto {
    private Long id;
    private LocalDateTime dataHora;
    private String usuarioNome;
    private CategoriaAuditoriaEnum categoria;
    private AcaoAuditoriaEnum acao;
    private String entidade;
    private String descricao;
    private String camposAlterados;
    private OrigemAuditoriaEnum origem;
    private ResultadoAuditoriaEnum resultado;
    private String motivoFalha;
    private String dadosAnteriores;
    private String dadosNovos;

    public AuditoriaDetalheResponseDto() {
    }

    public AuditoriaDetalheResponseDto(Long id, LocalDateTime dataHora, String usuarioNome,
                                       CategoriaAuditoriaEnum categoria, AcaoAuditoriaEnum acao,
                                       String entidade, String descricao, String camposAlterados,
                                       OrigemAuditoriaEnum origem, ResultadoAuditoriaEnum resultado,
                                       String motivoFalha, String dadosAnteriores, String dadosNovos) {
        this.id = id;
        this.dataHora = dataHora;
        this.usuarioNome = usuarioNome;
        this.categoria = categoria;
        this.acao = acao;
        this.entidade = entidade;
        this.descricao = descricao;
        this.camposAlterados = camposAlterados;
        this.origem = origem;
        this.resultado = resultado;
        this.motivoFalha = motivoFalha;
        this.dadosAnteriores = dadosAnteriores;
        this.dadosNovos = dadosNovos;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public LocalDateTime getDataHora() {
        return dataHora;
    }

    public void setDataHora(LocalDateTime dataHora) {
        this.dataHora = dataHora;
    }

    public String getUsuarioNome() {
        return usuarioNome;
    }

    public void setUsuarioNome(String usuarioNome) {
        this.usuarioNome = usuarioNome;
    }

    public CategoriaAuditoriaEnum getCategoria() {
        return categoria;
    }

    public void setCategoria(CategoriaAuditoriaEnum categoria) {
        this.categoria = categoria;
    }

    public AcaoAuditoriaEnum getAcao() {
        return acao;
    }

    public void setAcao(AcaoAuditoriaEnum acao) {
        this.acao = acao;
    }

    public String getEntidade() {
        return entidade;
    }

    public void setEntidade(String entidade) {
        this.entidade = entidade;
    }

    public String getDescricao() {
        return descricao;
    }

    public void setDescricao(String descricao) {
        this.descricao = descricao;
    }

    public String getCamposAlterados() {
        return camposAlterados;
    }

    public void setCamposAlterados(String camposAlterados) {
        this.camposAlterados = camposAlterados;
    }

    public OrigemAuditoriaEnum getOrigem() {
        return origem;
    }

    public void setOrigem(OrigemAuditoriaEnum origem) {
        this.origem = origem;
    }

    public ResultadoAuditoriaEnum getResultado() {
        return resultado;
    }

    public void setResultado(ResultadoAuditoriaEnum resultado) {
        this.resultado = resultado;
    }

    public String getMotivoFalha() {
        return motivoFalha;
    }

    public void setMotivoFalha(String motivoFalha) {
        this.motivoFalha = motivoFalha;
    }

    public String getDadosAnteriores() {
        return dadosAnteriores;
    }

    public void setDadosAnteriores(String dadosAnteriores) {
        this.dadosAnteriores = dadosAnteriores;
    }

    public String getDadosNovos() {
        return dadosNovos;
    }

    public void setDadosNovos(String dadosNovos) {
        this.dadosNovos = dadosNovos;
    }
}
