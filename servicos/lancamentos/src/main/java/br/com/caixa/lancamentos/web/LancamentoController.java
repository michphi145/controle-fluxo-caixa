package br.com.caixa.lancamentos.web;

import java.security.Principal;
import java.time.LocalDate;
import java.util.List;

import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.com.caixa.lancamentos.domain.Lancamento;
import br.com.caixa.lancamentos.exportacao.ExportacaoCsv;
import br.com.caixa.lancamentos.service.LancamentoService;
import jakarta.validation.Valid;

@RestController
@Profile("!publicador")
@RequestMapping("/api/v1/lancamentos")
public class LancamentoController {

    private static final int TAMANHO_MAXIMO_CHAVE = 128;

    private final LancamentoService service;

    public LancamentoController(LancamentoService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<LancamentoResponse> registrar(
            @RequestHeader(name = "Idempotency-Key", required = false) String chave,
            @Valid @RequestBody LancamentoRequest request,
            Principal conta) {
        if (chave == null || chave.isBlank() || chave.length() > TAMANHO_MAXIMO_CHAVE) {
            throw new ChaveIdempotenciaInvalidaException(
                    "O cabeçalho Idempotency-Key é obrigatório e tem de 1 a 128 caracteres.");
        }
        Lancamento lancamento = service.registrar(conta.getName(), chave, request.tipo(), request.descricao(),
                request.valorCentavos(), request.dataReferencia());
        return ResponseEntity.status(HttpStatus.CREATED).body(LancamentoResponse.de(lancamento));
    }

    @GetMapping("/exportacao.csv")
    public ResponseEntity<String> exportar(@RequestParam LocalDate inicio, @RequestParam LocalDate fim) {
        if (inicio.isAfter(fim)) {
            throw new PeriodoInvalidoException("O parâmetro inicio não pode ser posterior a fim.");
        }
        String csv = ExportacaoCsv.gerar(inicio, fim, service.listar(inicio, fim));
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .body(csv);
    }

    @GetMapping
    public List<LancamentoResponse> listar(@RequestParam LocalDate inicio, @RequestParam LocalDate fim) {
        if (inicio.isAfter(fim)) {
            throw new PeriodoInvalidoException("O parâmetro inicio não pode ser posterior a fim.");
        }
        return service.listar(inicio, fim).stream().map(LancamentoResponse::de).toList();
    }
}
