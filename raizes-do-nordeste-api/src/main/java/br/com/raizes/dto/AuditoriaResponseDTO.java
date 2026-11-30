package br.com.raizes.dto;

import java.time.LocalDateTime;

import com.fasterxml.jackson.databind.JsonNode;

import br.com.raizes.entity.LogAuditoria.Acao;

public record AuditoriaResponseDTO(
        Long id,
        Long usuarioId,
        Long unidadeId,
        Acao acao,
        String entidade,
        Long registroId,
        JsonNode dadosAnteriores,
        JsonNode dadosNovos,
        String ipOrigem,
        LocalDateTime dataCriacao
) {
}
