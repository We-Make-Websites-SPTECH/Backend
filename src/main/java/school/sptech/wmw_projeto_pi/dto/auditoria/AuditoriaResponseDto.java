package school.sptech.wmw_projeto_pi.dto.auditoria;

import school.sptech.wmw_projeto_pi.enums.AcaoAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.CategoriaAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.ResultadoAuditoriaEnum;

import java.time.LocalDateTime;

public class AuditoriaResponseDto {
    private Long id;
    private LocalDateTime dataHora;
    private Integer usuarioId;
    private String usuarioNome;
    private CategoriaAuditoriaEnum categoria;
    private AcaoAuditoriaEnum acao;
    private String descricao;
    private ResultadoAuditoriaEnum resultado;

    public AuditoriaResponseDto() {
    }

    public AuditoriaResponseDto(Long id, LocalDateTime dataHora, Integer usuarioId, String usuarioNome, CategoriaAuditoriaEnum categoria, AcaoAuditoriaEnum acao, String descricao, ResultadoAuditoriaEnum resultado) {
        this.id = id;
        this.dataHora = dataHora;
        this.usuarioId = usuarioId;
        this.usuarioNome = usuarioNome;
        this.categoria = categoria;
        this.acao = acao;
        this.descricao = descricao;
        this.resultado = resultado;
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

    public Integer getUsuarioId() {
        return usuarioId;
    }

    public void setUsuarioId(Integer usuarioId) {
        this.usuarioId = usuarioId;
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

    public String getDescricao() {
        return descricao;
    }

    public void setDescricao(String descricao) {
        this.descricao = descricao;
    }

    public ResultadoAuditoriaEnum getResultado() {
        return resultado;
    }

    public void setResultado(ResultadoAuditoriaEnum resultado) {
        this.resultado = resultado;
    }
}
