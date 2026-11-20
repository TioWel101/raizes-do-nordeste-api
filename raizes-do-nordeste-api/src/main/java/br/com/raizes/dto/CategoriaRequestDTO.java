
package br.com.raizes.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CategoriaRequestDTO(

    @NotBlank(message = "O nome da categoria é obrigatório.")
    @Size(max = 80, message = "O nome deve ter no máximo 80 caracteres.")
    String nome,

    @Size(max = 255, message = "A descrição deve ter no máximo 255 caracteres.")
    String descricao

) {}
