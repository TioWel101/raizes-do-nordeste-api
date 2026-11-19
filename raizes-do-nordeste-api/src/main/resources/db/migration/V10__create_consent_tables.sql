-- 1. TABELA DE CONSENTIMENTOS
CREATE TABLE consentimento (
    id BIGINT AUTO_INCREMENT,

    usuario_id BIGINT NOT NULL,

    tipo_consentimento ENUM(
        'TERMOS_USO',
        'POLITICA_PRIVACIDADE',
        'TRATAMENTO_DADOS',
        'MARKETING'
    ) NOT NULL,

    versao_termo VARCHAR(30) NOT NULL,

    concedido BOOLEAN NOT NULL,

    data_consentimento DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    data_revogacao DATETIME,

    origem ENUM(
        'APP',
        'WEB',
        'TOTEM',
        'BALCAO'
    ) NOT NULL,

    data_criacao DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_consentimento PRIMARY KEY (id),

    CONSTRAINT fk_consentimento_usuario
        FOREIGN KEY (usuario_id)
        REFERENCES usuario(id),

    CONSTRAINT chk_consentimento_datas
        CHECK (
            (
                concedido = TRUE
                AND (
                    data_revogacao IS NULL
                    OR data_revogacao >= data_consentimento
                )
            )
            OR
            (
                concedido = FALSE
                AND data_revogacao IS NULL
            )
        )
) ENGINE=InnoDB;


-- 2. INDICES PARA CONSULTAS
CREATE INDEX idx_consentimento_usuario
ON consentimento (usuario_id);

CREATE INDEX idx_consentimento_tipo
ON consentimento (tipo_consentimento);

CREATE INDEX idx_consentimento_data
ON consentimento (data_consentimento);
