package br.com.raizes.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doAnswer;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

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

import br.com.raizes.dto.CriarPedidoRequestDTO;
import br.com.raizes.dto.EnderecoPedidoResponseDTO;
import br.com.raizes.dto.ItemPedidoRequestDTO;
import br.com.raizes.dto.PedidoResponseDTO;
import br.com.raizes.entity.Pedido;
import br.com.raizes.entity.EnderecoPedido;
import br.com.raizes.entity.EnderecoUsuario;
import br.com.raizes.entity.LogAuditoria.Acao;
import br.com.raizes.entity.Pedido.CanalPedido;
import br.com.raizes.entity.Pedido.ModalidadeAtendimento;
import br.com.raizes.entity.PrecoProduto;
import br.com.raizes.entity.Produto;
import br.com.raizes.entity.Unidade;
import br.com.raizes.entity.Usuario;
import br.com.raizes.exception.BusinessRuleException;
import br.com.raizes.repository.PedidoRepository;
import br.com.raizes.repository.PrecoProdutoRepository;
import br.com.raizes.repository.ProdutoRepository;
import br.com.raizes.repository.UnidadeRepository;
import br.com.raizes.repository.UsuarioRepository;
import br.com.raizes.repository.UsuarioUnidadeRepository;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;

@ExtendWith(MockitoExtension.class)
class PedidoServiceDiscountTest {

    private static final Long UNIDADE_ID = 5L;
    private static final Long PRODUTO_ID = 20L;
    private static final String EMAIL = "cliente@raizes.local";
    private static final BigDecimal PRECO_UNITARIO = new BigDecimal("12.50");

    @Mock
    private PedidoRepository pedidoRepository;

    @Mock
    private ProdutoRepository produtoRepository;

    @Mock
    private PrecoProdutoRepository precoProdutoRepository;

    @Mock
    private UnidadeRepository unidadeRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private UsuarioUnidadeRepository usuarioUnidadeRepository;

    @Mock
    private EstoqueService estoqueService;

    @Mock
    private EnderecoService enderecoService;

    @Mock
    private PromocaoService promocaoService;

    @Mock
    private AuditoriaService auditoriaService;

    @InjectMocks
    private PedidoService pedidoService;

    @BeforeEach
    void autenticarCliente() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        EMAIL,
                        "n/a",
                        List.of(new SimpleGrantedAuthority("ROLE_CLIENTE"))));
    }

    @AfterEach
    void limparContexto() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void pedidoSemDescontoTemTotalIgualAoSubtotal() {
        PedidoResponseDTO response = criarPedido(null);

        assertEquals(new BigDecimal("25.00"), response.valorSubtotal());
        assertEquals(new BigDecimal("0.00"), response.valorDesconto());
        assertEquals(response.valorSubtotal(), response.valorTotal());
    }

    @Test
    void descontoZeroPermiteCalculoNormalDoPedido() {
        PedidoResponseDTO response = criarPedido(BigDecimal.ZERO);

        assertEquals(new BigDecimal("25.00"), response.valorSubtotal());
        assertEquals(new BigDecimal("0.00"), response.valorDesconto());
        assertEquals(new BigDecimal("25.00"), response.valorTotal());
    }

    @Test
    void descontoPositivoNaoEConcedido() {
        rejeitarDesconto(new BigDecimal("1.00"));
    }

    @Test
    void descontoMaiorQueSubtotalERejeitadoSemAlterarEstoque() {
        rejeitarDesconto(new BigDecimal("100.00"));
    }

    @Test
    void descontoNegativoERejeitadoPelaRegraDeNegocio() {
        rejeitarDesconto(new BigDecimal("-0.01"));
    }

    @Test
    void dtoRejeitaDescontoNegativoNaValidacaoDaRequisicao() {
        ValidatorFactory factory = Validation.buildDefaultValidatorFactory();
        try {
            Set<ConstraintViolation<CriarPedidoRequestDTO>> violations =
                    factory.getValidator().validate(
                            requisicao(new BigDecimal("-0.01")));

            assertTrue(violations.stream().anyMatch(
                    violation -> violation.getPropertyPath()
                            .toString()
                            .equals("valorDesconto")));
        } finally {
            factory.close();
        }
    }

    @Test
    void itemMantemSnapshotDoPrecoVigenteNoMomentoDaCompra() {
        PedidoResponseDTO response = criarPedido(null);

        assertEquals(PRECO_UNITARIO, response.itens().get(0).precoUnitario());
        assertEquals(new BigDecimal("25.00"), response.valorTotal());
    }

    @Test
    void promocaoCalculaDescontoNoServidorSobreProdutosParticipantes() {
        when(promocaoService.calcularDesconto(eq(42L), anyMap()))
                .thenReturn(new BigDecimal("5.00"));

        PedidoResponseDTO response = criarPedido(null, 42L);

        assertEquals(new BigDecimal("25.00"), response.valorSubtotal());
        assertEquals(new BigDecimal("5.00"), response.valorDesconto());
        assertEquals(new BigDecimal("20.00"), response.valorTotal());
        verify(promocaoService).calcularDesconto(
                eq(42L), eq(Map.of(PRODUTO_ID, new BigDecimal("25.00"))));
        verify(auditoriaService).registrar(
                eq(Acao.INSERT),
                eq("Pedido"),
                eq(10L),
                eq(UNIDADE_ID),
                isNull(),
                argThat(dados -> Long.valueOf(42L).equals(
                        dados.get("promocaoId"))));
    }

    @Test
    void pedidoDeliveryExigeEnderecoAntesDeReservarEstoque() {
        prepararAutorizacaoCriacao();
        CriarPedidoRequestDTO request = new CriarPedidoRequestDTO(
                UNIDADE_ID,
                CanalPedido.APP,
                ModalidadeAtendimento.DELIVERY,
                null,
                null,
                List.of(new ItemPedidoRequestDTO(PRODUTO_ID, 1, null)),
                null,
                null);

        assertThrows(BusinessRuleException.class,
                () -> pedidoService.criar(request));

        verificarPedidoNaoPersistidoNemReservado();
        verify(enderecoService, never())
                .buscarEnderecoParaEntrega(any(Long.class), any(Long.class));
    }

    @Test
    void pedidoDeliverySalvaSnapshotDoEnderecoDoCliente() {
        prepararAutorizacaoCriacao();
        prepararProdutoEPreco();
        EnderecoUsuario origem = enderecoUsuario();
        when(enderecoService.buscarEnderecoParaEntrega(77L, 1L))
                .thenReturn(origem);
        doAnswer(invocacao -> {
            Pedido pedido = invocacao.getArgument(0);
            EnderecoPedido snapshot = new EnderecoPedido();
            snapshot.setPedido(pedido);
            snapshot.setCep(origem.getCep());
            snapshot.setLogradouro(origem.getLogradouro());
            snapshot.setNumero(origem.getNumero());
            snapshot.setBairro(origem.getBairro());
            snapshot.setCidade(origem.getCidade());
            snapshot.setEstado(origem.getEstado());
            pedido.setEnderecoEntrega(snapshot);
            return snapshot;
        }).when(enderecoService).criarSnapshotDoPedido(
                any(Pedido.class), eq(origem));

        PedidoResponseDTO response = pedidoService.criar(
                new CriarPedidoRequestDTO(
                        UNIDADE_ID,
                        CanalPedido.APP,
                        ModalidadeAtendimento.DELIVERY,
                        null,
                        null,
                        List.of(new ItemPedidoRequestDTO(PRODUTO_ID, 1, null)),
                        null,
                        77L));

        verify(enderecoService).buscarEnderecoParaEntrega(77L, 1L);
        verify(enderecoService).criarSnapshotDoPedido(
                any(Pedido.class), eq(origem));
        EnderecoPedidoResponseDTO endereco = response.enderecoEntrega();
        assertEquals("50000000", endereco.cep());
        assertEquals("Rua A", endereco.logradouro());
        assertEquals("8", endereco.numero());
    }

    @Test
    void enderecoInformadoParaOutroClienteImpedeCriacaoDePedidoDelivery() {
        prepararAutorizacaoCriacao();
        when(enderecoService.buscarEnderecoParaEntrega(77L, 1L))
                .thenThrow(new br.com.raizes.exception.ResourceNotFoundException(
                        "Endereço ativo do cliente não encontrado."));

        assertThrows(
                br.com.raizes.exception.ResourceNotFoundException.class,
                () -> pedidoService.criar(new CriarPedidoRequestDTO(
                        UNIDADE_ID,
                        CanalPedido.APP,
                        ModalidadeAtendimento.DELIVERY,
                        null,
                        null,
                        List.of(new ItemPedidoRequestDTO(PRODUTO_ID, 1, null)),
                        null,
                        77L)));

        verificarPedidoNaoPersistidoNemReservado();
    }

    @Test
    void descontoInformadoPeloClienteERejeitadoMesmoComPromocao() {
        assertThrows(
                BusinessRuleException.class,
                () -> pedidoService.criar(requisicao(new BigDecimal("1.00"), 42L)));

        verify(promocaoService, never()).calcularDesconto(eq(42L), anyMap());
        verificarPedidoNaoPersistidoNemReservado();
    }

    @Test
    void promocaoNaoAplicavelNaoReservaEstoqueNemPersistePedido() {
        prepararAutorizacaoCriacao();
        Produto produto = new Produto();
        produto.setId(PRODUTO_ID);
        produto.setNome("Tapioca");
        produto.setAtivo(true);
        PrecoProduto preco = new PrecoProduto();
        preco.setValor(PRECO_UNITARIO);
        when(produtoRepository.findById(PRODUTO_ID))
                .thenReturn(Optional.of(produto));
        when(precoProdutoRepository.findPrecoVigente(
                eq(PRODUTO_ID), any(LocalDateTime.class)))
                .thenReturn(Optional.of(preco));
        when(promocaoService.calcularDesconto(eq(42L), anyMap()))
                .thenThrow(new BusinessRuleException(
                        "A promoção não se aplica aos produtos do pedido."));

        assertThrows(
                BusinessRuleException.class,
                () -> pedidoService.criar(requisicao(null, 42L)));

        verificarPedidoNaoPersistidoNemReservado();
    }

    private PedidoResponseDTO criarPedido(BigDecimal desconto) {
        return criarPedido(desconto, null);
    }

    private PedidoResponseDTO criarPedido(BigDecimal desconto, Long promocaoId) {
        prepararAutorizacaoCriacao();
        Produto produto = new Produto();
        produto.setId(PRODUTO_ID);
        produto.setNome("Tapioca");
        produto.setAtivo(true);
        PrecoProduto preco = new PrecoProduto();
        preco.setValor(PRECO_UNITARIO);

        when(pedidoRepository.existsByCodigo(anyString())).thenReturn(false);
        when(produtoRepository.findById(PRODUTO_ID))
                .thenReturn(Optional.of(produto));
        when(precoProdutoRepository.findPrecoVigente(
                eq(PRODUTO_ID), any(LocalDateTime.class)))
                .thenReturn(Optional.of(preco));
        when(pedidoRepository.save(any(Pedido.class)))
                .thenAnswer(invocation -> {
                    Pedido pedido = invocation.getArgument(0);
                    pedido.setId(10L);
                    return pedido;
                });

        return pedidoService.criar(requisicao(desconto, promocaoId));
    }

    private void rejeitarDesconto(BigDecimal desconto) {
        assertThrows(
                BusinessRuleException.class,
                () -> pedidoService.criar(requisicao(desconto)));
        verificarPedidoNaoPersistidoNemReservado();
    }

    private void prepararAutorizacaoCriacao() {
        Unidade unidade = new Unidade();
        unidade.setId(UNIDADE_ID);
        unidade.setAtiva(true);
        when(usuarioRepository.findByEmail(EMAIL))
                .thenReturn(Optional.of(usuario()));
        when(unidadeRepository.findById(UNIDADE_ID))
                .thenReturn(Optional.of(unidade));
    }

    private void prepararProdutoEPreco() {
        Produto produto = new Produto();
        produto.setId(PRODUTO_ID);
        produto.setNome("Tapioca");
        produto.setAtivo(true);
        PrecoProduto preco = new PrecoProduto();
        preco.setValor(PRECO_UNITARIO);
        when(pedidoRepository.existsByCodigo(anyString())).thenReturn(false);
        when(produtoRepository.findById(PRODUTO_ID))
                .thenReturn(Optional.of(produto));
        when(precoProdutoRepository.findPrecoVigente(
                eq(PRODUTO_ID), any(LocalDateTime.class)))
                .thenReturn(Optional.of(preco));
        when(pedidoRepository.save(any(Pedido.class)))
                .thenAnswer(invocation -> {
                    Pedido pedido = invocation.getArgument(0);
                    pedido.setId(10L);
                    return pedido;
                });
    }

    private CriarPedidoRequestDTO requisicao(BigDecimal desconto) {
        return requisicao(desconto, null);
    }

    private CriarPedidoRequestDTO requisicao(
            BigDecimal desconto,
            Long promocaoId) {
        return new CriarPedidoRequestDTO(
                UNIDADE_ID,
                CanalPedido.APP,
                ModalidadeAtendimento.RETIRADA,
                desconto,
                null,
                List.of(new ItemPedidoRequestDTO(PRODUTO_ID, 2, null)),
                promocaoId);
    }

    private void verificarPedidoNaoPersistidoNemReservado() {
        verify(pedidoRepository, never()).save(any(Pedido.class));
        verify(estoqueService, never()).reservarParaPedido(
                eq(UNIDADE_ID), eq(PRODUTO_ID), eq(2), any(Long.class), anyString());
    }

    private Usuario usuario() {
        Usuario usuario = new Usuario();
        usuario.setId(1L);
        usuario.setEmail(EMAIL);
        return usuario;
    }

    private EnderecoUsuario enderecoUsuario() {
        EnderecoUsuario endereco = new EnderecoUsuario();
        endereco.setId(77L);
        endereco.setUsuario(usuario());
        endereco.setCep("50000000");
        endereco.setLogradouro("Rua A");
        endereco.setNumero("8");
        endereco.setBairro("Centro");
        endereco.setCidade("Recife");
        endereco.setEstado("PE");
        return endereco;
    }
}
