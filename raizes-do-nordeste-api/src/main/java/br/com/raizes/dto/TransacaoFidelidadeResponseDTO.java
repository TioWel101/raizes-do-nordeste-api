package br.com.raizes.dto;

import java.time.LocalDateTime;

import br.com.raizes.entity.TransacaoFidelidade.TipoTransacao;

public record TransacaoFidelidadeResponseDTO(
        Long id,
        Long pedidoId,
        TipoTransacao tipo,
        Integer quantidadePontos,
        String descricao,
        LocalDateTime dataTransacao
) {
}
