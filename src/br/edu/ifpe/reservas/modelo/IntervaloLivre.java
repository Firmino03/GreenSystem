package br.edu.ifpe.reservas.modelo;

import java.time.Duration;
import java.time.LocalTime;

public record IntervaloLivre(LocalTime inicio, LocalTime fim) {

    public IntervaloLivre {
        if (!fim.isAfter(inicio)) {
            throw new IllegalArgumentException("O fim do intervalo deve ser depois do início.");
        }
    }

    public Duration duracao() {
        return Duration.between(inicio, fim);
    }
}