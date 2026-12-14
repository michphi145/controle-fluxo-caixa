package br.com.caixa.lancamentos.publicacao;

/**
 * Falha ao publicar um evento. Quando o broker está indisponível, o lote para e o evento segue pendente.
 * Quando a mensagem é recusada ou não tem rota, só este evento fica pendente e o lote continua.
 */
public class FalhaDePublicacaoException extends RuntimeException {

    private final boolean brokerIndisponivel;

    public FalhaDePublicacaoException(String mensagem, boolean brokerIndisponivel, Throwable causa) {
        super(mensagem, causa);
        this.brokerIndisponivel = brokerIndisponivel;
    }

    public boolean interrompeLote() {
        return brokerIndisponivel;
    }
}
