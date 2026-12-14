package br.com.caixa.lancamentos.publicacao;

/** Porta de publicação. A implementação do MVP1 usa RabbitMQ (ADR2). */
public interface PublicadorDeEventos {

    /** Retorna só depois da confirmação do broker e do roteamento. Lança FalhaDePublicacaoException caso contrário. */
    void publicar(EventoLancamentoRegistrado evento);
}
