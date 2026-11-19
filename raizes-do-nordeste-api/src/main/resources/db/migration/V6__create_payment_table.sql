-- 1. TABELA DE PAGAMENTOS
CREATE TABLE pagamento (
    id BIGINT AUTO_INCREMENT,
    pedido_id BIGINT NOT NULL,

    metodo_pagamento ENUM(
        'PIX',
        'CARTAO_CREDITO',
        'CARTAO_DEBITO'
    ) NOT NULL,

    status ENUM(
        'PENDENTE',
        'APROVADO',
        'RECUSADO',
        'ESTORNADO'
    ) NOT NULL DEFAULT 'PENDENTE',

    valor DECIMAL(10,2) NOT NULL,

    codigo_transacao VARCHAR(100) UNIQUE,

    mensagem_retorno VARCHAR(255),

    data_pagamento DATETIME,
    data_estorno DATETIME,

    data_criacao DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_pagamento PRIMARY KEY (id),

    CONSTRAINT fk_pagamento_pedido
        FOREIGN KEY (pedido_id)
        REFERENCES pedido(id),

    CONSTRAINT chk_pagamento_valor
        CHECK (valor > 0),

    CONSTRAINT chk_pagamento_datas
        CHECK (
            data_estorno IS NULL
            OR data_pagamento IS NOT NULL
        )
) ENGINE=InnoDB;


-- 2. INDICES PARA CONSULTAS
CREATE INDEX idx_pagamento_pedido
ON pagamento (pedido_id);

CREATE INDEX idx_pagamento_status
ON pagamento (status);

CREATE INDEX idx_pagamento_data
ON pagamento (data_criacao);
