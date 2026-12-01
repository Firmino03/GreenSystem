package br.edu.ifpe.reservas.app;

import br.edu.ifpe.reservas.excecao.RegraDeReservaException;
import br.edu.ifpe.reservas.modelo.AreaDeCultivo;
import br.edu.ifpe.reservas.modelo.Estufa;
import br.edu.ifpe.reservas.modelo.Horta;
import br.edu.ifpe.reservas.modelo.IntervaloLivre;
import br.edu.ifpe.reservas.modelo.Reserva;
import br.edu.ifpe.reservas.modelo.Viveiro;
import br.edu.ifpe.reservas.servico.GerenciadorReservas;

import java.time.LocalDate;

public class TesteBuscaArea {

    private static final LocalDate HOJE = LocalDate.of(2026, 12, 1);

    public static void main(String[] args) throws Exception {
        GerenciadorReservas g = new GerenciadorReservas();
        g.cadastrarArea(new Horta("HOR01", "Horta Central", 20));
        g.cadastrarArea(new Horta("HOR02", "Horta Sul", 10));
        g.cadastrarArea(new Estufa("EST01", "Estufa de Mudas", 10));
        g.cadastrarArea(new Viveiro("VIV01", "Viveiro Norte", 15));

        System.out.println("--- Pelo código (esperado: EST01 nas três) ---");
        buscar(g, "EST01");
        buscar(g, "est01");
        buscar(g, "Est01");

        System.out.println("--- Pelo nome (esperado: EST01 nas três) ---");
        buscar(g, "Estufa de Mudas");
        buscar(g, "estufa de mudas");
        buscar(g, "ESTUFA DE MUDAS");

        System.out.println("--- Pelo tipo, quando só há uma (esperado: EST01, EST01, EST01, VIV01, VIV01) ---");
        buscar(g, "Estufa");
        buscar(g, "estufa");
        buscar(g, "ESTUFA");
        buscar(g, "Viveiro");
        buscar(g, "  viveiro  ");

        System.out.println("--- Nome de uma das hortas (esperado: HOR02) ---");
        buscar(g, "horta sul");

        System.out.println("--- Tipo com duas áreas (esperado: erro pedindo o código) ---");
        buscar(g, "Horta");

        System.out.println("--- Casos de erro ---");
        buscar(g, "Pomar");
        buscar(g, "");

        System.out.println("--- Usando o nome ou o tipo em reservar, agenda e horários livres ---");
        LocalDate dia = Reserva.converterData("02/12/2026");
        Reserva r = g.reservar("estufa", "Cláudia", dia,
                Reserva.converterHora("09:00"), Reserva.converterHora("09:30"), "visita", HOJE);
        System.out.println("  reservou com 'estufa' -> #" + r.getNumero() + " na " + r.getArea().getCodigo());
        System.out.println("  agenda de 'Estufa de Mudas': " + g.agendaDoDia(dia, "Estufa de Mudas").size()
                + " reserva(s) (esperado 1)");
        for (IntervaloLivre i : g.horariosLivres(dia, "ESTUFA")) {
            System.out.println("  livre: " + Reserva.formatarHora(i.inicio()) + "-" + Reserva.formatarHora(i.fim())
                    + " (esperado: 07:00-09:00 e 09:30-19:00)");
        }
        try {
            g.reservar("Horta", "Ana", dia, Reserva.converterHora("10:00"), Reserva.converterHora("11:00"), "x", HOJE);
            System.out.println("  ERRO: devia ter recusado a área ambígua");
        } catch (RegraDeReservaException e) {
            System.out.println("  reservar em 'Horta' -> " + e.getMessage());
        }
    }

    private static void buscar(GerenciadorReservas g, String texto) {
        try {
            AreaDeCultivo area = g.buscarArea(texto);
            System.out.println("  \"" + texto + "\" -> " + area.getCodigo());
        } catch (RegraDeReservaException e) {
            System.out.println("  \"" + texto + "\" -> erro: " + e.getMessage());
        }
    }
}