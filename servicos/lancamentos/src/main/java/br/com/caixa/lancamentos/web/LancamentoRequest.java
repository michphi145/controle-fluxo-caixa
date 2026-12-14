package br.com.caixa.lancamentos.web;

import java.time.LocalDate;

import br.com.caixa.lancamentos.domain.TipoLancamento;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record LancamentoRequest(
        @NotNull TipoLancamento tipo,
        @NotBlank @Size(max = 200) String descricao,
        @NotNull @Positive Long valorCentavos,
        @NotNull LocalDate dataReferencia) {
}
