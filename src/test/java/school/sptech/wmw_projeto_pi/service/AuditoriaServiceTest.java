package school.sptech.wmw_projeto_pi.service;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import school.sptech.wmw_projeto_pi.config.AuditoriaContexto;
import school.sptech.wmw_projeto_pi.entity.Auditoria;
import school.sptech.wmw_projeto_pi.enums.AcaoAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.CategoriaAuditoriaEnum;
import school.sptech.wmw_projeto_pi.repository.AuditoriaRepository;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class AuditoriaServiceTest {

    @Mock
    private AuditoriaRepository auditoriaRepository;
    @Mock
    private JsonMapper jsonMapper;

    @InjectMocks
    private AuditoriaService auditoriaService;

    @Nested
    @DisplayName("Testes registrar auditoria")
    class RegistrarTest {

        @Test
        @DisplayName("Deve salvar a auditoria com o usuário do contexto")
        void deveSalvarAuditoriaComUsuarioDoContexto() {
            // Given
            AuditoriaContexto.limpar();
            AuditoriaContexto.definir(new AuditoriaContexto.DadosContexto(1, "Ana", "ana@exemplo.com"));

            // When
            auditoriaService.registrar(
                    CategoriaAuditoriaEnum.ESTOQUE, AcaoAuditoriaEnum.ENTRADA, "insumo", 10, "Entrada"
            );

            // Then
            Mockito.verify(auditoriaRepository).save(Mockito.any(Auditoria.class));

            AuditoriaContexto.limpar();
        }

        @Test
        @DisplayName("Deve lançar exceção quando não há usuário no contexto")
        void deveLancarExcecaoSemUsuarioNoContexto() {
            // Given
            AuditoriaContexto.limpar();

            // When & Then
            Assertions.assertThrows(
                    IllegalStateException.class,
                    () -> auditoriaService.registrar(
                            CategoriaAuditoriaEnum.ESTOQUE, AcaoAuditoriaEnum.ENTRADA, "insumo", 10, "Entrada"
                    )
            );

            Mockito.verify(auditoriaRepository, Mockito.never()).save(Mockito.any());
        }
    }
}
