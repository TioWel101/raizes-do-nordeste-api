-- 1. REGRAS DE FIDELIDADE
CREATE TABLE regra_fidelidade (
    id BIGINT AUTO_INCREMENT,

    nome VARCHAR(100) NOT NULL,
    descricao VARCHAR(255),

    valor_gasto DECIMAL(10,2) NOT NULL,
    pontos_gerados INT NOT NULL,

    ativa BOOLEAN NOT NULL DEFAULT TRUE,

    data_inicio DATETIME NOT NULL,
    data_fim DATETIME,

    data_criacao DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    data_atualizacao DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT pk_regra_fidelidade PRIMARY KEY (id),

    CONSTRAINT chk_fidelidade_valor_gasto
        CHECK (valor_gasto > 0),

    CONSTRAINT chk_fidelidade_pontos
        CHECK (pontos_gerados > 0),

    CONSTRAINT chk_fidelidade_periodo
        CHECK (
            data_fim IS NULL
            OR data_fim > data_inicio
        )
) ENGINE=InnoDB;


-- 2. CONTA DE FIDELIDADE DOS CLIENTES
CREATE TABLE conta_fidelidade (
    id BIGINT AUTO_INCREMENT,

    usuario_id BIGINT NOT NULL,

    saldo_pontos INT NOT NULL DEFAULT 0,
    total_pontos_acumulados INT NOT NULL DEFAULT 0,
    total_pontos_utilizados INT NOT NULL DEFAULT 0,

    ativa BOOLEAN NOT NULL DEFAULT TRUE,

    data_criacao DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    data_atualizacao DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT pk_conta_fidelidade PRIMARY KEY (id),

    CONSTRAINT uk_conta_fidelidade_usuario
        UNIQUE (usuario_id),

    CONSTRAINT fk_conta_fidelidade_usuario
        FOREIGN KEY (usuario_id)
        REFERENCES usuario(id),

    CONSTRAINT chk_conta_saldo
        CHECK (saldo_pontos >= 0),

    CONSTRAINT chk_conta_acumulados
        CHECK (total_pontos_acumulados >= 0),

    CONSTRAINT chk_conta_utilizados
        CHECK (total_pontos_utilizados >= 0)
) ENGINE=InnoDB;


-- 3. HISTORICO DE TRANSACOES DE FIDELIDADE
CREATE TABLE transacao_fidelidade (
    id BIGINT AUTO_INCREMENT,

    conta_fidelidade_id BIGINT NOT NULL,
    pedido_id BIGINT,

    tipo ENUM(
        'CREDITO',
        'DEBITO',
        'ESTORNO'
    ) NOT NULL,

    quantidade_pontos INT NOT NULL,

    descricao VARCHAR(255),

    data_transacao DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_transacao_fidelidade PRIMARY KEY (id),

    CONSTRAINT fk_transacao_conta
        FOREIGN KEY (conta_fidelidade_id)
        REFERENCES conta_fidelidade(id),

    CONSTRAINT fk_transacao_pedido
        FOREIGN KEY (pedido_id)
        REFERENCES pedido(id),

    CONSTRAINT chk_transacao_pontos
        CHECK (quantidade_pontos > 0)
) ENGINE=InnoDB;


-- 4. INDICES PARA CONSULTAS
CREATE INDEX idx_regra_fidelidade_ativa
ON regra_fidelidade (ativa);

CREATE INDEX idx_transacao_fidelidade_conta
ON transacao_fidelidade (conta_fidelidade_id);

CREATE INDEX idx_transacao_fidelidade_pedido
ON transacao_fidelidade (pedido_id);

CREATE INDEX idx_transacao_fidelidade_data
ON transacao_fidelidade (data_transacao);
