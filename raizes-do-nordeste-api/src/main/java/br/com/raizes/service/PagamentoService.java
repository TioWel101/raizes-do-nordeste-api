package br.com.raizes.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.raizes.dto.PagamentoRequestDTO;
import br.com.raizes.dto.PagamentoResponseDTO;
import br.com.raizes.entity.Pagamento;
import br.com.raizes.entity.LogAuditoria.Acao;
import br.com.raizes.entity.Pedido;
import br.com.raizes.entity.Usuario;
import br.com.raizes.exception.BusinessRuleException;
import br.com.raizes.exception.ResourceNotFoundException;
import br.com.raizes.repository.PagamentoRepository;
import br.com.raizes.repository.PedidoRepository;
import br.com.raizes.repository.UsuarioRepository;
import br.com.raizes.repository.UsuarioUnidadeRepository;
import br.com.raizes.security.SecurityPrincipal;

@Service
public class PagamentoService {

    private final PedidoRepository pedidoRepository;
    private final PagamentoRepository pagamentoRepository;
    private final UsuarioRepository usuarioRepository;
    private final UsuarioUnidadeRepository usuarioUnidadeRepository;
    private final AuditoriaService auditoriaService;

    public PagamentoService(
            PedidoRepository pedidoRepository,
            PagamentoRepository pagamentoRepository,
            UsuarioRepository usuarioRepository,
            UsuarioUnidadeRepository usuarioUnidadeRepository,
            AuditoriaService auditoriaService) {
        this.pedidoRepository = pedidoRepository;
        this.pagamentoRepository = pagamentoRepository;
        this.usuarioRepository = usuarioRepository;
        this.usuarioUnidadeRepository = usuarioUnidadeRepository;
        this.auditoriaService = auditoriaService;
    }

    @Transactional
    public PagamentoResponseDTO processar(
            Long pedidoId,
            PagamentoRequestDTO dados) {
        Pedido pedido = pedidoRepository.findByIdParaAtualizacao(pedidoId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Pedido não encontrado."));

        Usuario usuario = usuarioAutenticado();
        validarAcessoAoPedido(usuario, pedido);

        if (pedido.getStatus() == Pedido.StatusPedido.CANCELADO) {
            throw new BusinessRuleException(
                    "Não é possível pagar um pedido cancelado.");
        }
        if (pedido.getStatus() != Pedido.StatusPedido.AGUARDANDO_PAGAMENTO) {
            throw new BusinessRuleException(
                    "O pedido não está aguardando pagamento.");
        }
        if (pedido.getValorTotal() == null
                || pedido.getValorTotal().signum() <= 0) {
            throw new BusinessRuleException(
                    "O valor do pedido deve ser maior que zero para pagamento.");
        }
        if (pagamentoRepository.existsByPedidoIdAndStatus(
                pedidoId, Pagamento.StatusPagamento.APROVADO)) {
            throw new BusinessRuleException(
                    "O pedido já possui um pagamento aprovado.");
        }

        Pedido.StatusPedido statusAnterior = pedido.getStatus();
        Pagamento pagamento = new Pagamento();
        pagamento.setPedido(pedido);
        pagamento.setMetodoPagamento(dados.metodoPagamento());
        pagamento.setValor(pedido.getValorTotal());
        pagamento.setStatus(Pagamento.StatusPagamento.PENDENTE);

        Pagamento.StatusPagamento resultado = dados.resultadoSimulado() == null
                || dados.resultadoSimulado()
                        == PagamentoRequestDTO.ResultadoSimulado.APROVADO
                ? Pagamento.StatusPagamento.APROVADO
                : Pagamento.StatusPagamento.RECUSADO;

        String codigoTransacao = "MOCK-" + UUID.randomUUID()
                .toString()
                .replace("-", "")
                .substring(0, 20)
                .toUpperCase();
        pagamento.setCodigoTransacao(codigoTransacao);

        if (resultado == Pagamento.StatusPagamento.APROVADO) {
            pagamento.setStatus(Pagamento.StatusPagamento.APROVADO);
            pagamento.setDataPagamento(LocalDateTime.now());
            pagamento.setMensagemRetorno(
                    dados.observacao() == null
                            ? "Pagamento aprovado pelo gateway mock."
                            : dados.observacao());
            pedido.setStatus(Pedido.StatusPedido.PAGO);
        } else {
            pagamento.setStatus(Pagamento.StatusPagamento.RECUSADO);
            pagamento.setMensagemRetorno(
                    dados.observacao() == null
                            ? "Pagamento recusado pelo gateway mock."
                            : dados.observacao());
        }

        Pagamento salvo = pagamentoRepository.save(pagamento);
        Pedido pedidoSalvo = pedidoRepository.save(pedido);
        auditoriaService.registrar(
                resultado == Pagamento.StatusPagamento.APROVADO
                        ? Acao.APROVACAO
                        : Acao.INSERT,
                "Pagamento",
                salvo.getId(),
                pedido.getUnidade().getId(),
                null,
                Map.of(
                        "pedidoId", pedido.getId(),
                        "metodoPagamento", salvo.getMetodoPagamento().name(),
                        "status", salvo.getStatus().name(),
                        "valor", salvo.getValor()));
        if (statusAnterior != pedidoSalvo.getStatus()) {
            auditoriaService.registrar(
                    Acao.UPDATE,
                    "Pedido",
                    pedidoSalvo.getId(),
                    pedidoSalvo.getUnidade().getId(),
                    Map.of("status", statusAnterior.name()),
                    Map.of("status", pedidoSalvo.getStatus().name()));
        }
        return paraResponse(salvo);
    }

    @Transactional(readOnly = true)
    public List<PagamentoResponseDTO> listarPorPedido(Long pedidoId) {
        Pedido pedido = pedidoRepository.findById(pedidoId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Pedido não encontrado."));
        Usuario usuario = usuarioAutenticado();
        validarAcessoAoPedido(usuario, pedido);
        return pagamentoRepository.findByPedidoIdOrderByDataCriacaoDesc(pedidoId)
                .stream()
                .map(this::paraResponse)
                .toList();
    }

    private Usuario usuarioAutenticado() {
        String email = SecurityPrincipal.getEmailObrigatorio();
        return usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Usuário autenticado não encontrado."));
    }

    private void validarAcessoAoPedido(Usuario usuario, Pedido pedido) {
        if (SecurityPrincipal.temPerfil("ADMINISTRADOR")) {
            return;
        }
        if (pedido.getUsuario().getId().equals(usuario.getId())) {
            return;
        }
        if (SecurityPrincipal.temPerfil("GERENTE")
                || SecurityPrincipal.temPerfil("ATENDENTE")) {
            if (!usuarioUnidadeRepository.existeVinculoAtivo(
                    usuario.getId(), pedido.getUnidade().getId())) {
                throw new AccessDeniedException(
                        "Usuário não possui acesso à unidade.");
            }
            return;
        }
        throw new AccessDeniedException(
                "Usuário não possui acesso ao pedido.");
    }

    private PagamentoResponseDTO paraResponse(Pagamento pagamento) {
        return new PagamentoResponseDTO(
                pagamento.getId(),
                pagamento.getPedido().getId(),
                pagamento.getMetodoPagamento(),
                pagamento.getStatus(),
                pagamento.getValor(),
                pagamento.getCodigoTransacao(),
                pagamento.getMensagemRetorno(),
                pagamento.getDataPagamento(),
                pagamento.getDataEstorno(),
                pagamento.getDataCriacao());
    }
}
