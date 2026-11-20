
package br.com.raizes.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ProdutoRequestDTO(

    @NotNull(message = "A categoria é obrigatória.")
    Long categoriaId,

    @NotBlank(message = "O nome do produto é obrigatório.")
    @Size(max = 120)
    String nome,

    @Size(max = 500)
    String descricao,

    @NotBlank(message = "O código do produto é obrigatório.")
    @Size(max = 40)
    String codigo,

    @Size(max = 500)
    String imagemUrl

) {}
