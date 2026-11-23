package br.com.raizes.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import br.com.raizes.entity.MovimentacaoEstoque;

public interface MovimentacaoEstoqueRepository
        extends JpaRepository<MovimentacaoEstoque, Long> {

    List<MovimentacaoEstoque>
        findByEstoqueUnidadeIdOrderByDataMovimentacaoDesc(
            Long estoqueUnidadeId
        );
}
