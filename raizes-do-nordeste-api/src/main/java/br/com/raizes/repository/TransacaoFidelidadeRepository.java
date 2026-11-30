package br.com.raizes.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import br.com.raizes.entity.TransacaoFidelidade;
import br.com.raizes.entity.TransacaoFidelidade.TipoTransacao;

public interface TransacaoFidelidadeRepository
        extends JpaRepository<TransacaoFidelidade, Long> {

    List<TransacaoFidelidade> findByContaFidelidadeIdOrderByDataTransacaoDesc(
            Long contaFidelidadeId);

    boolean existsByPedidoIdAndTipo(Long pedidoId, TipoTransacao tipo);
}
