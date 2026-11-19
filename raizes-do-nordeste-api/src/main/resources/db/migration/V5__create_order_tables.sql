-- 1. TABELA DE PEDIDOS
CREATE TABLE pedido (
    id BIGINT AUTO_INCREMENT,
    unidade_id BIGINT NOT NULL,
    usuario_id BIGINT NOT NULL,

    codigo VARCHAR(30) NOT NULL,

    canal_pedido ENUM(
        'APP',
        'TOTEM',
        'BALCAO',
        'PICKUP',
        'WEB'
    ) NOT NULL,

    modalidade_atendimento ENUM(
        'RETIRADA',
        'LOCAL',
        'DELIVERY'
    ) NOT NULL,

    status ENUM(
        'AGUARDANDO_PAGAMENTO',
        'PAGO',
        'EM_PREPARACAO',
        'PRONTO',
        'EM_ENTREGA',
        'ENTREGUE',
        'CANCELADO'
    ) NOT NULL DEFAULT 'AGUARDANDO_PAGAMENTO',

    valor_subtotal DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    valor_desconto DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    valor_total DECIMAL(10,2) NOT NULL DEFAULT 0.00,

    observacao VARCHAR(500),

    data_pedido DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    data_atualizacao DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT pk_pedido PRIMARY KEY (id),

    CONSTRAINT uk_pedido_codigo UNIQUE (codigo),

    CONSTRAINT fk_pedido_unidade
        FOREIGN KEY (unidade_id)
        REFERENCES unidade(id),

    CONSTRAINT fk_pedido_usuario
        FOREIGN KEY (usuario_id)
        REFERENCES usuario(id),

    CONSTRAINT chk_pedido_subtotal
        CHECK (valor_subtotal >= 0),

    CONSTRAINT chk_pedido_desconto
        CHECK (valor_desconto >= 0),

    CONSTRAINT chk_pedido_total
        CHECK (valor_total >= 0),

    CONSTRAINT chk_pedido_valores
        CHECK (valor_total = valor_subtotal - valor_desconto)
) ENGINE=InnoDB;


-- 2. TABELA DE ITENS DO PEDIDO
CREATE TABLE item_pedido (
    id BIGINT AUTO_INCREMENT,
    pedido_id BIGINT NOT NULL,
    produto_id BIGINT NOT NULL,

    quantidade INT NOT NULL,
    preco_unitario DECIMAL(10,2) NOT NULL,

    observacao VARCHAR(255),

    data_criacao DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_item_pedido PRIMARY KEY (id),

    CONSTRAINT fk_item_pedido_pedido
        FOREIGN KEY (pedido_id)
        REFERENCES pedido(id),

    CONSTRAINT fk_item_pedido_produto
        FOREIGN KEY (produto_id)
        REFERENCES produto(id),

    CONSTRAINT chk_item_pedido_quantidade
        CHECK (quantidade > 0),

    CONSTRAINT chk_item_pedido_preco
        CHECK (preco_unitario >= 0)
) ENGINE=InnoDB;


-- 3. INDICES PARA CONSULTAS
CREATE INDEX idx_pedido_unidade
ON pedido (unidade_id);

CREATE INDEX idx_pedido_usuario
ON pedido (usuario_id);

CREATE INDEX idx_pedido_status
ON pedido (status);

CREATE INDEX idx_pedido_data
ON pedido (data_pedido);

CREATE INDEX idx_pedido_canal
ON pedido (canal_pedido);

CREATE INDEX idx_item_pedido_pedido
ON item_pedido (pedido_id);

CREATE INDEX idx_item_pedido_produto
ON item_pedido (produto_id);
