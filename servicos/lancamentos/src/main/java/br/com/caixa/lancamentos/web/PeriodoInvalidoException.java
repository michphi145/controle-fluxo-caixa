package br.com.caixa.lancamentos.web;

public class PeriodoInvalidoException extends RuntimeException {

    public PeriodoInvalidoException(String mensagem) {
        super(mensagem);
    }
}
