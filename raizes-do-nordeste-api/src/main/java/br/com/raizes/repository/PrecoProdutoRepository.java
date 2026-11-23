package br.com.raizes.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import br.com.raizes.entity.PrecoProduto;

public interface PrecoProdutoRepository extends JpaRepository<PrecoProduto, Long> {

    List<PrecoProduto> findByProdutoIdOrderByInicioVigenciaDesc(Long produtoId);

    @Query("""
            SELECT p FROM PrecoProduto p
            WHERE p.produto.id = :produtoId
              AND p.inicioVigencia <= :momento
              AND (p.fimVigencia IS NULL OR p.fimVigencia > :momento)
            ORDER BY p.inicioVigencia DESC
            """)
    Optional<PrecoProduto> findPrecoVigente(
            @Param("produtoId") Long produtoId,
            @Param("momento") LocalDateTime momento);
}
