package br.edu.ifpe.reservas.modelo;

import java.time.Duration;

public record LinhaRelatorio(String codigoArea, String nomeArea, int totalReservas, 
    Duration reservado, Duration disponivel) {

    // Porcentagem do tempo disponível que foi reservado (de 0 a 100)
    public double taxaOcupacao() {
        if (disponivel.isZero()) {
            return 0.0;
        }
        return reservado.toMinutes() * 100.0 / disponivel.toMinutes();
    }
}