package br.com.raizes.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import br.com.raizes.entity.ItemPedido;

public interface ItemPedidoRepository extends JpaRepository<ItemPedido, Long> {
    List<ItemPedido> findByPedidoId(Long pedidoId);
}
