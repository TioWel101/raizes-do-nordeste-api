package br.com.raizes.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import br.com.raizes.entity.Pagamento;

public interface PagamentoRepository extends JpaRepository<Pagamento, Long> {

    List<Pagamento> findByPedidoIdOrderByDataCriacaoDesc(Long pedidoId);

    boolean existsByPedidoIdAndStatus(
            Long pedidoId,
            Pagamento.StatusPagamento status);
}
