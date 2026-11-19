-- 1. ENDERECOS CADASTRADOS PELOS USUARIOS
CREATE TABLE endereco_usuario (
    id BIGINT AUTO_INCREMENT,
    usuario_id BIGINT NOT NULL,

    apelido VARCHAR(50),

    cep VARCHAR(8) NOT NULL,
    logradouro VARCHAR(150) NOT NULL,
    numero VARCHAR(20) NOT NULL,
    complemento VARCHAR(100),
    bairro VARCHAR(100) NOT NULL,
    cidade VARCHAR(100) NOT NULL,
    estado CHAR(2) NOT NULL,
    referencia VARCHAR(255),

    principal BOOLEAN NOT NULL DEFAULT FALSE,
    ativo BOOLEAN NOT NULL DEFAULT TRUE,

    data_criacao DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    data_atualizacao DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT pk_endereco_usuario PRIMARY KEY (id),

    CONSTRAINT fk_endereco_usuario
        FOREIGN KEY (usuario_id)
        REFERENCES usuario(id)
) ENGINE=InnoDB;


-- 2. ENDERECO UTILIZADO NO PEDIDO
CREATE TABLE endereco_pedido (
    id BIGINT AUTO_INCREMENT,
    pedido_id BIGINT NOT NULL,

    cep VARCHAR(8) NOT NULL,
    logradouro VARCHAR(150) NOT NULL,
    numero VARCHAR(20) NOT NULL,
    complemento VARCHAR(100),
    bairro VARCHAR(100) NOT NULL,
    cidade VARCHAR(100) NOT NULL,
    estado CHAR(2) NOT NULL,
    referencia VARCHAR(255),

    data_criacao DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_endereco_pedido PRIMARY KEY (id),

    CONSTRAINT uk_endereco_pedido UNIQUE (pedido_id),

    CONSTRAINT fk_endereco_pedido
        FOREIGN KEY (pedido_id)
        REFERENCES pedido(id)
) ENGINE=InnoDB;


-- 3. INDICES PARA CONSULTAS
CREATE INDEX idx_endereco_usuario_usuario
ON endereco_usuario (usuario_id);

CREATE INDEX idx_endereco_usuario_cep
ON endereco_usuario (cep);

CREATE INDEX idx_endereco_pedido_cep
ON endereco_pedido (cep);
