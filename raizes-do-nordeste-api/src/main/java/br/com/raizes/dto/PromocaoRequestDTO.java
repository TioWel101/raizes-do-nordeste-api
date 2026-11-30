package br.com.raizes.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import br.com.raizes.entity.Promocao.TipoDesconto;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record PromocaoRequestDTO(
        @NotBlank @Size(max = 120) String nome,
        @Size(max = 500) String descricao,
        @NotNull TipoDesconto tipoDesconto,
        @NotNull @DecimalMin("0.01") @Digits(integer = 8, fraction = 2)
        BigDecimal valorDesconto,
        @NotNull LocalDateTime dataInicio,
        @NotNull LocalDateTime dataFim
) {
}
