package br.com.raizes.service;

import java.util.List;
import java.util.Map;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.raizes.entity.EstoqueUnidade;
import br.com.raizes.entity.LogAuditoria.Acao;
import br.com.raizes.entity.MovimentacaoEstoque;
import br.com.raizes.entity.MovimentacaoEstoque.TipoMovimentacao;
import br.com.raizes.entity.Produto;
import br.com.raizes.entity.Unidade;
import br.com.raizes.entity.Usuario;
import br.com.raizes.exception.ResourceNotFoundException;
import br.com.raizes.repository.EstoqueUnidadeRepository;
import br.com.raizes.repository.MovimentacaoEstoqueRepository;
import br.com.raizes.repository.ProdutoRepository;
import br.com.raizes.repository.UnidadeRepository;
import br.com.raizes.repository.UsuarioRepository;
import br.com.raizes.repository.UsuarioUnidadeRepository;
import br.com.raizes.security.SecurityPrincipal;

@Service
public class EstoqueService {

    private final EstoqueUnidadeRepository estoqueRepository;
    private final MovimentacaoEstoqueRepository movimentacaoRepository;
    private final ProdutoRepository produtoRepository;
    private final UnidadeRepository unidadeRepository;
    private final UsuarioRepository usuarioRepository;
    private final UsuarioUnidadeRepository usuarioUnidadeRepository;
    private final AuditoriaService auditoriaService;

    public EstoqueService(
            EstoqueUnidadeRepository estoqueRepository,
            MovimentacaoEstoqueRepository movimentacaoRepository,
            ProdutoRepository produtoRepository,
            UnidadeRepository unidadeRepository,
            UsuarioRepository usuarioRepository,
            UsuarioUnidadeRepository usuarioUnidadeRepository,
            AuditoriaService auditoriaService) {

        this.estoqueRepository = estoqueRepository;
        this.movimentacaoRepository = movimentacaoRepository;
        this.produtoRepository = produtoRepository;
        this.unidadeRepository = unidadeRepository;
        this.usuarioRepository = usuarioRepository;
        this.usuarioUnidadeRepository = usuarioUnidadeRepository;
        this.auditoriaService = auditoriaService;
    }

    @Transactional(readOnly = true)
    public EstoqueUnidade consultarEstoque(
            Long unidadeId,
            Long produtoId) {

        autorizar(unidadeId, Operacao.CONSULTAR);

        return estoqueRepository
                .findByUnidadeIdAndProdutoId(unidadeId, produtoId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Estoque não encontrado."
                ));
    }

    @Transactional
    public EstoqueUnidade registrarEntrada(
            Long unidadeId,
            Long produtoId,
            Integer quantidade,
            String observacao) {

        Usuario responsavel = autorizar(unidadeId, Operacao.ENTRADA);
        validarQuantidade(quantidade);
        return registrarEntradaInterna(
                unidadeId, produtoId, quantidade, responsavel.getId(), observacao);
    }

    @Transactional
    public EstoqueUnidade reservarEstoque(
            Long unidadeId,
            Long produtoId,
            Integer quantidade,
            String observacao) {

        Usuario responsavel = autorizar(unidadeId, Operacao.RESERVAR);
        return reservarEstoqueInterno(
                unidadeId, produtoId, quantidade, responsavel.getId(), observacao);
    }

    @Transactional
    public EstoqueUnidade liberarReserva(
            Long unidadeId,
            Long produtoId,
            Integer quantidade,
            String observacao) {

        Usuario responsavel = autorizar(unidadeId, Operacao.LIBERAR);
        return liberarReservaInterna(
                unidadeId, produtoId, quantidade, responsavel.getId(), observacao);
    }

    @Transactional
    public EstoqueUnidade registrarSaida(
            Long unidadeId,
            Long produtoId,
            Integer quantidade,
            String observacao) {

        Usuario responsavel = autorizar(unidadeId, Operacao.SAIDA);
        return registrarSaidaInterna(
                unidadeId, produtoId, quantidade, responsavel.getId(), observacao);
    }

    @Transactional(readOnly = true)
    public List<EstoqueUnidade> listarEstoqueDaUnidade(Long unidadeId) {
        autorizar(unidadeId, Operacao.CONSULTAR);
        return estoqueRepository.findByUnidadeId(unidadeId);
    }

    EstoqueUnidade reservarParaPedido(
            Long unidadeId,
            Long produtoId,
            Integer quantidade,
            Long responsavelId,
            String observacao) {

        return reservarEstoqueInterno(
                unidadeId, produtoId, quantidade, responsavelId, observacao);
    }

    EstoqueUnidade liberarReservaDoPedido(
            Long unidadeId,
            Long produtoId,
            Integer quantidade,
            Long responsavelId,
            String observacao) {

        return liberarReservaInterna(
                unidadeId, produtoId, quantidade, responsavelId, observacao);
    }

    EstoqueUnidade registrarSaidaDoPedido(
            Long unidadeId,
            Long produtoId,
            Integer quantidade,
            Long responsavelId,
            String observacao) {

        return registrarSaidaInterna(
                unidadeId, produtoId, quantidade, responsavelId, observacao);
    }

    private EstoqueUnidade registrarEntradaInterna(
            Long unidadeId,
            Long produtoId,
            Integer quantidade,
            Long responsavelId,
            String observacao) {

        Unidade unidade = unidadeRepository.findByIdParaAtualizacao(unidadeId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Unidade não encontrada."));
        EstoqueUnidade estoque = buscarOuCriarEstoque(unidade, produtoId);
        int disponivelAnterior = estoque.getQuantidadeDisponivel();
        int reservadoAnterior = estoque.getQuantidadeReservada();
        estoque.setQuantidadeDisponivel(
                estoque.getQuantidadeDisponivel() + quantidade);
        estoqueRepository.save(estoque);
        registrarMovimentacao(
                estoque, responsavelId, TipoMovimentacao.ENTRADA, quantidade,
                observacao, disponivelAnterior, reservadoAnterior);
        return estoque;
    }

    private EstoqueUnidade reservarEstoqueInterno(
            Long unidadeId,
            Long produtoId,
            Integer quantidade,
            Long responsavelId,
            String observacao) {

        validarQuantidade(quantidade);
        EstoqueUnidade estoque = buscarEstoqueParaAtualizacao(unidadeId, produtoId);
        int disponivel = estoque.getQuantidadeDisponivel()
                - estoque.getQuantidadeReservada();

        if (disponivel < quantidade) {
            throw new IllegalArgumentException(
                    "Estoque insuficiente para realizar a reserva.");
        }

        int disponivelAnterior = estoque.getQuantidadeDisponivel();
        int reservadoAnterior = estoque.getQuantidadeReservada();
        estoque.setQuantidadeReservada(
                estoque.getQuantidadeReservada() + quantidade);
        estoqueRepository.save(estoque);
        registrarMovimentacao(
                estoque, responsavelId, TipoMovimentacao.RESERVA, quantidade,
                observacao, disponivelAnterior, reservadoAnterior);
        return estoque;
    }

    private EstoqueUnidade liberarReservaInterna(
            Long unidadeId,
            Long produtoId,
            Integer quantidade,
            Long responsavelId,
            String observacao) {

        validarQuantidade(quantidade);
        EstoqueUnidade estoque = buscarEstoqueParaAtualizacao(unidadeId, produtoId);

        if (estoque.getQuantidadeReservada() < quantidade) {
            throw new IllegalArgumentException(
                    "Quantidade reservada insuficiente para liberação.");
        }

        int disponivelAnterior = estoque.getQuantidadeDisponivel();
        int reservadoAnterior = estoque.getQuantidadeReservada();
        estoque.setQuantidadeReservada(
                estoque.getQuantidadeReservada() - quantidade);
        estoqueRepository.save(estoque);
        registrarMovimentacao(
                estoque, responsavelId, TipoMovimentacao.LIBERACAO, quantidade,
                observacao, disponivelAnterior, reservadoAnterior);
        return estoque;
    }

    private EstoqueUnidade registrarSaidaInterna(
            Long unidadeId,
            Long produtoId,
            Integer quantidade,
            Long responsavelId,
            String observacao) {

        validarQuantidade(quantidade);
        EstoqueUnidade estoque = buscarEstoqueParaAtualizacao(unidadeId, produtoId);

        if (estoque.getQuantidadeReservada() < quantidade) {
            throw new IllegalArgumentException(
                    "Quantidade reservada insuficiente para registrar a saída.");
        }

        if (estoque.getQuantidadeDisponivel() < quantidade) {
            throw new IllegalArgumentException("Estoque disponível insuficiente.");
        }

        int disponivelAnterior = estoque.getQuantidadeDisponivel();
        int reservadoAnterior = estoque.getQuantidadeReservada();
        estoque.setQuantidadeDisponivel(
                estoque.getQuantidadeDisponivel() - quantidade);
        estoque.setQuantidadeReservada(
                estoque.getQuantidadeReservada() - quantidade);
        estoqueRepository.save(estoque);
        registrarMovimentacao(
                estoque, responsavelId, TipoMovimentacao.SAIDA, quantidade,
                observacao, disponivelAnterior, reservadoAnterior);
        return estoque;
    }

    private Usuario autorizar(Long unidadeId, Operacao operacao) {
        String email = SecurityPrincipal.getEmailObrigatorio();
        Usuario usuario = usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Usuário autenticado não encontrado."));

        boolean administrador = SecurityPrincipal.temPerfil("ADMINISTRADOR");
        if (!administrador && !perfilPodeExecutar(operacao)) {
            throw new AccessDeniedException(
                    "Perfil não autorizado para esta operação de estoque.");
        }

        if (!administrador
                && !usuarioUnidadeRepository.existeVinculoAtivo(
                        usuario.getId(), unidadeId)) {
            throw new AccessDeniedException(
                    "Usuário não possui acesso à unidade.");
        }

        return usuario;
    }

    private boolean perfilPodeExecutar(Operacao operacao) {
        if (SecurityPrincipal.temPerfil("GERENTE")) {
            return true;
        }
        if (SecurityPrincipal.temPerfil("ATENDENTE")) {
            return operacao == Operacao.CONSULTAR
                    || operacao == Operacao.RESERVAR
                    || operacao == Operacao.LIBERAR;
        }
        if (SecurityPrincipal.temPerfil("COZINHA")) {
            return operacao != Operacao.ENTRADA;
        }
        return false;
    }

    private EstoqueUnidade buscarOuCriarEstoque(
            Unidade unidade,
            Long produtoId) {

        return estoqueRepository
                .buscarParaAtualizacao(unidade.getId(), produtoId)
                .orElseGet(() -> {
                    Produto produto = produtoRepository.findById(produtoId)
                            .orElseThrow(() -> new IllegalArgumentException(
                                    "Produto não encontrado."));
                    EstoqueUnidade estoque = new EstoqueUnidade();
                    estoque.setUnidade(unidade);
                    estoque.setProduto(produto);
                    return estoque;
                });
    }

    private EstoqueUnidade buscarEstoqueParaAtualizacao(
            Long unidadeId,
            Long produtoId) {

        return estoqueRepository
                .buscarParaAtualizacao(unidadeId, produtoId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Estoque não encontrado."));
    }

    private void registrarMovimentacao(
            EstoqueUnidade estoque,
            Long responsavelId,
            TipoMovimentacao tipo,
            Integer quantidade,
            String observacao,
            int disponivelAnterior,
            int reservadoAnterior) {

        Usuario responsavel = usuarioRepository.findById(responsavelId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Usuário não encontrado."));
        MovimentacaoEstoque movimentacao = new MovimentacaoEstoque();
        movimentacao.setEstoqueUnidade(estoque);
        movimentacao.setUsuario(responsavel);
        movimentacao.setTipo(tipo);
        movimentacao.setQuantidade(quantidade);
        movimentacao.setObservacao(observacao);
        MovimentacaoEstoque salva = movimentacaoRepository.save(movimentacao);
        Long produtoId = estoque.getProduto().getId();
        auditoriaService.registrar(
                Acao.INSERT,
                "MovimentacaoEstoque",
                salva == null ? movimentacao.getId() : salva.getId(),
                estoque.getUnidade().getId(),
                Map.of(
                        "quantidadeDisponivel", disponivelAnterior,
                        "quantidadeReservada", reservadoAnterior),
                Map.of(
                        "produtoId", produtoId,
                        "tipo", tipo.name(),
                        "quantidade", quantidade,
                        "quantidadeDisponivel", estoque.getQuantidadeDisponivel(),
                        "quantidadeReservada", estoque.getQuantidadeReservada()));
    }

    private void validarQuantidade(Integer quantidade) {
        if (quantidade == null || quantidade <= 0) {
            throw new IllegalArgumentException(
                    "A quantidade deve ser maior que zero.");
        }
    }

    private enum Operacao {
        CONSULTAR,
        ENTRADA,
        RESERVAR,
        LIBERAR,
        SAIDA
    }
}
