package br.com.raizes.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import br.com.raizes.entity.Promocao.TipoDesconto;

public record PromocaoResponseDTO(
        Long id,
        String nome,
        String descricao,
        TipoDesconto tipoDesconto,
        BigDecimal valorDesconto,
        LocalDateTime dataInicio,
        LocalDateTime dataFim,
        Boolean ativa,
        LocalDateTime dataCriacao,
        LocalDateTime dataAtualizacao,
        List<Long> produtosIds
) {
}
