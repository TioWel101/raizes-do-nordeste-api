package br.com.raizes.dto;

import jakarta.validation.constraints.NotNull;

public record AtivacaoRequestDTO(
        @NotNull Boolean ativo
) {
}
