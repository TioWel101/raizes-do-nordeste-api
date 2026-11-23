package br.com.raizes.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import br.com.raizes.entity.EstoqueUnidade;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EstoqueUnidadeRepository
        extends JpaRepository<EstoqueUnidade, Long> {

    Optional<EstoqueUnidade> findByUnidadeIdAndProdutoId(
            Long unidadeId,
            Long produtoId
    );

    List<EstoqueUnidade> findByUnidadeId(Long unidadeId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
    SELECT e FROM EstoqueUnidade e
    WHERE e.unidade.id = :unidadeId
    AND e.produto.id = :produtoId
    """)
    Optional<EstoqueUnidade> buscarParaAtualizacao(
    @Param("unidadeId") Long unidadeId,
    @Param("produtoId") Long produtoId
    );
}
