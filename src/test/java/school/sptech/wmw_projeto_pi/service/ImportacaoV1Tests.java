package school.sptech.wmw_projeto_pi.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;
import school.sptech.wmw_projeto_pi.config.AuditoriaContexto;
import school.sptech.wmw_projeto_pi.dto.importacao.ConsumoIngredienteRequestDto;
import school.sptech.wmw_projeto_pi.dto.importacao.ConsumoPersonalizacaoRequestDto;
import school.sptech.wmw_projeto_pi.dto.importacao.ConsumoVariacaoRequestDto;
import school.sptech.wmw_projeto_pi.dto.importacao.ImportacaoConfirmacaoRequestDto;
import school.sptech.wmw_projeto_pi.dto.importacao.ImportacaoLinhaResponseDto;
import school.sptech.wmw_projeto_pi.dto.importacao.ImportacaoResumoResponseDto;
import school.sptech.wmw_projeto_pi.dto.importacao.ImportacaoResultadoResponseDto;
import school.sptech.wmw_projeto_pi.dto.importacao.ImportacaoSelecaoRequestDto;
import school.sptech.wmw_projeto_pi.dto.importacao.LancamentoManualItemRequestDto;
import school.sptech.wmw_projeto_pi.dto.importacao.LancamentoManualRequestDto;
import school.sptech.wmw_projeto_pi.entity.Insumo;
import school.sptech.wmw_projeto_pi.entity.Produto;
import school.sptech.wmw_projeto_pi.entity.ProdutoInsumo;
import school.sptech.wmw_projeto_pi.entity.Usuario;
import school.sptech.wmw_projeto_pi.enums.OrigemRegistroEnum;
import school.sptech.wmw_projeto_pi.enums.StatusImportacaoEnum;
import school.sptech.wmw_projeto_pi.enums.StatusImportacaoLinhaEnum;
import school.sptech.wmw_projeto_pi.enums.TipoProdutoEnum;
import school.sptech.wmw_projeto_pi.enums.UnidadeMedidaEnum;
import school.sptech.wmw_projeto_pi.exception.ImportacaoInvalidaException;
import school.sptech.wmw_projeto_pi.repository.ImportacaoLinhaConsumoRepository;
import school.sptech.wmw_projeto_pi.repository.ImportacaoLinhaRepository;
import school.sptech.wmw_projeto_pi.repository.ImportacaoRepository;
import school.sptech.wmw_projeto_pi.repository.InsumoRepository;
import school.sptech.wmw_projeto_pi.repository.MovimentacaoEstoqueRepository;
import school.sptech.wmw_projeto_pi.repository.ProdutoInsumoRepository;
import school.sptech.wmw_projeto_pi.repository.ProdutoRepository;
import school.sptech.wmw_projeto_pi.repository.UsuarioRepository;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:txt_v1;MODE=MySQL;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.sql.init.mode=never"
})
@AutoConfigureMockMvc
class ImportacaoV1Tests {
    @Autowired
    RegistroConsumoService service;

    @Autowired
    ProcessamentoConsumoService worker;

    @Autowired
    LancamentoManualService manual;

    @Autowired
    ConsumoService calculoConsumoService;

    @Autowired
    DashboardService dashboardService;

    @Autowired
    MovimentacaoEstoqueService movimentacaoEstoqueService;

    @Autowired
    ImportacaoRepository lotes;

    @Autowired
    ImportacaoLinhaRepository linhas;

    @Autowired
    ImportacaoLinhaConsumoRepository consumos;

    @Autowired
    MovimentacaoEstoqueRepository movimentos;

    @Autowired
    ProdutoRepository produtos;

    @Autowired
    ProdutoInsumoRepository receitas;

    @Autowired
    InsumoRepository insumos;

    @Autowired
    UsuarioRepository usuarios;

    @Autowired
    MockMvc http;

    @Autowired
    JdbcTemplate jdbc;

    static AuditoriaContexto.DadosContexto contextoDoTeste;

    Usuario usuario;
    Insumo queijo;
    Insumo cebola;
    Insumo azeitona;
    Produto pizza;
    Produto simples;

    @Test
    void saldoInicialAplicaPerdaUmaVezEPreservaMovimento() throws Exception {
        for (String unidade : List.of("g", "un")) {
            for (int perda : List.of(0, 20, 99)) {
                String nome = "Inicial " + unidade + perda;
                http.perform(post("/insumo").header("Usuario-Id", usuario.getId())
                        .contentType("application/json").content("{\"nome\":\"" + nome
                                + "\",\"unidadeMedida\":\"" + unidade
                                + "\",\"saldoInicial\":1000,\"percentualPerda\":" + perda + "}"))
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.saldo").value(1000 * (100 - perda) / 100));
                Insumo salvo = insumos.findByNomeContainingIgnoreCaseOrderByNomeAscIdAsc(nome).getFirst();
                var historico = movimentos.findByInsumoIdOrderByDataHoraAscIdAsc(salvo.getId());
                assertThat(historico).hasSize(1);
                assertThat(historico.getFirst().getQuantidade()).isEqualByComparingTo(salvo.getQuantidadeAtual());
                assertThat(historico.getFirst().getMotivo()).isEqualTo(school.sptech.wmw_projeto_pi.enums.MotivoMovimentacaoEnum.SALDO_INICIAL);
            }
        }
    }

    @Test
    void perdaInicialSemPrecisaoDesfazCadastroEMovimento() throws Exception {
        long antes = movimentos.count();
        http.perform(post("/insumo").header("Usuario-Id", usuario.getId())
                .contentType("application/json")
                .content("{\"nome\":\"Inicial impreciso\",\"unidadeMedida\":\"g\",\"saldoInicial\":0.001,\"percentualPerda\":1}"))
                .andExpect(status().isBadRequest());
        assertThat(insumos.findByNomeContainingIgnoreCaseOrderByNomeAscIdAsc("Inicial impreciso")).isEmpty();
        assertThat(movimentos.count()).isEqualTo(antes);
    }

    @Test
    void receitasPermitemOrigemDoFrontendNasLeiturasEGravacoes() throws Exception {
        for (String metodo : List.of("GET", "POST", "PUT")) {
            String caminho = metodo.equals("PUT") ? "/receita/" + pizza.getId() : "/receita";
            http.perform(options(caminho).header("Origin", "http://localhost:5173")
                    .header("Access-Control-Request-Method", metodo)
                    .header("Access-Control-Request-Headers", "content-type,usuario-id"))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
        }
        http.perform(get("/receita/{id}", pizza.getId()).header("Origin", "http://localhost:5173"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
        http.perform(put("/receita/{id}", pizza.getId()).header("Origin", "http://localhost:5173")
                .header("Usuario-Id", usuario.getId()).contentType("application/json")
                .content("{\"ingredientes\":[{\"insumoId\":" + queijo.getId() + ",\"quantidade\":10}]}"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
        http.perform(options("/receita").header("Origin", "http://origem-nao-permitida.invalid")
                .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden());
    }

    @Test
    void deveManterNomesDasDatasNoBancoSemCampoDeEncerramento() {
        List<String> colunasImportacao = jdbc.queryForList(
                "SELECT COLUMN_NAME FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_NAME = 'IMPORTACAO'",
                String.class
        );
        List<String> colunasLinha = jdbc.queryForList(
                "SELECT COLUMN_NAME FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_NAME = 'IMPORTACAO_LINHA'",
                String.class
        );

        assertThat(colunasImportacao)
                .contains("CREATED_AT")
                .doesNotContain("CRIADO_EM", "createdAt", "ENCERRADO_EM");
        assertThat(colunasLinha)
                .contains("UPDATED_AT")
                .doesNotContain("ATUALIZADO_EM", "updatedAt");
    }

    @BeforeEach
    void preparar() {
        movimentos.deleteAll();
        consumos.deleteAll();
        linhas.deleteAll();
        lotes.deleteAll();
        receitas.deleteAll();
        produtos.deleteAll();
        insumos.deleteAll();
        usuarios.deleteAll();

        usuario = new Usuario();
        usuario.setNome("Teste");
        usuario.setEmail("txt@example.invalid");
        usuario.setSenha("hash");
        usuario.setAtivo(true);
        usuario = usuarios.save(usuario);

        // Os testes chamam os services direto, fora de uma requisição HTTP.
        // Por isso o usuário da auditoria precisa ser definido aqui, como o AuditoriaInterceptor faria.
        contextoDoTeste = new AuditoriaContexto.DadosContexto(usuario.getId(), usuario.getNome(), usuario.getEmail());
        AuditoriaContexto.definir(contextoDoTeste);

        queijo = insumo("Queijo", "100");
        cebola = insumo("Cebola", "100");
        azeitona = insumo("Azeitona", "0");
        pizza = produto("Pizza");
        simples = produto("Simples");

        ingrediente(pizza, queijo, "10");
        ingrediente(pizza, cebola, "2");
        ingrediente(simples, queijo, "10");
    }

    @AfterEach
    void limparContextoAuditoria() {
        contextoDoTeste = null;
        AuditoriaContexto.limpar();
    }

    // Cada http.perform passa pelo AuditoriaInterceptor, que limpa o contexto no fim da requisição.
    // Este customizer devolve o usuário do teste ao contexto depois de cada chamada HTTP,
    // para que as chamadas diretas aos services feitas em seguida continuem auditáveis.
    @TestConfiguration
    static class ContextoAuditoriaConfig {
        @Bean
        MockMvcBuilderCustomizer restaurarContextoAuditoria() {
            return builder -> builder.alwaysDo(resultado -> {
                if (contextoDoTeste != null) {
                    AuditoriaContexto.definir(contextoDoTeste);
                }
            });
        }
    }

    @Test
    void cadastroEdicaoEAjusteDevemSepararDadosCadastraisDoSaldo() throws Exception {
        http.perform(post("/insumo")
                        .header("Usuario-Id", usuario.getId())
                        .contentType("application/json")
                        .content("{\"nome\":\"Insumo cadastrado\",\"unidadeMedida\":\"g\","
                                + "\"saldoInicial\":10,\"percentualPerda\":15}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.saldo").value(8.5))
                .andExpect(jsonPath("$.percentualPerda").value(15));

        Insumo cadastrado = insumos.findByNomeContainingIgnoreCaseOrderByNomeAscIdAsc("Insumo cadastrado").getFirst();

        http.perform(put("/insumo/{id}", cadastrado.getId())
                        .header("Usuario-Id", usuario.getId())
                        .contentType("application/json")
                        .content("{\"nome\":\"Nome atualizado\",\"unidadeMedida\":\"g\","
                                + "\"percentualPerda\":20,\"saldo\":999}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Nome atualizado"))
                .andExpect(jsonPath("$.saldo").value(8.5))
                .andExpect(jsonPath("$.percentualPerda").value(20));

        assertThat(movimentos.findByInsumoIdOrderByDataHoraAscIdAsc(cadastrado.getId())).hasSize(1);

        http.perform(post("/estoque/ajustes")
                        .header("Usuario-Id", usuario.getId())
                        .contentType("application/json")
                        .content("{\"insumoId\":" + cadastrado.getId() + ",\"novoSaldo\":8}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.quantidade").value(0.5))
                .andExpect(jsonPath("$.saldoAtual").value(8));

        http.perform(get("/insumo/{id}/movimentacoes", cadastrado.getId()).header("Usuario-Id", usuario.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].motivo").value("SALDO_INICIAL"))
                .andExpect(jsonPath("$[1].motivo").value("AJUSTE"));

        var indicadores = dashboardService.getIndicadores();
        assertThat(indicadores.entradasSaidas().totalEntradas().getFirst().quantidade()).isEqualByComparingTo("8.5");
        assertThat(indicadores.entradasSaidas().movimentacoes().getFirst().quantidade()).isEqualByComparingTo("8.5");
        assertThat(indicadores.insumosMaisConsumidos()).isEmpty();
    }

    @Test
    void saldoInicialZeroDeveSerRegistradoUmaVezESomenteNoCadastro() throws Exception {
        http.perform(post("/insumo")
                        .header("Usuario-Id", usuario.getId())
                        .contentType("application/json")
                        .content("{\"nome\":\"Insumo zerado\",\"unidadeMedida\":\"un\",\"saldoInicial\":0}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.saldo").value(0))
                .andExpect(jsonPath("$.percentualPerda").value(0));

        Insumo cadastrado = insumos.findByNomeContainingIgnoreCaseOrderByNomeAscIdAsc("Insumo zerado").getFirst();
        var historico = movimentos.findByInsumoIdOrderByDataHoraAscIdAsc(cadastrado.getId());
        assertThat(historico).hasSize(1);
        assertThat(historico.getFirst().getQuantidade()).isEqualByComparingTo("0");
        assertThat(historico.getFirst().getTipo().name()).isEqualTo("ENTRADA");

        assertThatThrownBy(() -> movimentacaoEstoqueService.registrarSaldoInicial(
                cadastrado.getId(), usuario, BigDecimal.ZERO
        )).isInstanceOf(school.sptech.wmw_projeto_pi.exception.SaldoInicialJaRegistradoException.class);

        http.perform(post("/estoque/saidas")
                        .header("Usuario-Id", usuario.getId())
                        .contentType("application/json")
                        .content("{\"insumoId\":" + cadastrado.getId() + ",\"quantidade\":1,\"motivo\":\"SALDO_INICIAL\"}"))
                .andExpect(status().isBadRequest());
        assertThat(movimentos.findByInsumoIdOrderByDataHoraAscIdAsc(cadastrado.getId())).hasSize(1);
    }

    @Test
    void edicaoDeveBloquearTrocaDeUnidadeAposMovimentoEValidarPerda() throws Exception {
        http.perform(post("/estoque/entradas")
                        .header("Usuario-Id", usuario.getId())
                        .contentType("application/json")
                        .content("{\"insumoId\":" + queijo.getId() + ",\"quantidadeBruta\":1,\"motivo\":\"COMPRA\"}"))
                .andExpect(status().isCreated());

        http.perform(put("/insumo/{id}", queijo.getId())
                        .header("Usuario-Id", usuario.getId())
                        .contentType("application/json")
                        .content("{\"nome\":\"Queijo\",\"unidadeMedida\":\"un\",\"percentualPerda\":0}"))
                .andExpect(status().isConflict());

        http.perform(put("/insumo/{id}", queijo.getId())
                        .header("Usuario-Id", usuario.getId())
                        .contentType("application/json")
                        .content("{\"nome\":\"Queijo\",\"unidadeMedida\":\"g\",\"percentualPerda\":100}"))
                .andExpect(status().isBadRequest());
        assertThat(insumos.findById(queijo.getId()).orElseThrow().getQuantidadeAtual()).isEqualByComparingTo("101");
        assertThat(insumos.findById(queijo.getId()).orElseThrow().getPercentualPerda()).isZero();
    }

    private Insumo insumo(String nome, String saldo) {
        Insumo insumo = new Insumo();
        insumo.setNome(nome);
        insumo.setQuantidadeAtual(new BigDecimal(saldo));
        insumo.setPercentualPerda(0);
        insumo.setUnidadeMedida(UnidadeMedidaEnum.GRAMA);
        insumo.setAtivo(true);
        insumo.setCreatedBy(usuario);
        return insumos.save(insumo);
    }

    private Produto produto(String nome) {
        Produto produto = new Produto();
        produto.setNome(nome);
        produto.setAtivo(true);
        produto.setTipo(TipoProdutoEnum.TRADICIONAL);
        produto.setTamanho(35);
        produto.setCreatedBy(usuario);
        return produtos.save(produto);
    }

    private void ingrediente(Produto produto, Insumo insumo, String quantidade) {
        ProdutoInsumo receita = new ProdutoInsumo();
        receita.setProduto(produto);
        receita.setInsumo(insumo);
        receita.setQuantidade(new BigDecimal(quantidade));
        receita.setCreatedBy(usuario);
        receitas.save(receita);
    }

    private ImportacaoResumoResponseDto upload(String txt) {
        return service.receber(
                "teste.txt", txt.getBytes(StandardCharsets.UTF_8), LocalDate.of(2026, 11, 3), usuario.getId()
        );
    }

    private String linha(Produto produto, int quantidade) {
        return produto.getId() + ";" + produto.getNome() + ";" + quantidade;
    }

    private List<ImportacaoLinhaResponseDto> detalhes(Long id) {
        return service.linhas(id);
    }

    private ImportacaoConfirmacaoRequestDto pedido(Long id) {
        return new ImportacaoConfirmacaoRequestDto(detalhes(id).stream()
                .filter(linha -> linha.getStatus() == StatusImportacaoLinhaEnum.PENDENTE)
                .map(linha -> new ImportacaoSelecaoRequestDto(linha.getId()))
                .toList());
    }

    private ConsumoIngredienteRequestDto ingrediente(Insumo insumo, String quantidade) {
        return new ConsumoIngredienteRequestDto(insumo.getId(), new BigDecimal(quantidade));
    }

    @Test
    void previaParcialPreservaNumeroFisicoEHistoricoSomenteDepoisDeConfirmar() throws Exception {
        var registro = upload("ID;NOME;QUANTIDADE\n\n" + linha(pizza, 2) + "\n999999;Nao cadastrado;abc");

        assertThat(registro.getPendentes()).isEqualTo(1);
        assertThat(registro.getInvalidas()).isEqualTo(1);
        assertThat(detalhes(registro.getId())).extracting(ImportacaoLinhaResponseDto::getNumeroLinha).containsExactly(3, 4);
        assertThat(movimentos.count()).isZero();
        assertThat(service.listar()).isEmpty();

        var resultado = service.confirmar(registro.getId(), pedido(registro.getId()), usuario.getId());

        assertThat(resultado).hasSize(2);
        assertThat(service.consultar(registro.getId()).getStatus()).isEqualTo(StatusImportacaoEnum.CONCLUIDO);
        assertThat(service.listar()).hasSize(1);
        assertThat(insumos.findById(queijo.getId()).orElseThrow().getQuantidadeAtual()).isEqualByComparingTo("80");

        http.perform(get("/importacoes/{id}/linhas", registro.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("quantidadeOriginal"))))
                .andExpect(content().string(not(containsString("idOriginal"))))
                .andExpect(content().string(not(containsString("textoOriginal"))));
    }

    @Test
    void deveRetornarTodasAsLinhasEmUmaListaSemPaginacao() throws Exception {
        StringBuilder txt = new StringBuilder();
        for (int numero = 1; numero <= 101; numero++) {
            txt.append(linha(pizza, 1)).append('\n');
        }

        var registro = upload(txt.toString());
        List<ImportacaoLinhaResponseDto> detalhes = service.linhas(registro.getId());

        assertThat(detalhes).hasSize(101);
        assertThat(detalhes.getFirst().getNumeroLinha()).isEqualTo(1);
        assertThat(detalhes.getLast().getNumeroLinha()).isEqualTo(101);

        http.perform(get("/importacoes/{id}/linhas", registro.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(101));

        http.perform(get("/importacoes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void previaManualDevePreservarProdutoValidoERegistrarProdutoInexistente() {
        var previa = manual.preparar(new LancamentoManualRequestDto(
                LocalDate.of(2026, 11, 3), List.of(
                        new LancamentoManualItemRequestDto(pizza.getId(), BigDecimal.ONE),
                        new LancamentoManualItemRequestDto(999999, BigDecimal.ONE)
                )
        ), usuario.getId());

        assertThat(previa.getRegistro().getPendentes()).isEqualTo(1);
        assertThat(previa.getRegistro().getInvalidas()).isEqualTo(1);
        assertThat(previa.getLinhas().getFirst().getNome()).isEqualTo(pizza.getNome());
        assertThat(previa.getLinhas().getFirst().getProdutoId()).isEqualTo(pizza.getId());
        assertThat(previa.getLinhas().getLast().getNome()).isEqualTo("Produto ID 999999");
        assertThat(previa.getLinhas().getLast().getErroMensagem()).isEqualTo("Produto inexistente.");
        assertThat(movimentos.count()).isZero();
    }

    @Test
    void deveReceberClassesDtoNoFluxoManualCompletoViaHttp() throws Exception {
        http.perform(post("/lancamentos/manuais/previa")
                        .header("Usuario-Id", usuario.getId())
                        .contentType("application/json")
                        .content("{\"dataReferencia\":\"2026-11-03\",\"itens\":[{\"produtoId\":"
                                + pizza.getId() + ",\"quantidade\":2}]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.registro.origem").value("MANUAL"))
                .andExpect(jsonPath("$.linhas[0].quantidade").value(2))
                .andExpect(jsonPath("$.consumoAgregado").isArray());

        Long id = lotes.findAll().getFirst().getId();
        var item = detalhes(id).getFirst();

        http.perform(patch("/lancamentos/manuais/{id}/linhas/{linhaId}/ingredientes", id, item.getId())
                        .header("Usuario-Id", usuario.getId())
                        .contentType("application/json")
                        .content("{\"variacoes\":[{\"unidades\":1,"
                                + "\"ingredientes\":[{\"insumoId\":" + queijo.getId() + ",\"quantidade\":3}]}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.consumo").isArray());

        item = detalhes(id).getFirst();
        http.perform(post("/lancamentos/manuais/{id}/confirmar", id)
                        .header("Usuario-Id", usuario.getId())
                        .contentType("application/json")
                        .content("{\"linhas\":[{\"linhaId\":" + item.getId()
                                + "}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].jaProcessada").value(false))
                .andExpect(jsonPath("$[0].linha.status").value("PROCESSADA"));
    }

    @Test
    void deveValidarDtosAninhadosAntesDeAlterarAPrevia() throws Exception {
        var registro = upload(linha(pizza, 2));
        var item = detalhes(registro.getId()).getFirst();

        http.perform(patch("/importacoes/{id}/linhas/{linhaId}/ingredientes", registro.getId(), item.getId())
                        .header("Usuario-Id", usuario.getId())
                        .contentType("application/json")
                        .content("{\"variacoes\":[{\"unidades\":1,"
                                + "\"ingredientes\":[{\"insumoId\":0,\"quantidade\":1}]}]}"))
                .andExpect(status().isBadRequest());

        http.perform(post("/importacoes/{id}/confirmar", registro.getId())
                        .header("Usuario-Id", usuario.getId())
                        .contentType("application/json")
                        .content("{\"linhas\":[{\"linhaId\":0}]}"))
                .andExpect(status().isBadRequest());

        assertThat(movimentos.count()).isZero();
    }

    @Test
    void entradaDeveAplicarPerdaSemArredondarQuantidadesInvalidas() throws Exception {
        queijo.setPercentualPerda(15);
        insumos.save(queijo);

        http.perform(post("/estoque/entradas")
                        .header("Usuario-Id", usuario.getId())
                        .contentType("application/json")
                        .content("{\"insumoId\":" + queijo.getId()
                                + ",\"quantidadeBruta\":10,\"motivo\":\"COMPRA\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tipo").value("ENTRADA"))
                .andExpect(jsonPath("$.quantidade").value(8.5))
                .andExpect(jsonPath("$.saldoAtual").value(108.5));

        http.perform(post("/estoque/entradas")
                        .header("Usuario-Id", usuario.getId())
                        .contentType("application/json")
                        .content("{\"insumoId\":" + queijo.getId()
                                + ",\"quantidadeBruta\":0.001,\"motivo\":\"COMPRA\"}"))
                .andExpect(status().isBadRequest());

        assertThat(movimentos.count()).isEqualTo(1);
        assertThat(insumos.findById(queijo.getId()).orElseThrow().getQuantidadeAtual())
                .isEqualByComparingTo("108.5");
    }

    @Test
    void ajusteDeveRegistrarDirecaoCorretaERejeitarSaldoSemAlteracao() throws Exception {
        http.perform(post("/estoque/ajustes")
                        .header("Usuario-Id", usuario.getId())
                        .contentType("application/json")
                        .content("{\"insumoId\":" + queijo.getId() + ",\"novoSaldo\":90}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tipo").value("SAIDA"))
                .andExpect(jsonPath("$.quantidade").value(10));

        http.perform(post("/estoque/ajustes")
                        .header("Usuario-Id", usuario.getId())
                        .contentType("application/json")
                        .content("{\"insumoId\":" + queijo.getId() + ",\"novoSaldo\":90}"))
                .andExpect(status().isConflict());

        http.perform(post("/estoque/ajustes")
                        .header("Usuario-Id", usuario.getId())
                        .contentType("application/json")
                        .content("{\"insumoId\":" + queijo.getId() + ",\"novoSaldo\":95}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tipo").value("ENTRADA"))
                .andExpect(jsonPath("$.quantidade").value(5))
                .andExpect(jsonPath("$.saldoAtual").value(95));

        assertThat(movimentos.count()).isEqualTo(2);
    }

    @Test
    void saidaAvulsaDeveCriarMovimentoComSaldoParcialERejeitarSaldoZero() throws Exception {
        queijo.setQuantidadeAtual(new BigDecimal("2"));
        insumos.save(queijo);
        String dados = "{\"insumoId\":" + queijo.getId() + ",\"quantidade\":5,\"motivo\":\"OUTRO\"}";

        http.perform(post("/estoque/saidas")
                        .header("Usuario-Id", usuario.getId())
                        .contentType("application/json")
                        .content(dados))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.quantidadeSolicitada").value(5))
                .andExpect(jsonPath("$.quantidadeEfetivada").value(2))
                .andExpect(jsonPath("$.saldoAtual").value(0));

        http.perform(post("/estoque/saidas")
                        .header("Usuario-Id", usuario.getId())
                        .contentType("application/json")
                        .content(dados))
                .andExpect(status().isConflict());

        assertThat(movimentos.count()).isEqualTo(1);
        assertThat(insumos.findById(queijo.getId()).orElseThrow().getQuantidadeAtual()).isEqualByComparingTo("0");
    }

    @Test
    void deveValidarIdEPrecisaoNosDtosDeEstoque() throws Exception {
        String[] rotas = {"entradas", "saidas", "ajustes"};
        String[] campos = {"quantidadeBruta", "quantidade", "novoSaldo"};

        for (int indice = 0; indice < rotas.length; indice++) {
            for (String dados : List.of(
                    "{\"insumoId\":0,\"" + campos[indice] + "\":1,\"motivo\":\"OUTRO\"}",
                    "{\"insumoId\":" + queijo.getId() + ",\"" + campos[indice]
                            + "\":1.0001,\"motivo\":\"OUTRO\"}")) {
                http.perform(post("/estoque/" + rotas[indice])
                                .header("Usuario-Id", usuario.getId())
                                .contentType("application/json")
                                .content(dados))
                        .andExpect(status().isBadRequest());
            }
        }

        assertThat(movimentos.count()).isZero();
    }

    @Test
    void parserDeveAceitar250LinhasERejeitar251() {
        ImportacaoTxtParser parser = new ImportacaoTxtParser();
        String texto = "1;Pizza;2\n".repeat(250);

        assertThat(parser.analisar(texto.getBytes(StandardCharsets.UTF_8))).hasSize(250);
        assertThatThrownBy(() -> parser.analisar((texto + "1;Pizza;2\n").getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Arquivo excede o limite de linhas.");
    }

    @Test
    void parserDevePreservarBomComoParteDoPrimeiroCampo() {
        ImportacaoTxtParser parser = new ImportacaoTxtParser();
        var resultado = parser.analisar(
                "\uFEFF1;Pizza;2\r\n2;Outra pizza;3\n".getBytes(StandardCharsets.UTF_8)
        );

        assertThat(resultado).hasSize(2);
        assertThat(resultado.getFirst().getId()).isEqualTo("\uFEFF1");
        assertThat(resultado.getFirst().getErro()).isNotNull();
        assertThat(resultado.getFirst().getNumero()).isEqualTo(1);
        assertThat(resultado.getLast().getId()).isEqualTo("2");
        assertThat(resultado.getLast().getErro()).isNull();
        assertThat(resultado.getLast().getNumero()).isEqualTo(2);
    }

    @Test
    void rejeitaArquivoSemValidasSemDeixarRegistros() {
        assertThatThrownBy(() -> upload("999999;Produto;abc")).isInstanceOf(ResponseStatusException.class);
        assertThat(lotes.count()).isZero();
        assertThat(linhas.count()).isZero();
        assertThatThrownBy(() -> upload("ID;NOME;QUANTIDADE\n")).isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void somaDeUnidadesPersonalizadasNaoDeveEstourarInteger() {
        BigDecimal unidades = BigDecimal.valueOf(Integer.MAX_VALUE);
        List<ConsumoVariacaoRequestDto> variacoes = List.of(
                new ConsumoVariacaoRequestDto(unidades, List.of()),
                new ConsumoVariacaoRequestDto(unidades, List.of())
        );

        assertThatThrownBy(() -> calculoConsumoService.calcularPersonalizado(
                pizza, Integer.MAX_VALUE, variacoes
        )).isInstanceOf(school.sptech.wmw_projeto_pi.exception.ImportacaoInvalidaException.class)
                .hasMessage("Variações excedem a quantidade de produtos.");

        assertThat(movimentos.count()).isZero();
    }

    @Test
    void personalizacaoMantemQuantidadeDoProdutoEAlteraSomenteSnapshotAgregado() {
        var registro = upload(linha(pizza, 5));
        var item = detalhes(registro.getId()).getFirst();
        var variacoes = List.of(
                new ConsumoVariacaoRequestDto(BigDecimal.ONE, List.of(ingrediente(queijo, "10"))),
                new ConsumoVariacaoRequestDto(BigDecimal.ONE, List.of(
                        ingrediente(queijo, "10"), ingrediente(cebola, "2"), ingrediente(azeitona, "3")
                ))
        );

        var editada = worker.personalizar(
                registro.getId(), item.getId(), new ConsumoPersonalizacaoRequestDto(variacoes), usuario.getId()
        );

        assertThat(editada.getQuantidade()).isEqualTo(5);

        Map<Integer, BigDecimal> total = new HashMap<>();
        editada.getConsumo().forEach(consumo -> total.put(consumo.getInsumoId(), consumo.getPrevisto()));

        assertThat(total.get(queijo.getId())).isEqualByComparingTo("50");
        assertThat(total.get(cebola.getId())).isEqualByComparingTo("8");
        assertThat(total.get(azeitona.getId())).isEqualByComparingTo("3");
        assertThat(receitas.findByProdutoId(pizza.getId())).hasSize(2);

        service.confirmar(registro.getId(), pedido(registro.getId()), usuario.getId());

        assertThat(detalhes(registro.getId()).getFirst().getConsumo().stream()
                .filter(consumo -> consumo.getInsumoId().equals(azeitona.getId()))
                .findFirst().orElseThrow().getEfetivado()).isEqualByComparingTo("0");
        assertThat(movimentos.count()).isEqualTo(2);
        assertThatThrownBy(() -> worker.personalizar(
                registro.getId(), item.getId(), new ConsumoPersonalizacaoRequestDto(List.of()), usuario.getId()
        )).isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void validacaoDasVariacoesNaoApagaPreviaExistente() throws Exception {
        var registro = upload(linha(pizza, 2));
        var item = detalhes(registro.getId()).getFirst();

        assertThatThrownBy(() -> worker.personalizar(
                registro.getId(), item.getId(), new ConsumoPersonalizacaoRequestDto(List.of(
                        new ConsumoVariacaoRequestDto(new BigDecimal("3"), List.of())
                )), usuario.getId()
        )).isInstanceOf(ImportacaoInvalidaException.class);

        http.perform(patch("/importacoes/{id}/linhas/{linhaId}/ingredientes", registro.getId(), item.getId())
                        .header("Usuario-Id", usuario.getId())
                        .contentType("application/json")
                        .content("{\"variacoes\":[{\"unidades\":3,\"ingredientes\":[]}]}"))
                .andExpect(status().isBadRequest());

        assertThat(detalhes(registro.getId()).getFirst().getConsumo()).hasSize(2);
    }

    @Test
    void confirmacaoDeveRejeitarSelecaoRepetidaIncompletaEExterna() throws Exception {
        var registro = upload(linha(pizza, 1) + "\n" + linha(simples, 1));
        var primeiroItem = detalhes(registro.getId()).getFirst();
        var segundoItem = detalhes(registro.getId()).getLast();
        var outroRegistro = upload(linha(pizza, 1));
        var itemExterno = detalhes(outroRegistro.getId()).getFirst();

        String primeiraSelecao = "{\"linhaId\":" + primeiroItem.getId()
                + "}";
        String selecaoExterna = "{\"linhaId\":" + itemExterno.getId()
                + "}";

        for (String selecoes : List.of(
                primeiraSelecao + "," + primeiraSelecao,
                primeiraSelecao,
                primeiraSelecao + "," + selecaoExterna)) {
            http.perform(post("/importacoes/{id}/confirmar", registro.getId())
                            .header("Usuario-Id", usuario.getId())
                            .contentType("application/json")
                            .content("{\"linhas\":[" + selecoes + "]}"))
                    .andExpect(status().isBadRequest());
        }


        assertThat(service.consultar(registro.getId()).getStatus()).isEqualTo(StatusImportacaoEnum.PREVIA);
        assertThat(movimentos.count()).isZero();

        service.confirmar(registro.getId(), pedido(registro.getId()), usuario.getId());

        assertThat(service.consultar(registro.getId()).getStatus()).isEqualTo(StatusImportacaoEnum.CONCLUIDO);
        assertThat(service.consultar(registro.getId()).getProcessadas()).isEqualTo(2);
    }

    @Test
    void falhaNoSegundoIngredienteDesfazItemMasNaoImpedeProximoItem() {
        var registro = upload(linha(pizza, 2) + "\n" + linha(simples, 1));
        var requisicao = pedido(registro.getId());
        cebola.setAtivo(false);
        insumos.save(cebola);

        var resultado = service.confirmar(registro.getId(), requisicao, usuario.getId());

        assertThat(resultado.getFirst().getErroCodigo()).isEqualTo("FALHA_PROCESSAMENTO");
        assertThat(resultado.get(1).getErroCodigo()).isNull();
        assertThat(movimentos.count()).isEqualTo(1);
        assertThat(insumos.findById(queijo.getId()).orElseThrow().getQuantidadeAtual()).isEqualByComparingTo("90");
        assertThat(service.consultar(registro.getId()).getInvalidas()).isEqualTo(1);

        service.confirmar(registro.getId(), requisicao, usuario.getId());
        assertThat(movimentos.count()).isEqualTo(1);
    }

    @Test
    void quantidadeManualFracionariaEhRejeitadaEOriginalNaoTemContratoHttp() throws Exception {
        http.perform(post("/lancamentos/manuais/previa")
                .header("Usuario-Id", usuario.getId())
                .contentType("application/json")
                .content("{\"dataReferencia\":\"2026-11-03\",\"itens\":[{\"produtoId\":"
                        + pizza.getId() + ",\"quantidade\":1.5}]}"))
                .andExpect(status().isBadRequest());

        var previa = manual.preparar(new LancamentoManualRequestDto(
                LocalDate.of(2026, 11, 3), List.of(new LancamentoManualItemRequestDto(pizza.getId(), BigDecimal.ONE))
        ), usuario.getId());

        assertThat(previa.getRegistro().getOrigem()).isEqualTo(OrigemRegistroEnum.MANUAL);
        assertThat(previa.getRegistro().getNomeArquivo()).isNull();
        manual.confirmar(previa.getRegistro().getId(), pedido(previa.getRegistro().getId()), usuario.getId());

        http.perform(patch("/lancamentos/manuais/{id}/linhas/{linha}",
                        previa.getRegistro().getId(), previa.getLinhas().getFirst().getId())
                .header("Usuario-Id", usuario.getId())
                .contentType("application/json")
                .content("{}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void personalizacaoPodeRemoverTodosOsIngredientesSemCriarMovimentoZero() {
        var registro = upload(linha(pizza, 1));
        var item = detalhes(registro.getId()).getFirst();

        worker.personalizar(registro.getId(), item.getId(), new ConsumoPersonalizacaoRequestDto(List.of(
                new ConsumoVariacaoRequestDto(BigDecimal.ONE, List.of())
        )), usuario.getId());
        service.confirmar(registro.getId(), pedido(registro.getId()), usuario.getId());

        assertThat(service.consultar(registro.getId()).getProcessadas()).isEqualTo(1);
        assertThat(movimentos.count()).isZero();
    }
}
