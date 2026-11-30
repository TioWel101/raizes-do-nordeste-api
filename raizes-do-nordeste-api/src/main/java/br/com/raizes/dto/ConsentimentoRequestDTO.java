package br.com.raizes.dto;

import br.com.raizes.entity.Consentimento.Origem;
import br.com.raizes.entity.Consentimento.TipoConsentimento;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ConsentimentoRequestDTO(
        @NotNull TipoConsentimento tipoConsentimento,
        @NotBlank @Size(max = 30) String versaoTermo,
        @NotNull Boolean concedido,
        @NotNull Origem origem
) {
}
