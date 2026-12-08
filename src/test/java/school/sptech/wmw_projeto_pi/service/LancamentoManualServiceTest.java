package school.sptech.wmw_projeto_pi.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import school.sptech.wmw_projeto_pi.dto.importacao.ConsumoInsumoResponseDto;
import school.sptech.wmw_projeto_pi.dto.importacao.ImportacaoConfirmacaoRequestDto;
import school.sptech.wmw_projeto_pi.dto.importacao.ImportacaoLinhaResponseDto;
import school.sptech.wmw_projeto_pi.dto.importacao.LancamentoManualItemRequestDto;
import school.sptech.wmw_projeto_pi.dto.importacao.LancamentoManualPreviaResponseDto;
import school.sptech.wmw_projeto_pi.dto.importacao.LancamentoManualRequestDto;
import school.sptech.wmw_projeto_pi.entity.Importacao;
import school.sptech.wmw_projeto_pi.entity.ImportacaoLinha;
import school.sptech.wmw_projeto_pi.entity.Usuario;
import school.sptech.wmw_projeto_pi.enums.OrigemRegistroEnum;
import school.sptech.wmw_projeto_pi.repository.ImportacaoRepository;

@ExtendWith(MockitoExtension.class)
class LancamentoManualServiceTest {

    @Mock
    private ImportacaoRepository importacaoRepository;
    @Mock
    private ProcessamentoConsumoService processamentoConsumoService;
    @Mock
    private RegistroConsumoService registroConsumoService;

    @InjectMocks
    private LancamentoManualService lancamentoManualService;

    @Nested
    @DisplayName("Testes preparar lançamento manual")
    class PrepararTest {

        @Test
        @DisplayName("Deve somar na prévia o consumo do mesmo insumo")
        void deveSomarConsumoDoMesmoInsumoNaPrevia() {
            // Given
            Usuario usuario = new Usuario();
            usuario.setId(1);

            LancamentoManualRequestDto pedido = new LancamentoManualRequestDto();
            pedido.setDataReferencia(LocalDate.of(2026, 12, 8));
            pedido.setItens(List.of(criarItem(1, "2"), criarItem(2, "1")));

            List<ImportacaoLinhaResponseDto> linhas = List.of(
                    criarLinhaResposta(10L, "400.000"),
                    criarLinhaResposta(11L, "200.000")
            );

            // When
            Mockito.when(processamentoConsumoService.buscarUsuario(1)).thenReturn(usuario);
            Mockito.when(importacaoRepository.save(Mockito.any(Importacao.class))).thenAnswer(invocacao -> {
                Importacao registro = invocacao.getArgument(0);
                registro.setId(1L);
                return registro;
            });
            Mockito.when(registroConsumoService.linhas(1L)).thenReturn(linhas);

            LancamentoManualPreviaResponseDto previa = lancamentoManualService.preparar(pedido, 1);

            // Then
            Mockito.verify(processamentoConsumoService, Mockito.times(2)).prepararLinhaManual(
                    Mockito.any(ImportacaoLinha.class), Mockito.any(), Mockito.any()
            );
            Assertions.assertEquals(1, previa.getConsumoAgregado().size());
            Assertions.assertEquals(2, previa.getConsumoAgregado().get(0).getInsumoId());
            Assertions.assertEquals(new BigDecimal("600.000"), previa.getConsumoAgregado().get(0).getQuantidadePrevista());
        }
    }

    @Nested
    @DisplayName("Testes validar registro manual")
    class ValidarRegistroManualTest {

        @Test
        @DisplayName("Deve retornar não encontrado quando o registro não existe")
        void deveRetornarNaoEncontradoQuandoRegistroNaoExiste() {
            // When & Then
            Mockito.when(importacaoRepository.findById(99L)).thenReturn(Optional.empty());

            ResponseStatusException exception = Assertions.assertThrows(
                    ResponseStatusException.class,
                    () -> lancamentoManualService.consultar(99L)
            );

            Assertions.assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        }

        @Test
        @DisplayName("Deve rejeitar a confirmação de um registro vindo de TXT")
        void deveRejeitarConfirmacaoDeRegistroDeTxt() {
            // Given
            Importacao registro = new Importacao();
            registro.setId(1L);
            registro.setOrigem(OrigemRegistroEnum.TXT);
            ImportacaoConfirmacaoRequestDto pedido = new ImportacaoConfirmacaoRequestDto();

            // When & Then
            Mockito.when(importacaoRepository.findById(1L)).thenReturn(Optional.of(registro));

            ResponseStatusException exception = Assertions.assertThrows(
                    ResponseStatusException.class,
                    () -> lancamentoManualService.confirmar(1L, pedido, 1)
            );

            Assertions.assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
            Mockito.verifyNoInteractions(registroConsumoService);
        }
    }

    private LancamentoManualItemRequestDto criarItem(Integer produtoId, String quantidade) {
        LancamentoManualItemRequestDto item = new LancamentoManualItemRequestDto();
        item.setProdutoId(produtoId);
        item.setQuantidade(new BigDecimal(quantidade));
        return item;
    }

    private ImportacaoLinhaResponseDto criarLinhaResposta(Long id, String previstoMussarela) {
        ConsumoInsumoResponseDto consumo = new ConsumoInsumoResponseDto();
        consumo.setInsumoId(2);
        consumo.setNome("Mussarela");
        consumo.setPrevisto(new BigDecimal(previstoMussarela));

        ImportacaoLinhaResponseDto linha = new ImportacaoLinhaResponseDto();
        linha.setId(id);
        linha.setConsumo(List.of(consumo));
        return linha;
    }
}
