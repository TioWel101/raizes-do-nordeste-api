
package br.com.raizes.dto;

public record ProdutoResponseDTO(
    Long id,
    Long categoriaId,
    String categoriaNome,
    String nome,
    String descricao,
    String codigo,
    String imagemUrl,
    Boolean ativo
) {}
