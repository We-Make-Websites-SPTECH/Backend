-- Atualização para bancos já criados antes do módulo de usuários/cargos/permissões.
-- Execute uma única vez no banco existente. Para banco novo, use schema.sql + data.sql.

START TRANSACTION;

-- Garante os dois cargos do sistema.
INSERT INTO cargo (nome, descricao)
VALUES ('Administrador', 'Administração da pizzaria')
ON DUPLICATE KEY UPDATE descricao = VALUES(descricao);

INSERT INTO cargo (nome, descricao)
VALUES ('Funcionário', 'Operação da pizzaria')
ON DUPLICATE KEY UPDATE descricao = VALUES(descricao);

-- Permissões do sistema.
INSERT INTO permissao (codigo, descricao)
VALUES
    ('ESTOQUE_VISUALIZAR', 'Visualizar estoque'),
    ('ESTOQUE_MOVIMENTAR', 'Movimentar estoque'),
    ('CARDAPIO_GERENCIAR', 'Gerenciar cardápio'),
    ('VENDAS_REGISTRAR', 'Registrar vendas'),
    ('VENDAS_DESFAZER', 'Desfazer registros'),
    ('ALERTAS_GERENCIAR', 'Gerenciar alertas'),
    ('AUDITORIA_CONSULTAR', 'Consultar auditoria'),
    ('USUARIOS_GERENCIAR', 'Gerenciar usuários'),
    ('CARGOS_GERENCIAR', 'Gerenciar cargos e permissões')
ON DUPLICATE KEY UPDATE descricao = VALUES(descricao);

-- Administrador recebe todas as permissões.
INSERT INTO permissao_cargo (permissao_id, cargo_id, created_at, created_by)
SELECT p.id, c.id, NOW(), 1
FROM permissao p
JOIN cargo c ON LOWER(c.nome) = LOWER('Administrador')
WHERE p.codigo IN (
    'ESTOQUE_VISUALIZAR',
    'ESTOQUE_MOVIMENTAR',
    'CARDAPIO_GERENCIAR',
    'VENDAS_REGISTRAR',
    'VENDAS_DESFAZER',
    'ALERTAS_GERENCIAR',
    'AUDITORIA_CONSULTAR',
    'USUARIOS_GERENCIAR',
    'CARGOS_GERENCIAR'
)
AND NOT EXISTS (
    SELECT 1 FROM permissao_cargo pc
    WHERE pc.permissao_id = p.id AND pc.cargo_id = c.id
);

-- Funcionário recebe as permissões operacionais.
INSERT INTO permissao_cargo (permissao_id, cargo_id, created_at, created_by)
SELECT p.id, c.id, NOW(), 1
FROM permissao p
JOIN cargo c ON LOWER(c.nome) = LOWER('Funcionário')
WHERE p.codigo IN (
    'ESTOQUE_VISUALIZAR',
    'ESTOQUE_MOVIMENTAR',
    'CARDAPIO_GERENCIAR',
    'VENDAS_REGISTRAR',
    'VENDAS_DESFAZER',
    'ALERTAS_GERENCIAR',
    'AUDITORIA_CONSULTAR'
)
AND NOT EXISTS (
    SELECT 1 FROM permissao_cargo pc
    WHERE pc.permissao_id = p.id AND pc.cargo_id = c.id
);

-- Move os usuários de demonstração para o cargo Funcionário.
DELETE uc
FROM usuario_cargo uc
JOIN usuario u ON u.id = uc.usuario_id
WHERE LOWER(u.email) IN ('operador@primarella.com', 'inativo@primarella.com');

INSERT INTO usuario_cargo (usuario_id, cargo_id, created_at, created_by)
SELECT u.id, c.id, NOW(), 1
FROM usuario u
JOIN cargo c ON LOWER(c.nome) = LOWER('Funcionário')
WHERE LOWER(u.email) IN ('operador@primarella.com', 'inativo@primarella.com')
AND NOT EXISTS (
    SELECT 1 FROM usuario_cargo uc
    WHERE uc.usuario_id = u.id AND uc.cargo_id = c.id
);

COMMIT;
