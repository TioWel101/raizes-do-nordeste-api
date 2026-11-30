package br.com.raizes.service;

import java.time.LocalDateTime;
import java.util.Map;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.raizes.dto.AtualizarStatusPedidoRequestDTO;
import br.com.raizes.dto.PedidoResponseDTO;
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
public class PedidoStatusService {

    private final PedidoRepository pedidoRepository;
    private final PagamentoRepository pagamentoRepository;
    private final UsuarioRepository usuarioRepository;
    private final UsuarioUnidadeRepository usuarioUnidadeRepository;
    private final EstoqueService estoqueService;
    private final PedidoService pedidoService;
    private final FidelidadeService fidelidadeService;
    private final AuditoriaService auditoriaService;

    public PedidoStatusService(
            PedidoRepository pedidoRepository,
            PagamentoRepository pagamentoRepository,
            UsuarioRepository usuarioRepository,
            UsuarioUnidadeRepository usuarioUnidadeRepository,
            EstoqueService estoqueService,
            PedidoService pedidoService,
            FidelidadeService fidelidadeService,
            AuditoriaService auditoriaService) {
        this.pedidoRepository = pedidoRepository;
        this.pagamentoRepository = pagamentoRepository;
        this.usuarioRepository = usuarioRepository;
        this.usuarioUnidadeRepository = usuarioUnidadeRepository;
        this.estoqueService = estoqueService;
        this.pedidoService = pedidoService;
        this.fidelidadeService = fidelidadeService;
        this.auditoriaService = auditoriaService;
    }

    @Transactional
    public PedidoResponseDTO atualizarStatus(
            Long pedidoId,
            AtualizarStatusPedidoRequestDTO dados) {
        Pedido pedido = pedidoRepository.findByIdParaAtualizacao(pedidoId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Pedido não encontrado."));
        Usuario usuario = usuarioAutenticado();
        validarAcessoDaOperacao(usuario, pedido);

        Pedido.StatusPedido atual = pedido.getStatus();
        Pedido.StatusPedido novo = dados.status();
        validarTransicao(atual, novo);
        validarPerfilParaTransicao(novo);

        if (novo == Pedido.StatusPedido.CANCELADO) {
            cancelarPedido(pedido, usuario, dados.motivo());
        } else if (novo == Pedido.StatusPedido.ENTREGUE) {
            entregarPedido(pedido, usuario);
        } else {
            pedido.setStatus(novo);
        }

        Pedido salvo = pedidoRepository.save(pedido);
        auditoriaService.registrar(
                novo == Pedido.StatusPedido.CANCELADO
                        ? Acao.CANCELAMENTO
                        : Acao.UPDATE,
                "Pedido",
                salvo.getId(),
                salvo.getUnidade().getId(),
                Map.of("status", atual.name()),
                Map.of("status", salvo.getStatus().name()));
        return pedidoService.paraResponse(salvo);
    }

    private void validarTransicao(
            Pedido.StatusPedido atual,
            Pedido.StatusPedido novo) {
        if (atual == novo) {
            throw new BusinessRuleException(
                    "O pedido já está no status informado.");
        }
        if (atual == Pedido.StatusPedido.CANCELADO
                || atual == Pedido.StatusPedido.ENTREGUE) {
            throw new BusinessRuleException(
                    "Pedidos finalizados não podem mudar de status.");
        }
        if (novo == Pedido.StatusPedido.PAGO) {
            throw new BusinessRuleException(
                    "O status PAGO só pode ser definido pelo pagamento.");
        }
        if (novo == Pedido.StatusPedido.CANCELADO) {
            return;
        }

        boolean valida = switch (atual) {
            case AGUARDANDO_PAGAMENTO ->
                    novo == Pedido.StatusPedido.CANCELADO;
            case PAGO ->
                    novo == Pedido.StatusPedido.EM_PREPARACAO
                            || novo == Pedido.StatusPedido.CANCELADO;
            case EM_PREPARACAO ->
                    novo == Pedido.StatusPedido.PRONTO
                            || novo == Pedido.StatusPedido.CANCELADO;
            case PRONTO ->
                    novo == Pedido.StatusPedido.EM_ENTREGA
                            || novo == Pedido.StatusPedido.CANCELADO;
            case EM_ENTREGA ->
                    novo == Pedido.StatusPedido.ENTREGUE
                            || novo == Pedido.StatusPedido.CANCELADO;
            default -> false;
        };
        if (!valida) {
            throw new BusinessRuleException(
                    "Transição de status inválida: " + atual + " -> " + novo);
        }
    }

    private void validarPerfilParaTransicao(Pedido.StatusPedido novo) {
        if (SecurityPrincipal.temPerfil("ADMINISTRADOR")
                || SecurityPrincipal.temPerfil("GERENTE")) {
            return;
        }
        if (SecurityPrincipal.temPerfil("COZINHA")
                && (novo == Pedido.StatusPedido.EM_PREPARACAO
                        || novo == Pedido.StatusPedido.PRONTO)) {
            return;
        }
        if (SecurityPrincipal.temPerfil("ATENDENTE")
                && (novo == Pedido.StatusPedido.EM_PREPARACAO
                        || novo == Pedido.StatusPedido.PRONTO
                        || novo == Pedido.StatusPedido.EM_ENTREGA
                        || novo == Pedido.StatusPedido.ENTREGUE
                        || novo == Pedido.StatusPedido.CANCELADO)) {
            return;
        }
        if (novo == Pedido.StatusPedido.CANCELADO
                && SecurityPrincipal.temPerfil("CLIENTE")) {
            return;
        }
        throw new AccessDeniedException(
                "Perfil não autorizado para esta mudança de status.");
    }

    private void cancelarPedido(
            Pedido pedido,
            Usuario usuario,
            String motivo) {
        pedido.getItens().forEach(item -> estoqueService.liberarReservaDoPedido(
                pedido.getUnidade().getId(),
                item.getProduto().getId(),
                item.getQuantidade(),
                usuario.getId(),
                motivo == null
                        ? "Cancelamento do pedido " + pedido.getCodigo()
                        : motivo));

        pagamentoRepository
                .findByPedidoIdOrderByDataCriacaoDesc(pedido.getId())
                .stream()
                .filter(pagamento ->
                        pagamento.getStatus() == Pagamento.StatusPagamento.APROVADO)
                .forEach(pagamento -> {
                    pagamento.setStatus(Pagamento.StatusPagamento.ESTORNADO);
                    pagamento.setDataEstorno(LocalDateTime.now());
                    pagamento.setMensagemRetorno(
                            motivo == null
                                    ? "Estorno mock registrado pelo cancelamento."
                                    : motivo);
                    auditoriaService.registrar(
                            Acao.ESTORNO,
                            "Pagamento",
                            pagamento.getId(),
                            pedido.getUnidade().getId(),
                            Map.of("status", Pagamento.StatusPagamento.APROVADO.name()),
                            Map.of("status", Pagamento.StatusPagamento.ESTORNADO.name()));
                });

        pedido.setStatus(Pedido.StatusPedido.CANCELADO);
    }

    private void entregarPedido(Pedido pedido, Usuario usuario) {
        pedido.getItens().forEach(item -> estoqueService.registrarSaidaDoPedido(
                pedido.getUnidade().getId(),
                item.getProduto().getId(),
                item.getQuantidade(),
                usuario.getId(),
                "Entrega do pedido " + pedido.getCodigo()));
        pedido.setStatus(Pedido.StatusPedido.ENTREGUE);
        fidelidadeService.creditarPorPedidoEntregue(pedido);
    }

    private Usuario usuarioAutenticado() {
        String email = SecurityPrincipal.getEmailObrigatorio();
        return usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Usuário autenticado não encontrado."));
    }

    private void validarAcessoDaOperacao(Usuario usuario, Pedido pedido) {
        if (SecurityPrincipal.temPerfil("ADMINISTRADOR")) {
            return;
        }
        if (SecurityPrincipal.temPerfil("CLIENTE")
                && pedido.getUsuario().getId().equals(usuario.getId())) {
            return;
        }
        if (SecurityPrincipal.temPerfil("GERENTE")
                || SecurityPrincipal.temPerfil("ATENDENTE")
                || SecurityPrincipal.temPerfil("COZINHA")) {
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
}
