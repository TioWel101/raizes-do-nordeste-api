package br.com.raizes.repository;

import java.time.LocalDateTime;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import br.com.raizes.entity.LogAuditoria;
import br.com.raizes.entity.LogAuditoria.Acao;

public interface LogAuditoriaRepository extends JpaRepository<LogAuditoria, Long> {

    @Query("""
            SELECT l FROM LogAuditoria l
            WHERE (:usuarioId IS NULL OR l.usuario.id = :usuarioId)
              AND (:unidadeId IS NULL OR l.unidade.id = :unidadeId)
              AND (:acao IS NULL OR l.acao = :acao)
              AND (:entidade IS NULL
                   OR LOWER(l.entidade) LIKE LOWER(CONCAT('%', :entidade, '%')))
              AND (:registroId IS NULL OR l.registroId = :registroId)
              AND (:desde IS NULL OR l.dataCriacao >= :desde)
              AND (:ate IS NULL OR l.dataCriacao <= :ate)
            """)
    Page<LogAuditoria> buscarComFiltros(
            @Param("usuarioId") Long usuarioId,
            @Param("unidadeId") Long unidadeId,
            @Param("acao") Acao acao,
            @Param("entidade") String entidade,
            @Param("registroId") Long registroId,
            @Param("desde") LocalDateTime desde,
            @Param("ate") LocalDateTime ate,
            Pageable pageable);
}
