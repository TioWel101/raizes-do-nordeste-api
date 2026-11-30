package br.com.raizes.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import br.com.raizes.dto.PromocaoRequestDTO;
import br.com.raizes.entity.Produto;
import br.com.raizes.entity.Promocao;
import br.com.raizes.entity.Promocao.TipoDesconto;
import br.com.raizes.entity.PromocaoProduto;
import br.com.raizes.exception.BusinessRuleException;
import br.com.raizes.exception.ConflictException;
import br.com.raizes.exception.ResourceNotFoundException;
import br.com.raizes.repository.ProdutoRepository;
import br.com.raizes.repository.PromocaoProdutoRepository;
import br.com.raizes.repository.PromocaoRepository;

@ExtendWith(MockitoExtension.class)
class PromocaoServiceTest {

    @Mock
    private PromocaoRepository promocaoRepository;
    @Mock
    private PromocaoProdutoRepository promocaoProdutoRepository;
    @Mock
    private ProdutoRepository produtoRepository;
    @Mock
    private AuditoriaService auditoriaService;

    private PromocaoService service;

    @BeforeEach
    void setUp() {
        service = new PromocaoService(
                promocaoRepository, promocaoProdutoRepository,
                produtoRepository, auditoriaService);
        autenticarAdministrador();
    }

    @AfterEach
    void limparContexto() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void cadastraEConsultaPromocaoComProdutosAssociados() {
        Promocao promocao = promocao(12L, TipoDesconto.PERCENTUAL, "15.00");
        when(promocaoRepository.save(any(Promocao.class))).thenReturn(promocao);
        when(promocaoRepository.findById(12L)).thenReturn(Optional.of(promocao));
        when(promocaoProdutoRepository.findByPromocaoId(12L))
                .thenReturn(List.of(associacao(12L, 3L)));

        var criada = service.cadastrar(dados(
                TipoDesconto.PERCENTUAL, "15.00",
                LocalDateTime.now().minusDays(1), LocalDateTime.now().plusDays(1)));
        var consultada = service.buscarPorId(12L);

        assertEquals(12L, criada.id());
        assertEquals(TipoDesconto.PERCENTUAL, consultada.tipoDesconto());
        assertEquals(List.of(3L), consultada.produtosIds());
    }

    @Test
    void calculaPercentualSomenteSobreProdutosParticipantes() {
        Promocao promocao = promocao(9L, TipoDesconto.PERCENTUAL, "20.00");
        when(promocaoRepository.buscarVigente(eq(9L), any(LocalDateTime.class)))
                .thenReturn(Optional.of(promocao));
        when(promocaoProdutoRepository.findByPromocaoId(9L))
                .thenReturn(List.of(associacao(9L, 1L)));

        BigDecimal desconto = service.calcularDesconto(
                9L,
                Map.of(
                        1L, new BigDecimal("50.00"),
                        2L, new BigDecimal("100.00")));

        assertEquals(new BigDecimal("10.00"), desconto);
    }

    @Test
    void recusaPromocaoSemProdutoParticipanteNoPedido() {
        when(promocaoRepository.buscarVigente(eq(9L), any(LocalDateTime.class)))
                .thenReturn(Optional.of(promocao(9L, TipoDesconto.PERCENTUAL, "20.00")));
        when(promocaoProdutoRepository.findByPromocaoId(9L))
                .thenReturn(List.of(associacao(9L, 2L)));

        assertThrows(BusinessRuleException.class, () -> service.calcularDesconto(
                9L, Map.of(1L, new BigDecimal("50.00"))));
    }

    @Test
    void aplicaValorFixoUmaVezPorPedidoEAplicaLimiteNoSubtotalElegivel() {
        when(promocaoRepository.buscarVigente(eq(9L), any(LocalDateTime.class)))
                .thenReturn(Optional.of(promocao(9L, TipoDesconto.VALOR_FIXO, "7.50")));
        when(promocaoProdutoRepository.findByPromocaoId(9L))
                .thenReturn(List.of(associacao(9L, 1L), associacao(9L, 2L)));

        BigDecimal desconto = service.calcularDesconto(
                9L,
                Map.of(
                        1L, new BigDecimal("20.00"),
                        2L, new BigDecimal("30.00")));

        assertEquals(new BigDecimal("7.50"), desconto);
    }

    @Test
    void limitaValorFixoAoSubtotalElegivel() {
        when(promocaoRepository.buscarVigente(eq(9L), any(LocalDateTime.class)))
                .thenReturn(Optional.of(promocao(9L, TipoDesconto.VALOR_FIXO, "20.00")));
        when(promocaoProdutoRepository.findByPromocaoId(9L))
                .thenReturn(List.of(associacao(9L, 1L)));

        BigDecimal desconto = service.calcularDesconto(
                9L, Map.of(1L, new BigDecimal("10.00")));

        assertEquals(new BigDecimal("10.00"), desconto);
    }

    @Test
    void promocaoInativaNaoPodeSerAplicada() {
        when(promocaoRepository.buscarVigente(eq(9L), any(LocalDateTime.class)))
                .thenReturn(Optional.empty());
        when(promocaoRepository.existsById(9L)).thenReturn(true);

        assertThrows(BusinessRuleException.class, () -> service.calcularDesconto(
                9L, Map.of(1L, new BigDecimal("10.00"))));
    }

    @Test
    void promocaoForaDaVigenciaNaoPodeSerAplicada() {
        when(promocaoRepository.buscarVigente(eq(10L), any(LocalDateTime.class)))
                .thenReturn(Optional.empty());
        when(promocaoRepository.existsById(10L)).thenReturn(true);

        assertThrows(BusinessRuleException.class, () -> service.calcularDesconto(
                10L, Map.of(1L, new BigDecimal("10.00"))));
    }

    @Test
    void promocaoInexistenteERejeitada() {
        when(promocaoRepository.buscarVigente(eq(99L), any(LocalDateTime.class)))
                .thenReturn(Optional.empty());
        when(promocaoRepository.existsById(99L)).thenReturn(false);

        assertThrows(ResourceNotFoundException.class, () -> service.calcularDesconto(
                99L, Map.of(1L, new BigDecimal("10.00"))));
    }

    @Test
    void impedeAssociarProdutoDuplicado() {
        when(promocaoRepository.findById(9L))
                .thenReturn(Optional.of(promocao(9L, TipoDesconto.VALOR_FIXO, "5.00")));
        when(produtoRepository.findById(1L))
                .thenReturn(Optional.of(produto(1L)));
        when(promocaoProdutoRepository.existsByPromocaoIdAndProdutoId(9L, 1L))
                .thenReturn(true);

        assertThrows(ConflictException.class, () -> service.associarProduto(9L, 1L));
    }

    @Test
    void associaProdutoExistente() {
        Promocao promocao = promocao(9L, TipoDesconto.VALOR_FIXO, "5.00");
        when(promocaoRepository.findById(9L)).thenReturn(Optional.of(promocao));
        when(produtoRepository.findById(1L)).thenReturn(Optional.of(produto(1L)));
        when(promocaoProdutoRepository.existsByPromocaoIdAndProdutoId(9L, 1L))
                .thenReturn(false);
        when(promocaoProdutoRepository.save(any(PromocaoProduto.class)))
                .thenAnswer(invocacao -> invocacao.getArgument(0));
        when(promocaoProdutoRepository.findByPromocaoId(9L))
                .thenReturn(List.of(associacao(9L, 1L)));

        var resposta = service.associarProduto(9L, 1L);

        assertEquals(List.of(1L), resposta.produtosIds());
    }

    @Test
    void removeProdutoDaPromocao() {
        Promocao promocao = promocao(9L, TipoDesconto.VALOR_FIXO, "5.00");
        when(promocaoRepository.findById(9L)).thenReturn(Optional.of(promocao));
        when(promocaoProdutoRepository.findByPromocaoIdAndProdutoId(9L, 1L))
                .thenReturn(Optional.of(associacao(9L, 1L)));
        when(promocaoProdutoRepository.findByPromocaoId(9L)).thenReturn(List.of());

        var resposta = service.removerProduto(9L, 1L);

        assertEquals(List.of(), resposta.produtosIds());
    }

    @Test
    void atualizaDadosDaPromocao() {
        Promocao promocao = promocao(9L, TipoDesconto.VALOR_FIXO, "5.00");
        when(promocaoRepository.findById(9L)).thenReturn(Optional.of(promocao));
        when(promocaoRepository.save(promocao)).thenReturn(promocao);
        when(promocaoProdutoRepository.findByPromocaoId(9L)).thenReturn(List.of());
        var dados = dados(
                TipoDesconto.PERCENTUAL, "10.00",
                LocalDateTime.now().minusDays(1), LocalDateTime.now().plusDays(1));

        var resposta = service.atualizar(9L, dados);

        assertEquals(TipoDesconto.PERCENTUAL, resposta.tipoDesconto());
        assertEquals(new BigDecimal("10.00"), resposta.valorDesconto());
    }

    @Test
    void ativaOuDesativaPromocao() {
        Promocao promocao = promocao(9L, TipoDesconto.VALOR_FIXO, "5.00");
        when(promocaoRepository.findById(9L)).thenReturn(Optional.of(promocao));
        when(promocaoRepository.save(promocao)).thenReturn(promocao);
        when(promocaoProdutoRepository.findByPromocaoId(9L)).thenReturn(List.of());

        var resposta = service.atualizarAtivacao(9L, false);

        assertEquals(false, resposta.ativa());
    }

    @Test
    void percentualAcimaDeCemNaoPodeSerCadastrado() {
        assertThrows(BusinessRuleException.class, () -> service.cadastrar(dados(
                TipoDesconto.PERCENTUAL, "100.01",
                LocalDateTime.now().minusDays(1), LocalDateTime.now().plusDays(1))));
    }

    private PromocaoRequestDTO dados(
            TipoDesconto tipo,
            String valor,
            LocalDateTime inicio,
            LocalDateTime fim) {
        return new PromocaoRequestDTO(
                "Promoção", null, tipo, new BigDecimal(valor), inicio, fim);
    }

    private Promocao promocao(Long id, TipoDesconto tipo, String valor) {
        Promocao promocao = new Promocao();
        promocao.setId(id);
        promocao.setNome("Promoção");
        promocao.setTipoDesconto(tipo);
        promocao.setValorDesconto(new BigDecimal(valor));
        promocao.setDataInicio(LocalDateTime.now().minusDays(1));
        promocao.setDataFim(LocalDateTime.now().plusDays(1));
        promocao.setAtiva(true);
        return promocao;
    }

    private PromocaoProduto associacao(Long promocaoId, Long produtoId) {
        PromocaoProduto associacao = new PromocaoProduto();
        associacao.setPromocao(promocao(promocaoId, TipoDesconto.VALOR_FIXO, "1.00"));
        associacao.setProduto(produto(produtoId));
        return associacao;
    }

    private Produto produto(Long id) {
        Produto produto = new Produto();
        produto.setId(id);
        return produto;
    }

    private void autenticarAdministrador() {
        var authentication = UsernamePasswordAuthenticationToken.authenticated(
                "admin",
                "N/A",
                List.of(new SimpleGrantedAuthority("ROLE_ADMINISTRADOR")));
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
    }
}
