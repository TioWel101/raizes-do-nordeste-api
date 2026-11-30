package br.com.raizes.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import br.com.raizes.entity.Pedido.CanalPedido;
import br.com.raizes.entity.Pedido.ModalidadeAtendimento;
import br.com.raizes.entity.Pedido.StatusPedido;

public record PedidoResponseDTO(
        Long id,
        String codigo,
        Long unidadeId,
        Long usuarioId,
        CanalPedido canalPedido,
        ModalidadeAtendimento modalidadeAtendimento,
        StatusPedido status,
        BigDecimal valorSubtotal,
        BigDecimal valorDesconto,
        BigDecimal valorTotal,
        String observacao,
        LocalDateTime dataPedido,
        LocalDateTime dataAtualizacao,
        List<ItemPedidoResponseDTO> itens,
        EnderecoPedidoResponseDTO enderecoEntrega
) {

    public PedidoResponseDTO(
            Long id,
            String codigo,
            Long unidadeId,
            Long usuarioId,
            CanalPedido canalPedido,
            ModalidadeAtendimento modalidadeAtendimento,
            StatusPedido status,
            BigDecimal valorSubtotal,
            BigDecimal valorDesconto,
            BigDecimal valorTotal,
            String observacao,
            LocalDateTime dataPedido,
            LocalDateTime dataAtualizacao,
            List<ItemPedidoResponseDTO> itens) {
        this(
                id,
                codigo,
                unidadeId,
                usuarioId,
                canalPedido,
                modalidadeAtendimento,
                status,
                valorSubtotal,
                valorDesconto,
                valorTotal,
                observacao,
                dataPedido,
                dataAtualizacao,
                itens,
                null);
    }
}
