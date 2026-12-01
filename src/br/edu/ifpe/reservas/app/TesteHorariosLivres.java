package br.edu.ifpe.reservas.app;

import br.edu.ifpe.reservas.excecao.RegraDeReservaException;
import br.edu.ifpe.reservas.modelo.Estufa;
import br.edu.ifpe.reservas.modelo.Horta;
import br.edu.ifpe.reservas.modelo.IntervaloLivre;
import br.edu.ifpe.reservas.modelo.Reserva;
import br.edu.ifpe.reservas.servico.GerenciadorReservas;

import java.time.LocalDate;
import java.util.List;

public class TesteHorariosLivres {

    private static final LocalDate HOJE = LocalDate.of(2026, 11, 27);

    public static void main(String[] args) throws Exception {
        GerenciadorReservas g = new GerenciadorReservas();
        g.cadastrarArea(new Horta("HOR01", "Horta Central", 20));   // 08:00 às 18:00
        g.cadastrarArea(new Estufa("EST01", "Estufa de Mudas", 10)); // 07:00 às 19:00

        // Horta em 03/12: reservas com espaços entre elas e duas que só encostam
        reservar(g, "HOR01", "03/12/2026", "09:00", "10:30");
        reservar(g, "HOR01", "03/12/2026", "10:30", "11:30");
        reservar(g, "HOR01", "03/12/2026", "14:00", "15:00");

        // Horta em 04/12: o dia inteiro ocupado (5 reservas de 2 horas)
        reservar(g, "HOR01", "04/12/2026", "08:00", "10:00");
        reservar(g, "HOR01", "04/12/2026", "10:00", "12:00");
        reservar(g, "HOR01", "04/12/2026", "12:00", "14:00");
        reservar(g, "HOR01", "04/12/2026", "14:00", "16:00");
        reservar(g, "HOR01", "04/12/2026", "16:00", "18:00");

        // Estufa em 03/12: uma reserva na abertura e outra no fechamento
        reservar(g, "EST01", "03/12/2026", "07:00", "08:00");
        reservar(g, "EST01", "03/12/2026", "18:00", "19:00");

        System.out.println("--- 1) Horta 03/12 (esperado: 08:00-09:00, 11:30-14:00, 15:00-18:00) ---");
        mostrar(g, "HOR01", "03/12/2026");

        System.out.println("--- 2) Horta 05/12, sem reservas (esperado: 08:00-18:00) ---");
        mostrar(g, "HOR01", "05/12/2026");

        System.out.println("--- 3) Horta 04/12, dia inteiro ocupado (esperado: nenhum) ---");
        mostrar(g, "HOR01", "04/12/2026");

        System.out.println("--- 4) Estufa 03/12, reservas na abertura e no fechamento (esperado: 08:00-18:00) ---");
        mostrar(g, "EST01", "03/12/2026");

        System.out.println("--- 5) Estufa 03/12 não é afetada pelas reservas da Horta (esperado: igual ao anterior) ---");
        mostrar(g, "EST01", "03/12/2026");

        System.out.println("--- 6) Área que não existe ---");
        try {
            g.horariosLivres(Reserva.converterData("03/12/2026"), "XXX99");
            System.out.println("  ERRO: devia ter dado exceção");
        } catch (RegraDeReservaException e) {
            System.out.println("  tratado: " + e.getMessage());
        }
    }

    private static void reservar(GerenciadorReservas g, String codigo, String data,
                                 String inicio, String fim) throws Exception {
        g.reservar(codigo, "Ana", Reserva.converterData(data),
                Reserva.converterHora(inicio), Reserva.converterHora(fim), "Teste", HOJE);
    }

    private static void mostrar(GerenciadorReservas g, String codigo, String data) throws Exception {
        List<IntervaloLivre> livres = g.horariosLivres(Reserva.converterData(data), codigo);
        if (livres.isEmpty()) {
            System.out.println("  nenhum horário livre");
            return;
        }
        for (IntervaloLivre i : livres) {
            System.out.println("  " + Reserva.formatarHora(i.inicio()) + "-" + Reserva.formatarHora(i.fim())
                    + " (" + Reserva.formatarDuracao(i.duracao()) + ")");
        }
    }
}