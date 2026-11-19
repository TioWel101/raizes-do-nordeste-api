-- 1. ESTOQUE INDIVIDUAL POR UNIDADE

CREATE TABLE estoque_unidade (
    id BIGINT AUTO_INCREMENT,
    unidade_id BIGINT NOT NULL,
    produto_id BIGINT NOT NULL,

    quantidade_disponivel INT NOT NULL DEFAULT 0,
    quantidade_reservada INT NOT NULL DEFAULT 0,

    estoque_minimo INT NOT NULL DEFAULT 0,

    data_criacao DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    data_atualizacao DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT pk_estoque_unidade PRIMARY KEY (id),

    CONSTRAINT uk_estoque_unidade_produto
        UNIQUE (unidade_id, produto_id),

    CONSTRAINT fk_estoque_unidade_unidade
        FOREIGN KEY (unidade_id)
        REFERENCES unidade(id),

    CONSTRAINT fk_estoque_unidade_produto
        FOREIGN KEY (produto_id)
        REFERENCES produto(id),

    CONSTRAINT chk_estoque_quantidade
        CHECK (quantidade_disponivel >= 0),

    CONSTRAINT chk_estoque_reservado
        CHECK (quantidade_reservada >= 0),

    CONSTRAINT chk_estoque_minimo
        CHECK (estoque_minimo >= 0),

    CONSTRAINT chk_estoque_reserva_disponivel
        CHECK (quantidade_reservada <= quantidade_disponivel)
) ENGINE=InnoDB;


-- 2. HISTORICO DE MOVIMENTACOES DO ESTOQUE
CREATE TABLE movimentacao_estoque (
    id BIGINT AUTO_INCREMENT,
    estoque_unidade_id BIGINT NOT NULL,
    usuario_id BIGINT,

    tipo ENUM(
        'ENTRADA',
        'SAIDA',
        'RESERVA',
        'LIBERACAO',
        'AJUSTE'
    ) NOT NULL,

    quantidade INT NOT NULL,
    observacao VARCHAR(255),

    data_movimentacao DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_movimentacao_estoque PRIMARY KEY (id),

    CONSTRAINT fk_movimentacao_estoque
        FOREIGN KEY (estoque_unidade_id)
        REFERENCES estoque_unidade(id),

    CONSTRAINT fk_movimentacao_usuario
        FOREIGN KEY (usuario_id)
        REFERENCES usuario(id),

    CONSTRAINT chk_movimentacao_quantidade
        CHECK (quantidade > 0)
) ENGINE=InnoDB;


-- 3. INDICES PARA CONSULTAS
CREATE INDEX idx_estoque_produto
ON estoque_unidade (produto_id);

CREATE INDEX idx_estoque_unidade
ON estoque_unidade (unidade_id);

CREATE INDEX idx_movimentacao_data
ON movimentacao_estoque (data_movimentacao);

CREATE INDEX idx_movimentacao_usuario
ON movimentacao_estoque (usuario_id);
