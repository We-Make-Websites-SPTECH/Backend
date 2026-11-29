package school.sptech.wmw_projeto_pi.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import school.sptech.wmw_projeto_pi.dto.importacao.ImportacaoConfirmacaoRequestDto;
import school.sptech.wmw_projeto_pi.dto.importacao.ImportacaoLinhaResponseDto;
import school.sptech.wmw_projeto_pi.dto.importacao.ImportacaoResumoResponseDto;
import school.sptech.wmw_projeto_pi.dto.importacao.ImportacaoResultadoResponseDto;
import school.sptech.wmw_projeto_pi.dto.interno.LinhaTxtDto;
import school.sptech.wmw_projeto_pi.entity.Importacao;
import school.sptech.wmw_projeto_pi.entity.ImportacaoLinha;
import school.sptech.wmw_projeto_pi.entity.ImportacaoLinhaConsumo;
import school.sptech.wmw_projeto_pi.entity.Usuario;
import school.sptech.wmw_projeto_pi.enums.AcaoAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.CategoriaAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.OrigemAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.OrigemRegistroEnum;
import school.sptech.wmw_projeto_pi.enums.StatusImportacaoEnum;
import school.sptech.wmw_projeto_pi.enums.StatusImportacaoLinhaEnum;
import school.sptech.wmw_projeto_pi.mapper.ImportacaoMapper;
import school.sptech.wmw_projeto_pi.repository.ImportacaoLinhaConsumoRepository;
import school.sptech.wmw_projeto_pi.repository.ImportacaoLinhaRepository;
import school.sptech.wmw_projeto_pi.repository.ImportacaoRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class RegistroConsumoService {
    private final ImportacaoRepository lotesRepository;
    private final ImportacaoLinhaRepository linhasRepository;
    private final ImportacaoLinhaConsumoRepository consumosRepository;
    private final ImportacaoTxtParser txtParser;
    private final ProcessamentoConsumoService processamentoConsumoService;
    private final AuditoriaService auditoriaService;

    public RegistroConsumoService(
            ImportacaoRepository lotesRepository,
            ImportacaoLinhaRepository linhasRepository,
            ImportacaoLinhaConsumoRepository consumosRepository,
            ImportacaoTxtParser txtParser,
            ProcessamentoConsumoService processamentoConsumoService,
            AuditoriaService auditoriaService) {
        this.lotesRepository = lotesRepository;
        this.linhasRepository = linhasRepository;
        this.consumosRepository = consumosRepository;
        this.txtParser = txtParser;
        this.processamentoConsumoService = processamentoConsumoService;
        this.auditoriaService = auditoriaService;
    }

    @Transactional
    public ImportacaoResumoResponseDto receber(String nomeArquivo, byte[] bytes, LocalDate dataReferencia, Integer usuarioId) {
        Usuario usuario = processamentoConsumoService.buscarUsuario(usuarioId);
        List<LinhaTxtDto> linhasRecebidas = txtParser.analisar(bytes);

        if (nomeArquivo == null) {
            nomeArquivo = "importacao.txt";
        }

        Importacao lote = new Importacao();
        lote.setNomeArquivo(ProcessamentoConsumoService.limitarTexto(nomeArquivo, 255));
        lote.setDataReferencia(dataReferencia);
        lote.setCreatedAt(LocalDateTime.now());
        lote.setUsuario(usuario);
        lotesRepository.save(lote);

        for (LinhaTxtDto linhaRecebida : linhasRecebidas) {
            Integer produtoId = ImportacaoTxtParser.converterParaInteiro(linhaRecebida.getId());
            Integer quantidade = ImportacaoTxtParser.converterParaInteiro(linhaRecebida.getQuantidade());
            String nomeProduto = linhaRecebida.getNome();

            if (nomeProduto.isBlank()) {
                nomeProduto = "Produto ID " + linhaRecebida.getId();
            }

            ImportacaoLinha linha = new ImportacaoLinha();
            linha.setImportacao(lote);
            linha.setNumeroLinha(linhaRecebida.getNumero());
            linha.setNomeAtual(ProcessamentoConsumoService.limitarTexto(nomeProduto, 255));
            linha.setQuantidadeAtual(quantidade);

            if (linhaRecebida.getErro() != null) {
                linha.setStatus(StatusImportacaoLinhaEnum.INVALIDA);
                linha.setErroCodigo("FORMATO_INVALIDO");
                linha.setErroMensagem(linhaRecebida.getErro());
                linhasRepository.save(linha);
            } else {
                processamentoConsumoService.prepararLinhaTxt(
                        linha, produtoId, linhaRecebida.getNome(), quantidade
                );
            }
        }

        validarExistenciaDeLinhasValidas(lote.getId());

        ImportacaoResumoResponseDto resumo = montarResumo(lote);

        Map<String, Object> dadosNovos = new LinkedHashMap<>();
        dadosNovos.put("importacao_id", lote.getId());
        dadosNovos.put("nome_arquivo", lote.getNomeArquivo());
        dadosNovos.put("data_referencia", lote.getDataReferencia());
        dadosNovos.put("origem", lote.getOrigem().name());
        dadosNovos.put("total_linhas", resumo.getPendentes() + resumo.getInvalidas() + resumo.getProcessadas());
        dadosNovos.put("validas", resumo.getPendentes());
        dadosNovos.put("invalidas", resumo.getInvalidas());

        auditoriaService.registrar(
                CategoriaAuditoriaEnum.IMPORTACAO,
                AcaoAuditoriaEnum.UPLOAD,
                "importacao",
                lote.getId(),
                "Upload do arquivo " + lote.getNomeArquivo() + " com "
                        + (resumo.getPendentes() + resumo.getInvalidas()) + " linha(s) ("
                        + resumo.getPendentes() + " válida(s), "
                        + resumo.getInvalidas() + " inválida(s))",
                null,
                dadosNovos,
                null,
                OrigemAuditoriaEnum.TXT
        );

        return resumo;
    }

    public void validarExistenciaDeLinhasValidas(Long id) {
        if (linhasRepository.countByImportacaoIdAndStatus(id, StatusImportacaoLinhaEnum.PENDENTE) == 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Registro sem linhas válidas. Corrija os dados e envie novamente."
            );
        }
    }

    @Transactional
    public List<ImportacaoResumoResponseDto> listar() {
        List<ImportacaoResumoResponseDto> registros = new ArrayList<>();

        for (Importacao lote : lotesRepository.findByStatusOrderByIdDesc(StatusImportacaoEnum.CONCLUIDO)) {
            ImportacaoResumoResponseDto resumo = montarResumo(lote);
            registros.add(resumo);
        }

        return registros;
    }

    @Transactional
    public ImportacaoResumoResponseDto consultar(Long id) {
        Importacao registro = buscarRegistro(id);

        return montarResumo(registro);
    }

    @Transactional
    public List<ImportacaoLinhaResponseDto> linhas(Long id) {
        buscarRegistro(id);
        List<ImportacaoLinhaResponseDto> detalhes = new ArrayList<>();

        for (ImportacaoLinha linha : linhasRepository.findByImportacaoIdOrderByNumeroLinhaAsc(id)) {
            List<ImportacaoLinhaConsumo> consumos = consumosRepository.findByLinhaIdOrderByInsumoIdAsc(linha.getId());
            ImportacaoLinhaResponseDto detalhe = ImportacaoMapper.toResponseDto(linha, consumos);
            detalhes.add(detalhe);
        }

        return detalhes;
    }

    public List<ImportacaoResultadoResponseDto> confirmar(
            Long id, ImportacaoConfirmacaoRequestDto confirmacaoRequest, Integer usuarioId) {
        List<Long> idsDasLinhas = processamentoConsumoService.iniciarConfirmacao(id, confirmacaoRequest, usuarioId);
        List<ImportacaoResultadoResponseDto> resultados = new ArrayList<>();
        List<Map<String, Object>> falhas = new ArrayList<>();

        for (Long linhaId : idsDasLinhas) {
            try {
                ImportacaoResultadoResponseDto resultado = processamentoConsumoService.confirmarLinha(id, linhaId, usuarioId);
                resultados.add(resultado);
            } catch (RuntimeException e) {
                ImportacaoResultadoResponseDto resultado = processamentoConsumoService.registrarFalha(id, linhaId);
                resultados.add(resultado);

                if (resultado.getErroCodigo() != null) {
                    Map<String, Object> falha = new LinkedHashMap<>();
                    falha.put("linha_id", resultado.getLinhaId());
                    falha.put("erro_codigo", resultado.getErroCodigo());
                    falha.put("erro_mensagem", resultado.getErroMensagem());
                    falhas.add(falha);
                }
            }
        }

        if (!falhas.isEmpty()) {
            Importacao lote = buscarRegistro(id);

            Map<String, Object> dadosNovos = new LinkedHashMap<>();
            dadosNovos.put("importacao_id", id);
            dadosNovos.put("origem", lote.getOrigem().name());
            dadosNovos.put("linhas", falhas);

            auditoriaService.registrarFalha(
                    CategoriaAuditoriaEnum.IMPORTACAO,
                    AcaoAuditoriaEnum.FALHA_PROCESSAMENTO,
                    "importacao",
                    id,
                    "Falha no processamento de " + falhas.size() + " linha(s) do registro " + id,
                    falhas.size() + " linha(s) não puderam ser processadas",
                    dadosNovos,
                    origemAuditoria(lote.getOrigem())
            );
        }

        processamentoConsumoService.concluirRegistro(id);

        return resultados;
    }

    private Importacao buscarRegistro(Long id) {
        Optional<Importacao> registroOptional = lotesRepository.findById(id);

        if (registroOptional.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Registro inexistente.");
        }

        return registroOptional.get();
    }

    private OrigemAuditoriaEnum origemAuditoria(OrigemRegistroEnum origem) {
        return origem == OrigemRegistroEnum.MANUAL
                ? OrigemAuditoriaEnum.MANUAL
                : OrigemAuditoriaEnum.TXT;
    }

    private ImportacaoResumoResponseDto montarResumo(Importacao lote) {
        Long quantidadePendente = linhasRepository.countByImportacaoIdAndStatus(lote.getId(), StatusImportacaoLinhaEnum.PENDENTE);
        Long quantidadeInvalida = linhasRepository.countByImportacaoIdAndStatus(lote.getId(), StatusImportacaoLinhaEnum.INVALIDA);
        Long quantidadeProcessada = linhasRepository.countByImportacaoIdAndStatus(lote.getId(), StatusImportacaoLinhaEnum.PROCESSADA);

        return new ImportacaoResumoResponseDto(
                lote.getId(),
                lote.getOrigem(),
                lote.getNomeArquivo(),
                lote.getDataReferencia(),
                lote.getCreatedAt(),
                lote.getStatus(),
                quantidadePendente,
                quantidadeInvalida,
                quantidadeProcessada
        );
    }
}
