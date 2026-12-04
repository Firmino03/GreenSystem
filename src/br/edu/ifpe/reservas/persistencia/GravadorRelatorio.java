package br.edu.ifpe.reservas.persistencia;

import br.edu.ifpe.reservas.modelo.LinhaRelatorio;
import br.edu.ifpe.reservas.modelo.Reserva;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class GravadorRelatorio {
    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");

    private final Path pasta;

    public GravadorRelatorio(Path pasta) {
        this.pasta = pasta;
    }

    // Grava relatorios/AAAA-MM.txt (UTF-8) e devolve o caminho do arquivo
    public Path gravar(YearMonth mes, List<LinhaRelatorio> linhas) throws IOException {
        Files.createDirectories(pasta); // se a pasta já existe, não dá erro
        Path arquivo = pasta.resolve(mes + ".txt"); // YearMonth vira "2026-11"
        Files.write(arquivo, montarTexto(mes, linhas), StandardCharsets.UTF_8);
        return arquivo;
    }

    public static List<String> montarTexto(YearMonth mes, List<LinhaRelatorio> linhas) {
        List<String> texto = new ArrayList<>();
        String nomeDoMes = mes.getMonth().getDisplayName(TextStyle.FULL, PT_BR);
        texto.add("Relatório de reservas - " + nomeDoMes + " de " + mes.getYear());
        texto.add("");

        int totalReservas = 0;
        Duration totalReservado = Duration.ZERO;
        Duration totalDisponivel = Duration.ZERO;

        for (LinhaRelatorio linha : linhas) {
            texto.add(linha.codigoArea() + " | " + linha.nomeArea());
            texto.add("  Reservas: " + linha.totalReservas());
            texto.add("  Horas reservadas: " + Reserva.formatarDuracao(linha.reservado()));
            texto.add("  Horas disponíveis no mês: " + Reserva.formatarDuracao(linha.disponivel()));
            texto.add("  Taxa de ocupação: " + formatarTaxa(linha.taxaOcupacao()));
            texto.add("");

            totalReservas += linha.totalReservas();
            totalReservado = totalReservado.plus(linha.reservado());
            totalDisponivel = totalDisponivel.plus(linha.disponivel());
        }

        double taxaGeral = totalDisponivel.isZero()
                ? 0.0
                : totalReservado.toMinutes() * 100.0 / totalDisponivel.toMinutes();

        texto.add("Total geral");
        texto.add("  Reservas: " + totalReservas);
        texto.add("  Horas reservadas: " + Reserva.formatarDuracao(totalReservado));
        texto.add("  Horas disponíveis no mês: " + Reserva.formatarDuracao(totalDisponivel));
        texto.add("  Taxa de ocupação: " + formatarTaxa(taxaGeral));
        return texto;
    }

    // 1.1666 -> "1,2%" (com vírgula, no formato brasileiro)
    private static String formatarTaxa(double taxa) {
        return String.format(PT_BR, "%.1f%%", taxa);
    }
}