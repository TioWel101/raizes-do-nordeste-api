package br.com.raizes.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.Set;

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
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import br.com.raizes.dto.AtualizarPerfisUsuarioRequestDTO;
import br.com.raizes.dto.UsuarioCadastroRequestDTO;
import br.com.raizes.entity.Perfil;
import br.com.raizes.entity.Usuario;
import br.com.raizes.exception.BusinessRuleException;
import br.com.raizes.exception.ConflictException;
import br.com.raizes.exception.ResourceNotFoundException;
import br.com.raizes.repository.PerfilRepository;
import br.com.raizes.repository.UsuarioRepository;
import br.com.raizes.repository.UsuarioUnidadeRepository;

@ExtendWith(MockitoExtension.class)
class UsuarioAdminServiceTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private PerfilRepository perfilRepository;

    @Mock
    private UsuarioUnidadeRepository usuarioUnidadeRepository;

    @Mock
    private AuditoriaService auditoriaService;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private UsuarioAdminService service;

    @BeforeEach
    void setUp() {
        service = new UsuarioAdminService(
                usuarioRepository, perfilRepository,
                usuarioUnidadeRepository, passwordEncoder, auditoriaService);
        autenticar("ADMINISTRADOR");
    }

    @AfterEach
    void limparContexto() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void cadastraUsuarioComSenhaBcryptEPerfilClientePadrao() {
        Perfil cliente = perfil(1L, "CLIENTE");
        when(usuarioRepository.existsByEmail("pessoa@exemplo.com")).thenReturn(false);
        when(perfilRepository.findByNome("CLIENTE")).thenReturn(Optional.of(cliente));
        when(usuarioRepository.save(any(Usuario.class)))
                .thenAnswer(invocacao -> invocacao.getArgument(0));

        var resposta = service.cadastrar(new UsuarioCadastroRequestDTO(
                "  Pessoa  ", "Pessoa@Exemplo.com", "senhaSegura123", " 81999990000 "));

        assertEquals("Pessoa", resposta.nome());
        assertEquals("pessoa@exemplo.com", resposta.email());
        assertEquals("81999990000", resposta.telefone());
        assertEquals("CLIENTE", resposta.perfis().get(0).nome());

        org.mockito.ArgumentCaptor<Usuario> captor =
                org.mockito.ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(captor.capture());
        String hash = captor.getValue().getSenha();
        assertNotEquals("senhaSegura123", hash);
        assertTrue(passwordEncoder.matches("senhaSegura123", hash));
    }

    @Test
    void perfilNaoAdministradorNaoPodeCadastrarUsuarios() {
        autenticar("CLIENTE");

        assertThrows(AccessDeniedException.class, () -> service.listar());
        verifyNoInteractions(usuarioRepository, perfilRepository);
    }

    @Test
    void rejeitaEmailJaCadastrado() {
        when(usuarioRepository.existsByEmail("pessoa@exemplo.com")).thenReturn(true);

        assertThrows(ConflictException.class, () -> service.cadastrar(
                new UsuarioCadastroRequestDTO(
                        "Pessoa", "pessoa@exemplo.com", "senhaSegura123", null)));
    }

    @Test
    void consultaUsuarioSemIncluirSenhaNaResposta() {
        Usuario usuario = new Usuario();
        usuario.setId(7L);
        usuario.setNome("Pessoa");
        usuario.setEmail("pessoa@exemplo.com");
        usuario.setSenha("hash-que-nao-deve-ser-retornado");
        usuario.getPerfis().add(perfil(1L, "CLIENTE"));
        when(usuarioRepository.findById(7L)).thenReturn(Optional.of(usuario));

        var resposta = service.buscarPorId(7L);

        assertEquals(7L, resposta.id());
        assertEquals("pessoa@exemplo.com", resposta.email());
        assertEquals("CLIENTE", resposta.perfis().get(0).nome());
    }

    @Test
    void substituiPerfisDoUsuarioSomenteQuandoTodosExistem() {
        Usuario usuario = new Usuario();
        usuario.setId(7L);
        usuario.setNome("Pessoa");
        Perfil cliente = perfil(1L, "CLIENTE");
        Perfil atendente = perfil(2L, "ATENDENTE");
        usuario.getPerfis().add(cliente);
        when(usuarioRepository.findById(7L)).thenReturn(Optional.of(usuario));
        when(perfilRepository.findAllById(Set.of(2L))).thenReturn(List.of(atendente));
        when(usuarioUnidadeRepository.existeVinculoAtivoParaUsuario(7L))
                .thenReturn(true);
        when(usuarioRepository.save(any(Usuario.class)))
                .thenAnswer(invocacao -> invocacao.getArgument(0));

        var resposta = service.atualizarPerfis(
                7L, new AtualizarPerfisUsuarioRequestDTO(Set.of(2L)));

        assertEquals(List.of("ATENDENTE"),
                resposta.perfis().stream().map(perfil -> perfil.nome()).toList());
    }

    @Test
    void naoAtribuiPerfilDeFuncionarioSemVinculoAtivo() {
        Usuario usuario = new Usuario();
        usuario.setId(7L);
        Perfil atendente = perfil(2L, "ATENDENTE");
        when(usuarioRepository.findById(7L)).thenReturn(Optional.of(usuario));
        when(perfilRepository.findAllById(Set.of(2L))).thenReturn(List.of(atendente));
        when(usuarioUnidadeRepository.existeVinculoAtivoParaUsuario(7L))
                .thenReturn(false);

        assertThrows(BusinessRuleException.class, () -> service.atualizarPerfis(
                7L, new AtualizarPerfisUsuarioRequestDTO(Set.of(2L))));
    }

    @Test
    void rejeitaPerfilInexistenteSemAlterarAssociacoes() {
        Usuario usuario = new Usuario();
        usuario.setId(7L);
        when(usuarioRepository.findById(7L)).thenReturn(Optional.of(usuario));
        when(perfilRepository.findAllById(Set.of(99L))).thenReturn(List.of());

        assertThrows(ResourceNotFoundException.class, () -> service.atualizarPerfis(
                7L, new AtualizarPerfisUsuarioRequestDTO(Set.of(99L))));
        assertTrue(usuario.getPerfis().isEmpty());
    }

    private Perfil perfil(Long id, String nome) {
        Perfil perfil = new Perfil();
        perfil.setId(id);
        perfil.setNome(nome);
        return perfil;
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
