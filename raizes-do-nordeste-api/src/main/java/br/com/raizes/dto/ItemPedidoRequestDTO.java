package br.com.raizes.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record ItemPedidoRequestDTO(
        @NotNull Long produtoId,
        @NotNull @Positive Integer quantidade,
        @Size(max = 255) String observacao
) {
}
