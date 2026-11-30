package br.com.raizes.dto;

import java.time.LocalDateTime;

import br.com.raizes.entity.LogAuditoria.Acao;

public record AuditoriaResponseDTO(
        Long id,
        Long usuarioId,
        Long unidadeId,
        Acao acao,
        String entidade,
        Long registroId,
        Object dadosAnteriores,
        Object dadosNovos,
        String ipOrigem,
        LocalDateTime dataCriacao
) {
}
