package br.com.caixa.lancamentos.exportacao;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import br.com.caixa.lancamentos.domain.Lancamento;
import br.com.caixa.lancamentos.domain.TipoLancamento;

/**
 * Gera o CSV do RF13 e do QA9, separado por ponto e vírgula. Os totais por data e as linhas de detalhe saem do mesmo conjunto de
 * registros, recebido de uma única consulta. Datas sem movimento aparecem com zero (RF7).
 */
public final class ExportacaoCsv {

    public static final String CABECALHO = "tipo_registro;data_referencia;id_lancamento;tipo_lancamento;"
            + "descricao;valor_centavos;creditos_centavos;debitos_centavos;movimento_liquido_centavos";

    private static final Comparator<Lancamento> ORDEM = Comparator
            .comparing(Lancamento::dataReferencia)
            .thenComparing(Lancamento::registradoEm)
            .thenComparing(l -> l.id().toString());

    private ExportacaoCsv() {
    }

    public static String gerar(LocalDate inicio, LocalDate fim, List<Lancamento> registros) {
        List<Lancamento> ordenados = registros.stream().sorted(ORDEM).toList();

        Map<LocalDate, long[]> totais = new TreeMap<>();
        for (LocalDate dia = inicio; !dia.isAfter(fim); dia = dia.plusDays(1)) {
            totais.put(dia, new long[] {0L, 0L});
        }
        for (Lancamento l : ordenados) {
            long[] t = totais.get(l.dataReferencia());
            if (t == null) {
                continue;
            }
            if (l.tipo() == TipoLancamento.CREDITO) {
                t[0] += l.valorCentavos();
            } else {
                t[1] += l.valorCentavos();
            }
        }

        List<String> linhas = new ArrayList<>();
        linhas.add(CABECALHO);
        for (Map.Entry<LocalDate, long[]> entrada : totais.entrySet()) {
            LocalDate dia = entrada.getKey();
            long creditos = entrada.getValue()[0];
            long debitos = entrada.getValue()[1];
            linhas.add(String.join(";", "consolidado", dia.toString(), "", "", "", "",
                    Long.toString(creditos), Long.toString(debitos), Long.toString(creditos - debitos)));
            for (Lancamento l : ordenados) {
                if (l.dataReferencia().equals(dia)) {
                    linhas.add(String.join(";", "detalhe", dia.toString(), l.id().toString(),
                            l.tipo().name(), escapar(l.descricao()), Long.toString(l.valorCentavos()),
                            "", "", ""));
                }
            }
        }
        return String.join("\n", linhas) + "\n";
    }

    static String escapar(String valor) {
        if (valor == null) {
            return "";
        }
        if (valor.contains(";") || valor.contains("\"") || valor.contains("\n") || valor.contains("\r")) {
            return "\"" + valor.replace("\"", "\"\"") + "\"";
        }
        return valor;
    }
}
