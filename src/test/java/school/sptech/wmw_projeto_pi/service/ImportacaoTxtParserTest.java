package school.sptech.wmw_projeto_pi.service;

import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import school.sptech.wmw_projeto_pi.dto.interno.LinhaTxtDto;

// O parser não tem dependências, então não precisa de mocks
class ImportacaoTxtParserTest {

    private final ImportacaoTxtParser parser = new ImportacaoTxtParser();

    @Nested
    @DisplayName("Testes analisar arquivo")
    class AnalisarTest {

        @Test
        @DisplayName("Deve ler arquivo válido com cabeçalho")
        void deveLerArquivoValidoComCabecalho() {
            // Given
            byte[] arquivo = "ID;NOME;QUANTIDADE\n1;Pizza Calabresa;2\n2;Pizza Mussarela;1"
                    .getBytes(StandardCharsets.UTF_8);

            // When
            List<LinhaTxtDto> linhas = parser.analisar(arquivo);

            // Then
            Assertions.assertEquals(2, linhas.size());
            Assertions.assertEquals("1", linhas.get(0).getId());
            Assertions.assertEquals("2", linhas.get(0).getQuantidade());
            Assertions.assertEquals(2, linhas.get(0).getNumero());
            Assertions.assertNull(linhas.get(0).getErro());
        }

        @Test
        @DisplayName("Deve ler arquivo do Windows (CRLF) sem cabeçalho")
        void deveLerArquivoDoWindowsSemCabecalho() {
            // Given
            byte[] arquivo = "1;Pizza Calabresa;2\r\n2;Pizza Mussarela;1\r\n"
                    .getBytes(StandardCharsets.UTF_8);

            // When
            List<LinhaTxtDto> linhas = parser.analisar(arquivo);

            // Then
            Assertions.assertEquals(2, linhas.size());
            Assertions.assertEquals(1, linhas.get(0).getNumero());
            Assertions.assertEquals("2", linhas.get(0).getQuantidade());
            Assertions.assertNull(linhas.get(1).getErro());
        }

        @Test
        @DisplayName("Deve marcar erro na linha com colunas erradas")
        void deveMarcarErroNaLinhaComColunasErradas() {
            // Given
            byte[] arquivo = "1;Pizza Calabresa".getBytes(StandardCharsets.UTF_8);

            // When
            List<LinhaTxtDto> linhas = parser.analisar(arquivo);

            // Then
            Assertions.assertEquals(1, linhas.size());
            Assertions.assertEquals("Use exatamente ID;NOME;QUANTIDADE.", linhas.get(0).getErro());
        }

        @Test
        @DisplayName("Deve rejeitar arquivo que não está em UTF-8")
        void deveRejeitarArquivoQueNaoEUtf8() {
            // Given
            byte[] arquivo = "1;Pizza Média;2".getBytes(StandardCharsets.ISO_8859_1);

            // When & Then
            ResponseStatusException exception = Assertions.assertThrows(
                    ResponseStatusException.class,
                    () -> parser.analisar(arquivo)
            );

            Assertions.assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        }
    }
}
