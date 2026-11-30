package br.com.raizes.dto;

import java.math.BigDecimal;
import java.util.List;

import br.com.raizes.entity.Pedido.CanalPedido;
import br.com.raizes.entity.Pedido.ModalidadeAtendimento;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CriarPedidoRequestDTO(
        @NotNull Long unidadeId,
        @NotNull CanalPedido canalPedido,
        @NotNull ModalidadeAtendimento modalidadeAtendimento,
        @DecimalMin(
                value = "0.00",
                message = "O desconto não pode ser negativo."
        ) BigDecimal valorDesconto,
        @Size(max = 500) String observacao,
        @NotEmpty @Valid List<ItemPedidoRequestDTO> itens,
        @Positive Long promocaoId,
        @Positive Long enderecoId
) {

    public CriarPedidoRequestDTO(
            Long unidadeId,
            CanalPedido canalPedido,
            ModalidadeAtendimento modalidadeAtendimento,
            BigDecimal valorDesconto,
            String observacao,
            List<ItemPedidoRequestDTO> itens,
            Long promocaoId) {
        this(
                unidadeId,
                canalPedido,
                modalidadeAtendimento,
                valorDesconto,
                observacao,
                itens,
                promocaoId,
                null);
    }

    public CriarPedidoRequestDTO(
            Long unidadeId,
            CanalPedido canalPedido,
            ModalidadeAtendimento modalidadeAtendimento,
            BigDecimal valorDesconto,
            String observacao,
            List<ItemPedidoRequestDTO> itens) {
        this(
                unidadeId,
                canalPedido,
                modalidadeAtendimento,
                valorDesconto,
                observacao,
                itens,
                null,
                null);
    }
}
