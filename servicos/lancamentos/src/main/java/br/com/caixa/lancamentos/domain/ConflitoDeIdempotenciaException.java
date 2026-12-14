package br.com.caixa.lancamentos.domain;

public class ConflitoDeIdempotenciaException extends RuntimeException {

    public ConflitoDeIdempotenciaException() {
        super("A chave de idempotência já foi usada com um conteúdo diferente.");
    }
}
