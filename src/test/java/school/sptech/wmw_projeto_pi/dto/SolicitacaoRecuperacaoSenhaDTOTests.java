package school.sptech.wmw_projeto_pi.dto;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import school.sptech.wmw_projeto_pi.dto.usuario.SolicitacaoRecuperacaoSenhaDTO;

import static org.assertj.core.api.Assertions.assertThat;

class SolicitacaoRecuperacaoSenhaDTOTests {

    private ValidatorFactory factory;
    private Validator validator;

    @BeforeEach
    void preparar() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterEach
    void finalizar() {
        factory.close();
    }

    @Test
    void deveAceitarEmailValidoComEspacosNasExtremidades() {
        SolicitacaoRecuperacaoSenhaDTO dto = solicitacao(" TESTE@EXAMPLE.COM ");

        assertThat(validator.validate(dto)).isEmpty();
    }

    @Test
    void deveRejeitarEmailNulo() {
        SolicitacaoRecuperacaoSenhaDTO dto = solicitacao(null);

        assertThat(validator.validate(dto)).isNotEmpty();
    }

    @Test
    void deveRejeitarEmailVazio() {
        SolicitacaoRecuperacaoSenhaDTO dto = solicitacao("");

        assertThat(validator.validate(dto)).isNotEmpty();
    }

    @Test
    void deveRejeitarEmailComApenasEspacos() {
        SolicitacaoRecuperacaoSenhaDTO dto = solicitacao("  ");

        assertThat(validator.validate(dto)).isNotEmpty();
    }

    @Test
    void deveRejeitarEmailComFormatoInvalido() {
        SolicitacaoRecuperacaoSenhaDTO dto = solicitacao("sem-arroba");

        assertThat(validator.validate(dto)).isNotEmpty();
    }

    @Test
    void deveRejeitarEmailAcimaDe255Caracteres() {
        SolicitacaoRecuperacaoSenhaDTO dto = solicitacao("a".repeat(256) + "@example.com");

        assertThat(validator.validate(dto)).isNotEmpty();
    }

    private SolicitacaoRecuperacaoSenhaDTO solicitacao(String email) {
        SolicitacaoRecuperacaoSenhaDTO dto = new SolicitacaoRecuperacaoSenhaDTO();
        dto.setEmail(email);
        return dto;
    }
}
