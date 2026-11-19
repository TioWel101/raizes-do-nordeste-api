CREATE TABLE unidade (

    -- 1. IDENTIFICACAO
    id BIGINT AUTO_INCREMENT,
    nome VARCHAR(120) NOT NULL,
    cnpj VARCHAR(14) NOT NULL,

    -- 2. CLASSIFICACAO DA UNIDADE
    tipo ENUM('MATRIZ', 'FILIAL') NOT NULL,

    -- 3. RELACIONAMENTO COM A MATRIZ
    matriz_id BIGINT,

    -- 4. GARANTIA DE UMA UNICA MATRIZ
    matriz_unica TINYINT
        GENERATED ALWAYS AS (
            CASE
                WHEN tipo = 'MATRIZ' THEN 1
                ELSE NULL
            END
        ) STORED,

    -- 5. CONTATO
    telefone VARCHAR(20),
    email VARCHAR(150),

    -- 6. ENDERECO
    cep VARCHAR(8) NOT NULL,
    logradouro VARCHAR(150) NOT NULL,
    numero VARCHAR(20) NOT NULL,
    complemento VARCHAR(100),
    bairro VARCHAR(100) NOT NULL,
    cidade VARCHAR(100) NOT NULL,
    estado CHAR(2) NOT NULL,

    -- 7. CONTROLE
    ativa BOOLEAN NOT NULL DEFAULT TRUE,

    -- 8. DATAS
    data_criacao DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    data_atualizacao DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,

    -- 9. CHAVE PRIMARIA
    CONSTRAINT pk_unidade
        PRIMARY KEY (id),

    -- 10. CNPJ NAO PODE SER REPETIDO
    CONSTRAINT uk_unidade_cnpj
        UNIQUE (cnpj),

    -- 11. APENAS UMA MATRIZ
    CONSTRAINT uk_unidade_matriz_unica
        UNIQUE (matriz_unica),

    -- 12. RELACIONAMENTO DA UNIDADE COM A MATRIZ
    CONSTRAINT fk_unidade_matriz
        FOREIGN KEY (matriz_id)
        REFERENCES unidade (id),

    -- 13. VALIDACAO DA HIERARQUIA
    CONSTRAINT chk_unidade_hierarquia
        CHECK (
            (tipo = 'MATRIZ' AND matriz_id IS NULL)
            OR
            (tipo = 'FILIAL' AND matriz_id IS NOT NULL)
        )

) ENGINE=InnoDB;
