package br.com.raizes.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import br.com.raizes.entity.Consentimento;
import jakarta.persistence.LockModeType;
import br.com.raizes.entity.Consentimento.TipoConsentimento;

public interface ConsentimentoRepository
        extends JpaRepository<Consentimento, Long> {

    List<Consentimento> findByUsuarioIdOrderByDataCriacaoDesc(Long usuarioId);

    Optional<Consentimento>
            findFirstByUsuarioIdAndTipoConsentimentoOrderByDataCriacaoDescIdDesc(
                    Long usuarioId,
                    TipoConsentimento tipoConsentimento);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT c FROM Consentimento c
            WHERE c.id = :consentimentoId AND c.usuario.id = :usuarioId
            """)
    Optional<Consentimento> findByIdAndUsuarioIdParaAtualizacao(
            @Param("consentimentoId") Long consentimentoId,
            @Param("usuarioId") Long usuarioId);
}
