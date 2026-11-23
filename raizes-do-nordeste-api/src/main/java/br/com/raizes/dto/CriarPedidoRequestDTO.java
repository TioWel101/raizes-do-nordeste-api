package br.com.raizes.dto;

import java.math.BigDecimal;
import java.util.List;

import br.com.raizes.entity.Pedido.CanalPedido;
import br.com.raizes.entity.Pedido.ModalidadeAtendimento;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CriarPedidoRequestDTO(
        @NotNull Long unidadeId,
        @NotNull CanalPedido canalPedido,
        @NotNull ModalidadeAtendimento modalidadeAtendimento,
        @DecimalMin(value = "0.00") BigDecimal valorDesconto,
        @Size(max = 500) String observacao,
        @NotEmpty @Valid List<ItemPedidoRequestDTO> itens
) {
}
