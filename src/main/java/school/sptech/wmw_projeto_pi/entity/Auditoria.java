package school.sptech.wmw_projeto_pi.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import org.hibernate.annotations.Check;
import school.sptech.wmw_projeto_pi.enums.AcaoAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.CategoriaAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.OrigemAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.ResultadoAuditoriaEnum;

import java.time.LocalDateTime;

@Entity
@Table(name = "auditoria", indexes = {
        @Index(name = "idx_aud_data", columnList = "data_hora"),
        @Index(name = "idx_aud_usuario_data", columnList = "usuario_id, data_hora"),
        @Index(name = "idx_aud_categoria_data", columnList = "categoria, data_hora"),
        @Index(name = "idx_aud_entidade", columnList = "entidade, entidade_id")
})
@Check(constraints = "resultado IN ('SUCESSO','FALHA')")
public class Auditoria {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "data_hora", nullable = false)
    private LocalDateTime dataHora;

    @Column(name = "usuario_id", nullable = false)
    private Integer usuarioId;

    @Column(name = "usuario_email", nullable = false, length = 255)
    private String usuarioEmail;

    @Column(name = "usuario_nome", nullable = false, length = 45)
    private String usuarioNome;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private CategoriaAuditoriaEnum categoria;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private AcaoAuditoriaEnum acao;

    @Column(length = 64)
    private String entidade;

    @Column(name = "entidade_id", length = 64)
    private String entidadeId;

    @Column(nullable = false, length = 255)
    private String descricao;

    @Column(name = "dados_anteriores", columnDefinition = "TEXT")
    private String dadosAnteriores;

    @Column(name = "dados_novos", columnDefinition = "TEXT")
    private String dadosNovos;

    @Column(name = "campos_alterados", length = 255)
    private String camposAlterados;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private OrigemAuditoriaEnum origem = OrigemAuditoriaEnum.API;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ResultadoAuditoriaEnum resultado = ResultadoAuditoriaEnum.SUCESSO;

    @Column(name = "motivo_falha", length = 255)
    private String motivoFalha;

    @PrePersist
    public void prePersist() {
        if (this.dataHora == null) {
            this.dataHora = LocalDateTime.now();
        }
        if (this.origem == null) {
            this.origem = OrigemAuditoriaEnum.API;
        }
        if (this.resultado == null) {
            this.resultado = ResultadoAuditoriaEnum.SUCESSO;
        }
    }

    public Auditoria() {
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

    public String getUsuarioEmail() {
        return usuarioEmail;
    }

    public void setUsuarioEmail(String usuarioEmail) {
        this.usuarioEmail = usuarioEmail;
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

    public String getEntidadeId() {
        return entidadeId;
    }

    public void setEntidadeId(String entidadeId) {
        this.entidadeId = entidadeId;
    }

    public String getDescricao() {
        return descricao;
    }

    public void setDescricao(String descricao) {
        this.descricao = descricao;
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
}
