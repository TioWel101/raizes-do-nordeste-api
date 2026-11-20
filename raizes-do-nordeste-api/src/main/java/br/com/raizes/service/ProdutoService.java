
package br.com.raizes.service;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import br.com.raizes.entity.Categoria;
import br.com.raizes.entity.Produto;
import br.com.raizes.repository.CategoriaRepository;
import br.com.raizes.repository.ProdutoRepository;

@Service
public class ProdutoService {

    private final ProdutoRepository produtoRepository;
    private final CategoriaRepository categoriaRepository;

    public ProdutoService(
            ProdutoRepository produtoRepository,
            CategoriaRepository categoriaRepository) {

        this.produtoRepository = produtoRepository;
        this.categoriaRepository = categoriaRepository;
    }

    @Transactional(readOnly = true)
    public List<Produto> listarTodos() {
        return produtoRepository.findAll();
    }

    @Transactional(readOnly = true)
    public List<Produto> listarAtivos() {
        return produtoRepository.findByAtivoTrue();
    }

    @Transactional(readOnly = true)
    public Produto buscarPorId(Long id) {
        return produtoRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Produto não encontrado."
                ));
    }

    @Transactional
    public Produto cadastrar(Produto produto) {

        if (produtoRepository.existsByCodigo(produto.getCodigo())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Já existe um produto com esse código."
            );
        }

        Categoria categoria = categoriaRepository
                .findById(produto.getCategoria().getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Categoria não encontrada."
                ));

        if (!categoria.getAtiva()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Não é possível cadastrar produto em categoria inativa."
            );
        }

        produto.setCategoria(categoria);
        produto.setAtivo(true);

        return produtoRepository.save(produto);
    }

    @Transactional
    public Produto atualizar(Long id, Produto dados) {

        Produto produto = buscarPorId(id);

        produtoRepository.findByCodigo(dados.getCodigo())
                .filter(existente -> !existente.getId().equals(id))
                .ifPresent(existente -> {
                    throw new ResponseStatusException(
                            HttpStatus.CONFLICT,
                            "Já existe outro produto com esse código."
                    );
                });

        Categoria categoria = categoriaRepository
                .findById(dados.getCategoria().getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Categoria não encontrada."
                ));

        if (!categoria.getAtiva()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A categoria selecionada está inativa."
            );
        }

        produto.setNome(dados.getNome());
        produto.setDescricao(dados.getDescricao());
        produto.setCodigo(dados.getCodigo());
        produto.setImagemUrl(dados.getImagemUrl());
        produto.setCategoria(categoria);

        return produtoRepository.save(produto);
    }

    @Transactional
    public void desativar(Long id) {

        Produto produto = buscarPorId(id);

        produto.setAtivo(false);

        produtoRepository.save(produto);
    }
}
