-- 1. TABELA DE AUDITORIA
CREATE TABLE log_auditoria (
    id BIGINT AUTO_INCREMENT,

    usuario_id BIGINT,
    unidade_id BIGINT,

    acao ENUM(
        'INSERT',
        'UPDATE',
        'DELETE',
        'LOGIN',
        'LOGOUT',
        'CANCELAMENTO',
        'APROVACAO',
        'ESTORNO'
    ) NOT NULL,

    entidade VARCHAR(100) NOT NULL,
    registro_id BIGINT,

    dados_anteriores JSON,
    dados_novos JSON,

    ip_origem VARCHAR(45),

    data_criacao DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_log_auditoria PRIMARY KEY (id),

    CONSTRAINT fk_log_auditoria_usuario
        FOREIGN KEY (usuario_id)
        REFERENCES usuario(id),

    CONSTRAINT fk_log_auditoria_unidade
        FOREIGN KEY (unidade_id)
        REFERENCES unidade(id)
) ENGINE=InnoDB;


-- 2. INDICES PARA CONSULTAS
CREATE INDEX idx_auditoria_usuario
ON log_auditoria (usuario_id);

CREATE INDEX idx_auditoria_unidade
ON log_auditoria (unidade_id);

CREATE INDEX idx_auditoria_entidade
ON log_auditoria (entidade, registro_id);

CREATE INDEX idx_auditoria_acao
ON log_auditoria (acao);

CREATE INDEX idx_auditoria_data
ON log_auditoria (data_criacao);
