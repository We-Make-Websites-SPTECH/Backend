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
