package br.com.raizes.dto;

import java.time.LocalDateTime;

import org.springframework.format.annotation.DateTimeFormat;

import br.com.raizes.entity.LogAuditoria.Acao;
import jakarta.validation.constraints.Size;

public record AuditoriaFiltroDTO(
        Long usuarioId,
        Long unidadeId,
        Acao acao,
        @Size(max = 100) String entidade,
        Long registroId,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime desde,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime ate
) {
}
