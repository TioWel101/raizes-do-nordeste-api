package br.com.raizes.dto;

import br.com.raizes.entity.Unidade.TipoUnidade;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record UnidadeRequestDTO(
        @NotBlank @Size(max = 120) String nome,
        @NotBlank @Pattern(regexp = "[0-9]{14}") String cnpj,
        @NotNull TipoUnidade tipo,
        @Positive Long matrizId,
        @Size(max = 20) String telefone,
        @Email @Size(max = 150) String email,
        @NotBlank @Pattern(regexp = "[0-9]{8}") String cep,
        @NotBlank @Size(max = 150) String logradouro,
        @NotBlank @Size(max = 20) String numero,
        @Size(max = 100) String complemento,
        @NotBlank @Size(max = 100) String bairro,
        @NotBlank @Size(max = 100) String cidade,
        @NotBlank @Pattern(regexp = "[A-Z]{2}") String estado
) {
}
