package br.com.raizes.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import br.com.raizes.entity.UsuarioUnidade;
import br.com.raizes.entity.UsuarioUnidadeId;

public interface UsuarioUnidadeRepository
        extends JpaRepository<UsuarioUnidade, UsuarioUnidadeId> {

    @Query("""
            SELECT COUNT(v) > 0 FROM UsuarioUnidade v
            WHERE v.usuario.id = :usuarioId
              AND v.unidade.id = :unidadeId
              AND v.ativo = true
            """)
    boolean existeVinculoAtivo(
            @Param("usuarioId") Long usuarioId,
            @Param("unidadeId") Long unidadeId);
}
