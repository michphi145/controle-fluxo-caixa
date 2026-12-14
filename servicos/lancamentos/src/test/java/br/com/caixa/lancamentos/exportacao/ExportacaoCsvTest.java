package br.com.caixa.lancamentos.exportacao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import br.com.caixa.lancamentos.domain.Lancamento;
import br.com.caixa.lancamentos.domain.TipoLancamento;

class ExportacaoCsvTest {

    private static final LocalDate DIA_1 = LocalDate.of(2026, 12, 12);
    private static final LocalDate DIA_2 = LocalDate.of(2026, 12, 13);

    private static Lancamento lancamento(TipoLancamento tipo, String descricao, long valor, LocalDate dia, String quando) {
        return new Lancamento(UUID.randomUUID(), tipo, descricao, valor, dia, Instant.parse(quando), "operador");
    }

    @Test
    void totaisSaoASomaDosDetalhesEDiasSemMovimentoFicamZerados() {
        List<Lancamento> registros = List.of(
                lancamento(TipoLancamento.CREDITO, "venda", 10000, DIA_2, "2026-12-13T10:00:00Z"),
                lancamento(TipoLancamento.DEBITO, "fornecedor", 4000, DIA_2, "2026-12-13T11:00:00Z"));

        List<String> linhas = ExportacaoCsv.gerar(DIA_1, DIA_2, registros).lines().toList();

        assertEquals(5, linhas.size());
        assertEquals(ExportacaoCsv.CABECALHO, linhas.get(0));
        assertEquals("consolidado;2026-12-12;;;;;0;0;0", linhas.get(1));
        assertEquals("consolidado;2026-12-13;;;;;10000;4000;6000", linhas.get(2));
        assertTrue(linhas.get(3).startsWith("detalhe;2026-12-13;"));
        assertTrue(linhas.get(4).startsWith("detalhe;2026-12-13;"));
    }

    @Test
    void consolidadoEhIgualAosDetalhesDoMesmoConjunto() {
        List<Lancamento> registros = List.of(
                lancamento(TipoLancamento.CREDITO, "a", 500, DIA_1, "2026-12-12T09:00:00Z"),
                lancamento(TipoLancamento.CREDITO, "b", 700, DIA_1, "2026-12-12T09:30:00Z"),
                lancamento(TipoLancamento.DEBITO, "c", 200, DIA_1, "2026-12-12T10:00:00Z"));

        List<String> linhas = ExportacaoCsv.gerar(DIA_1, DIA_1, registros).lines().toList();

        long creditos = 0;
        long debitos = 0;
        for (String linha : linhas.subList(1, linhas.size())) {
            String[] campos = linha.split(";", -1);
            if (campos[0].equals("detalhe")) {
                if (campos[3].equals("CREDITO")) {
                    creditos += Long.parseLong(campos[5]);
                } else {
                    debitos += Long.parseLong(campos[5]);
                }
            }
        }
        String[] total = linhas.get(1).split(";", -1);
        assertEquals("consolidado", total[0]);
        assertEquals(creditos, Long.parseLong(total[6]));
        assertEquals(debitos, Long.parseLong(total[7]));
        assertEquals(creditos - debitos, Long.parseLong(total[8]));
    }

    @Test
    void descricaoComVirgulaEAspasSaiEntreAspas() {
        List<Lancamento> registros = List.of(
                lancamento(TipoLancamento.CREDITO, "venda; \"premium\", loja", 100, DIA_1, "2026-12-12T09:00:00Z"));

        String csv = ExportacaoCsv.gerar(DIA_1, DIA_1, registros);

        assertTrue(csv.contains(";\"venda; \"\"premium\"\", loja\";"), csv);
    }

    @Test
    void periodoSemRegistrosTemUmaLinhaConsolidadaPorDia() {
        List<String> linhas = ExportacaoCsv.gerar(DIA_1, DIA_2, List.of()).lines().toList();

        assertEquals(3, linhas.size());
        assertEquals("consolidado;2026-12-12;;;;;0;0;0", linhas.get(1));
        assertEquals("consolidado;2026-12-13;;;;;0;0;0", linhas.get(2));
    }
}
