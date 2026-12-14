package br.com.caixa.saldo.web;

import java.net.URI;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import br.com.caixa.saldo.domain.PeriodoInvalidoException;

/** Erros em RFC 9457, com URNs no padrão do serviço de Lançamentos. */
@RestControllerAdvice
public class TratadorDeErros {

    @ExceptionHandler(PeriodoInvalidoException.class)
    ProblemDetail periodoInvalido(PeriodoInvalidoException erro) {
        return problema(HttpStatus.BAD_REQUEST, "urn:caixa:problema:periodo-invalido", "Período inválido",
                erro.getMessage());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ProblemDetail parametroInvalido(MethodArgumentTypeMismatchException erro) {
        return problema(HttpStatus.BAD_REQUEST, "urn:caixa:problema:parametro-invalido", "Parâmetro inválido",
                "O parâmetro " + erro.getName() + " não é uma data válida no formato AAAA-MM-DD.");
    }

    private static ProblemDetail problema(HttpStatus status, String tipo, String titulo, String detalhe) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(status, detalhe);
        problema.setType(URI.create(tipo));
        problema.setTitle(titulo);
        return problema;
    }
}
