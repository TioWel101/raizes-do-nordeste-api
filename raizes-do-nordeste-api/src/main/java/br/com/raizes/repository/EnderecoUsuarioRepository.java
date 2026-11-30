package br.com.raizes.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import br.com.raizes.entity.EnderecoUsuario;

public interface EnderecoUsuarioRepository
        extends JpaRepository<EnderecoUsuario, Long> {

    List<EnderecoUsuario> findByUsuarioIdAndAtivoTrueOrderByPrincipalDescDataCriacaoDesc(
            Long usuarioId);

    Optional<EnderecoUsuario> findByIdAndUsuarioIdAndAtivoTrue(
            Long id,
            Long usuarioId);
}
