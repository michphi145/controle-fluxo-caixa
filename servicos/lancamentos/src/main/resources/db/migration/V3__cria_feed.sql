-- Posição sequencial do feed por cursor (spec 02). O contador tem uma linha só, bloqueada na gravação.
CREATE TABLE contador_feed (
    id             SMALLINT PRIMARY KEY CHECK (id = 1),
    ultima_posicao BIGINT   NOT NULL CHECK (ultima_posicao >= 0)
);

INSERT INTO contador_feed (id, ultima_posicao) VALUES (1, 0);

ALTER TABLE evento_outbox ADD COLUMN posicao BIGINT;

-- Eventos já gravados recebem posições em ordem de criação. O desempate é o id.
UPDATE evento_outbox e
SET posicao = ordenado.linha
FROM (
    SELECT id, ROW_NUMBER() OVER (ORDER BY criado_em, id) AS linha
    FROM evento_outbox
) ordenado
WHERE e.id = ordenado.id;

-- O contador começa no maior valor atribuído, ou em zero para uma base vazia.
UPDATE contador_feed
SET ultima_posicao = COALESCE((SELECT MAX(posicao) FROM evento_outbox), 0)
WHERE id = 1;

ALTER TABLE evento_outbox ALTER COLUMN posicao SET NOT NULL;
ALTER TABLE evento_outbox ADD CONSTRAINT uq_evento_outbox_posicao UNIQUE (posicao);
