package br.com.raizes.dto;

import java.util.List;

public record AuditoriaPaginaResponseDTO(
        List<AuditoriaResponseDTO> registros,
        int pagina,
        int tamanho,
        long totalRegistros,
        int totalPaginas
) {
}
