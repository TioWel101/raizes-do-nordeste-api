package br.com.raizes.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import br.com.raizes.entity.Unidade;
import jakarta.persistence.LockModeType;

public interface UnidadeRepository extends JpaRepository<Unidade, Long> {

    Optional<Unidade> findByCnpj(String cnpj);

    List<Unidade> findByAtivaTrue();

    List<Unidade> findByTipo(Unidade.TipoUnidade tipo);

    boolean existsByMatrizIdAndAtivaTrue(Long matrizId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM Unidade u WHERE u.id = :id")
    Optional<Unidade> findByIdParaAtualizacao(@Param("id") Long id);
}
