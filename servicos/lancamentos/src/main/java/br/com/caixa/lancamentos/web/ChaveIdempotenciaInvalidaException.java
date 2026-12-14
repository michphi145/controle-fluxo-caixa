package br.com.caixa.lancamentos.web;

public class ChaveIdempotenciaInvalidaException extends RuntimeException {

    public ChaveIdempotenciaInvalidaException(String mensagem) {
        super(mensagem);
    }
}
