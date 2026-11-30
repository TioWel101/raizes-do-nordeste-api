package br.com.raizes.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import br.com.raizes.dto.AtualizarStatusPedidoRequestDTO;
import br.com.raizes.entity.ItemPedido;
import br.com.raizes.entity.Consentimento.TipoConsentimento;
import br.com.raizes.entity.Pedido;
import br.com.raizes.entity.Produto;
import br.com.raizes.entity.Unidade;
import br.com.raizes.entity.Usuario;
import br.com.raizes.repository.ContaFidelidadeRepository;
import br.com.raizes.repository.PagamentoRepository;
import br.com.raizes.repository.PedidoRepository;
import br.com.raizes.repository.TransacaoFidelidadeRepository;
import br.com.raizes.repository.UsuarioRepository;
import br.com.raizes.repository.UsuarioUnidadeRepository;

@ExtendWith(MockitoExtension.class)
class PedidoStatusServiceTest {

    private static final Long PEDIDO_ID = 10L;
    private static final Long UNIDADE_ID = 5L;
    private static final Long PRODUTO_ID = 20L;
    private static final Long USUARIO_ID = 1L;
    private static final String EMAIL = "cliente@raizes.local";

    @Mock
    private PedidoRepository pedidoRepository;

    @Mock
    private PagamentoRepository pagamentoRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private UsuarioUnidadeRepository usuarioUnidadeRepository;

    @Mock
    private EstoqueService estoqueService;

    @Mock
    private PedidoService pedidoService;

    @Mock
    private FidelidadeService fidelidadeService;

    @Mock
    private ContaFidelidadeRepository contaFidelidadeRepository;

    @Mock
    private TransacaoFidelidadeRepository transacaoFidelidadeRepository;

    @Mock
    private ConsentimentoService consentimentoService;

    @Mock
    private AuditoriaService auditoriaService;

    @InjectMocks
    private PedidoStatusService pedidoStatusService;

    @AfterEach
    void limparContexto() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void clienteAindaPodeCancelarProprioPedidoELiberarReserva() {
        autenticarCliente();
        Usuario cliente = usuario();
        Pedido pedido = pedido(cliente);
        when(pedidoRepository.findByIdParaAtualizacao(PEDIDO_ID))
                .thenReturn(Optional.of(pedido));
        when(usuarioRepository.findByEmail(EMAIL))
                .thenReturn(Optional.of(cliente));
        when(pagamentoRepository.findByPedidoIdOrderByDataCriacaoDesc(PEDIDO_ID))
                .thenReturn(List.of());
        when(pedidoRepository.save(pedido)).thenReturn(pedido);

        pedidoStatusService.atualizarStatus(
                PEDIDO_ID,
                new AtualizarStatusPedidoRequestDTO(
                        Pedido.StatusPedido.CANCELADO,
                        "Solicitação do cliente"));

        assertEquals(Pedido.StatusPedido.CANCELADO, pedido.getStatus());
        assertEquals(new java.math.BigDecimal("12.00"), pedido.getValorSubtotal());
        assertEquals(new java.math.BigDecimal("2.00"), pedido.getValorDesconto());
        assertEquals(new java.math.BigDecimal("10.00"), pedido.getValorTotal());
        verify(estoqueService).liberarReservaDoPedido(
                UNIDADE_ID,
                PRODUTO_ID,
                1,
                USUARIO_ID,
                "Solicitação do cliente");
        verify(fidelidadeService, org.mockito.Mockito.never())
                .creditarPorPedidoEntregue(pedido);
    }

    @Test
    void entregaDePedidoCreditaFidelidade() {
        autenticarAdministrador();
        Usuario cliente = usuario();
        Pedido pedido = pedido(cliente);
        pedido.setStatus(Pedido.StatusPedido.EM_ENTREGA);
        when(pedidoRepository.findByIdParaAtualizacao(PEDIDO_ID))
                .thenReturn(Optional.of(pedido));
        when(usuarioRepository.findByEmail(EMAIL))
                .thenReturn(Optional.of(cliente));
        when(pedidoRepository.save(pedido)).thenReturn(pedido);

        pedidoStatusService.atualizarStatus(
                PEDIDO_ID,
                new AtualizarStatusPedidoRequestDTO(
                        Pedido.StatusPedido.ENTREGUE,
                        null));

        assertEquals(Pedido.StatusPedido.ENTREGUE, pedido.getStatus());
        verify(estoqueService).registrarSaidaDoPedido(
                UNIDADE_ID, PRODUTO_ID, 1, USUARIO_ID,
                "Entrega do pedido " + pedido.getCodigo());
        verify(fidelidadeService).creditarPorPedidoEntregue(pedido);
    }

    @Test
    void entregaContinuaMesmoSemConsentimentoDeFidelidade() {
        autenticarAdministrador();
        Usuario cliente = usuario();
        Pedido pedido = pedido(cliente);
        pedido.setStatus(Pedido.StatusPedido.EM_ENTREGA);
        when(pedidoRepository.findByIdParaAtualizacao(PEDIDO_ID))
                .thenReturn(Optional.of(pedido));
        when(usuarioRepository.findByEmail(EMAIL))
                .thenReturn(Optional.of(cliente));
        when(usuarioRepository.findByIdParaAtualizacao(USUARIO_ID))
                .thenReturn(Optional.of(cliente));
        when(pedidoRepository.save(pedido)).thenReturn(pedido);
        when(transacaoFidelidadeRepository.existsByPedidoIdAndTipo(
                PEDIDO_ID,
                br.com.raizes.entity.TransacaoFidelidade.TipoTransacao.CREDITO))
                .thenReturn(false);
        when(consentimentoService.possuiConsentimentoVigente(
                USUARIO_ID, TipoConsentimento.TRATAMENTO_DADOS))
                .thenReturn(false);

        FidelidadeService fidelidadeSemConsentimento = new FidelidadeService(
                contaFidelidadeRepository,
                transacaoFidelidadeRepository,
                pagamentoRepository,
                usuarioRepository,
                consentimentoService);
        PedidoStatusService service = new PedidoStatusService(
                pedidoRepository,
                pagamentoRepository,
                usuarioRepository,
                usuarioUnidadeRepository,
                estoqueService,
                pedidoService,
                fidelidadeSemConsentimento,
                auditoriaService);

        service.atualizarStatus(
                PEDIDO_ID,
                new AtualizarStatusPedidoRequestDTO(
                        Pedido.StatusPedido.ENTREGUE,
                        null));

        assertEquals(Pedido.StatusPedido.ENTREGUE, pedido.getStatus());
        verify(estoqueService).registrarSaidaDoPedido(
                UNIDADE_ID, PRODUTO_ID, 1, USUARIO_ID,
                "Entrega do pedido " + pedido.getCodigo());
        verify(contaFidelidadeRepository, org.mockito.Mockito.never())
                .save(org.mockito.ArgumentMatchers.any());
        verify(transacaoFidelidadeRepository, org.mockito.Mockito.never())
                .save(org.mockito.ArgumentMatchers.any());
    }

    private void autenticarCliente() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        EMAIL,
                        "n/a",
                        List.of(new SimpleGrantedAuthority("ROLE_CLIENTE"))));
    }

    private void autenticarAdministrador() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        EMAIL,
                        "n/a",
                        List.of(new SimpleGrantedAuthority("ROLE_ADMINISTRADOR"))));
    }

    private Usuario usuario() {
        Usuario usuario = new Usuario();
        usuario.setId(USUARIO_ID);
        usuario.setEmail(EMAIL);
        return usuario;
    }

    private Pedido pedido(Usuario cliente) {
        Unidade unidade = new Unidade();
        unidade.setId(UNIDADE_ID);

        Produto produto = new Produto();
        produto.setId(PRODUTO_ID);

        ItemPedido item = new ItemPedido();
        item.setProduto(produto);
        item.setQuantidade(1);

        Pedido pedido = new Pedido();
        pedido.setId(PEDIDO_ID);
        pedido.setUsuario(cliente);
        pedido.setUnidade(unidade);
        pedido.setStatus(Pedido.StatusPedido.AGUARDANDO_PAGAMENTO);
        pedido.setCodigo("RDN-TESTE");
        pedido.setValorSubtotal(new java.math.BigDecimal("12.00"));
        pedido.setValorDesconto(new java.math.BigDecimal("2.00"));
        pedido.setValorTotal(new java.math.BigDecimal("10.00"));
        pedido.adicionarItem(item);
        return pedido;
    }
}
