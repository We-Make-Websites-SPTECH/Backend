# Sistema de auditoria — proposta para este backend

> Documento de apoio ao projeto **wmw-projeto-pi** (Spring Boot + MySQL).
> Descreve o modelo de dados, as categorias de auditoria, os registros que devem ser auditados, o que já existe no código e o que falta implementar em cada service.
>
> Última atualização: 27/11/2026.

---

## 1. Ponto de partida: o que o projeto já tem

Antes de propor a tabela, vale separar três coisas que já existem (ou quase):

| Camada | O que é | Situação no projeto |
|---|---|---|
| **Livro operacional** | O que aconteceu com o estoque | `movimentacao_estoque` já faz isso muito bem: insumo, tipo, motivo, quantidade, usuário, data e vínculo com venda/consumo |
| **Histórico de negócio** | Como um dado evoluiu | `produto_insumo_historico` existe no `schema.sql` e no `data.sql`, mas **nenhum código Java grava nela** |
| **Trilha de auditoria** | Quem fez o quê, quando, de onde e com quais valores | **Não existe** |

Ou seja: **não precisa auditar de novo cada movimentação de estoque em detalhe**. `movimentacao_estoque` já é a trilha daquele domínio. A auditoria central deve registrar **ações**, principalmente as que alteram cadastros, alertas, receitas, estoque e importações — e apontar para o registro operacional quando fizer sentido (`movimentacao_id`, `importacao_id`).

### Escopo já definido

- **Não auditar autenticação**: login, logout e tentativas falhas de login ficam de fora.
- **Auditar gestão de usuários, cargos e permissões** (criação, alteração, desativação, vínculos).
- **Importação**: auditar somente **upload de TXT**, **confirmação da baixa** e **falha de processamento**.
- **Prévia manual não é auditada** (`POST /lancamentos/manuais/previa`).
- **Personalização de ingredientes não é auditada** (continua registrada em `importacao_linha_consumo`).
- A categoria `CONFIGURACAO` passa a se chamar **`ALERTAS`**.
- **Não existe categoria `SISTEMA`**: erros 500 e afins ficam somente em log de aplicação.

### Lacunas atuais que a auditoria vai expor

- `InsumoService.desativar()` não grava `updated_by`;
- a entity `Usuario` **não mapeia** `created_at`, `created_by`, `updated_at` e `updated_by`, embora essas colunas existam no `schema.sql`;
- `ImportacaoController.personalizar()` e `confirmar()` recebem `Usuario-Id`, mas **não persistem quem personalizou/confirmou** — `importacao` só guarda o criador;
- `cargo`, `permissao`, `permissao_cargo` e `usuario_cargo` existem no banco, mas não há código Java usando isso;
- `produto_insumo_historico` existe no banco, mas não tem entity, repository nem gravação;
- o usuário vem do header `Usuario-Id`, que é **falsificável**. A auditoria registra o que o cliente declarou; sem JWT/sessão, o "quem" não é confiável.

---

## 2. Modelo de dados proposto

Uma tabela append-only, centralizada:

```sql
CREATE TABLE auditoria (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    data_hora DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),

    usuario_id INT NOT NULL,                -- usuário que executou a ação
    usuario_email VARCHAR(255) NOT NULL,    -- snapshot: sobrevive a troca de e-mail/desativação
    usuario_nome VARCHAR(45) NOT NULL,      -- snapshot para consulta sem JOIN

    categoria VARCHAR(32) NOT NULL,         -- USUARIO_PERMISSAO, ESTOQUE, RECEITA...
    acao VARCHAR(32) NOT NULL,              -- CRIAR, ATUALIZAR, AJUSTE, CONFIRMAR...
    entidade VARCHAR(64) NULL,              -- insumo, produto, importacao...
    entidade_id VARCHAR(64) NULL,           -- id do registro afetado

    descricao VARCHAR(255) NOT NULL,        -- texto legível: "Ajuste de saldo da Mussarela de 45kg para 46,25kg"
    dados_anteriores TEXT NULL,             -- JSON serializado
    dados_novos TEXT NULL,                  -- JSON serializado
    campos_alterados VARCHAR(255) NULL,     -- "quantidade_atual,percentual_perda"

    origem VARCHAR(16) NOT NULL DEFAULT 'API',        -- API, TXT, MANUAL
    resultado VARCHAR(16) NOT NULL DEFAULT 'SUCESSO', -- SUCESSO, FALHA
    motivo_falha VARCHAR(255) NULL,

    ip VARCHAR(45) NULL,
    user_agent VARCHAR(255) NULL,
    request_id VARCHAR(64) NULL,            -- correlação com logs

    CONSTRAINT chk_aud_resultado CHECK (resultado IN ('SUCESSO','FALHA')),
    CONSTRAINT fk_aud_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id)
);
```

Índices mínimos:

```sql
CREATE INDEX idx_aud_data ON auditoria (data_hora);
CREATE INDEX idx_aud_usuario_data ON auditoria (usuario_id, data_hora);
CREATE INDEX idx_aud_categoria_data ON auditoria (categoria, data_hora);
CREATE INDEX idx_aud_entidade ON auditoria (entidade, entidade_id);
```

Observações:

- Use `TEXT` em vez de `JSON` para os campos de dados. O projeto usa H2 em modo MySQL nos testes (`ddl-auto=create-drop`), e `TEXT` evita divergência entre H2 e MySQL. Se quiser tipar como JSON no MySQL, use `@JdbcTypeCode(SqlTypes.JSON)`, mas o custo não compensa aqui.
- `usuario_email`/`usuario_nome` denormalizados são importantes: se o usuário for renomeado ou desativado, o histórico continua legível.
- Como não há eventos de login nem de sistema, **todo evento auditado tem usuário**. Por isso `usuario_id` pode ser `NOT NULL`.
- Não grave `senha`, hash, token nem corpo inteiro de requisição. Se houver CPF/telefone no futuro, mascarar.

### Enums sugeridos

```java
public enum CategoriaAuditoriaEnum {
    USUARIO_PERMISSAO,
    CADASTRO_INSUMO,
    CADASTRO_PRODUTO,
    RECEITA,
    ESTOQUE,
    IMPORTACAO,
    ALERTAS
}

public enum AcaoAuditoriaEnum {
    CRIAR, ATUALIZAR, DESATIVAR, REATIVAR,
    ENTRADA, SAIDA, AJUSTE, QUEBRA,
    UPLOAD, CONFIRMAR, FALHA_PROCESSAMENTO
}

public enum ResultadoAuditoriaEnum { SUCESSO, FALHA }

public enum OrigemAuditoriaEnum { API, TXT, MANUAL }
```

---

## 3. Quais registros auditar e em qual categoria

A regra geral: **audite ações que mudam estado; não audite leitura comum, validação 400 nem eventos de autenticação**.

| Categoria | Registros auditados | Ações | Origem no código atual |
|---|---|---|---|
| **USUARIO_PERMISSAO** | Criação/desativação/reativação de usuário, alteração de nome/e-mail, vínculo com cargo, alteração de permissões. **Não inclui login/logout/senha.** | `CRIAR`, `ATUALIZAR`, `DESATIVAR`, `REATIVAR` | `AuthService.cadastrar`; endpoints de gestão ainda não existem |
| **CADASTRO_INSUMO** | Criação, edição de nome/unidade/percentual de perda, desativação | `CRIAR`, `ATUALIZAR`, `DESATIVAR` | `InsumoService.create/update/desativar` |
| **CADASTRO_PRODUTO** | Criação, edição de nome/tipo/tamanho, ativação/desativação via `PUT` | `CRIAR`, `ATUALIZAR`, `DESATIVAR`, `REATIVAR` | `ProdutoService.create/update` (não há endpoint dedicado de desativar) |
| **RECEITA** | Inclusão de ingrediente, alteração de quantidade, remoção de ingrediente | `CRIAR`, `ATUALIZAR` | `ProdutoInsumoService.create/updateReceita` + `produto_insumo_historico` (histórico de negócio) + `auditoria` (trilha oficial) |
| **ESTOQUE** | Entrada (compra/outro), saída (quebra/outro), ajuste de saldo, quebra. Para ajuste, gravar saldo anterior e novo | `ENTRADA`, `SAIDA`, `AJUSTE`, `QUEBRA` | `EstoqueService.registrarEntrada/registrarSaida/ajustarSaldo`; `MovimentacaoEstoqueService.registrar` |
| **IMPORTACAO** | **Somente** upload de TXT, confirmação da baixa (TXT e manual) e falha de processamento — **uma linha por lote** | `UPLOAD`, `CONFIRMAR`, `FALHA_PROCESSAMENTO` | `RegistroConsumoService.receber/confirmar`; `ProcessamentoConsumoService.registrarFalha` |
| **ALERTAS** | Criação/alteração/desativação de limite de estoque baixo por cargo | `CRIAR`, `ATUALIZAR`, `DESATIVAR` | Tabela `alerta_estoque_baixo` existe, mas não há endpoints |

### O que **não** vale a pena auditar

- **Login, logout e tentativas falhas de login** — fora do escopo por decisão.
- **Prévia manual** (`POST /lancamentos/manuais/previa`) — fora do escopo.
- **Personalização de ingredientes** (`PATCH .../ingredientes`) — continua registrada em `importacao_linha_consumo`, mas não gera linha em `auditoria`.
- `GET /insumo`, `GET /produto`, `GET /receita`, `GET /importacoes` etc. — a menos que exista exigência de LGPD para acesso a dado pessoal ou exportação.
- Toda validação 400 (campo obrigatório, quantidade inválida). Gera ruído e não é evento de auditoria; isso é log de aplicação.
- Erros 500 e falhas técnicas — log de aplicação, não auditoria.
- O detalhe completo de cada movimentação de estoque. Registre a **ação** com referência ao `movimentacao_estoque.id` e os saldos antes/depois, não uma cópia da linha inteira.
- Cada insumo consumido durante a confirmação de uma importação. A confirmação gera uma linha de auditoria do lote; o detalhe fica em `movimentacao_estoque` e `importacao_linha_consumo`.

### Caso especial: receita

**Decisão:** manter as duas coisas.

- `produto_insumo_historico` continua sendo o **histórico de negócio** (ingrediente, quantidade anterior, quantidade nova, ação).
- `auditoria` é a **trilha oficial** (quem, quando, de onde, antes/depois).
- O `ProdutoInsumoService` grava nas duas: primeiro o histórico de negócio, depois o evento `RECEITA` na auditoria.
- A tabela `produto_insumo_historico` não será aposentada neste momento.

### Caso especial: produto desativado pelo `PUT`

Hoje o produto é desativado pelo mesmo endpoint de atualização:

- `PUT /produto/{id}` recebe `nome`, `ativo`, `tipo` e `tamanho` (todos `@NotNull`);
- `ProdutoService.update()` substitui a entidade inteira;
- para desativar, o cliente manda `ativo: false`; para reativar, `ativo: true`.

**Não é errado e funciona**, mas tem pontos de atenção:

| Ponto | Efeito |
|---|---|
| Status misturado com edição | O mesmo endpoint edita dados cadastrais e muda o ciclo de vida |
| `ativo` obrigatório em todo `PUT` | Um `ativo` desatualizado no front pode desativar/reativar sem querer |
| Substituição total | Duas edições simultâneas: a última sobrescreve a outra |
| Regras de negócio | Desativar pode exigir validações (produto em importação aberta, receita vinculada) |
| Auditoria | É preciso comparar `ativo` antes/depois para saber que houve desativação |

Há também uma inconsistência: insumo tem `DELETE /insumo/{id}` (desativação lógica); produto não tem endpoint equivalente.

**Decisão:** manter a desativação via `PUT`; não criar endpoint dedicado neste momento.

Na auditoria:

- `ativo` mudou de `true` → `false`: ação `DESATIVAR`;
- `ativo` mudou de `false` → `true`: ação `REATIVAR`;
- `ativo` mudou **e** outros campos também: uma linha `ATUALIZAR` com `campos_alterados` incluindo `ativo`;
- só nome/tipo/tamanho mudaram: `ATUALIZAR`.

Um endpoint dedicado (`DELETE /produto/{id}` ou `PATCH /produto/{id}/ativo`) fica como melhoria futura, fora do escopo atual. Independentemente disso, `InsumoService.desativar()` deve ser corrigido para gravar `updated_by`.

---

## 4. Como implementar

### Opção adotada: serviço de auditoria explícito + interceptor de contexto

Decisão fechada: serviço explícito, sem AOP e sem Envers. Não é a opção "mágica", mas é a que dá o melhor resultado para este projeto:

1. **`AuditoriaService.registrar(...)`** com sobrecargas, chamado dentro dos serviços de negócio.
2. **Interceptor** (`HandlerInterceptor`) que lê `Usuario-Id`, valida o usuário e guarda em um `ThreadLocal` (`AuditoriaContexto`): id, nome, e-mail, IP, user-agent, path e request-id.
3. O serviço monta o registro com o contexto e persiste.
4. Para alterações, o chamador passa `dadosAnteriores` e `dadosNovos` (pode ser um `Map<String,Object>` serializado com Jackson).

Vantagens: captura a intenção do negócio, permite before/after, funciona para falhas de processamento e não depende de proxy/AOP.

Transação:

- Eventos de **sucesso** devem ser gravados **na mesma transação** da mudança, para não existir auditoria de algo que sofreu rollback.
- Eventos de **falha** (por exemplo, `FALHA_PROCESSAMENTO` da importação) devem usar `REQUIRES_NEW`, porque a transação da linha que falhou será desfeita. No fluxo atual, `ProcessamentoConsumoService.registrarFalha` já tem sua própria `@Transactional`, então a auditoria pode ser gravada nela.
- Alternativa elegante: `@TransactionalEventListener(phase = AFTER_COMMIT)` para o sucesso.

### Alternativas não adotadas

| Abordagem | Prós | Contras |
|---|---|---|
| **AOP com `@Auditavel`** | Menos boilerplate, consistente | Antes/depois é difícil; proxy pode não interceptar chamadas internas; exige cuidado com transação |
| **Hibernate Envers (`@Audited`)** | Histórico automático por entidade, ótimo para "estado anterior" | Uma tabela por entidade, não cobre falhas de processamento, aumenta muito o schema, difícil de explicar em PI |
| **Triggers no MySQL** | Impossível burlar pela aplicação | Não tem o usuário da aplicação sem variável de sessão; difícil testar; acopla ao MySQL |

Ficam descartadas para o escopo atual. A abordagem adotada é o **serviço explícito**; um AOP para eventos simples pode ser reavaliado no futuro, mas não faz parte deste plano.

### Contexto do usuário

```java
public final class AuditoriaContexto {
    private static final ThreadLocal<DadosContexto> ATUAL = new ThreadLocal<>();
    // usuarioId, usuarioNome, usuarioEmail, ip, userAgent, requestId
}
```

Registrar o interceptor em uma `WebMvcConfigurer`. O interceptor deve **limpar o ThreadLocal no `afterCompletion`** para evitar vazamento entre requisições.

Limitação importante: enquanto o `Usuario-Id` for header, a auditoria registra a identidade **declarada**. **Decisão:** seguir com `Usuario-Id` por enquanto; JWT/sessão fica para uma etapa futura. A auditoria não substitui autenticação.

---

## 5. Consulta e API

Criar um controller somente leitura:

```http
GET /auditoria?categoria=ALERTAS&entidade=alerta_estoque_baixo&entidadeId=7
             &usuarioId=2&acao=ATUALIZAR&resultado=SUCESSO
             &de=2026-11-01&ate=2026-11-30&page=0&size=20
GET /auditoria/{id}
```

- Paginação obrigatória (`Pageable`), ordenação por `data_hora DESC`.
- DTO de resposta com nome/e-mail do usuário e os campos JSON já parseados (ou como string, para simplificar).
- Restringir a um cargo/permissão, por exemplo `AUDITORIA_CONSULTAR`, usando as tabelas `permissao`/`permissao_cargo` que já existem no schema. Sem isso, qualquer usuário lê a trilha inteira.
- Opcional: `GET /auditoria/export.csv` para o administrador.
- Opcional: KPIs no dashboard — ajustes por usuário, quebras por período, falhas de processamento por importação.

---

## 6. Integridade, retenção e segurança

- **Append-only**: o repositório de auditoria não deve expor `delete`/`update`. No MySQL, revogar `UPDATE`/`DELETE` do usuário da aplicação nessa tabela, ou criar trigger que bloqueie.
- **Não registrar dados sensíveis**: senha, hash, token, corpo completo. Se houver CPF/telefone no futuro, mascarar.
- **Retenção**: definir prazo (12–24 meses) e uma rotina de arquivamento/expurgo. Para PI, documentar a política já é suficiente.
- **Fuso**: gravar em UTC ou `America/Sao_Paulo` de forma consistente; `DATETIME(6)` ajuda na ordenação.
- **Opcional avançado**: encadeamento de hash (`hash_anterior`, `hash_registro`) para detectar adulteração. Bonito para a apresentação, mas só vale se sobrar tempo.
- **Volume**: se crescer muito, particionar por mês em `data_hora`. Para o escopo atual, índices bastam.

---

## 7. Plano de ação: o que já temos x o que falta

Legenda: ✅ pronto, 🟡 parcial, ⬜ não existe.

### 7.1 Infraestrutura de auditoria (do zero)

| Item | Já temos | O que falta |
|---|---|---|
| Tabela `auditoria` | — | DDL + índices no `schema.sql` |
| Enums | Enums de domínio (`MotivoMovimentacaoEnum`, `TipoMovimentacaoEnum`, etc.) | `CategoriaAuditoriaEnum`, `AcaoAuditoriaEnum`, `ResultadoAuditoriaEnum`, `OrigemAuditoriaEnum` |
| Entity/Repository | Padrão JPA já usado no projeto | `entity/Auditoria.java`, `repository/AuditoriaRepository.java` |
| Service | — | `AuditoriaService.registrar(...)` e `consultar(...)` + serialização JSON |
| Contexto | Header `Usuario-Id` nos controllers | `AuditoriaContexto` (ThreadLocal) + `HandlerInterceptor` + `WebMvcConfigurer` |
| Consulta | — | `AuditoriaController`, DTOs, mapper, paginação e filtros |
| Permissão | Tabelas `permissao` e `permissao_cargo` | Seed de `AUDITORIA_CONSULTAR` + checagem (depende do controle de permissões) |

### 7.2 O que já temos e o que falta em cada service

| Service / arquivo | Já temos | O que falta para auditar | Status |
|---|---|---|---|
| `AuthService` | `cadastrar`, `login` | Auditar `cadastrar` como `USUARIO_PERMISSAO`/`CRIAR`; **não** auditar `login`; definir o ator no autocadastro (o próprio usuário criado) | 🟡 |
| `Usuario` (entity) + `UsuarioRepository` | `id`, `nome`, `email`, `senha`, `ativo`; repository com `findByEmail`/`existsByEmail` | Mapear `created_at`, `created_by`, `updated_at` e `updated_by`, que já existem no schema | 🟡 |
| `InsumoService` | `create`, `update`, `desativar`; entity com `createdBy`/`updatedBy` | Auditar `CRIAR`/`ATUALIZAR`/`DESATIVAR` com before/after; corrigir `desativar` para setar `updatedBy` | 🟡 |
| `ProdutoService` | `create`, `update` (com `ativo`), entity com `createdBy`/`updatedBy` | Auditar `CRIAR`/`ATUALIZAR`; detectar transição de `ativo` e usar `DESATIVAR`/`REATIVAR`; decisão: manter a desativação via `PUT` | 🟡 |
| `ProdutoInsumoService` | `create`, `updateReceita`, entity com `createdBy`/`updatedBy` | Gravar `produto_insumo_historico` (`ADICIONADO`/`QUANTIDADE_ALTERADA`/`REMOVIDO`) + auditoria `RECEITA` | 🟡 |
| `MovimentacaoEstoqueService` | Ledger completo; atualiza saldo e `updatedBy`; centraliza `registrar(...)` | Auditar `ENTRADA`/`SAIDA`/`AJUSTE`/`QUEBRA` com saldo antes/depois e `movimentacao_id` | 🟡 |
| `EstoqueService` | `registrarEntrada`, `registrarSaida`, `ajustarSaldo`, `registrarSaidaPorConsumo` | Passar saldo antes/depois para a auditoria; **não** auditar cada insumo do consumo em massa (a confirmação do lote já cobre) | 🟡 |
| `RegistroConsumoService` | `receber` (upload TXT), `confirmar`, `listar`, `consultar`, `linhas` | Auditar `UPLOAD` após `receber`; auditar `CONFIRMAR` após `concluirRegistro` (uma linha por lote, vale para TXT e manual) | 🟡 |
| `ProcessamentoConsumoService` | `personalizar`, `iniciarConfirmacao`, `confirmarLinha`, `registrarFalha`, `concluirRegistro` | Agregar as falhas e auditar `FALHA_PROCESSAMENTO` **uma vez por lote**; **não** auditar `personalizar` | 🟡 |
| `LancamentoManualService` | `preparar`, `consultar`, `personalizar`, `confirmar` | Nada para `preparar`/`personalizar`; `confirmar` já delega para `RegistroConsumoService`, que será auditado | ✅ |
| Alertas (`alerta_estoque_baixo`) | Só a tabela no `schema.sql` | Entity, repository, service, controller, DTOs + auditoria `ALERTAS` | ⬜ |
| Cargo/Permissão (`cargo`, `permissao`, `usuario_cargo`, `permissao_cargo`) | Só as tabelas no `schema.sql` | Entities, repositories, services, controllers + auditoria `USUARIO_PERMISSAO` | ⬜ |
| `DashboardService` | KPIs de leitura | Nada — leitura não é auditada | ✅ |
| `schema.sql` | Tabelas de negócio | Tabela `auditoria` + índices | ⬜ |
| `data.sql` | Carga de demonstração | Opcional: permissões e alguns registros de auditoria de exemplo | ⬜ |

### 7.3 Detalhamento por service

**`AuthService` / `Usuario`**

- O que já existe: autocadastro e login.
- O que fazer:
  - adicionar os campos de auditoria na entity `Usuario` (`createdAt`, `createdBy`, `updatedAt`, `updatedBy`);
  - no `cadastrar`, gravar o usuário e registrar `USUARIO_PERMISSAO`/`CRIAR` com `usuario_id` = id do usuário criado (autocadastro) ou do admin (endpoint futuro);
  - **não** registrar `login` nem falhas de login;
  - para gestão de usuários/cargos/permissões, criar endpoints e auditar cada alteração.

**`InsumoService`**

- O que já existe: criação com saldo inicial, edição de nome/unidade/perda, desativação lógica.
- O que fazer:
  - capturar o estado anterior no `update` (nome, unidade, percentual de perda);
  - registrar `CADASTRO_INSUMO`/`CRIAR`, `ATUALIZAR` e `DESATIVAR`;
  - no `create`, incluir o saldo inicial na linha de `CRIAR` (não gerar uma segunda linha de estoque para `SALDO_INICIAL`);
  - corrigir `desativar` para setar `updatedBy` antes de salvar.

**`ProdutoService`**

- O que já existe: criação e atualização (com `ativo`).
- O que fazer:
  - capturar o estado anterior no `update`;
  - comparar `ativo` antes/depois e escolher a ação (`ATUALIZAR`, `DESATIVAR` ou `REATIVAR`);
  - registrar `CADASTRO_PRODUTO` com `campos_alterados`;
  - decisão: manter a desativação via `PUT`; não criar endpoint dedicado agora.

**`ProdutoInsumoService`**

- O que já existe: criação e atualização da receita; entity `ProdutoInsumo` com `createdBy`/`updatedBy`.
- O que falta: a tabela `produto_insumo_historico` não tem entity/repository e não é gravada.
- Decisão: manter `produto_insumo_historico` como histórico de negócio e gravar nela; a trilha oficial de auditoria vai para `auditoria`.
- O que fazer:
  - criar `ProdutoInsumoHistorico` + repository;
  - no `create`: gravar `ADICIONADO` para cada ingrediente;
  - no `updateReceita`: comparar antes/depois e gravar `QUANTIDADE_ALTERADA` (com quantidade anterior e nova) e `REMOVIDO` (com quantidade anterior);
  - registrar também `RECEITA`/`CRIAR` ou `ATUALIZAR` na auditoria central.

**`MovimentacaoEstoqueService` / `EstoqueService`**

- O que já existe: ledger completo; `registrar(...)` centraliza a atualização do saldo e do `updatedBy`; `EstoqueService` calcula perda, quantidade efetivada e ajuste.
- O que fazer:
  - no `MovimentacaoEstoqueService.registrar`, capturar `saldoAnterior` (antes de `insumo.setQuantidadeAtual(novoSaldo)`) e `saldoNovo`;
  - registrar `ESTOQUE` com `movimentacao_id`, motivo, quantidade, saldo anterior e saldo novo;
  - mapear motivo para ação: `COMPRA`/`OUTRO`/`SALDO_INICIAL` → `ENTRADA`; `QUEBRA` → `QUEBRA`; `AJUSTE` → `AJUSTE`; demais saídas → `SAIDA`;
  - **não** gerar auditoria para `CONSUMO_PRODUTO`: a confirmação do lote já registra o evento;
  - **não** gerar auditoria para `SALDO_INICIAL`: ele entra na linha de criação do insumo.

**`RegistroConsumoService` / `ProcessamentoConsumoService` / `LancamentoManualService`**

- O que já existe:
  - `receber`: cria a `importacao` e as linhas do TXT;
  - `confirmar`: inicia a confirmação, processa linha a linha, captura `RuntimeException` e chama `registrarFalha`;
  - `registrarFalha`: marca a linha como `INVALIDA` com `FALHA_PROCESSAMENTO`;
  - `LancamentoManualService.confirmar` delega para `RegistroConsumoService.confirmar`.
- O que fazer:
  - `UPLOAD`: após `receber`, registrar `IMPORTACAO`/`UPLOAD` com `importacao_id`, nome do arquivo, data de referência e contagens (válidas/inválidas);
  - `CONFIRMAR`: após `concluirRegistro`, registrar `IMPORTACAO`/`CONFIRMAR` com `importacao_id`, contagens de processadas/inválidas e resumo dos insumos movimentados;
  - `FALHA_PROCESSAMENTO`: coletar as falhas no loop de `confirmar` e registrar **uma linha por lote**, com a lista de `linha_id`, `erro_codigo` e `erro_mensagem` em `dados_novos`;
  - origem: `TXT` para upload TXT; `TXT` ou `MANUAL` na confirmação, lendo `importacao.origem`;
  - **não** registrar `preparar` (prévia manual) nem `personalizar`.

**Alertas**

- O que já existe: somente a tabela `alerta_estoque_baixo`.
- O que falta: entity, repository, service, controller e DTOs.
- O que fazer: CRUD do alerta e auditoria `ALERTAS` (`CRIAR`, `ATUALIZAR`, `DESATIVAR`).

**Cargo/Permissão**

- O que já existe: somente as tabelas `cargo`, `permissao`, `usuario_cargo` e `permissao_cargo`.
- O que falta: entities, repositories, services, controllers e DTOs.
- O que fazer: CRUD de cargos/permissões e vínculos, com auditoria `USUARIO_PERMISSAO`.

**`DashboardService`**

- Somente leitura. Não auditar.

### 7.4 Backlog priorizado (o que já pode ser implementado)

A ordem segue um critério prático: **primeiro o que não depende de endpoint novo**; depois o que depende de CRUD que ainda não existe. Alertas ficam por último.

| Ordem | Entrega | Depende de | Pode começar agora? |
|---|---|---|---|
| 1 | Tabela `auditoria` + índices no `schema.sql` | — | ✅ |
| 2 | Enums de auditoria | 1 | ✅ |
| 3 | `entity/Auditoria` + `repository/AuditoriaRepository` | 1, 2 | ✅ |
| 4 | `service/AuditoriaService` + serialização JSON | 2, 3 | ✅ |
| 5 | `config/AuditoriaContexto` + `HandlerInterceptor` + `WebMvcConfigurer` | 4 | ✅ |
| 6 | Auditoria em `InsumoService` + correção do `updatedBy` | 4, 5 | ✅ |
| 7 | Auditoria em `ProdutoService` (incluindo transição de `ativo`) | 4, 5 | ✅ |
| 8 | Auditoria em `MovimentacaoEstoqueService`/`EstoqueService` | 4, 5 | ✅ |
| 9 | `ProdutoInsumoService`: gravar `produto_insumo_historico` + auditoria `RECEITA` | 4, 5 | ✅ |
| 10 | Auditoria em `RegistroConsumoService`/`ProcessamentoConsumoService` (`UPLOAD`, `CONFIRMAR`, `FALHA_PROCESSAMENTO`) | 4, 5 | ✅ |
| 11 | Auditoria em `AuthService.cadastrar` + campos de auditoria na entity `Usuario` | 4, 5 | ✅ |
| 12 | `GET /auditoria` + DTOs + mapper + paginação/filtros | 1–5 | ✅ |
| 13 | Testes de auditoria dos services acima | 6–12 | ✅ |
| 14 | Imutabilidade da tabela (revogar `UPDATE`/`DELETE` ou trigger) | 1 | ✅ |
| 15 | CRUD de usuários/cargos/permissões | — | ⬜ endpoints não existem |
| 16 | Auditoria de usuários/cargos/permissões | 15 | ⬜ |
| 17 | CRUD de alertas (`alerta_estoque_baixo`) | — | ⬜ endpoints não existem |
| 18 | Auditoria de alertas | 17 | ⬜ (último) |
| 19 | JWT/sessão | — | ⏸️ fora do escopo imediato |

#### Fase 1 — Base (ordens 1–5)

- Criar tabela, enums, entity, repository, service e contexto.
- Ao final, `AuditoriaService.registrar(...)` deve funcionar em teste unitário, mesmo sem nenhum service de negócio integrado.

#### Fase 2 — Services com endpoints prontos (ordens 6–11)

Ordem sugerida por risco e simplicidade:

1. `InsumoService` — cadastro e edição de insumo; corrigir `updatedBy` no desativar.
2. `ProdutoService` — cadastro/edição e transição de `ativo`.
3. `MovimentacaoEstoqueService`/`EstoqueService` — ledger central; ajuste e quebra são os eventos mais sensíveis.
4. `ProdutoInsumoService` — receita; gravar histórico + auditoria.
5. `RegistroConsumoService`/`ProcessamentoConsumoService` — upload, confirmação e falha.
6. `AuthService.cadastrar` — criação de usuário; login não é auditado.

#### Fase 3 — Consulta (ordem 12)

- `AuditoriaController`, DTOs, mapper, filtros e paginação.
- A checagem por permissão `AUDITORIA_CONSULTAR` fica para quando o CRUD de cargos/permissões existir; até lá, o endpoint pode validar apenas se o usuário está ativo.

#### Fase 4 — Testes e imutabilidade (ordens 13–14)

- Testes de upload/confirmação/falha, ajuste com before/after, rollback e filtros.
- Bloquear `UPDATE`/`DELETE` na tabela de auditoria.

#### Fase 5 — Usuários/cargos/permissões (ordens 15–16)

- Primeiro criar os endpoints de gestão (hoje não existem).
- Depois auditar cada alteração como `USUARIO_PERMISSAO`.

#### Fase 6 — Alertas (ordens 17–18)

- Primeiro criar entity/repository/service/controller/DTOs de `alerta_estoque_baixo`.
- Depois auditar como `ALERTAS`.
- É a última entrega porque hoje só existe a tabela no schema.

#### Fora do escopo imediato

- JWT/sessão (decisão: seguir com `Usuario-Id`).
- Aposentar `produto_insumo_historico`.
- Endpoint dedicado para desativar produto.
- Hash chain de auditoria.

---

## 8. Decisões fechadas

| # | Decisão | Consequência prática |
|---|---|---|
| 1 | Manter `produto_insumo_historico` + auditoria central | `ProdutoInsumoService` grava nas duas; a trilha oficial é `auditoria` |
| 2 | Serviço explícito | `AuditoriaService.registrar(...)` chamado nos services; sem AOP/Envers |
| 3 | Seguir com `Usuario-Id` | JWT/sessão fica para depois; a identidade auditada é a declarada no header |
| 4 | Manter desativação de produto via `PUT` | Auditar transição de `ativo` (`DESATIVAR`/`REATIVAR`); sem endpoint novo |
| 5 | Uma linha de auditoria por lote na importação | `UPLOAD` 1/lote; `CONFIRMAR` 1/lote; `FALHA_PROCESSAMENTO` 1/lote agregando as linhas falhas |
| 6 | Auditar alertas/cargos/permissões só quando os endpoints existirem | Entram no fim do backlog, depois dos CRUDs |

### Pendências conhecidas

- Controle de permissão para consultar auditoria (`AUDITORIA_CONSULTAR`) depende do CRUD de cargos/permissões.
- JWT/sessão não entra agora; o header `Usuario-Id` continua sendo a identidade declarada.
- `InsumoService.desativar()` precisa gravar `updatedBy`.
- A entity `Usuario` precisa mapear os campos de auditoria que já existem no schema.
