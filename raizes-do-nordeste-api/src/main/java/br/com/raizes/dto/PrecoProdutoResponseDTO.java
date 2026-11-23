package br.com.raizes.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PrecoProdutoResponseDTO(
        Long id,
        Long produtoId,
        BigDecimal valor,
        LocalDateTime inicioVigencia,
        LocalDateTime fimVigencia,
        LocalDateTime dataCriacao
) {
}
