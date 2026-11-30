package br.com.raizes.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import br.com.raizes.entity.PromocaoProduto;

public interface PromocaoProdutoRepository
        extends JpaRepository<PromocaoProduto, Long> {

    List<PromocaoProduto> findByPromocaoId(Long promocaoId);

    boolean existsByPromocaoIdAndProdutoId(Long promocaoId, Long produtoId);

    Optional<PromocaoProduto> findByPromocaoIdAndProdutoId(
            Long promocaoId,
            Long produtoId);

    void deleteByPromocaoIdAndProdutoId(Long promocaoId, Long produtoId);
}
