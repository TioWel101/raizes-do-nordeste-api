-- 1. TABELA DE USUARIOS

CREATE TABLE usuario (

    id BIGINT AUTO_INCREMENT,

    nome VARCHAR(120) NOT NULL,

    email VARCHAR(150) NOT NULL,

    senha VARCHAR(255) NOT NULL,

    telefone VARCHAR(20),

    ativo BOOLEAN NOT NULL DEFAULT TRUE,

    data_criacao DATETIME NOT NULL
        DEFAULT CURRENT_TIMESTAMP,

    data_atualizacao DATETIME NOT NULL
        DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT pk_usuario
        PRIMARY KEY (id),

    CONSTRAINT uk_usuario_email
        UNIQUE (email)

) ENGINE=InnoDB;


-- 2. TABELA DE PERFIS

CREATE TABLE perfil (

    id BIGINT AUTO_INCREMENT,

    nome VARCHAR(30) NOT NULL,

    descricao VARCHAR(150),

    CONSTRAINT pk_perfil
        PRIMARY KEY (id),

    CONSTRAINT uk_perfil_nome
        UNIQUE (nome)

) ENGINE=InnoDB;


-- 3. RELACIONAMENTO ENTRE USUARIOS E PERFIS

CREATE TABLE usuario_perfil (

    usuario_id BIGINT NOT NULL,

    perfil_id BIGINT NOT NULL,

    data_atribuicao DATETIME NOT NULL
        DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_usuario_perfil
        PRIMARY KEY (usuario_id, perfil_id),

    CONSTRAINT fk_usuario_perfil_usuario
        FOREIGN KEY (usuario_id)
        REFERENCES usuario (id),

    CONSTRAINT fk_usuario_perfil_perfil
        FOREIGN KEY (perfil_id)
        REFERENCES perfil (id)

) ENGINE=InnoDB;


-- 4. RELACIONAMENTO ENTRE USUARIOS E UNIDADES

CREATE TABLE usuario_unidade (

    usuario_id BIGINT NOT NULL,

    unidade_id BIGINT NOT NULL,

    data_vinculo DATETIME NOT NULL
        DEFAULT CURRENT_TIMESTAMP,

    ativo BOOLEAN NOT NULL DEFAULT TRUE,

    CONSTRAINT pk_usuario_unidade
        PRIMARY KEY (usuario_id, unidade_id),

    CONSTRAINT fk_usuario_unidade_usuario
        FOREIGN KEY (usuario_id)
        REFERENCES usuario (id),

    CONSTRAINT fk_usuario_unidade_unidade
        FOREIGN KEY (unidade_id)
        REFERENCES unidade (id)

) ENGINE=InnoDB;


-- 5. CADASTRO DOS PERFIS INICIAIS

INSERT INTO perfil (nome, descricao) VALUES

('CLIENTE', 'Usuario que realiza pedidos'),

('ATENDENTE', 'Responsavel pelo atendimento'),

('COZINHA', 'Responsavel pela preparacao dos pedidos'),

('GERENTE', 'Responsavel pela gestao das unidades'),

('ADMINISTRADOR', 'Administrador central da rede');