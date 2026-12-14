CREATE TABLE lancamento (
    id              UUID         PRIMARY KEY,
    tipo            VARCHAR(10)  NOT NULL CHECK (tipo IN ('CREDITO', 'DEBITO')),
    descricao       VARCHAR(200) NOT NULL,
    valor_centavos  BIGINT       NOT NULL CHECK (valor_centavos > 0),
    data_referencia DATE         NOT NULL,
    registrado_em   TIMESTAMPTZ  NOT NULL
);

CREATE TABLE evento_outbox (
    id              UUID        PRIMARY KEY,
    lancamento_id   UUID        NOT NULL UNIQUE REFERENCES lancamento (id),
    criado_em       TIMESTAMPTZ NOT NULL
);
