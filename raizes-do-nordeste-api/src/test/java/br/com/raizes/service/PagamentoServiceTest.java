package br.com.raizes.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import br.com.raizes.dto.PagamentoRequestDTO;
import br.com.raizes.dto.PagamentoResponseDTO;
import br.com.raizes.entity.Pagamento;
import br.com.raizes.entity.LogAuditoria.Acao;
import br.com.raizes.entity.Pedido;
import br.com.raizes.entity.Unidade;
import br.com.raizes.entity.Usuario;
import br.com.raizes.exception.BusinessRuleException;
import br.com.raizes.repository.PagamentoRepository;
import br.com.raizes.repository.PedidoRepository;
import br.com.raizes.repository.UsuarioRepository;
import br.com.raizes.repository.UsuarioUnidadeRepository;

@ExtendWith(MockitoExtension.class)
class PagamentoServiceTest {

    @Mock
    private PedidoRepository pedidoRepository;

    @Mock
    private PagamentoRepository pagamentoRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private UsuarioUnidadeRepository usuarioUnidadeRepository;

    @Mock
    private AuditoriaService auditoriaService;

    @InjectMocks
    private PagamentoService pagamentoService;

    @BeforeEach
    void autenticarCliente() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        "cliente@raizes.local",
                        "n/a",
                        java.util.List.of(
                                new SimpleGrantedAuthority("ROLE_CLIENTE"))));
    }

    @AfterEach
    void limparContexto() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void pagamentoAprovadoAtualizaPedidoParaPago() {
        Usuario usuario = new Usuario();
        usuario.setId(10L);
        usuario.setEmail("cliente@raizes.local");

        Unidade unidade = new Unidade();
        unidade.setId(1L);

        Pedido pedido = new Pedido();
        pedido.setId(20L);
        pedido.setUsuario(usuario);
        pedido.setUnidade(unidade);
        pedido.setStatus(Pedido.StatusPedido.AGUARDANDO_PAGAMENTO);
        pedido.setValorSubtotal(new BigDecimal("30.00"));
        pedido.setValorDesconto(new BigDecimal("5.00"));
        pedido.setValorTotal(new BigDecimal("25.00"));

        when(pedidoRepository.findByIdParaAtualizacao(20L))
                .thenReturn(Optional.of(pedido));
        when(usuarioRepository.findByEmail("cliente@raizes.local"))
                .thenReturn(Optional.of(usuario));
        when(pagamentoRepository.existsByPedidoIdAndStatus(
                20L, Pagamento.StatusPagamento.APROVADO))
                .thenReturn(false);
        when(pagamentoRepository.save(any(Pagamento.class)))
                .thenAnswer(invocation -> {
                    Pagamento pagamento = invocation.getArgument(0);
                    pagamento.setId(30L);
                    return pagamento;
                });
        when(pedidoRepository.save(pedido)).thenReturn(pedido);

        PagamentoRequestDTO request = new PagamentoRequestDTO(
                Pagamento.MetodoPagamento.PIX,
                PagamentoRequestDTO.ResultadoSimulado.APROVADO,
                null);

        PagamentoResponseDTO response =
                pagamentoService.processar(20L, request);

        assertEquals(Pagamento.StatusPagamento.APROVADO, response.status());
        assertEquals(new BigDecimal("25.00"), response.valor());
        assertEquals(Pedido.StatusPedido.PAGO, pedido.getStatus());
        verify(auditoriaService).registrar(
                eq(Acao.APROVACAO),
                eq("Pagamento"),
                eq(30L),
                eq(1L),
                isNull(),
                anyMap());
        verify(auditoriaService).registrar(
                eq(Acao.UPDATE),
                eq("Pedido"),
                eq(20L),
                eq(1L),
                anyMap(),
                anyMap());
    }

    @Test
    void pagamentoRecusadoMantemPedidoAguardandoPagamento() {
        Usuario usuario = new Usuario();
        usuario.setId(10L);

        Unidade unidade = new Unidade();
        unidade.setId(1L);

        Pedido pedido = new Pedido();
        pedido.setId(21L);
        pedido.setUsuario(usuario);
        pedido.setUnidade(unidade);
        pedido.setStatus(Pedido.StatusPedido.AGUARDANDO_PAGAMENTO);
        pedido.setValorTotal(new BigDecimal("10.00"));

        when(pedidoRepository.findByIdParaAtualizacao(21L))
                .thenReturn(Optional.of(pedido));
        when(usuarioRepository.findByEmail("cliente@raizes.local"))
                .thenReturn(Optional.of(usuario));
        when(pagamentoRepository.existsByPedidoIdAndStatus(
                21L, Pagamento.StatusPagamento.APROVADO))
                .thenReturn(false);
        when(pagamentoRepository.save(any(Pagamento.class)))
                .thenAnswer(invocation -> {
                    Pagamento pagamento = invocation.getArgument(0);
                    pagamento.setId(31L);
                    return pagamento;
                });
        when(pedidoRepository.save(pedido)).thenReturn(pedido);

        PagamentoRequestDTO request = new PagamentoRequestDTO(
                Pagamento.MetodoPagamento.CARTAO_CREDITO,
                PagamentoRequestDTO.ResultadoSimulado.RECUSADO,
                null);

        PagamentoResponseDTO response =
                pagamentoService.processar(21L, request);

        assertEquals(Pagamento.StatusPagamento.RECUSADO, response.status());
        assertEquals(
                Pedido.StatusPedido.AGUARDANDO_PAGAMENTO,
                pedido.getStatus());
    }

    @Test
    void pagamentoUsaValorDoPedidoERejeitaTotalNaoPositivo() {
        Usuario usuario = new Usuario();
        usuario.setId(10L);
        usuario.setEmail("cliente@raizes.local");

        Unidade unidade = new Unidade();
        unidade.setId(1L);

        Pedido pedido = new Pedido();
        pedido.setId(22L);
        pedido.setUsuario(usuario);
        pedido.setUnidade(unidade);
        pedido.setStatus(Pedido.StatusPedido.AGUARDANDO_PAGAMENTO);
        pedido.setValorTotal(BigDecimal.ZERO);

        when(pedidoRepository.findByIdParaAtualizacao(22L))
                .thenReturn(Optional.of(pedido));
        when(usuarioRepository.findByEmail("cliente@raizes.local"))
                .thenReturn(Optional.of(usuario));

        assertThrows(
                BusinessRuleException.class,
                () -> pagamentoService.processar(
                        22L,
                        new PagamentoRequestDTO(
                                Pagamento.MetodoPagamento.PIX,
                                PagamentoRequestDTO.ResultadoSimulado.APROVADO,
                                null)));

        verify(pagamentoRepository, never()).save(any(Pagamento.class));
    }
}
