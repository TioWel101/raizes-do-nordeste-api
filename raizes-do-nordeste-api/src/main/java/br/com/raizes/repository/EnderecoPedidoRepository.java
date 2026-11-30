package br.com.raizes.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import br.com.raizes.entity.EnderecoPedido;

public interface EnderecoPedidoRepository
        extends JpaRepository<EnderecoPedido, Long> {

    Optional<EnderecoPedido> findByPedidoId(Long pedidoId);
}
