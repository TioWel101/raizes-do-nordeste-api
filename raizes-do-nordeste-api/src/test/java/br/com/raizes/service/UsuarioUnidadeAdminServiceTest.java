package br.com.raizes.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import br.com.raizes.entity.Unidade;
import br.com.raizes.entity.Perfil;
import br.com.raizes.entity.Usuario;
import br.com.raizes.entity.UsuarioUnidade;
import br.com.raizes.entity.UsuarioUnidadeId;
import br.com.raizes.exception.BusinessRuleException;
import br.com.raizes.exception.ConflictException;
import br.com.raizes.repository.UnidadeRepository;
import br.com.raizes.repository.UsuarioRepository;
import br.com.raizes.repository.UsuarioUnidadeRepository;

@ExtendWith(MockitoExtension.class)
class UsuarioUnidadeAdminServiceTest {

    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private UnidadeRepository unidadeRepository;
    @Mock
    private UsuarioUnidadeRepository usuarioUnidadeRepository;

    private UsuarioUnidadeAdminService service;

    @BeforeEach
    void setUp() {
        service = new UsuarioUnidadeAdminService(
                usuarioRepository, unidadeRepository, usuarioUnidadeRepository);
        autenticar("ADMINISTRADOR");
    }

    @AfterEach
    void limparContexto() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void criaVinculoParaUsuarioEUnidadeAtivos() {
        Usuario usuario = usuario();
        Unidade unidade = unidade();
        UsuarioUnidadeId id = id();
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(usuario));
        when(unidadeRepository.findById(2L)).thenReturn(Optional.of(unidade));
        when(usuarioUnidadeRepository.findById(id)).thenReturn(Optional.empty());
        when(usuarioUnidadeRepository.save(any(UsuarioUnidade.class)))
                .thenAnswer(invocacao -> invocacao.getArgument(0));

        var resposta = service.vincular(1L, 2L);

        assertEquals(true, resposta.ativo());
        assertEquals(1L, resposta.usuarioId());
        assertEquals(2L, resposta.unidadeId());
    }

    @Test
    void rejeitaVinculoDuplicadoAtivo() {
        UsuarioUnidade existente = vinculo(true);
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(usuario()));
        when(unidadeRepository.findById(2L)).thenReturn(Optional.of(unidade()));
        when(usuarioUnidadeRepository.findById(id()))
                .thenReturn(Optional.of(existente));

        assertThrows(ConflictException.class, () -> service.vincular(1L, 2L));
        verify(usuarioUnidadeRepository, never()).save(any(UsuarioUnidade.class));
    }

    @Test
    void reativaVinculoExistenteSemApagarDataOriginal() {
        LocalDateTime dataOriginal = LocalDateTime.of(2024, 1, 2, 3, 4);
        UsuarioUnidade existente = vinculo(false);
        existente.setDataVinculo(dataOriginal);
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(usuario()));
        when(unidadeRepository.findById(2L)).thenReturn(Optional.of(unidade()));
        when(usuarioUnidadeRepository.findById(id()))
                .thenReturn(Optional.of(existente));
        when(usuarioUnidadeRepository.save(existente)).thenReturn(existente);

        var resposta = service.vincular(1L, 2L);

        assertEquals(true, resposta.ativo());
        assertEquals(dataOriginal, resposta.dataVinculo());
    }

    @Test
    void desativaSemExcluirVinculo() {
        UsuarioUnidade existente = vinculo(true);
        when(usuarioUnidadeRepository.findById(id()))
                .thenReturn(Optional.of(existente));
        when(usuarioUnidadeRepository.save(existente)).thenReturn(existente);

        service.desativar(1L, 2L);

        assertEquals(false, existente.getAtivo());
        verify(usuarioUnidadeRepository).save(existente);
        verify(usuarioUnidadeRepository, never()).delete(any(UsuarioUnidade.class));
    }

    @Test
    void naoDesativaUltimoVinculoDeFuncionarioAtivo() {
        UsuarioUnidade existente = vinculo(true);
        Perfil atendente = new Perfil();
        atendente.setNome("ATENDENTE");
        existente.getUsuario().getPerfis().add(atendente);
        when(usuarioUnidadeRepository.findById(id()))
                .thenReturn(Optional.of(existente));
        when(usuarioUnidadeRepository.contarVinculosAtivosPorUsuario(1L))
                .thenReturn(1L);

        assertThrows(BusinessRuleException.class, () -> service.desativar(1L, 2L));
        verify(usuarioUnidadeRepository, never()).save(any(UsuarioUnidade.class));
    }

    @Test
    void perfilNaoAdministradorNaoPodeAdministrarVinculos() {
        autenticar("GERENTE");

        assertThrows(AccessDeniedException.class,
                () -> service.listarUnidadesDoUsuario(1L));
    }

    private Usuario usuario() {
        Usuario usuario = new Usuario();
        usuario.setId(1L);
        usuario.setNome("Funcionário");
        usuario.setAtivo(true);
        return usuario;
    }

    private Unidade unidade() {
        Unidade unidade = new Unidade();
        unidade.setId(2L);
        unidade.setNome("Unidade");
        unidade.setAtiva(true);
        return unidade;
    }

    private UsuarioUnidadeId id() {
        UsuarioUnidadeId id = new UsuarioUnidadeId();
        id.setUsuarioId(1L);
        id.setUnidadeId(2L);
        return id;
    }

    private UsuarioUnidade vinculo(boolean ativo) {
        UsuarioUnidade vinculo = new UsuarioUnidade();
        vinculo.setId(id());
        vinculo.setUsuario(usuario());
        vinculo.setUnidade(unidade());
        vinculo.setAtivo(ativo);
        return vinculo;
    }

    private void autenticar(String perfil) {
        var authentication = UsernamePasswordAuthenticationToken.authenticated(
                "admin",
                "N/A",
                List.of(new SimpleGrantedAuthority("ROLE_" + perfil)));
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
    }
}
