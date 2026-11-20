
package br.com.raizes.dto;

public record CategoriaResponseDTO(
    Long id,
    String nome,
    String descricao,
    Boolean ativa
) {}
