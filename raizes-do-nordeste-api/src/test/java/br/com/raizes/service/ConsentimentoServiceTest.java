package br.com.raizes.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import br.com.raizes.dto.ConsentimentoRequestDTO;
import br.com.raizes.entity.Consentimento;
import br.com.raizes.entity.Consentimento.Origem;
import br.com.raizes.entity.Consentimento.TipoConsentimento;
import br.com.raizes.entity.Usuario;
import br.com.raizes.exception.ResourceNotFoundException;
import br.com.raizes.repository.ConsentimentoRepository;
import br.com.raizes.repository.UsuarioRepository;

@ExtendWith(MockitoExtension.class)
class ConsentimentoServiceTest {

    private static final Long USUARIO_ID = 7L;
    private static final Long CONSENTIMENTO_ID = 16L;
    private static final String EMAIL = "pessoa@raizes.local";

    @Mock
    private ConsentimentoRepository consentimentoRepository;
    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private AuditoriaService auditoriaService;

    private ConsentimentoService service;

    @BeforeEach
    void setUp() {
        service = new ConsentimentoService(
                consentimentoRepository, usuarioRepository, auditoriaService);
        autenticar("CLIENTE");
    }

    @AfterEach
    void limparContexto() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void registraConsentimentoVinculadoAoUsuarioDoPrincipal() {
        when(usuarioRepository.findByEmail(EMAIL))
                .thenReturn(Optional.of(usuario()));
        when(usuarioRepository.findByIdParaAtualizacao(USUARIO_ID))
                .thenReturn(Optional.of(usuario()));
        when(consentimentoRepository.save(any(Consentimento.class)))
                .thenAnswer(invocacao -> invocacao.getArgument(0));

        var resposta = service.registrarMeuConsentimento(new ConsentimentoRequestDTO(
                TipoConsentimento.POLITICA_PRIVACIDADE,
                "2026.1",
                true,
                Origem.WEB));

        ArgumentCaptor<Consentimento> captor =
                ArgumentCaptor.forClass(Consentimento.class);
        verify(consentimentoRepository).save(captor.capture());
        Consentimento salvo = captor.getValue();
        assertEquals(USUARIO_ID, salvo.getUsuario().getId());
        assertEquals(TipoConsentimento.POLITICA_PRIVACIDADE,
                salvo.getTipoConsentimento());
        assertEquals("2026.1", salvo.getVersaoTermo());
        assertEquals(Origem.WEB, salvo.getOrigem());
        assertEquals(true, salvo.isConcedido());
        assertNotNull(salvo.getDataConsentimento());
        assertNotNull(salvo.getDataCriacao());
        assertEquals(salvo.getDataConsentimento(), resposta.dataConsentimento());
    }

    @Test
    void registraRecusaComoRegistroHistoricoSemDataDeRevogacao() {
        when(usuarioRepository.findByEmail(EMAIL))
                .thenReturn(Optional.of(usuario()));
        when(usuarioRepository.findByIdParaAtualizacao(USUARIO_ID))
                .thenReturn(Optional.of(usuario()));
        when(consentimentoRepository.save(any(Consentimento.class)))
                .thenAnswer(invocacao -> invocacao.getArgument(0));

        var resposta = service.registrarMeuConsentimento(new ConsentimentoRequestDTO(
                TipoConsentimento.MARKETING,
                "v2",
                false,
                Origem.APP));

        assertEquals(false, resposta.concedido());
        assertEquals(null, resposta.dataRevogacao());
        assertEquals(Origem.APP, resposta.origem());
    }

    @Test
    void consultaSomenteHistoricoDoUsuarioAutenticado() {
        when(usuarioRepository.findByEmail(EMAIL))
                .thenReturn(Optional.of(usuario()));
        when(consentimentoRepository.findByUsuarioIdOrderByDataCriacaoDesc(USUARIO_ID))
                .thenReturn(List.of(consentimento(true, null), consentimento(true,
                        LocalDateTime.now())));

        var historico = service.listarMeusConsentimentos();

        assertEquals(2, historico.size());
        verify(consentimentoRepository)
                .findByUsuarioIdOrderByDataCriacaoDesc(USUARIO_ID);
    }

    @Test
    void revogaConsentimentoDoUsuarioAutenticadoEPreservaRegistro() {
        Consentimento consentimento = consentimento(true, null);
        when(usuarioRepository.findByEmail(EMAIL))
                .thenReturn(Optional.of(usuario()));
        when(usuarioRepository.findByIdParaAtualizacao(USUARIO_ID))
                .thenReturn(Optional.of(usuario()));
        when(consentimentoRepository.findByIdAndUsuarioIdParaAtualizacao(
                CONSENTIMENTO_ID, USUARIO_ID))
                .thenReturn(Optional.of(consentimento));
        when(consentimentoRepository.save(consentimento)).thenReturn(consentimento);

        var resposta = service.revogarMeuConsentimento(CONSENTIMENTO_ID);

        assertEquals(true, consentimento.isConcedido());
        assertNotNull(consentimento.getDataRevogacao());
        assertEquals(consentimento.getDataConsentimento(),
                resposta.dataConsentimento());
        assertEquals(consentimento.getDataRevogacao(), resposta.dataRevogacao());
    }

    @Test
    void clienteNaoPodeRevogarConsentimentoDeOutroUsuario() {
        when(usuarioRepository.findByEmail(EMAIL))
                .thenReturn(Optional.of(usuario()));
        when(usuarioRepository.findByIdParaAtualizacao(USUARIO_ID))
                .thenReturn(Optional.of(usuario()));
        when(consentimentoRepository.findByIdAndUsuarioIdParaAtualizacao(
                CONSENTIMENTO_ID, USUARIO_ID))
                .thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> service.revogarMeuConsentimento(CONSENTIMENTO_ID));
        verify(consentimentoRepository, never()).save(any(Consentimento.class));
    }

    @Test
    void clienteNaoPodeConsultarConsentimentosDeTerceiros() {
        assertThrows(AccessDeniedException.class,
                () -> service.listarConsentimentosDoUsuario(USUARIO_ID + 1));
        verifyNoInteractions(usuarioRepository, consentimentoRepository);
    }

    @Test
    void administradorPodeConsultarHistoricoDeOutroUsuario() {
        autenticar("ADMINISTRADOR");
        when(usuarioRepository.existsById(USUARIO_ID)).thenReturn(true);
        when(consentimentoRepository.findByUsuarioIdOrderByDataCriacaoDesc(USUARIO_ID))
                .thenReturn(List.of(consentimento(true, null)));

        var historico = service.listarConsentimentosDoUsuario(USUARIO_ID);

        assertEquals(1, historico.size());
        verify(usuarioRepository).existsById(USUARIO_ID);
    }

    @Test
    void administradorNaoConsultaUsuarioInexistente() {
        autenticar("ADMINISTRADOR");
        when(usuarioRepository.existsById(USUARIO_ID)).thenReturn(false);

        assertThrows(ResourceNotFoundException.class,
                () -> service.listarConsentimentosDoUsuario(USUARIO_ID));
        verify(consentimentoRepository, never())
                .findByUsuarioIdOrderByDataCriacaoDesc(USUARIO_ID);
    }

    @Test
    void consentimentoVigenteConsideraVersaoMaisRecenteEConcessao() {
        Consentimento maisRecente = consentimento(
                TipoConsentimento.TRATAMENTO_DADOS,
                "v2",
                true,
                null,
                LocalDateTime.now());
        when(consentimentoRepository
                .findFirstByUsuarioIdAndTipoConsentimentoOrderByDataCriacaoDescIdDesc(
                        USUARIO_ID, TipoConsentimento.TRATAMENTO_DADOS))
                .thenReturn(Optional.of(maisRecente));

        assertEquals(true, service.possuiConsentimentoVigente(
                USUARIO_ID, TipoConsentimento.TRATAMENTO_DADOS));
    }

    @Test
    void recusaOuRevogacaoMaisRecenteNaoReutilizaConcessaoAnterior() {
        Consentimento recusa = consentimento(
                TipoConsentimento.TRATAMENTO_DADOS,
                "v2",
                false,
                null,
                LocalDateTime.now());
        when(consentimentoRepository
                .findFirstByUsuarioIdAndTipoConsentimentoOrderByDataCriacaoDescIdDesc(
                        USUARIO_ID, TipoConsentimento.TRATAMENTO_DADOS))
                .thenReturn(Optional.of(recusa));

        assertEquals(false, service.possuiConsentimentoVigente(
                USUARIO_ID, TipoConsentimento.TRATAMENTO_DADOS));

        Consentimento revogado = consentimento(
                TipoConsentimento.TRATAMENTO_DADOS,
                "v3",
                true,
                LocalDateTime.now(),
                LocalDateTime.now().plusMinutes(1));
        when(consentimentoRepository
                .findFirstByUsuarioIdAndTipoConsentimentoOrderByDataCriacaoDescIdDesc(
                        USUARIO_ID, TipoConsentimento.TRATAMENTO_DADOS))
                .thenReturn(Optional.of(revogado));

        assertEquals(false, service.possuiConsentimentoVigente(
                USUARIO_ID, TipoConsentimento.TRATAMENTO_DADOS));
    }

    private Consentimento consentimento(
            boolean concedido, LocalDateTime dataRevogacao) {
        return consentimento(
                TipoConsentimento.TERMOS_USO,
                "v1",
                concedido,
                dataRevogacao,
                LocalDateTime.now().minusDays(1));
    }

    private Consentimento consentimento(
            TipoConsentimento tipo,
            String versao,
            boolean concedido,
            LocalDateTime dataRevogacao,
            LocalDateTime dataCriacao) {
        Consentimento consentimento = new Consentimento();
        consentimento.setId(CONSENTIMENTO_ID);
        consentimento.setUsuario(usuario());
        consentimento.setTipoConsentimento(tipo);
        consentimento.setVersaoTermo(versao);
        consentimento.setConcedido(concedido);
        consentimento.setDataConsentimento(dataCriacao.minusHours(1));
        consentimento.setDataRevogacao(dataRevogacao);
        consentimento.setOrigem(Origem.APP);
        consentimento.setDataCriacao(dataCriacao);
        return consentimento;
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
