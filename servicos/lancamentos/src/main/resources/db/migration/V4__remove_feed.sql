-- Remove o feed por cursor (spec 02, alternativa validada e não adotada). O canal é o RabbitMQ (ADR2).
ALTER TABLE evento_outbox DROP CONSTRAINT IF EXISTS uq_evento_outbox_posicao;
ALTER TABLE evento_outbox DROP COLUMN IF EXISTS posicao;
DROP TABLE IF EXISTS contador_feed;
