-- Estado de publicação da outbox (ADR2, spec 05). O publicador marca publicado_em só depois da
-- confirmação do broker e do roteamento. Eventos já existentes ficam pendentes (publicado_em NULL).
-- Antes de ligar o publicador sobre uma base reaproveitada, decidir o tratamento dos eventos já
-- aplicados (plano da primeira fatia, decisões fechadas). Esta migração não republica nada.
ALTER TABLE evento_outbox
    ADD COLUMN publicado_em TIMESTAMPTZ NULL,
    ADD COLUMN tentativas   INTEGER     NOT NULL DEFAULT 0 CHECK (tentativas >= 0),
    -- Só entram no lote pendentes com proxima_tentativa_em vencida (ou NULL): espera progressiva.
    ADD COLUMN proxima_tentativa_em TIMESTAMPTZ NULL,
    ADD COLUMN ultimo_erro  TEXT        NULL;

CREATE INDEX idx_evento_outbox_pendente ON evento_outbox (criado_em) WHERE publicado_em IS NULL;
