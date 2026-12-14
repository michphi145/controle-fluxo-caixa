package br.com.caixa.lancamentos.web;

import java.net.URI;

import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import br.com.caixa.lancamentos.domain.ConflitoDeIdempotenciaException;
import br.com.caixa.lancamentos.domain.DataForaDaJanelaException;

@RestControllerAdvice
@Profile("!publicador")
public class TratadorDeErros {

    @ExceptionHandler(DataForaDaJanelaException.class)
    ProblemDetail dataForaDaJanela(DataForaDaJanelaException ex) {
        return problema(HttpStatus.UNPROCESSABLE_ENTITY, "data-fora-da-janela",
                "Data fora da janela", ex.getMessage());
    }

    @ExceptionHandler(ConflitoDeIdempotenciaException.class)
    ProblemDetail conflitoDeIdempotencia(ConflitoDeIdempotenciaException ex) {
        return problema(HttpStatus.UNPROCESSABLE_ENTITY, "conflito-de-idempotencia",
                "Chave reutilizada com conteúdo diferente", ex.getMessage());
    }

    @ExceptionHandler(ChaveIdempotenciaInvalidaException.class)
    ProblemDetail chaveInvalida(ChaveIdempotenciaInvalidaException ex) {
        return problema(HttpStatus.BAD_REQUEST, "chave-idempotencia-invalida",
                "Chave de idempotência inválida", ex.getMessage());
    }

    @ExceptionHandler(PeriodoInvalidoException.class)
    ProblemDetail periodoInvalido(PeriodoInvalidoException ex) {
        return problema(HttpStatus.BAD_REQUEST, "periodo-invalido", "Período inválido", ex.getMessage());
    }

    @ExceptionHandler(ParametroInvalidoException.class)
    ProblemDetail parametroInvalido(ParametroInvalidoException ex) {
        return problema(HttpStatus.BAD_REQUEST, "parametro-invalido", "Parâmetro inválido", ex.getMessage());
    }

    private static ProblemDetail problema(HttpStatus status, String codigo, String titulo, String detalhe) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(status, detalhe);
        problema.setType(URI.create("urn:caixa:problema:" + codigo));
        problema.setTitle(titulo);
        return problema;
    }
}
