package br.com.caixa.lancamentos.publicacao;

import java.time.Clock;
import java.time.Instant;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Lê as pendências elegíveis da outbox e publica em ordem. O evento só recebe publicado_em depois da
 * confirmação e do roteamento. Se o broker está indisponível, o lote para. Se a mensagem é recusada,
 * só aquele evento espera e os seguintes seguem.
 */
@Component
@Profile("publicador")
public class PublicadorPendentes {

    private final OutboxPublicacaoRepository outbox;
    private final PublicadorDeEventos publicador;
    private final PoliticaDeRetentativa politica;
    private final Clock relogio;
    private final int lote;

    public PublicadorPendentes(OutboxPublicacaoRepository outbox, PublicadorDeEventos publicador,
            PoliticaDeRetentativa politica, Clock relogio,
            @Value("${caixa.publicador.lote:100}") int lote) {
        this.outbox = outbox;
        this.publicador = publicador;
        this.politica = politica;
        this.relogio = relogio;
        this.lote = lote;
    }

    @Scheduled(fixedDelayString = "${caixa.publicador.intervalo-ms:1000}",
            initialDelayString = "${caixa.publicador.intervalo-ms:1000}")
    public void ciclo() {
        publicarPendentes();
    }

    /** Retorna o número de eventos confirmados neste ciclo. */
    public int publicarPendentes() {
        int publicados = 0;
        for (EventoPendente pendente : outbox.pendentes(Instant.now(relogio), lote)) {
            try {
                publicador.publicar(pendente.paraEvento());
            } catch (FalhaDePublicacaoException falha) {
                Instant proxima = Instant.now(relogio).plus(politica.esperaApos(pendente.tentativas() + 1));
                outbox.registrarFalha(pendente.id(), falha.getMessage(), proxima);
                if (falha.interrompeLote()) {
                    break;
                }
                continue;
            }
            outbox.marcarPublicado(pendente.id(), Instant.now(relogio));
            publicados++;
        }
        return publicados;
    }
}
