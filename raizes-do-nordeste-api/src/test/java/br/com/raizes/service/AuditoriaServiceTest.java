package br.com.raizes.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import br.com.raizes.dto.AuditoriaFiltroDTO;
import br.com.raizes.entity.LogAuditoria;
import br.com.raizes.entity.LogAuditoria.Acao;
import br.com.raizes.entity.Unidade;
import br.com.raizes.entity.Usuario;
import br.com.raizes.repository.LogAuditoriaRepository;
import br.com.raizes.repository.UsuarioRepository;

@ExtendWith(MockitoExtension.class)
class AuditoriaServiceTest {

    private static final String EMAIL = "admin@raizes.local";
    private static final Long USUARIO_ID = 8L;
    private static final Long UNIDADE_ID = 12L;

    @Mock
    private LogAuditoriaRepository logRepository;
    @Mock
    private UsuarioRepository usuarioRepository;

    private AuditoriaService service;

    @BeforeEach
    void setUp() {
        service = new AuditoriaService(logRepository, usuarioRepository);
        autenticar("ADMINISTRADOR");
    }

    @AfterEach
    void limparContexto() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void registraUsuarioDoPrincipalUnidadeEJsonSemDadosSensíveis() {
        when(usuarioRepository.findByEmail(EMAIL))
                .thenReturn(Optional.of(usuario()));
        when(logRepository.save(any(LogAuditoria.class)))
                .thenAnswer(invocacao -> invocacao.getArgument(0));

        service.registrar(
                Acao.UPDATE,
                "EstoqueUnidade",
                31L,
                UNIDADE_ID,
                Map.of("quantidadeDisponivel", 4),
                Map.of("quantidadeDisponivel", 7, "produtoId", 21L));

        ArgumentCaptor<LogAuditoria> captor =
                ArgumentCaptor.forClass(LogAuditoria.class);
        verify(logRepository).save(captor.capture());
        LogAuditoria log = captor.getValue();
        assertEquals(USUARIO_ID, log.getUsuario().getId());
        assertEquals(UNIDADE_ID, log.getUnidade().getId());
        assertEquals(Acao.UPDATE, log.getAcao());
        assertEquals(31L, log.getRegistroId());
        assertEquals(4, log.getDadosAnteriores().get("quantidadeDisponivel").asInt());
        assertEquals(7, log.getDadosNovos().get("quantidadeDisponivel").asInt());
        assertEquals(-1, log.getDadosNovos().toString().indexOf("senha"));
        assertEquals(-1, log.getDadosNovos().toString().indexOf("token"));
    }

    @Test
    void rejeitaCredenciaisNosSnapshotsDeAuditoria() {
        assertThrows(IllegalArgumentException.class,
                () -> service.registrar(
                        Acao.INSERT,
                        "Usuario",
                        20L,
                        null,
                        null,
                        Map.of("perfil", "CLIENTE",
                                "dados", Map.of("access_token", "nao-armazenar"))));
        verifyNoInteractions(usuarioRepository, logRepository);
    }

    @Test
    void administradorConsultaRegistrosComPaginacao() {
        LogAuditoria log = new LogAuditoria();
        log.setId(5L);
        log.setUsuario(usuario());
        log.setAcao(Acao.INSERT);
        log.setEntidade("Pedido");
        log.setRegistroId(31L);
        when(logRepository.buscarComFiltros(
                null, null, Acao.INSERT, "Pedido", null,
                null, null, PageRequest.of(
                        0, 25,
                        org.springframework.data.domain.Sort.by(
                                org.springframework.data.domain.Sort.Direction.DESC,
                                "dataCriacao"))))
                .thenReturn(new PageImpl<>(List.of(log)));

        var pagina = service.consultar(
                new AuditoriaFiltroDTO(
                        null, null, Acao.INSERT, " Pedido ", null, null, null),
                PageRequest.of(0, 25));

        assertEquals(1, pagina.getTotalElements());
        assertEquals(5L, pagina.getContent().get(0).id());
        assertEquals("Pedido", pagina.getContent().get(0).entidade());
    }

    @Test
    void clienteNaoPodeConsultarAuditoria() {
        autenticar("CLIENTE");

        assertThrows(AccessDeniedException.class,
                () -> service.consultar(
                        new AuditoriaFiltroDTO(
                                null, null, null, null, null, null, null),
                        PageRequest.of(0, 25)));
        verifyNoInteractions(logRepository);
    }

    private Usuario usuario() {
        Usuario usuario = new Usuario();
        usuario.setId(USUARIO_ID);
        usuario.setEmail(EMAIL);
        return usuario;
    }

    private void autenticar(String perfil) {
        var authentication = UsernamePasswordAuthenticationToken.authenticated(
                EMAIL,
                "n/a",
                List.of(new SimpleGrantedAuthority("ROLE_" + perfil)));
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
    }
}
