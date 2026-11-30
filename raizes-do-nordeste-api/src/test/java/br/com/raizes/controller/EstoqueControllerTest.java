package br.com.raizes.controller;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import br.com.raizes.dto.EstoqueRequestDTO;
import br.com.raizes.entity.EstoqueUnidade;
import br.com.raizes.entity.Produto;
import br.com.raizes.entity.Unidade;
import br.com.raizes.service.EstoqueService;

@ExtendWith(MockitoExtension.class)
class EstoqueControllerTest {

    private static final Long UNIDADE_ID = 5L;
    private static final Long PRODUTO_ID = 20L;
    private static final Long USUARIO_ID_FORNECIDO = 999L;

    @Mock
    private EstoqueService estoqueService;

    @InjectMocks
    private EstoqueController estoqueController;

    @Test
    void ignoraUsuarioIdDoCorpoAoRegistrarEntrada() {
        when(estoqueService.registrarEntrada(
                UNIDADE_ID, PRODUTO_ID, 2, "Reposição"))
                .thenReturn(estoque());

        estoqueController.registrarEntrada(
                UNIDADE_ID,
                new EstoqueRequestDTO(
                        PRODUTO_ID, 2, USUARIO_ID_FORNECIDO, "Reposição"));

        verify(estoqueService).registrarEntrada(
                UNIDADE_ID, PRODUTO_ID, 2, "Reposição");
    }

    private EstoqueUnidade estoque() {
        Unidade unidade = new Unidade();
        unidade.setId(UNIDADE_ID);
        unidade.setNome("Unidade de teste");

        Produto produto = new Produto();
        produto.setId(PRODUTO_ID);
        produto.setNome("Produto de teste");

        EstoqueUnidade estoque = new EstoqueUnidade();
        estoque.setId(1L);
        estoque.setUnidade(unidade);
        estoque.setProduto(produto);
        estoque.setQuantidadeDisponivel(2);
        estoque.setQuantidadeReservada(0);
        estoque.setEstoqueMinimo(0);
        return estoque;
    }
}
