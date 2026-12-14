package br.com.caixa.saldo.web;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.com.caixa.saldo.service.MovimentoDiarioService;

/** Consulta do movimento líquido diário por data e por intervalo (spec 03, RF8 e RF12). */
@RestController
@RequestMapping("/api/v1/movimentos-diarios")
public class MovimentosDiariosController {

    private final MovimentoDiarioService service;

    public MovimentosDiariosController(MovimentoDiarioService service) {
        this.service = service;
    }

    @GetMapping("/{data}")
    public MovimentoDiarioResponse porData(
            @PathVariable("data") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data) {
        return MovimentoDiarioResponse.de(service.dia(data));
    }

    @GetMapping
    public List<MovimentoDiarioResponse> porIntervalo(
            @RequestParam("inicio") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam("fim") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim) {
        return service.intervalo(inicio, fim).stream().map(MovimentoDiarioResponse::de).toList();
    }
}
