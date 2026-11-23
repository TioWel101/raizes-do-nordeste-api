package br.com.raizes.dto;

import br.com.raizes.entity.Pedido.StatusPedido;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AtualizarStatusPedidoRequestDTO(
        @NotNull StatusPedido status,
        @Size(max = 500) String motivo
) {
}
