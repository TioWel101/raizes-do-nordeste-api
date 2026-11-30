package br.com.raizes.dto;

import java.util.Set;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record AtualizarPerfisUsuarioRequestDTO(
        @NotNull Set<@NotNull @Positive Long> perfilIds
) {
}
