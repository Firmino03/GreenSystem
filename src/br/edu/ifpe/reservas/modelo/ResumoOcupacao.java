package br.edu.ifpe.reservas.modelo;

import java.time.Duration;

public record ResumoOcupacao(String codigoArea, String nomeArea, int totalReservas, Duration total) {

    public String horasFormatadas() {
        return Reserva.formatarDuracao(total);
    }
}