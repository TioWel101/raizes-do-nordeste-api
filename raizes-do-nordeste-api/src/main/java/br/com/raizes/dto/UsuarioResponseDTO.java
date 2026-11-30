package br.com.raizes.dto;

import java.util.List;

public record UsuarioResponseDTO(
        Long id,
        String nome,
        String email,
        String telefone,
        Boolean ativo,
        List<PerfilResponseDTO> perfis
) {
}
