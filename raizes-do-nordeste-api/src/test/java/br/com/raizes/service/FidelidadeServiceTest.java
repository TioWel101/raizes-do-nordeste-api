package br.com.raizes.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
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

import br.com.raizes.entity.ContaFidelidade;
import br.com.raizes.entity.Consentimento.TipoConsentimento;
import br.com.raizes.entity.Pagamento;
import br.com.raizes.entity.Pedido;
import br.com.raizes.entity.Perfil;
import br.com.raizes.entity.TransacaoFidelidade;
import br.com.raizes.entity.TransacaoFidelidade.TipoTransacao;
import br.com.raizes.entity.Usuario;
import br.com.raizes.exception.ResourceNotFoundException;
import br.com.raizes.repository.ContaFidelidadeRepository;
import br.com.raizes.repository.PagamentoRepository;
import br.com.raizes.repository.TransacaoFidelidadeRepository;
import br.com.raizes.repository.UsuarioRepository;

@ExtendWith(MockitoExtension.class)
class FidelidadeServiceTest {

    private static final Long CLIENTE_ID = 4L;
    private static final Long PEDIDO_ID = 18L;
    private static final String EMAIL = "cliente@raizes.local";

    @Mock
    private ContaFidelidadeRepository contaRepository;
    @Mock
    private TransacaoFidelidadeRepository transacaoRepository;
    @Mock
    private PagamentoRepository pagamentoRepository;
    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private ConsentimentoService consentimentoService;

    private FidelidadeService service;

    @BeforeEach
    void setUp() {
        service = new FidelidadeService(
                contaRepository, transacaoRepository,
                pagamentoRepository, usuarioRepository, consentimentoService);
        autenticar("ADMINISTRADOR");
    }

    @AfterEach
    void limparContexto() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void creditaUmPontoPorRealPagoAposEntregaERegistraTransacao() {
        Pedido pedido = pedido(Pedido.StatusPedido.ENTREGUE, "42.90");
        when(transacaoRepository.existsByPedidoIdAndTipo(PEDIDO_ID, TipoTransacao.CREDITO))
                .thenReturn(false);
        when(usuarioRepository.findByIdParaAtualizacao(CLIENTE_ID))
                .thenReturn(Optional.of(cliente()));
        when(consentimentoService.possuiConsentimentoVigente(
                CLIENTE_ID, TipoConsentimento.TRATAMENTO_DADOS))
                .thenReturn(true);
        when(pagamentoRepository.findByPedidoIdOrderByDataCriacaoDesc(PEDIDO_ID))
                .thenReturn(List.of(
                        pagamento(Pagamento.StatusPagamento.APROVADO, "42.90"),
                        pagamento(Pagamento.StatusPagamento.RECUSADO, "50.00")));
        when(contaRepository.findByUsuarioIdParaAtualizacao(CLIENTE_ID))
                .thenReturn(Optional.empty());
        when(contaRepository.save(any(ContaFidelidade.class)))
                .thenAnswer(invocacao -> invocacao.getArgument(0));
        when(transacaoRepository.save(any(TransacaoFidelidade.class)))
                .thenAnswer(invocacao -> invocacao.getArgument(0));

        service.creditarPorPedidoEntregue(pedido);

        ArgumentCaptor<ContaFidelidade> contaCaptor =
                ArgumentCaptor.forClass(ContaFidelidade.class);
        verify(contaRepository).save(contaCaptor.capture());
        assertEquals(42, contaCaptor.getValue().getSaldoPontos());
        assertEquals(42, contaCaptor.getValue().getTotalPontosAcumulados());

        ArgumentCaptor<TransacaoFidelidade> transacaoCaptor =
                ArgumentCaptor.forClass(TransacaoFidelidade.class);
        verify(transacaoRepository).save(transacaoCaptor.capture());
        assertEquals(TipoTransacao.CREDITO, transacaoCaptor.getValue().getTipo());
        assertEquals(42, transacaoCaptor.getValue().getQuantidadePontos());
        assertEquals(PEDIDO_ID, transacaoCaptor.getValue().getPedido().getId());
    }

    @Test
    void pedidoCanceladoNaoGeraCredito() {
        service.creditarPorPedidoEntregue(
                pedido(Pedido.StatusPedido.CANCELADO, "42.00"));

        verifyNoInteractions(
                contaRepository, transacaoRepository,
                pagamentoRepository, usuarioRepository);
    }

    @Test
    void naoCreditaDuasVezesParaOMesmoPedido() {
        when(transacaoRepository.existsByPedidoIdAndTipo(PEDIDO_ID, TipoTransacao.CREDITO))
                .thenReturn(true);

        service.creditarPorPedidoEntregue(
                pedido(Pedido.StatusPedido.ENTREGUE, "42.00"));

        verifyNoInteractions(
                contaRepository, pagamentoRepository, usuarioRepository);
        verify(transacaoRepository, never()).save(any(TransacaoFidelidade.class));
    }

    @Test
    void naoCreditaSemConsentimentoVigenteSemFalharAEntrega() {
        when(transacaoRepository.existsByPedidoIdAndTipo(
                PEDIDO_ID, TipoTransacao.CREDITO)).thenReturn(false);
        when(usuarioRepository.findByIdParaAtualizacao(CLIENTE_ID))
                .thenReturn(Optional.of(cliente()));
        when(consentimentoService.possuiConsentimentoVigente(
                CLIENTE_ID, TipoConsentimento.TRATAMENTO_DADOS))
                .thenReturn(false);

        service.creditarPorPedidoEntregue(
                pedido(Pedido.StatusPedido.ENTREGUE, "42.00"));

        verify(consentimentoService).possuiConsentimentoVigente(
                CLIENTE_ID, TipoConsentimento.TRATAMENTO_DADOS);
        verifyNoInteractions(contaRepository, pagamentoRepository);
        verify(transacaoRepository, never()).save(any(TransacaoFidelidade.class));
    }

    @Test
    void consultaSaldoDoClienteAutenticado() {
        autenticar("CLIENTE");
        when(usuarioRepository.findByEmail(EMAIL))
                .thenReturn(Optional.of(cliente()));
        when(contaRepository.findByUsuarioId(CLIENTE_ID))
                .thenReturn(Optional.of(conta(23, 40, 17)));

        var saldo = service.consultarMeuSaldo();

        assertEquals(CLIENTE_ID, saldo.usuarioId());
        assertEquals(23, saldo.saldoPontos());
        assertEquals(40, saldo.totalPontosAcumulados());
        assertEquals(17, saldo.totalPontosUtilizados());
    }

    @Test
    void saldoSemContaRetornaZeros() {
        autenticar("CLIENTE");
        when(usuarioRepository.findByEmail(EMAIL))
                .thenReturn(Optional.of(cliente()));
        when(contaRepository.findByUsuarioId(CLIENTE_ID))
                .thenReturn(Optional.empty());

        var saldo = service.consultarMeuSaldo();

        assertEquals(0, saldo.saldoPontos());
        assertEquals(0, saldo.totalPontosAcumulados());
        assertEquals(0, saldo.totalPontosUtilizados());
    }

    @Test
    void consultaHistoricoDoClienteAutenticado() {
        autenticar("CLIENTE");
        ContaFidelidade conta = conta(8, 8, 0);
        conta.setId(11L);
        TransacaoFidelidade transacao = new TransacaoFidelidade();
        transacao.setId(13L);
        transacao.setContaFidelidade(conta);
        transacao.setPedido(pedido(Pedido.StatusPedido.ENTREGUE, "8.00"));
        transacao.setTipo(TipoTransacao.CREDITO);
        transacao.setQuantidadePontos(8);
        transacao.setDescricao("Crédito de teste");
        transacao.setDataTransacao(LocalDateTime.now());
        when(usuarioRepository.findByEmail(EMAIL))
                .thenReturn(Optional.of(cliente()));
        when(contaRepository.findByUsuarioId(CLIENTE_ID))
                .thenReturn(Optional.of(conta));
        when(transacaoRepository
                .findByContaFidelidadeIdOrderByDataTransacaoDesc(11L))
                .thenReturn(List.of(transacao));

        var historico = service.listarMeuHistorico();

        assertEquals(1, historico.size());
        assertEquals(13L, historico.get(0).id());
        assertEquals(8, historico.get(0).quantidadePontos());
        assertEquals(PEDIDO_ID, historico.get(0).pedidoId());
    }

    @Test
    void clienteNaoPodeConsultarFidelidadeDeOutroUsuario() {
        autenticar("CLIENTE");

        assertThrows(AccessDeniedException.class,
                () -> service.consultarSaldoDoCliente(CLIENTE_ID + 1));
        verifyNoInteractions(usuarioRepository, contaRepository);
    }

    @Test
    void administradorSoConsultaContasDeClientesExistentes() {
        Usuario cliente = cliente();
        Perfil perfilCliente = new Perfil();
        perfilCliente.setNome("CLIENTE");
        cliente.getPerfis().add(perfilCliente);
        when(usuarioRepository.findById(CLIENTE_ID))
                .thenReturn(Optional.of(cliente));
        when(contaRepository.findByUsuarioId(CLIENTE_ID))
                .thenReturn(Optional.empty());

        var saldo = service.consultarSaldoDoCliente(CLIENTE_ID);

        assertEquals(CLIENTE_ID, saldo.usuarioId());
        assertEquals(0, saldo.saldoPontos());
    }

    @Test
    void clienteInexistenteNaoPodeSerConsultadoPeloAdministrador() {
        when(usuarioRepository.findById(CLIENTE_ID)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> service.consultarSaldoDoCliente(CLIENTE_ID));
    }

    private Pedido pedido(Pedido.StatusPedido status, String total) {
        Pedido pedido = new Pedido();
        pedido.setId(PEDIDO_ID);
        pedido.setCodigo("RDN-18");
        pedido.setUsuario(cliente());
        pedido.setStatus(status);
        pedido.setValorTotal(new BigDecimal(total));
        return pedido;
    }

    private Usuario cliente() {
        Usuario usuario = new Usuario();
        usuario.setId(CLIENTE_ID);
        usuario.setEmail(EMAIL);
        return usuario;
    }

    private Pagamento pagamento(Pagamento.StatusPagamento status, String valor) {
        Pagamento pagamento = new Pagamento();
        pagamento.setStatus(status);
        pagamento.setValor(new BigDecimal(valor));
        return pagamento;
    }

    private ContaFidelidade conta(int saldo, int acumulados, int utilizados) {
        ContaFidelidade conta = new ContaFidelidade();
        conta.setUsuario(cliente());
        conta.setSaldoPontos(saldo);
        conta.setTotalPontosAcumulados(acumulados);
        conta.setTotalPontosUtilizados(utilizados);
        conta.setAtiva(true);
        return conta;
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
