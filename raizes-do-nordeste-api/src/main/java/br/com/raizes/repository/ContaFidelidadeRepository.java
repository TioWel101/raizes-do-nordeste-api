package br.com.raizes.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import br.com.raizes.entity.ContaFidelidade;
import jakarta.persistence.LockModeType;

public interface ContaFidelidadeRepository
        extends JpaRepository<ContaFidelidade, Long> {

    Optional<ContaFidelidade> findByUsuarioId(Long usuarioId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT c FROM ContaFidelidade c
            WHERE c.usuario.id = :usuarioId
            """)
    Optional<ContaFidelidade> findByUsuarioIdParaAtualizacao(
            @Param("usuarioId") Long usuarioId);
}
