package br.com.raizes.dto;

import java.time.LocalDateTime;

public record EstoqueResponseDTO(

    Long id,
    Long unidadeId,
    String unidadeNome,
    Long produtoId,
    String produtoNome,
    Integer quantidadeDisponivel,
    Integer quantidadeReservada,
    Integer quantidadeLivre,
    Integer estoqueMinimo,
    LocalDateTime dataAtualizacao

) {}
