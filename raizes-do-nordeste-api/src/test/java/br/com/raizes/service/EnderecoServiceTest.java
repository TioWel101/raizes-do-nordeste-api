package br.com.raizes.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import br.com.raizes.dto.EnderecoRequestDTO;
import br.com.raizes.entity.EnderecoPedido;
import br.com.raizes.entity.EnderecoUsuario;
import br.com.raizes.entity.Pedido;
import br.com.raizes.entity.Usuario;
import br.com.raizes.exception.BusinessRuleException;
import br.com.raizes.exception.ResourceNotFoundException;
import br.com.raizes.repository.EnderecoPedidoRepository;
import br.com.raizes.repository.EnderecoUsuarioRepository;
import br.com.raizes.repository.UsuarioRepository;

@ExtendWith(MockitoExtension.class)
class EnderecoServiceTest {

    private static final Long USUARIO_ID = 12L;
    private static final Long ENDERECO_ID = 34L;
    private static final String EMAIL = "cliente@raizes.local";

    @Mock
    private EnderecoUsuarioRepository enderecoUsuarioRepository;

    @Mock
    private EnderecoPedidoRepository enderecoPedidoRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    private EnderecoService service;

    @BeforeEach
    void setUp() {
        service = new EnderecoService(
                enderecoUsuarioRepository,
                enderecoPedidoRepository,
                usuarioRepository);
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(
                        EMAIL, "n/a", List.of()));
    }

    @AfterEach
    void limparContexto() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void cadastraEnderecoVinculadoAoUsuarioAutenticado() {
        when(usuarioRepository.findByEmail(EMAIL))
                .thenReturn(Optional.of(usuario()));
        when(enderecoUsuarioRepository.save(any(EnderecoUsuario.class)))
                .thenAnswer(invocacao -> invocacao.getArgument(0));

        var response = service.cadastrarMeuEndereco(request());

        ArgumentCaptor<EnderecoUsuario> captor =
                ArgumentCaptor.forClass(EnderecoUsuario.class);
        verify(enderecoUsuarioRepository).save(captor.capture());
        EnderecoUsuario salvo = captor.getValue();
        assertEquals(USUARIO_ID, salvo.getUsuario().getId());
        assertEquals("50000000", response.cep());
        assertEquals("Recife", response.cidade());
        assertEquals(false, response.principal());
        assertEquals(true, response.ativo());
    }

    @Test
    void consultaSomenteEnderecosAtivosDoUsuarioAutenticado() {
        when(usuarioRepository.findByEmail(EMAIL))
                .thenReturn(Optional.of(usuario()));
        when(enderecoUsuarioRepository
                .findByUsuarioIdAndAtivoTrueOrderByPrincipalDescDataCriacaoDesc(
                        USUARIO_ID))
                .thenReturn(List.of(endereco()));

        var response = service.listarMeusEnderecos();

        assertEquals(1, response.size());
        assertEquals(ENDERECO_ID, response.get(0).id());
        verify(enderecoUsuarioRepository)
                .findByUsuarioIdAndAtivoTrueOrderByPrincipalDescDataCriacaoDesc(
                        USUARIO_ID);
    }

    @Test
    void enderecoDeOutroUsuarioNaoPodeSerUsadoNoPedido() {
        when(enderecoUsuarioRepository.findByIdAndUsuarioIdAndAtivoTrue(
                ENDERECO_ID, USUARIO_ID))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> service.buscarEnderecoParaEntrega(
                        ENDERECO_ID, USUARIO_ID));

        verify(enderecoUsuarioRepository)
                .findByIdAndUsuarioIdAndAtivoTrue(ENDERECO_ID, USUARIO_ID);
    }

    @Test
    void snapshotDoPedidoPreservaEnderecoMesmoSeCadastroMudar() {
        EnderecoUsuario origem = endereco();
        Pedido pedido = new Pedido();
        pedido.setId(91L);
        pedido.setUsuario(usuario());
        when(enderecoPedidoRepository.save(any(EnderecoPedido.class)))
                .thenAnswer(invocacao -> invocacao.getArgument(0));

        EnderecoPedido snapshot =
                service.criarSnapshotDoPedido(pedido, origem);

        assertEquals(pedido, snapshot.getPedido());
        assertEquals(snapshot, pedido.getEnderecoEntrega());
        assertEquals(origem.getCep(), snapshot.getCep());
        assertEquals(origem.getLogradouro(), snapshot.getLogradouro());
        assertEquals(origem.getNumero(), snapshot.getNumero());
        assertEquals(origem.getBairro(), snapshot.getBairro());
        assertEquals(origem.getCidade(), snapshot.getCidade());
        assertEquals(origem.getEstado(), snapshot.getEstado());
        verify(enderecoPedidoRepository).save(snapshot);
    }

    @Test
    void snapshotRejeitaEnderecoQueNaoPertenceAoClienteDoPedido() {
        Pedido pedido = new Pedido();
        pedido.setUsuario(usuario());
        EnderecoUsuario origem = endereco();
        origem.setUsuario(new Usuario());
        origem.getUsuario().setId(USUARIO_ID + 1);

        assertThrows(
                BusinessRuleException.class,
                () -> service.criarSnapshotDoPedido(pedido, origem));
        verify(enderecoPedidoRepository, never()).save(any(EnderecoPedido.class));
    }

    private EnderecoRequestDTO request() {
        return new EnderecoRequestDTO(
                "Casa",
                "50000000",
                "Rua A",
                "8",
                null,
                "Centro",
                "Recife",
                "PE",
                null);
    }

    private EnderecoUsuario endereco() {
        EnderecoUsuario endereco = new EnderecoUsuario();
        endereco.setId(ENDERECO_ID);
        endereco.setUsuario(usuario());
        endereco.setApelido("Casa");
        endereco.setCep("50000000");
        endereco.setLogradouro("Rua A");
        endereco.setNumero("8");
        endereco.setBairro("Centro");
        endereco.setCidade("Recife");
        endereco.setEstado("PE");
        endereco.setAtivo(true);
        endereco.setPrincipal(false);
        return endereco;
    }

    private Usuario usuario() {
        Usuario usuario = new Usuario();
        usuario.setId(USUARIO_ID);
        usuario.setEmail(EMAIL);
        return usuario;
    }
}
