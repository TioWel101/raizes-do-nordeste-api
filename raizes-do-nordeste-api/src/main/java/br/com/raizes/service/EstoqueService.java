package br.com.raizes.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.raizes.entity.EstoqueUnidade;
import br.com.raizes.entity.MovimentacaoEstoque;
import br.com.raizes.entity.MovimentacaoEstoque.TipoMovimentacao;
import br.com.raizes.entity.Produto;
import br.com.raizes.entity.Unidade;
import br.com.raizes.entity.Usuario;

import br.com.raizes.repository.EstoqueUnidadeRepository;
import br.com.raizes.repository.MovimentacaoEstoqueRepository;
import br.com.raizes.repository.ProdutoRepository;
import br.com.raizes.repository.UnidadeRepository;
import br.com.raizes.repository.UsuarioRepository;

@Service
public class EstoqueService {

    private final EstoqueUnidadeRepository estoqueRepository;
    private final MovimentacaoEstoqueRepository movimentacaoRepository;
    private final ProdutoRepository produtoRepository;
    private final UnidadeRepository unidadeRepository;
    private final UsuarioRepository usuarioRepository;

    public EstoqueService(
            EstoqueUnidadeRepository estoqueRepository,
            MovimentacaoEstoqueRepository movimentacaoRepository,
            ProdutoRepository produtoRepository,
            UnidadeRepository unidadeRepository,
            UsuarioRepository usuarioRepository) {

        this.estoqueRepository = estoqueRepository;
        this.movimentacaoRepository = movimentacaoRepository;
        this.produtoRepository = produtoRepository;
        this.unidadeRepository = unidadeRepository;
        this.usuarioRepository = usuarioRepository;
    }

    // CONSULTAR ESTOQUE
    @Transactional(readOnly = true)
    public EstoqueUnidade consultarEstoque(
            Long unidadeId,
            Long produtoId) {

        return estoqueRepository
                .findByUnidadeIdAndProdutoId(unidadeId, produtoId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Estoque não encontrado."
                ));
    }

    // REGISTRAR ENTRADA
    @Transactional
    public EstoqueUnidade registrarEntrada(
            Long unidadeId,
            Long produtoId,
            Integer quantidade,
            Long usuarioId,
            String observacao) {

        validarQuantidade(quantidade);

        EstoqueUnidade estoque = buscarOuCriarEstoque(
                unidadeId, produtoId
        );

        estoque.setQuantidadeDisponivel(
                estoque.getQuantidadeDisponivel() + quantidade
        );

        estoqueRepository.save(estoque);

        registrarMovimentacao(
                estoque,
                usuarioId,
                TipoMovimentacao.ENTRADA,
                quantidade,
                observacao
        );

        return estoque;
    }

    // RESERVAR ESTOQUE
    @Transactional
    public EstoqueUnidade reservarEstoque(
            Long unidadeId,
            Long produtoId,
            Integer quantidade,
            Long usuarioId,
            String observacao) {

        validarQuantidade(quantidade);

        EstoqueUnidade estoque = buscarEstoqueParaAtualizacao(
                unidadeId, produtoId
        );

        int disponivel = estoque.getQuantidadeDisponivel()
                - estoque.getQuantidadeReservada();

        if (disponivel < quantidade) {
            throw new IllegalArgumentException(
                    "Estoque insuficiente para realizar a reserva."
            );
        }

        estoque.setQuantidadeReservada(
                estoque.getQuantidadeReservada() + quantidade
        );

        estoqueRepository.save(estoque);

        registrarMovimentacao(
                estoque,
                usuarioId,
                TipoMovimentacao.RESERVA,
                quantidade,
                observacao
        );

        return estoque;
    }

    // LIBERAR RESERVA
    @Transactional
    public EstoqueUnidade liberarReserva(
            Long unidadeId,
            Long produtoId,
            Integer quantidade,
            Long usuarioId,
            String observacao) {

        validarQuantidade(quantidade);

        EstoqueUnidade estoque = buscarEstoqueParaAtualizacao(
                unidadeId, produtoId
        );

        if (estoque.getQuantidadeReservada() < quantidade) {
            throw new IllegalArgumentException(
                    "Quantidade reservada insuficiente para liberação."
            );
        }

        estoque.setQuantidadeReservada(
                estoque.getQuantidadeReservada() - quantidade
        );

        estoqueRepository.save(estoque);

        registrarMovimentacao(
                estoque,
                usuarioId,
                TipoMovimentacao.LIBERACAO,
                quantidade,
                observacao
        );

        return estoque;
    }

    // REGISTRAR SAÍDA DEFINITIVA
    @Transactional
    public EstoqueUnidade registrarSaida(
            Long unidadeId,
            Long produtoId,
            Integer quantidade,
            Long usuarioId,
            String observacao) {

        validarQuantidade(quantidade);

        EstoqueUnidade estoque = buscarEstoqueParaAtualizacao(
                unidadeId, produtoId
        );

        if (estoque.getQuantidadeReservada() < quantidade) {
            throw new IllegalArgumentException(
                    "Quantidade reservada insuficiente para registrar a saída."
            );
        }

        if (estoque.getQuantidadeDisponivel() < quantidade) {
            throw new IllegalArgumentException(
                    "Estoque disponível insuficiente."
            );
        }

        // Diminui a quantidade física do estoque.
        estoque.setQuantidadeDisponivel(
                estoque.getQuantidadeDisponivel() - quantidade
        );

        // Libera a reserva correspondente.
        estoque.setQuantidadeReservada(
                estoque.getQuantidadeReservada() - quantidade
        );

        estoqueRepository.save(estoque);

        registrarMovimentacao(
                estoque,
                usuarioId,
                TipoMovimentacao.SAIDA,
                quantidade,
                observacao
        );

        return estoque;
    }

    // BUSCAR OU CRIAR ESTOQUE
    private EstoqueUnidade buscarOuCriarEstoque(
            Long unidadeId,
            Long produtoId) {

        return estoqueRepository
                .findByUnidadeIdAndProdutoId(unidadeId, produtoId)
                .orElseGet(() -> {

                    Unidade unidade = unidadeRepository.findById(unidadeId)
                            .orElseThrow(() -> new IllegalArgumentException(
                                    "Unidade não encontrada."
                            ));

                    Produto produto = produtoRepository.findById(produtoId)
                            .orElseThrow(() -> new IllegalArgumentException(
                                    "Produto não encontrado."
                            ));

                    EstoqueUnidade estoque = new EstoqueUnidade();
                    estoque.setUnidade(unidade);
                    estoque.setProduto(produto);

                    return estoque;
                });
    }

    // BUSCAR ESTOQUE COM BLOQUEIO PARA ATUALIZAÇÃO
    private EstoqueUnidade buscarEstoqueParaAtualizacao(
            Long unidadeId,
            Long produtoId) {

        return estoqueRepository
                .buscarParaAtualizacao(unidadeId, produtoId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Estoque não encontrado."
                ));
    }

    // REGISTRAR MOVIMENTAÇÃO
    private void registrarMovimentacao(
            EstoqueUnidade estoque,
            Long usuarioId,
            TipoMovimentacao tipo,
            Integer quantidade,
            String observacao) {

        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Usuário não encontrado."
                ));

        MovimentacaoEstoque movimentacao =
                new MovimentacaoEstoque();

        movimentacao.setEstoqueUnidade(estoque);
        movimentacao.setUsuario(usuario);
        movimentacao.setTipo(tipo);
        movimentacao.setQuantidade(quantidade);
        movimentacao.setObservacao(observacao);

        movimentacaoRepository.save(movimentacao);
    }

    // VALIDAR QUANTIDADE
    private void validarQuantidade(Integer quantidade) {

        if (quantidade == null || quantidade <= 0) {
            throw new IllegalArgumentException(
                    "A quantidade deve ser maior que zero."
            );
        }
    }

    // LISTAR ESTOQUE DE UMA UNIDADE
    @Transactional(readOnly = true)
    public List<EstoqueUnidade> listarEstoqueDaUnidade(
            Long unidadeId) {

        return estoqueRepository.findByUnidadeId(unidadeId);
    }
}
