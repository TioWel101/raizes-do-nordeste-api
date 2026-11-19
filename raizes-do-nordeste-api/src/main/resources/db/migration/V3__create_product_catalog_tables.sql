-- 1. TABELA DE CATEGORIAS
CREATE TABLE categoria (
    id BIGINT AUTO_INCREMENT,
    nome VARCHAR(80) NOT NULL,
    descricao VARCHAR(255),
    ativa BOOLEAN NOT NULL DEFAULT TRUE,
    data_criacao DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_categoria PRIMARY KEY (id),
    CONSTRAINT uk_categoria_nome UNIQUE (nome)
) ENGINE=InnoDB;


-- 2. TABELA DE PRODUTOS
CREATE TABLE produto (
    id BIGINT AUTO_INCREMENT,
    categoria_id BIGINT NOT NULL,
    nome VARCHAR(120) NOT NULL,
    descricao VARCHAR(500),
    codigo VARCHAR(40) NOT NULL,
    imagem_url VARCHAR(500),
    ativo BOOLEAN NOT NULL DEFAULT TRUE,
    data_criacao DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    data_atualizacao DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT pk_produto PRIMARY KEY (id),
    CONSTRAINT uk_produto_codigo UNIQUE (codigo),

    CONSTRAINT fk_produto_categoria
        FOREIGN KEY (categoria_id)
        REFERENCES categoria(id)
) ENGINE=InnoDB;


-- 3. TABELA DE HISTORICO DE PRECOS
CREATE TABLE preco_produto (
    id BIGINT AUTO_INCREMENT,
    produto_id BIGINT NOT NULL,
    valor DECIMAL(10,2) NOT NULL,
    inicio_vigencia DATETIME NOT NULL,
    fim_vigencia DATETIME,
    data_criacao DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_preco_produto PRIMARY KEY (id),

    CONSTRAINT fk_preco_produto
        FOREIGN KEY (produto_id)
        REFERENCES produto(id),

    CONSTRAINT chk_preco_valor
        CHECK (valor >= 0),

    CONSTRAINT chk_preco_vigencia
        CHECK (
            fim_vigencia IS NULL
            OR fim_vigencia > inicio_vigencia
        )
) ENGINE=InnoDB;


-- INDICE PARA CONSULTAS DE PRECO POR PRODUTO
CREATE INDEX idx_preco_produto_vigencia
ON preco_produto (produto_id, inicio_vigencia, fim_vigencia);
