package br.com.raizes.repository;

import java.util.List;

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

    @Query("""
            SELECT COUNT(v) > 0 FROM UsuarioUnidade v
            WHERE v.usuario.id = :usuarioId
              AND v.ativo = true
            """)
    boolean existeVinculoAtivoParaUsuario(
            @Param("usuarioId") Long usuarioId);

    @Query("""
            SELECT COUNT(v) FROM UsuarioUnidade v
            WHERE v.usuario.id = :usuarioId
              AND v.ativo = true
            """)
    long contarVinculosAtivosPorUsuario(
            @Param("usuarioId") Long usuarioId);

    @Query("""
            SELECT v FROM UsuarioUnidade v
            JOIN FETCH v.unidade
            WHERE v.usuario.id = :usuarioId
            ORDER BY v.dataVinculo
            """)
    List<UsuarioUnidade> listarPorUsuario(
            @Param("usuarioId") Long usuarioId);

    @Query("""
            SELECT v FROM UsuarioUnidade v
            JOIN FETCH v.usuario
            WHERE v.unidade.id = :unidadeId
            ORDER BY v.dataVinculo
            """)
    List<UsuarioUnidade> listarPorUnidade(
            @Param("unidadeId") Long unidadeId);
}
