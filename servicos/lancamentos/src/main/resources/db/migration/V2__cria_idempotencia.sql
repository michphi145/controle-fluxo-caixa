-- Chave de idempotência escopada pelo estabelecimento (spec 01). A conta fica só para auditoria.
CREATE TABLE idempotencia (
    estabelecimento VARCHAR(64)  NOT NULL,
    conta           VARCHAR(64)  NOT NULL,
    chave           VARCHAR(128) NOT NULL,
    hash_requisicao CHAR(64)     NOT NULL,
    lancamento_id   UUID         NOT NULL,
    criado_em       TIMESTAMPTZ  NOT NULL,
    PRIMARY KEY (estabelecimento, chave),
    CONSTRAINT fk_idempotencia_lancamento
        FOREIGN KEY (lancamento_id) REFERENCES lancamento (id)
        DEFERRABLE INITIALLY DEFERRED
);
