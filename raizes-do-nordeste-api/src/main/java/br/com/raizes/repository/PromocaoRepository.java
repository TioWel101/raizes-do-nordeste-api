package br.com.raizes.repository;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import br.com.raizes.entity.Promocao;

public interface PromocaoRepository extends JpaRepository<Promocao, Long> {

    @Query("""
            SELECT p FROM Promocao p
            WHERE p.id = :id
              AND p.ativa = true
              AND p.dataInicio <= :momento
              AND p.dataFim > :momento
            """)
    Optional<Promocao> buscarVigente(
            @Param("id") Long id,
            @Param("momento") LocalDateTime momento);
}
