package br.com.raizes.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

public record PrecoProdutoRequestDTO(
        @NotNull @DecimalMin(value = "0.00") BigDecimal valor,
        @NotNull LocalDateTime inicioVigencia,
        LocalDateTime fimVigencia
) {
}
