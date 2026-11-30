package br.com.raizes.dto;

import java.time.LocalDateTime;

import br.com.raizes.entity.Consentimento.Origem;
import br.com.raizes.entity.Consentimento.TipoConsentimento;

public record ConsentimentoResponseDTO(
        Long id,
        TipoConsentimento tipoConsentimento,
        String versaoTermo,
        boolean concedido,
        LocalDateTime dataConsentimento,
        LocalDateTime dataRevogacao,
        Origem origem,
        LocalDateTime dataCriacao
) {
}
