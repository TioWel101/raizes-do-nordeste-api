package br.com.raizes.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record EstoqueRequestDTO(

    @NotNull(message = "O produto é obrigatório.")
    Long produtoId,

    @NotNull(message = "A quantidade é obrigatória.")
    @Positive(message = "A quantidade deve ser maior que zero.")
    Integer quantidade,

    @NotNull(message = "O usuário responsável é obrigatório.")
    Long usuarioId,

    @Size(max = 255, message = "A observação deve ter no máximo 255 caracteres.")
    String observacao

) {}
