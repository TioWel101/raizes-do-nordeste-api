package br.com.raizes.dto;

public record SaldoFidelidadeResponseDTO(
        Long usuarioId,
        Integer saldoPontos,
        Integer totalPontosAcumulados,
        Integer totalPontosUtilizados,
        Boolean ativa
) {
}
