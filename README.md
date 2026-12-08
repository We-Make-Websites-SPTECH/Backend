# Backend

Estrutura inicial do GitHub para o backend do serviço.

## Sistema de usuários, cargos e permissões

Este módulo adiciona a gestão de usuários, cargos e permissões. Todos os endpoints abaixo exigem o header:

```http
Usuario-Id: 1
```

O usuário informado precisa estar ativo e possuir o cargo **Administrador**. Caso contrário, a API responde `403`.

### Perfis

- **Administrador**: cargo fixo, identificado pelo nome. Possui todas as permissões automaticamente, não pode ser renomeado e sua matriz de permissões não pode ser alterada.
- **Funcionário**: perfil operacional. As telas e endpoints de gestão de usuários, cargos e permissões são exclusivos do Administrador.

### Endpoints

#### Usuários

| Método | URL | Descrição |
|---|---|---|
| GET | `/usuarios?busca=&ativo=&cargoId=` | Lista usuários, incluindo inativos |
| GET | `/usuarios/{id}` | Detalha um usuário |
| POST | `/usuarios` | Cadastra um usuário |
| PUT | `/usuarios/{id}` | Edita nome, e-mail, cargos e, opcionalmente, senha |
| PATCH | `/usuarios/{id}/status` | Ativa ou desativa um usuário |
| GET | `/usuarios/{id}/permissoes` | Lista as permissões efetivas do usuário |

Criar usuário:

```json
{
  "nome": "Usuário 4",
  "email": "usuario4@exemplo.com",
  "senha": "SenhaForte123",
  "cargoIds": [2]
}
```

Editar usuário:

```json
{
  "nome": "Usuário 4",
  "email": "usuario4@exemplo.com",
  "senha": "NovaSenha123",
  "cargoIds": [2]
}
```

Alterar status:

```json
{
  "ativo": false
}
```

#### Cargos

| Método | URL | Descrição |
|---|---|---|
| GET | `/cargos` | Lista cargos com suas permissões |
| GET | `/cargos/{id}` | Detalha um cargo |
| POST | `/cargos` | Cria um cargo |
| PUT | `/cargos/{id}` | Edita nome e descrição |
| PUT | `/cargos/{id}/permissoes` | Substitui a matriz de permissões |

Criar cargo:

```json
{
  "nome": "Atendente",
  "descricao": "Atendimento no balcão",
  "permissaoIds": [1, 4]
}
```

Atualizar permissões:

```json
{
  "permissaoIds": [1, 2, 4]
}
```

#### Permissões

| Método | URL | Descrição |
|---|---|---|
| GET | `/permissoes` | Lista todas as permissões |

### Respostas

Usuário:

```json
{
  "id": 4,
  "nome": "Usuário 4",
  "email": "usuario4@exemplo.com",
  "ativo": true,
  "cargos": [
    { "id": 2, "nome": "Funcionário" }
  ],
  "createdAt": "2026-12-06T10:00:00",
  "updatedAt": "2026-12-06T10:00:00"
}
```

Cargo:

```json
{
  "id": 1,
  "nome": "Administrador",
  "descricao": "Administração da pizzaria",
  "fixo": true,
  "permissoes": [
    {
      "id": 1,
      "codigo": "ESTOQUE_VISUALIZAR",
      "descricao": "Visualizar estoque"
    }
  ]
}
```

Permissão:

```json
{
  "id": 1,
  "codigo": "ESTOQUE_VISUALIZAR",
  "descricao": "Visualizar estoque"
}
```

### Regras de negócio

- E-mail normalizado para minúsculo e único.
- Senha obrigatória no cadastro e opcional na edição; armazenada com hash PBKDF2.
- Todo usuário precisa de pelo menos um cargo.
- Nome de cargo único, sem diferenciar maiúsculas/minúsculas.
- O cargo Administrador não pode ser renomeado.
- As permissões do cargo Administrador são sempre todas e não podem ser alteradas.
- Não é possível desativar o próprio usuário.
- Não é possível desativar ou remover o cargo do último Administrador ativo.
- Todas as alterações são registradas em `auditoria`, sem registrar senha ou hash.
- Erros previstos: `400` dados inválidos, `403` sem permissão, `404` não encontrado e `409` duplicidade.

### Banco de dados

- Banco novo: execute `schema.sql` e depois `data.sql`.
- Banco já existente: execute uma única vez `atualizacao-cargos-permissoes.sql`.
- Se o banco for anterior à auditoria, crie também a tabela `auditoria` usando o trecho correspondente do `schema.sql`.

A carga de demonstração cria:

- cargo `Administrador` com todas as permissões;
- cargo `Funcionário` com as permissões operacionais;
- usuário `demo@primarella.com` como Administrador;
- usuário `operador@primarella.com` como Funcionário;
- usuário `inativo@primarella.com` como Funcionário inativo.

Senha dos usuários de demonstração: `Primarella@2026`.

### Teste rápido no Postman

1. `POST /auth/login`

```json
{
  "email": "demo@primarella.com",
  "senha": "Primarella@2026"
}
```

O login retorna também os cargos do usuário, para o front-end esconder as telas administrativas:

```json
{
  "id": 1,
  "nome": "Mariana Costa",
  "email": "demo@primarella.com",
  "ativo": true,
  "cargos": [
    { "id": 1, "nome": "Administrador" }
  ]
}
```

2. Use o `id` retornado no header `Usuario-Id` das demais requisições.
3. `GET /permissoes`
4. `GET /cargos`
5. `POST /cargos`
6. `PUT /cargos/{id}/permissoes`
7. `GET /usuarios`
8. `POST /usuarios`
9. `PUT /usuarios/{id}`
10. `PATCH /usuarios/{id}/status`
11. Repita um endpoint de gestão com `Usuario-Id: 2` para confirmar o `403`.


## Solicitação de redefinição de senha

O funcionário informa o e-mail cadastrado e o sistema notifica um destinatário fixo.
O administrador confirma a identidade do funcionário e usa `PUT /usuarios/{id}`
para cadastrar uma nova senha definitiva. A solicitação não altera a senha e não
cria tokens, tabelas ou links de recuperação. O frontend ainda precisa integrar o fluxo.

### Configuração local

Preencha as variáveis `MAIL_*` do `.env.example` no `.env` local, ao lado do `pom.xml`,
preservando as variáveis do banco. Reinicie o backend após alterar a configuração.

- `MAIL_HOST=smtp.gmail.com` e `MAIL_PORT=587`: SMTP com STARTTLS obrigatório.
- `MAIL_USERNAME`: conta Gmail que envia a notificação (conta 1).
- `MAIL_PASSWORD`: senha de app dessa conta, não a senha normal. Configure localmente.
- `MAIL_FROM`: o mesmo endereço da conta 1.
- `MAIL_ADMIN_DESTINO`: sua segunda conta, que recebe como administrador. Não precisa fornecer a senha dela.

O `.env` não deve ser versionado; compartilhe somente o exemplo sem credenciais.
Sem configuração, os demais endpoints continuam disponíveis, mas tentativas de
envio retornam `503`. Os timeouts de conexão, leitura e escrita SMTP são de 5 segundos cada.

### Endpoint público

```http
POST /auth/solicitacoes-redefinicao
Content-Type: application/json

{"email":"funcionario@example.com"}
```

Não exige `Usuario-Id`. O endereço é normalizado antes da consulta.

| Status | Significado |
|---|---|
| `204` | Solicitação processada, sem corpo. Só usuários ativos geram e-mail. |
| `400` | E-mail vazio, inválido ou maior que 255 caracteres. |
| `429` | Limite de solicitações atingido; aguardar 60 segundos. |
| `503` | Configuração ou envio indisponível; mensagem genérica, sem detalhes SMTP. |

No frontend, para `204`, exibir: “Se houver uma conta ativa associada a este e-mail,
o administrador será notificado.” O e-mail contém apenas nome, e-mail e ID do cadastro,
além das instruções para o administrador; nunca inclui senha ou hash.

O limite de 60 segundos por e-mail também vale para contas inexistentes, inativas
e tentativas com falha. O controle é atômico, local a uma instância e reinicia com a aplicação.
A memória mantém no máximo 1000 endereços dentro da janela; ao atingir esse limite,
novos pedidos recebem `429`. Isso é uma proteção básica para a demonstração, não
substitui controle distribuído ou limitação por IP. O envio é síncrono; tempos de
resposta e falhas SMTP ainda podem revelar diferenças entre contas existentes e inexistentes.

### Validação e limitações

Os testes usam JUnit, Mockito e Bean Validation, sem MockMvc e sem envio real de e-mail.
Após configurar as contas, testar manualmente uma solicitação para um usuário ativo,
conferir a caixa do administrador, alterar a senha pela edição de usuários e validar
o login com a senha nova.

A edição administrativa existente verifica o cargo pelo header `Usuario-Id`, mas
esse header é informado pelo cliente e ainda não é vinculado a uma sessão/token autenticado.
Essa limitação de identidade permanece; autenticação com sessão/JWT está fora desta entrega.
