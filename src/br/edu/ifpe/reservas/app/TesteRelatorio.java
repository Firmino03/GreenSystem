package br.edu.ifpe.reservas.app;

import br.edu.ifpe.reservas.excecao.RegraDeReservaException;
import br.edu.ifpe.reservas.modelo.Estufa;
import br.edu.ifpe.reservas.modelo.Horta;
import br.edu.ifpe.reservas.modelo.Reserva;
import br.edu.ifpe.reservas.modelo.Viveiro;
import br.edu.ifpe.reservas.persistencia.GravadorRelatorio;
import br.edu.ifpe.reservas.servico.GerenciadorReservas;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;

public class TesteRelatorio {

    private static final LocalDate HOJE = LocalDate.of(2026, 11, 10);

    public static void main(String[] args) throws Exception {
        GerenciadorReservas g = new GerenciadorReservas();
        g.cadastrarArea(new Horta("HOR01", "Horta Central", 20));   // 10h por dia
        g.cadastrarArea(new Estufa("EST01", "Estufa de Mudas", 10)); // 12h por dia
        g.cadastrarArea(new Viveiro("VIV01", "Viveiro Norte", 15));  // 14h por dia

        // Novembro: Horta com 2 reservas (1h30 + 2h00) e Estufa com 1 (1h00). Viveiro sem nenhuma.
        reservar(g, "HOR01", "12/11/2026", "14:00", "15:30");
        reservar(g, "HOR01", "13/11/2026", "09:00", "11:00");
        reservar(g, "EST01", "15/11/2026", "10:00", "11:00");
        // Dezembro: não pode contar no relatório de novembro
        reservar(g, "HOR01", "03/12/2026", "09:00", "10:00");

        System.out.println("--- 1) Relatório de novembro de 2026 ---");
        YearMonth novembro = Reserva.converterMes("11/2026");
        for (String linha : GravadorRelatorio.montarTexto(novembro, g.relatorioDoMes(novembro))) {
            System.out.println(linha);
        }

        System.out.println();
        System.out.println("--- 2) Relatório de dezembro de 2026 (31 dias) ---");
        YearMonth dezembro = Reserva.converterMes("12/2026");
        for (String linha : GravadorRelatorio.montarTexto(dezembro, g.relatorioDoMes(dezembro))) {
            System.out.println(linha);
        }

        System.out.println();
        System.out.println("--- 3) Gravar o arquivo (a pasta ainda não existe) ---");
        Path pasta = Files.createTempDirectory("greensystem-relatorios").resolve("relatorios");
        Path arquivo = new GravadorRelatorio(pasta).gravar(novembro, g.relatorioDoMes(novembro));
        System.out.println("  arquivo: " + arquivo.getFileName() + " (esperado 2026-11.txt)");
        System.out.println("  primeira linha: " + Files.readAllLines(arquivo, StandardCharsets.UTF_8).get(0));

        System.out.println();
        System.out.println("--- 4) Conversão do mês ---");
        mes("11/2026");
        mes("1/2026");
        mes("13/2026");
        mes("11/26");
        mes("abc");
        mes("");
    }

    private static void reservar(GerenciadorReservas g, String codigo, String data,
                                 String inicio, String fim) throws Exception {
        g.reservar(codigo, "Ana", Reserva.converterData(data),
                Reserva.converterHora(inicio), Reserva.converterHora(fim), "Teste", HOJE);
    }

    private static void mes(String texto) {
        try {
            System.out.println("  \"" + texto + "\" -> " + Reserva.converterMes(texto));
        } catch (RegraDeReservaException e) {
            System.out.println("  \"" + texto + "\" -> erro: " + e.getMessage());
        }
    }
}