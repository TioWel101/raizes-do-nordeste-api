package br.com.raizes.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import br.com.raizes.dto.CriarPedidoRequestDTO;
import br.com.raizes.dto.ItemPedidoRequestDTO;
import br.com.raizes.dto.PedidoResponseDTO;
import br.com.raizes.entity.Pedido.CanalPedido;
import br.com.raizes.entity.Pedido.ModalidadeAtendimento;
import br.com.raizes.entity.PrecoProduto;
import br.com.raizes.entity.Produto;
import br.com.raizes.entity.Pedido;
import br.com.raizes.entity.Unidade;
import br.com.raizes.entity.Usuario;
import br.com.raizes.repository.PedidoRepository;
import br.com.raizes.repository.PrecoProdutoRepository;
import br.com.raizes.repository.ProdutoRepository;
import br.com.raizes.repository.UnidadeRepository;
import br.com.raizes.repository.UsuarioRepository;
import br.com.raizes.repository.UsuarioUnidadeRepository;

@ExtendWith(MockitoExtension.class)
class PedidoServiceAuthorizationTest {

    private static final Long UNIDADE_ID = 5L;
    private static final Long PEDIDO_ID = 10L;
    private static final String EMAIL = "usuario@raizes.local";

    @Mock
    private PedidoRepository pedidoRepository;

    @Mock
    private ProdutoRepository produtoRepository;

    @Mock
    private PrecoProdutoRepository precoProdutoRepository;

    @Mock
    private UnidadeRepository unidadeRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private UsuarioUnidadeRepository usuarioUnidadeRepository;

    @Mock
    private EstoqueService estoqueService;

    @Mock
    private EnderecoService enderecoService;

    @Mock
    private PromocaoService promocaoService;

    @Mock
    private AuditoriaService auditoriaService;

    @InjectMocks
    private PedidoService pedidoService;

    @AfterEach
    void limparContexto() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void clientePodeConsultarProprioPedido() {
        Usuario cliente = usuario(1L);
        autenticar("CLIENTE");
        when(usuarioRepository.findByEmail(EMAIL))
                .thenReturn(Optional.of(cliente));
        when(pedidoRepository.findById(PEDIDO_ID))
                .thenReturn(Optional.of(pedido(cliente)));

        PedidoResponseDTO response = pedidoService.buscarPorId(PEDIDO_ID);

        assertEquals(cliente.getId(), response.usuarioId());
    }

    @Test
    void clientePodeCriarPedidoComSuaIdentidadeAutenticada() {
        Usuario cliente = usuario(1L);
        Unidade unidade = unidade(UNIDADE_ID);
        unidade.setAtiva(true);
        Produto produto = new Produto();
        produto.setId(20L);
        produto.setNome("Tapioca");
        produto.setAtivo(true);
        PrecoProduto preco = new PrecoProduto();
        preco.setValor(new BigDecimal("12.50"));

        autenticar("CLIENTE");
        when(usuarioRepository.findByEmail(EMAIL))
                .thenReturn(Optional.of(cliente));
        when(unidadeRepository.findById(UNIDADE_ID))
                .thenReturn(Optional.of(unidade));
        when(pedidoRepository.existsByCodigo(any(String.class)))
                .thenReturn(false);
        when(produtoRepository.findById(20L))
                .thenReturn(Optional.of(produto));
        when(precoProdutoRepository.findPrecoVigente(
                eq(20L), any(LocalDateTime.class)))
                .thenReturn(Optional.of(preco));
        when(pedidoRepository.save(any(Pedido.class)))
                .thenAnswer(invocation -> {
                    Pedido pedido = invocation.getArgument(0);
                    pedido.setId(PEDIDO_ID);
                    return pedido;
                });

        PedidoResponseDTO response = pedidoService.criar(
                new CriarPedidoRequestDTO(
                        UNIDADE_ID,
                        CanalPedido.APP,
                        ModalidadeAtendimento.RETIRADA,
                        null,
                        null,
                        List.of(new ItemPedidoRequestDTO(20L, 1, null))));

        assertEquals(cliente.getId(), response.usuarioId());
        assertEquals(Pedido.StatusPedido.AGUARDANDO_PAGAMENTO, response.status());
    }

    @Test
    void clienteNaoPodeConsultarPedidoDeOutroCliente() {
        Usuario clienteAutenticado = usuario(1L);
        Usuario outroCliente = usuario(2L);
        autenticar("CLIENTE");
        when(usuarioRepository.findByEmail(EMAIL))
                .thenReturn(Optional.of(clienteAutenticado));
        when(pedidoRepository.findById(PEDIDO_ID))
                .thenReturn(Optional.of(pedido(outroCliente)));

        assertThrows(
                AccessDeniedException.class,
                () -> pedidoService.buscarPorId(PEDIDO_ID));
    }

    @Test
    void clienteNaoPodeListarPedidosDaUnidade() {
        autenticarComUsuario("CLIENTE");

        assertThrows(
                AccessDeniedException.class,
                () -> pedidoService.listarPorUnidade(UNIDADE_ID));

        verify(unidadeRepository, never()).findById(UNIDADE_ID);
        verify(pedidoRepository, never())
                .findByUnidadeIdOrderByDataPedidoDesc(UNIDADE_ID);
    }

    @Test
    void atendentePodeListarPedidosDaUnidadeVinculada() {
        permitirListagemParaPerfilVinculado("ATENDENTE");

        List<PedidoResponseDTO> pedidos =
                pedidoService.listarPorUnidade(UNIDADE_ID);

        assertEquals(1, pedidos.size());
        verify(usuarioUnidadeRepository)
                .existeVinculoAtivo(1L, UNIDADE_ID);
    }

    @Test
    void atendenteNaoPodeListarPedidosDeUnidadeNaoVinculada() {
        negarListagemParaUnidadeNaoVinculada("ATENDENTE");
    }

    @Test
    void gerentePodeListarPedidosDaUnidadeVinculada() {
        permitirListagemParaPerfilVinculado("GERENTE");

        List<PedidoResponseDTO> pedidos =
                pedidoService.listarPorUnidade(UNIDADE_ID);

        assertEquals(1, pedidos.size());
        verify(usuarioUnidadeRepository)
                .existeVinculoAtivo(1L, UNIDADE_ID);
    }

    @Test
    void gerenteNaoPodeListarPedidosDeUnidadeNaoVinculada() {
        negarListagemParaUnidadeNaoVinculada("GERENTE");
    }

    @Test
    void administradorPodeListarPedidosDeQualquerUnidade() {
        autenticarComUsuario("ADMINISTRADOR");
        when(unidadeRepository.findById(UNIDADE_ID))
                .thenReturn(Optional.of(unidade(UNIDADE_ID)));
        when(pedidoRepository.findByUnidadeIdOrderByDataPedidoDesc(UNIDADE_ID))
                .thenReturn(List.of(pedido(usuario(2L))));

        List<PedidoResponseDTO> pedidos =
                pedidoService.listarPorUnidade(UNIDADE_ID);

        assertEquals(1, pedidos.size());
        verify(usuarioUnidadeRepository, never())
                .existeVinculoAtivo(1L, UNIDADE_ID);
    }

    private void permitirListagemParaPerfilVinculado(String perfil) {
        autenticarComUsuario(perfil);
        when(usuarioUnidadeRepository.existeVinculoAtivo(1L, UNIDADE_ID))
                .thenReturn(true);
        when(unidadeRepository.findById(UNIDADE_ID))
                .thenReturn(Optional.of(unidade(UNIDADE_ID)));
        when(pedidoRepository.findByUnidadeIdOrderByDataPedidoDesc(UNIDADE_ID))
                .thenReturn(List.of(pedido(usuario(2L))));
    }

    private void negarListagemParaUnidadeNaoVinculada(String perfil) {
        autenticarComUsuario(perfil);
        when(usuarioUnidadeRepository.existeVinculoAtivo(1L, UNIDADE_ID))
                .thenReturn(false);

        assertThrows(
                AccessDeniedException.class,
                () -> pedidoService.listarPorUnidade(UNIDADE_ID));

        verify(pedidoRepository, never())
                .findByUnidadeIdOrderByDataPedidoDesc(UNIDADE_ID);
    }

    private void autenticarComUsuario(String perfil) {
        autenticar(perfil);
        when(usuarioRepository.findByEmail(EMAIL))
                .thenReturn(Optional.of(usuario(1L)));
    }

    private void autenticar(String perfil) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        EMAIL,
                        "n/a",
                        List.of(new SimpleGrantedAuthority("ROLE_" + perfil))));
    }

    private Pedido pedido(Usuario cliente) {
        Pedido pedido = new Pedido();
        pedido.setId(PEDIDO_ID);
        pedido.setUsuario(cliente);
        pedido.setUnidade(unidade(UNIDADE_ID));
        return pedido;
    }

    private Usuario usuario(Long id) {
        Usuario usuario = new Usuario();
        usuario.setId(id);
        usuario.setEmail(EMAIL);
        return usuario;
    }

    private Unidade unidade(Long id) {
        Unidade unidade = new Unidade();
        unidade.setId(id);
        return unidade;
    }
}
