-- Passo 4 (plano da primeira fatia): o efeito único passa a depender só do identificador do evento.
-- A posição do feed não é necessária no consumo pela fila. Eventos já aplicados pelo feed continuam
-- registrados pelo mesmo evento_id, então a fila não os aplica de novo.

ALTER TABLE eventos_processados DROP COLUMN posicao;
