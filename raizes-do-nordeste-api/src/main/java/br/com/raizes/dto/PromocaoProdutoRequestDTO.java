package br.com.raizes.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record PromocaoProdutoRequestDTO(
        @NotNull @Positive Long produtoId
) {
}
