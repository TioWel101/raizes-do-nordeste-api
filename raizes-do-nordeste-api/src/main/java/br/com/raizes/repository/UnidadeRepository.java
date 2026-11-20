
package br.com.raizes.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import br.com.raizes.entity.Unidade;

public interface UnidadeRepository extends JpaRepository<Unidade, Long> {

    Optional<Unidade> findByCnpj(String cnpj);

    List<Unidade> findByAtivaTrue();

    List<Unidade> findByTipo(Unidade.TipoUnidade tipo);
}
