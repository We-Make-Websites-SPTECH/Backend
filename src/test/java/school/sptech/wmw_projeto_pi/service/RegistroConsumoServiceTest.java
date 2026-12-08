package school.sptech.wmw_projeto_pi.service;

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
import school.sptech.wmw_projeto_pi.dto.importacao.ImportacaoConfirmacaoRequestDto;
import school.sptech.wmw_projeto_pi.dto.importacao.ImportacaoResultadoResponseDto;
import school.sptech.wmw_projeto_pi.dto.importacao.ImportacaoResumoResponseDto;
import school.sptech.wmw_projeto_pi.dto.interno.LinhaTxtDto;
import school.sptech.wmw_projeto_pi.entity.Importacao;
import school.sptech.wmw_projeto_pi.entity.ImportacaoLinha;
import school.sptech.wmw_projeto_pi.entity.Usuario;
import school.sptech.wmw_projeto_pi.enums.StatusImportacaoLinhaEnum;
import school.sptech.wmw_projeto_pi.repository.ImportacaoLinhaConsumoRepository;
import school.sptech.wmw_projeto_pi.repository.ImportacaoLinhaRepository;
import school.sptech.wmw_projeto_pi.repository.ImportacaoRepository;

@ExtendWith(MockitoExtension.class)
class RegistroConsumoServiceTest {

    @Mock
    private ImportacaoRepository importacaoRepository;
    @Mock
    private ImportacaoLinhaRepository importacaoLinhaRepository;
    @Mock
    private ImportacaoLinhaConsumoRepository importacaoLinhaConsumoRepository;
    @Mock
    private ImportacaoTxtParser importacaoTxtParser;
    @Mock
    private ProcessamentoConsumoService processamentoConsumoService;
    @Mock
    private AuditoriaService auditoriaService;

    @InjectMocks
    private RegistroConsumoService registroConsumoService;

    @Nested
    @DisplayName("Testes confirmar registro")
    class ConfirmarTest {

        @Test
        @DisplayName("Deve confirmar todas as linhas e concluir o registro sem auditar falha")
        void deveConfirmarTodasAsLinhasSemFalha() {
            // Given
            ImportacaoConfirmacaoRequestDto pedido = new ImportacaoConfirmacaoRequestDto();

            // When
            Mockito.when(processamentoConsumoService.iniciarConfirmacao(1L, pedido, 1))
                    .thenReturn(List.of(10L, 11L));
            Mockito.when(processamentoConsumoService.confirmarLinha(1L, 10L, 1))
                    .thenReturn(criarResultado(10L, null));
            Mockito.when(processamentoConsumoService.confirmarLinha(1L, 11L, 1))
                    .thenReturn(criarResultado(11L, null));

            List<ImportacaoResultadoResponseDto> resultados = registroConsumoService.confirmar(1L, pedido, 1);

            // Then
            Assertions.assertEquals(2, resultados.size());
            Mockito.verify(processamentoConsumoService).concluirRegistro(1L);
            Mockito.verifyNoInteractions(auditoriaService);
        }

        @Test
        @DisplayName("Deve continuar processando quando uma linha falha")
        void deveContinuarProcessandoQuandoUmaLinhaFalha() {
            // Given
            ImportacaoConfirmacaoRequestDto pedido = new ImportacaoConfirmacaoRequestDto();
            Importacao registro = new Importacao();
            registro.setId(1L);

            // When
            Mockito.when(processamentoConsumoService.iniciarConfirmacao(1L, pedido, 1))
                    .thenReturn(List.of(10L, 11L));
            Mockito.when(processamentoConsumoService.confirmarLinha(1L, 10L, 1))
                    .thenThrow(new RuntimeException("Falha ao descontar"));
            Mockito.when(processamentoConsumoService.registrarFalha(1L, 10L))
                    .thenReturn(criarResultado(10L, "FALHA_PROCESSAMENTO"));
            Mockito.when(processamentoConsumoService.confirmarLinha(1L, 11L, 1))
                    .thenReturn(criarResultado(11L, null));
            Mockito.when(importacaoRepository.findById(1L)).thenReturn(Optional.of(registro));

            List<ImportacaoResultadoResponseDto> resultados = registroConsumoService.confirmar(1L, pedido, 1);

            // Then
            Assertions.assertEquals(2, resultados.size());
            Mockito.verify(processamentoConsumoService).confirmarLinha(1L, 11L, 1);
            Mockito.verify(auditoriaService).registrarFalha(
                    Mockito.any(), Mockito.any(), Mockito.any(), Mockito.any(),
                    Mockito.any(), Mockito.any(), Mockito.any(), Mockito.any()
            );
            Mockito.verify(processamentoConsumoService).concluirRegistro(1L);
        }
    }

    @Nested
    @DisplayName("Testes receber arquivo")
    class ReceberTest {

        @Test
        @DisplayName("Deve montar o resumo com linhas válidas e inválidas")
        void deveMontarResumoComLinhasValidasEInvalidas() {
            // Given
            Usuario usuario = new Usuario();
            usuario.setId(1);
            byte[] arquivo = "conteudo".getBytes();

            List<LinhaTxtDto> linhasLidas = List.of(
                    new LinhaTxtDto(1, "1", "Pizza Calabresa", "2", null),
                    new LinhaTxtDto(2, "abc", "Pizza", "2", "ID e quantidade devem ser inteiros positivos.")
            );

            // When
            Mockito.when(processamentoConsumoService.buscarUsuario(1)).thenReturn(usuario);
            Mockito.when(importacaoTxtParser.analisar(arquivo)).thenReturn(linhasLidas);
            Mockito.when(importacaoRepository.save(Mockito.any(Importacao.class))).thenAnswer(invocacao -> {
                Importacao registro = invocacao.getArgument(0);
                registro.setId(1L);
                return registro;
            });
            Mockito.when(importacaoLinhaRepository.countByImportacaoIdAndStatus(1L, StatusImportacaoLinhaEnum.PENDENTE))
                    .thenReturn(1L);
            Mockito.when(importacaoLinhaRepository.countByImportacaoIdAndStatus(1L, StatusImportacaoLinhaEnum.INVALIDA))
                    .thenReturn(1L);
            Mockito.when(importacaoLinhaRepository.countByImportacaoIdAndStatus(1L, StatusImportacaoLinhaEnum.PROCESSADA))
                    .thenReturn(0L);

            ImportacaoResumoResponseDto resumo = registroConsumoService.receber(
                    "vendas.txt", arquivo, LocalDate.of(2026, 12, 8), 1
            );

            // Then
            Assertions.assertEquals(1, resumo.getPendentes());
            Assertions.assertEquals(1, resumo.getInvalidas());
            Mockito.verify(processamentoConsumoService).prepararLinhaTxt(
                    Mockito.any(ImportacaoLinha.class), Mockito.eq(1), Mockito.eq("Pizza Calabresa"), Mockito.eq(2)
            );
        }

        @Test
        @DisplayName("Deve rejeitar arquivo sem nenhuma linha válida")
        void deveRejeitarArquivoSemLinhasValidas() {
            // Given
            Usuario usuario = new Usuario();
            usuario.setId(1);
            byte[] arquivo = "conteudo".getBytes();

            List<LinhaTxtDto> linhasLidas = List.of(
                    new LinhaTxtDto(1, "abc", "Pizza", "2", "ID e quantidade devem ser inteiros positivos.")
            );

            // When & Then
            Mockito.when(processamentoConsumoService.buscarUsuario(1)).thenReturn(usuario);
            Mockito.when(importacaoTxtParser.analisar(arquivo)).thenReturn(linhasLidas);
            Mockito.when(importacaoRepository.save(Mockito.any(Importacao.class))).thenAnswer(invocacao -> {
                Importacao registro = invocacao.getArgument(0);
                registro.setId(1L);
                return registro;
            });
            Mockito.when(importacaoLinhaRepository.countByImportacaoIdAndStatus(1L, StatusImportacaoLinhaEnum.PENDENTE))
                    .thenReturn(0L);

            ResponseStatusException exception = Assertions.assertThrows(
                    ResponseStatusException.class,
                    () -> registroConsumoService.receber("vendas.txt", arquivo, LocalDate.of(2026, 12, 8), 1)
            );

            Assertions.assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
            Mockito.verifyNoInteractions(auditoriaService);
        }
    }

    private ImportacaoResultadoResponseDto criarResultado(Long linhaId, String erroCodigo) {
        ImportacaoResultadoResponseDto resultado = new ImportacaoResultadoResponseDto();
        resultado.setLinhaId(linhaId);
        resultado.setErroCodigo(erroCodigo);
        return resultado;
    }
}
