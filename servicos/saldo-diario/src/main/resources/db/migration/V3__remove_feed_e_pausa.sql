-- Passo 5 (plano da primeira fatia): o feed e a pausa do atualizador saem com o recorte de Lançamentos.
-- O consumo agora é só pela fila (spec 03). A V2 já removeu a posição de eventos_processados.

DROP TABLE cursor_feed;
DROP TABLE controle_atualizador;
