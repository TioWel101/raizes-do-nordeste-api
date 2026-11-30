package br.com.raizes.dto;

import java.time.LocalDateTime;

public record UsuarioUnidadeResponseDTO(
        Long usuarioId,
        String nomeUsuario,
        Long unidadeId,
        String nomeUnidade,
        Boolean ativo,
        LocalDateTime dataVinculo
) {
}
