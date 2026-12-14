-- Projeção do Saldo diário (spec 03). Guarda movimentos por data; abertura e fechamento são derivados na leitura.

CREATE TABLE projecao_diaria (
    data               DATE   PRIMARY KEY,
    creditos_centavos  BIGINT NOT NULL DEFAULT 0 CHECK (creditos_centavos >= 0),
    debitos_centavos   BIGINT NOT NULL DEFAULT 0 CHECK (debitos_centavos >= 0)
);

-- Efeito único (RNF6): o identificador do evento da outbox é a chave.
CREATE TABLE eventos_processados (
    evento_id    UUID PRIMARY KEY,
    posicao      BIGINT NOT NULL,
    aplicado_em  TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Último ponto confirmado do feed. Avança na mesma transação do efeito.
CREATE TABLE cursor_feed (
    id              SMALLINT PRIMARY KEY CHECK (id = 1),
    ultima_posicao  BIGINT NOT NULL DEFAULT 0 CHECK (ultima_posicao >= 0)
);
INSERT INTO cursor_feed (id, ultima_posicao) VALUES (1, 0);

-- Pausa operacional do atualizador (spec 03, controle do atualizador).
CREATE TABLE controle_atualizador (
    chave     VARCHAR(40) PRIMARY KEY,
    pausado   BOOLEAN NOT NULL DEFAULT false
);
INSERT INTO controle_atualizador (chave, pausado) VALUES ('saldo_diario', false);
