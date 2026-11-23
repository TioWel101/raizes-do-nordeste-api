package br.com.raizes.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import br.com.raizes.entity.Pagamento.MetodoPagamento;
import br.com.raizes.entity.Pagamento.StatusPagamento;

public record PagamentoResponseDTO(
        Long id,
        Long pedidoId,
        MetodoPagamento metodoPagamento,
        StatusPagamento status,
        BigDecimal valor,
        String codigoTransacao,
        String mensagemRetorno,
        LocalDateTime dataPagamento,
        LocalDateTime dataEstorno,
        LocalDateTime dataCriacao
) {
}
