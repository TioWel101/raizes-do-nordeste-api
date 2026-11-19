-- 1. TABELA DE PROMOCOES
CREATE TABLE promocao (
    id BIGINT AUTO_INCREMENT,

    nome VARCHAR(120) NOT NULL,
    descricao VARCHAR(500),

    tipo_desconto ENUM(
        'PERCENTUAL',
        'VALOR_FIXO'
    ) NOT NULL,

    valor_desconto DECIMAL(10,2) NOT NULL,

    data_inicio DATETIME NOT NULL,
    data_fim DATETIME NOT NULL,

    ativa BOOLEAN NOT NULL DEFAULT TRUE,

    data_criacao DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    data_atualizacao DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT pk_promocao PRIMARY KEY (id),

    CONSTRAINT chk_promocao_valor
        CHECK (valor_desconto > 0),

    CONSTRAINT chk_promocao_periodo
        CHECK (data_fim > data_inicio),

    CONSTRAINT chk_promocao_percentual
        CHECK (
            tipo_desconto <> 'PERCENTUAL'
            OR valor_desconto <= 100
        )
) ENGINE=InnoDB;


-- 2. PRODUTOS PARTICIPANTES DA PROMOCAO
CREATE TABLE promocao_produto (
    id BIGINT AUTO_INCREMENT,

    promocao_id BIGINT NOT NULL,
    produto_id BIGINT NOT NULL,

    data_criacao DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_promocao_produto PRIMARY KEY (id),

    CONSTRAINT uk_promocao_produto
        UNIQUE (promocao_id, produto_id),

    CONSTRAINT fk_promocao_produto_promocao
        FOREIGN KEY (promocao_id)
        REFERENCES promocao(id),

    CONSTRAINT fk_promocao_produto_produto
        FOREIGN KEY (produto_id)
        REFERENCES produto(id)
) ENGINE=InnoDB;


-- 3. INDICES PARA CONSULTAS
CREATE INDEX idx_promocao_periodo
ON promocao (data_inicio, data_fim);

CREATE INDEX idx_promocao_ativa
ON promocao (ativa);

CREATE INDEX idx_promocao_produto_produto
ON promocao_produto (produto_id);
