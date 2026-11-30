package br.com.raizes.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.raizes.dto.SaldoFidelidadeResponseDTO;
import br.com.raizes.dto.TransacaoFidelidadeResponseDTO;
import br.com.raizes.entity.ContaFidelidade;
import br.com.raizes.entity.Consentimento.TipoConsentimento;
import br.com.raizes.entity.Pagamento;
import br.com.raizes.entity.Pedido;
import br.com.raizes.entity.TransacaoFidelidade;
import br.com.raizes.entity.TransacaoFidelidade.TipoTransacao;
import br.com.raizes.entity.Usuario;
import br.com.raizes.exception.BusinessRuleException;
import br.com.raizes.exception.ResourceNotFoundException;
import br.com.raizes.repository.ContaFidelidadeRepository;
import br.com.raizes.repository.PagamentoRepository;
import br.com.raizes.repository.TransacaoFidelidadeRepository;
import br.com.raizes.repository.UsuarioRepository;
import br.com.raizes.security.SecurityPrincipal;

@Service
public class FidelidadeService {

    private static final BigDecimal UM_REAL = BigDecimal.ONE;

    private final ContaFidelidadeRepository contaRepository;
    private final TransacaoFidelidadeRepository transacaoRepository;
    private final PagamentoRepository pagamentoRepository;
    private final UsuarioRepository usuarioRepository;
    private final ConsentimentoService consentimentoService;

    public FidelidadeService(
            ContaFidelidadeRepository contaRepository,
            TransacaoFidelidadeRepository transacaoRepository,
            PagamentoRepository pagamentoRepository,
            UsuarioRepository usuarioRepository,
            ConsentimentoService consentimentoService) {
        this.contaRepository = contaRepository;
        this.transacaoRepository = transacaoRepository;
        this.pagamentoRepository = pagamentoRepository;
        this.usuarioRepository = usuarioRepository;
        this.consentimentoService = consentimentoService;
    }

    @Transactional(readOnly = true)
    public SaldoFidelidadeResponseDTO consultarMeuSaldo() {
        Usuario cliente = clienteAutenticado();
        return consultarSaldo(cliente.getId());
    }

    @Transactional(readOnly = true)
    public List<TransacaoFidelidadeResponseDTO> listarMeuHistorico() {
        Usuario cliente = clienteAutenticado();
        return listarHistorico(cliente.getId());
    }

    @Transactional(readOnly = true)
    public SaldoFidelidadeResponseDTO consultarSaldoDoCliente(Long usuarioId) {
        exigirAdministrador();
        buscarCliente(usuarioId);
        return consultarSaldo(usuarioId);
    }

    @Transactional(readOnly = true)
    public List<TransacaoFidelidadeResponseDTO> listarHistoricoDoCliente(
            Long usuarioId) {
        exigirAdministrador();
        buscarCliente(usuarioId);
        return listarHistorico(usuarioId);
    }

    @Transactional
    public void creditarPorPedidoEntregue(Pedido pedido) {
        if (pedido.getStatus() != Pedido.StatusPedido.ENTREGUE) {
            return;
        }
        if (pedido.getId() == null || pedido.getUsuario() == null) {
            throw new BusinessRuleException(
                    "O pedido precisa estar persistido e associado a um usuário.");
        }
        if (transacaoRepository.existsByPedidoIdAndTipo(
                pedido.getId(), TipoTransacao.CREDITO)) {
            return;
        }

        Long usuarioId = pedido.getUsuario().getId();
        Usuario usuario = usuarioRepository.findByIdParaAtualizacao(usuarioId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Usuário do pedido não encontrado."));

        if (transacaoRepository.existsByPedidoIdAndTipo(
                pedido.getId(), TipoTransacao.CREDITO)) {
            return;
        }
        if (!consentimentoService.possuiConsentimentoVigente(
                usuarioId, TipoConsentimento.TRATAMENTO_DADOS)) {
            return;
        }

        BigDecimal valorPago = pagamentoRepository
                .findByPedidoIdOrderByDataCriacaoDesc(pedido.getId())
                .stream()
                .filter(pagamento ->
                        pagamento.getStatus() == Pagamento.StatusPagamento.APROVADO)
                .map(Pagamento::getValor)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        if (pedido.getValorTotal() == null || pedido.getValorTotal().signum() <= 0
                || valorPago.signum() <= 0) {
            return;
        }

        BigDecimal valorElegivel = valorPago.min(pedido.getValorTotal());
        int pontos = valorElegivel
                .divide(UM_REAL, 0, RoundingMode.DOWN)
                .intValueExact();
        if (pontos <= 0) {
            return;
        }

        ContaFidelidade conta = contaRepository
                .findByUsuarioIdParaAtualizacao(usuarioId)
                .orElseGet(() -> novaConta(usuario));
        if (!Boolean.TRUE.equals(conta.getAtiva())) {
            return;
        }

        try {
            conta.setSaldoPontos(Math.addExact(conta.getSaldoPontos(), pontos));
            conta.setTotalPontosAcumulados(
                    Math.addExact(conta.getTotalPontosAcumulados(), pontos));
        } catch (ArithmeticException exception) {
            throw new BusinessRuleException(
                    "O saldo de pontos excede o limite suportado.");
        }
        contaRepository.save(conta);

        TransacaoFidelidade transacao = new TransacaoFidelidade();
        transacao.setContaFidelidade(conta);
        transacao.setPedido(pedido);
        transacao.setTipo(TipoTransacao.CREDITO);
        transacao.setQuantidadePontos(pontos);
        transacao.setDescricao(
                "Pontos por valor pago no pedido " + pedido.getCodigo());
        transacaoRepository.save(transacao);
    }

    private ContaFidelidade novaConta(Usuario usuario) {
        ContaFidelidade conta = new ContaFidelidade();
        conta.setUsuario(usuario);
        conta.setSaldoPontos(0);
        conta.setTotalPontosAcumulados(0);
        conta.setTotalPontosUtilizados(0);
        conta.setAtiva(true);
        return conta;
    }

    private SaldoFidelidadeResponseDTO consultarSaldo(Long usuarioId) {
        return contaRepository.findByUsuarioId(usuarioId)
                .map(conta -> new SaldoFidelidadeResponseDTO(
                        usuarioId,
                        conta.getSaldoPontos(),
                        conta.getTotalPontosAcumulados(),
                        conta.getTotalPontosUtilizados(),
                        conta.getAtiva()))
                .orElseGet(() -> new SaldoFidelidadeResponseDTO(
                        usuarioId, 0, 0, 0, true));
    }

    private List<TransacaoFidelidadeResponseDTO> listarHistorico(Long usuarioId) {
        return contaRepository.findByUsuarioId(usuarioId)
                .map(conta -> transacaoRepository
                        .findByContaFidelidadeIdOrderByDataTransacaoDesc(conta.getId())
                        .stream()
                        .map(this::paraResposta)
                        .toList())
                .orElseGet(List::of);
    }

    private TransacaoFidelidadeResponseDTO paraResposta(
            TransacaoFidelidade transacao) {
        return new TransacaoFidelidadeResponseDTO(
                transacao.getId(),
                transacao.getPedido() == null ? null : transacao.getPedido().getId(),
                transacao.getTipo(),
                transacao.getQuantidadePontos(),
                transacao.getDescricao(),
                transacao.getDataTransacao());
    }

    private Usuario clienteAutenticado() {
        if (!SecurityPrincipal.temPerfil("CLIENTE")) {
            throw new AccessDeniedException(
                    "A consulta própria de fidelidade exige o perfil CLIENTE.");
        }
        String email = SecurityPrincipal.getEmailObrigatorio();
        return usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Usuário autenticado não encontrado."));
    }

    private Usuario buscarCliente(Long usuarioId) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Cliente não encontrado."));
        boolean cliente = usuario.getPerfis().stream()
                .anyMatch(perfil -> "CLIENTE".equals(perfil.getNome()));
        if (!cliente) {
            throw new ResourceNotFoundException("Cliente não encontrado.");
        }
        return usuario;
    }

    private void exigirAdministrador() {
        if (!SecurityPrincipal.temPerfil("ADMINISTRADOR")) {
            throw new AccessDeniedException(
                    "A operação exige o perfil ADMINISTRADOR.");
        }
    }
}
