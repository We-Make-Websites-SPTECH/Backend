package school.sptech.wmw_projeto_pi.controller;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import school.sptech.wmw_projeto_pi.config.AuditoriaContexto;
import school.sptech.wmw_projeto_pi.entity.Insumo;
import school.sptech.wmw_projeto_pi.entity.Produto;
import school.sptech.wmw_projeto_pi.entity.ProdutoInsumo;
import school.sptech.wmw_projeto_pi.entity.Usuario;
import school.sptech.wmw_projeto_pi.enums.TipoProdutoEnum;
import school.sptech.wmw_projeto_pi.enums.UnidadeMedidaEnum;
import school.sptech.wmw_projeto_pi.repository.InsumoRepository;
import school.sptech.wmw_projeto_pi.repository.MovimentacaoEstoqueRepository;
import school.sptech.wmw_projeto_pi.repository.ProdutoInsumoRepository;
import school.sptech.wmw_projeto_pi.repository.ProdutoRepository;
import school.sptech.wmw_projeto_pi.repository.UsuarioRepository;
import school.sptech.wmw_projeto_pi.service.RegistroConsumoService;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:dtos_http;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.sql.init.mode=never"
})
@AutoConfigureMockMvc
@Transactional
class DtosHttpTests {
    @Autowired MockMvc http;
    @Autowired UsuarioRepository usuarios;
    @Autowired ProdutoRepository produtos;
    @Autowired InsumoRepository insumos;
    @Autowired ProdutoInsumoRepository receitas;
    @Autowired MovimentacaoEstoqueRepository movimentos;
    @Autowired RegistroConsumoService registros;

    Usuario usuario;
    Produto produto;
    Insumo insumo;

    @BeforeEach
    void preparar() {
        usuario = usuarios.save(new Usuario(null, "Operador", "dto@example.invalid", "hash", true));
        produto = new Produto();
        produto.setNome("Pizza");
        produto.setTipo(TipoProdutoEnum.TRADICIONAL);
        produto.setTamanho(35);
        produto.setAtivo(true);
        produto.setCreatedBy(usuario);
        produto = produtos.save(produto);
        insumo = new Insumo();
        insumo.setNome("Farinha");
        insumo.setUnidadeMedida(UnidadeMedidaEnum.GRAMA);
        insumo.setQuantidadeAtual(new BigDecimal("100"));
        insumo.setPercentualPerda(0);
        insumo.setAtivo(true);
        insumo.setCreatedBy(usuario);
        insumo = insumos.save(insumo);
    }

    @AfterEach
    void limparContextoAuditoria() {
        AuditoriaContexto.limpar();
    }

    @Test
    void produtoRejeitaTamanhoInvalidoENomeLongoSemGravar() throws Exception {
        for (String dados : List.of(
                "{\"nome\":\"Pizza\",\"tamanho\":0",
                "{\"nome\":\"Pizza\",\"tamanho\":-1",
                "{\"nome\":\"" + "P".repeat(256) + "\",\"tamanho\":35")) {
            String corpo = dados + ",\"tipo\":\"TRADICIONAL\",\"ativo\":true}";
            http.perform(post("/produto").header("Usuario-Id", usuario.getId())
                    .contentType("application/json").content(corpo)).andExpect(status().isBadRequest());
            http.perform(put("/produto/{id}", produto.getId()).header("Usuario-Id", usuario.getId())
                    .contentType("application/json").content(corpo)).andExpect(status().isBadRequest());
        }
        assertThat(produtos.count()).isEqualTo(1);
        assertThat(produtos.findById(produto.getId()).orElseThrow().getTamanho()).isEqualTo(35);
        http.perform(post("/produto").header("Usuario-Id", usuario.getId())
                .contentType("application/json").content("{\"nome\":\"" + "P".repeat(255)
                        + "\",\"tipo\":\"TRADICIONAL\",\"tamanho\":1}"))
                .andExpect(status().isCreated());
    }

    @Test
    void receitaRejeitaIdsPrecisaoENulosAntesDeGravar() throws Exception {
        for (String ingredientes : List.of(
                "[null]", "[{\"insumoId\":0,\"quantidade\":1}]",
                "[{\"insumoId\":-1,\"quantidade\":1}]",
                "[{\"insumoId\":" + insumo.getId() + ",\"quantidade\":0}]",
                "[{\"insumoId\":" + insumo.getId() + ",\"quantidade\":0.0001}]",
                "[{\"insumoId\":" + insumo.getId() + ",\"quantidade\":1000000000}]")) {
            String corpo = "{\"produtoId\":" + produto.getId() + ",\"ingredientes\":" + ingredientes + "}";
            http.perform(post("/receita").header("Usuario-Id", usuario.getId())
                    .contentType("application/json").content(corpo)).andExpect(status().isBadRequest());
            http.perform(put("/receita/{id}", produto.getId()).header("Usuario-Id", usuario.getId())
                    .contentType("application/json").content(corpo)).andExpect(status().isBadRequest());
        }
        for (int id : List.of(0, -1)) {
            http.perform(post("/receita").header("Usuario-Id", usuario.getId())
                    .contentType("application/json").content("{\"produtoId\":" + id
                            + ",\"ingredientes\":[{\"insumoId\":" + insumo.getId() + ",\"quantidade\":1}]}"))
                    .andExpect(status().isBadRequest());
        }
        assertThat(receitas.count()).isZero();
        http.perform(post("/receita").header("Usuario-Id", usuario.getId())
                .contentType("application/json").content("{\"produtoId\":" + produto.getId()
                        + ",\"ingredientes\":[{\"insumoId\":" + insumo.getId() + ",\"quantidade\":999999999.999}]}"))
                .andExpect(status().isCreated());
        assertThat(receitas.findByProdutoId(produto.getId()).getFirst().getQuantidade())
                .isEqualByComparingTo("999999999.999");
    }

    @Test
    void consumoRetornaNomeEUnidadeNoManualENoTxtSemBaixarEstoque() throws Exception {
        ProdutoInsumo ingrediente = new ProdutoInsumo();
        ingrediente.setProduto(produto);
        ingrediente.setInsumo(insumo);
        ingrediente.setQuantidade(new BigDecimal("1.125"));
        ingrediente.setCreatedBy(usuario);
        receitas.save(ingrediente);

        http.perform(post("/lancamentos/manuais/previa").header("Usuario-Id", usuario.getId())
                .contentType("application/json").content("{\"dataReferencia\":\"2026-11-05\",\"itens\":[{\"produtoId\":"
                        + produto.getId() + ",\"quantidade\":2}]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.linhas[0].consumo[0].nome").value("Farinha"))
                .andExpect(jsonPath("$.linhas[0].consumo[0].unidadeMedida").value("GRAMA"))
                .andExpect(jsonPath("$.linhas[0].consumo[0].previsto").value(2.25))
                .andExpect(jsonPath("$.consumoAgregado[0].nome").value("Farinha"))
                .andExpect(jsonPath("$.consumoAgregado[0].unidadeMedida").value("GRAMA"))
                .andExpect(jsonPath("$.consumoAgregado[0].quantidadePrevista").value(2.25));

        // A chamada abaixo vai direto ao service, sem passar pelo AuditoriaInterceptor.
        // Por isso o usuário da auditoria é definido aqui, como o interceptor faria numa requisição HTTP.
        AuditoriaContexto.definir(new AuditoriaContexto.DadosContexto(usuario.getId(), usuario.getNome(), usuario.getEmail()));
        var registro = registros.receber("teste.txt", (produto.getId() + ";Pizza;2").getBytes(StandardCharsets.UTF_8),
                LocalDate.of(2026, 11, 5), usuario.getId());
        http.perform(get("/importacoes/{id}/linhas", registro.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].consumo[0].nome").value("Farinha"))
                .andExpect(jsonPath("$[0].consumo[0].unidadeMedida").value("GRAMA"))
                .andExpect(jsonPath("$[0].consumo[0].previsto").value(2.25));
        assertThat(movimentos.count()).isZero();
        assertThat(insumos.findById(insumo.getId()).orElseThrow().getQuantidadeAtual()).isEqualByComparingTo("100");
    }
}
