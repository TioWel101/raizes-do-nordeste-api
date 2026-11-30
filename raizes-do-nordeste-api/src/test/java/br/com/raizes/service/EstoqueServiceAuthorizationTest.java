package br.com.raizes.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.inOrder;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import br.com.raizes.entity.EstoqueUnidade;
import br.com.raizes.entity.MovimentacaoEstoque;
import br.com.raizes.entity.Produto;
import br.com.raizes.entity.Unidade;
import br.com.raizes.entity.Usuario;
import br.com.raizes.repository.EstoqueUnidadeRepository;
import br.com.raizes.repository.MovimentacaoEstoqueRepository;
import br.com.raizes.repository.ProdutoRepository;
import br.com.raizes.repository.UnidadeRepository;
import br.com.raizes.repository.UsuarioRepository;
import br.com.raizes.repository.UsuarioUnidadeRepository;

@ExtendWith(MockitoExtension.class)
class EstoqueServiceAuthorizationTest {

    private static final Long UNIDADE_ID = 5L;
    private static final Long OUTRA_UNIDADE_ID = 99L;
    private static final Long PRODUTO_ID = 20L;
    private static final Long USUARIO_AUTENTICADO_ID = 17L;
    private static final String EMAIL = "operador@raizes.local";

    @Mock
    private EstoqueUnidadeRepository estoqueRepository;

    @Mock
    private MovimentacaoEstoqueRepository movimentacaoRepository;

    @Mock
    private ProdutoRepository produtoRepository;

    @Mock
    private UnidadeRepository unidadeRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private UsuarioUnidadeRepository usuarioUnidadeRepository;

    @Mock
    private AuditoriaService auditoriaService;

    @InjectMocks
    private EstoqueService estoqueService;

    @AfterEach
    void limparContexto() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void administradorConsultaEMovimentaEstoqueDeQualquerUnidade() {
        autenticar("ADMINISTRADOR");
        EstoqueUnidade estoque = estoque(OUTRA_UNIDADE_ID, 4, 0);
        prepararUnidadeParaAtualizacao(OUTRA_UNIDADE_ID);
        when(estoqueRepository.findByUnidadeId(OUTRA_UNIDADE_ID))
                .thenReturn(List.of(estoque));
        when(estoqueRepository.buscarParaAtualizacao(
                OUTRA_UNIDADE_ID, PRODUTO_ID))
                .thenReturn(Optional.of(estoque));
        when(usuarioRepository.findById(USUARIO_AUTENTICADO_ID))
                .thenReturn(Optional.of(usuario()));

        assertEquals(1, estoqueService
                .listarEstoqueDaUnidade(OUTRA_UNIDADE_ID).size());
        estoqueService.registrarEntrada(
                OUTRA_UNIDADE_ID, PRODUTO_ID, 2, "Reposição");

        assertEquals(6, estoque.getQuantidadeDisponivel());
        verify(usuarioUnidadeRepository, never())
                .existeVinculoAtivo(USUARIO_AUTENTICADO_ID, OUTRA_UNIDADE_ID);
    }

    @Test
    void gerenteOperaEstoqueDeUnidadeVinculada() {
        autenticar("GERENTE");
        vincularUsuario(true);
        EstoqueUnidade estoque = estoque(UNIDADE_ID, 2, 0);
        prepararUnidadeParaAtualizacao(UNIDADE_ID);
        when(estoqueRepository.buscarParaAtualizacao(UNIDADE_ID, PRODUTO_ID))
                .thenReturn(Optional.of(estoque));
        quandoUsuarioAutenticadoParaMovimentacao();

        estoqueService.registrarEntrada(UNIDADE_ID, PRODUTO_ID, 1, "Reposição");

        assertEquals(3, estoque.getQuantidadeDisponivel());
        verify(usuarioUnidadeRepository)
                .existeVinculoAtivo(USUARIO_AUTENTICADO_ID, UNIDADE_ID);
    }

    @Test
    void gerenteSemVinculoAtivoNaoPodeMovimentarEstoque() {
        autenticar("GERENTE");
        vincularUsuario(false);

        assertThrows(
                AccessDeniedException.class,
                () -> estoqueService.registrarEntrada(
                        UNIDADE_ID, PRODUTO_ID, 1, "Reposição"));

        verify(estoqueRepository, never())
                .findByUnidadeIdAndProdutoId(UNIDADE_ID, PRODUTO_ID);
        verify(movimentacaoRepository, never()).save(any());
    }

    @Test
    void atendentePodeReservarELiberarMasNaoRegistrarEntradaOuSaida() {
        autenticar("ATENDENTE");
        vincularUsuario(true);
        EstoqueUnidade estoque = estoque(UNIDADE_ID, 5, 0);
        when(estoqueRepository.findByUnidadeId(UNIDADE_ID))
                .thenReturn(List.of(estoque));
        when(estoqueRepository.buscarParaAtualizacao(UNIDADE_ID, PRODUTO_ID))
                .thenReturn(Optional.of(estoque));
        quandoUsuarioAutenticadoParaMovimentacao();

        assertEquals(1, estoqueService.listarEstoqueDaUnidade(UNIDADE_ID).size());
        estoqueService.reservarEstoque(UNIDADE_ID, PRODUTO_ID, 1, "Pedido");
        estoqueService.liberarReserva(UNIDADE_ID, PRODUTO_ID, 1, "Cancelamento");

        assertEquals(0, estoque.getQuantidadeReservada());
        assertThrows(
                AccessDeniedException.class,
                () -> estoqueService.registrarEntrada(
                        UNIDADE_ID, PRODUTO_ID, 1, "Reposição"));
        assertThrows(
                AccessDeniedException.class,
                () -> estoqueService.registrarSaida(
                        UNIDADE_ID, PRODUTO_ID, 1, "Saída"));
    }

    @Test
    void cozinhaPodeConsultarERegistrarSaidaMasNaoEntrada() {
        autenticar("COZINHA");
        vincularUsuario(true);
        EstoqueUnidade estoque = estoque(UNIDADE_ID, 3, 2);
        when(estoqueRepository.findByUnidadeId(UNIDADE_ID))
                .thenReturn(List.of(estoque));
        when(estoqueRepository.buscarParaAtualizacao(UNIDADE_ID, PRODUTO_ID))
                .thenReturn(Optional.of(estoque));
        quandoUsuarioAutenticadoParaMovimentacao();

        assertEquals(1, estoqueService.listarEstoqueDaUnidade(UNIDADE_ID).size());
        estoqueService.registrarSaida(UNIDADE_ID, PRODUTO_ID, 1, "Preparação");
        estoqueService.reservarEstoque(UNIDADE_ID, PRODUTO_ID, 1, "Pedido");
        estoqueService.liberarReserva(UNIDADE_ID, PRODUTO_ID, 1, "Cancelamento");

        assertEquals(2, estoque.getQuantidadeDisponivel());
        assertEquals(1, estoque.getQuantidadeReservada());
        assertThrows(
                AccessDeniedException.class,
                () -> estoqueService.registrarEntrada(
                        UNIDADE_ID, PRODUTO_ID, 1, "Reposição"));
    }

    @Test
    void clienteNaoPodeConsultarOuExecutarOperacoesDeEstoque() {
        autenticar("CLIENTE");

        assertThrows(
                AccessDeniedException.class,
                () -> estoqueService.listarEstoqueDaUnidade(UNIDADE_ID));
        assertThrows(
                AccessDeniedException.class,
                () -> estoqueService.consultarEstoque(UNIDADE_ID, PRODUTO_ID));
        assertThrows(
                AccessDeniedException.class,
                () -> estoqueService.registrarEntrada(
                        UNIDADE_ID, PRODUTO_ID, 1, "Reposição"));
        assertThrows(
                AccessDeniedException.class,
                () -> estoqueService.reservarEstoque(
                        UNIDADE_ID, PRODUTO_ID, 1, "Reserva"));
        assertThrows(
                AccessDeniedException.class,
                () -> estoqueService.liberarReserva(
                        UNIDADE_ID, PRODUTO_ID, 1, "Liberação"));
        assertThrows(
                AccessDeniedException.class,
                () -> estoqueService.registrarSaida(
                        UNIDADE_ID, PRODUTO_ID, 1, "Saída"));

        verify(estoqueRepository, never()).findByUnidadeId(UNIDADE_ID);
        verify(estoqueRepository, never())
                .findByUnidadeIdAndProdutoId(UNIDADE_ID, PRODUTO_ID);
        verify(estoqueRepository, never())
                .buscarParaAtualizacao(UNIDADE_ID, PRODUTO_ID);
    }

    @Test
    void movimentacaoUsaSempreUsuarioAutenticadoComoResponsavel() {
        autenticar("ADMINISTRADOR");
        EstoqueUnidade estoque = estoque(OUTRA_UNIDADE_ID, 0, 0);
        prepararUnidadeParaAtualizacao(OUTRA_UNIDADE_ID);
        when(estoqueRepository.buscarParaAtualizacao(
                OUTRA_UNIDADE_ID, PRODUTO_ID))
                .thenReturn(Optional.of(estoque));
        when(usuarioRepository.findById(USUARIO_AUTENTICADO_ID))
                .thenReturn(Optional.of(usuario()));

        estoqueService.registrarEntrada(
                OUTRA_UNIDADE_ID, PRODUTO_ID, 1, "Reposição");

        ArgumentCaptor<MovimentacaoEstoque> movimentacao =
                ArgumentCaptor.forClass(MovimentacaoEstoque.class);
        verify(movimentacaoRepository).save(movimentacao.capture());
        assertEquals(
                USUARIO_AUTENTICADO_ID,
                movimentacao.getValue().getUsuario().getId());
    }

    @Test
    void entradaBloqueiaUnidadeAntesDeConsultarOuCriarEstoque() {
        autenticar("ADMINISTRADOR");
        prepararUnidadeParaAtualizacao(UNIDADE_ID);
        EstoqueUnidade estoque = estoque(UNIDADE_ID, 0, 0);
        when(estoqueRepository.buscarParaAtualizacao(UNIDADE_ID, PRODUTO_ID))
                .thenReturn(Optional.of(estoque));
        quandoUsuarioAutenticadoParaMovimentacao();

        estoqueService.registrarEntrada(UNIDADE_ID, PRODUTO_ID, 1, "Reposição");

        InOrder ordem = inOrder(unidadeRepository, estoqueRepository);
        ordem.verify(unidadeRepository).findByIdParaAtualizacao(UNIDADE_ID);
        ordem.verify(estoqueRepository)
                .buscarParaAtualizacao(UNIDADE_ID, PRODUTO_ID);
    }

    @Test
    void entradaCriaRegistroAusenteSobBloqueioDaUnidade() {
        autenticar("ADMINISTRADOR");
        prepararUnidadeParaAtualizacao(UNIDADE_ID);
        when(estoqueRepository.buscarParaAtualizacao(UNIDADE_ID, PRODUTO_ID))
                .thenReturn(Optional.empty());
        Produto produto = new Produto();
        produto.setId(PRODUTO_ID);
        when(produtoRepository.findById(PRODUTO_ID))
                .thenReturn(Optional.of(produto));
        quandoUsuarioAutenticadoParaMovimentacao();

        EstoqueUnidade resultado = estoqueService.registrarEntrada(
                UNIDADE_ID, PRODUTO_ID, 2, "Primeira entrada");

        assertEquals(2, resultado.getQuantidadeDisponivel());
        verify(unidadeRepository).findByIdParaAtualizacao(UNIDADE_ID);
        verify(estoqueRepository).buscarParaAtualizacao(UNIDADE_ID, PRODUTO_ID);
    }

    private void autenticar(String perfil) {
        Usuario usuario = usuario();
        when(usuarioRepository.findByEmail(EMAIL))
                .thenReturn(Optional.of(usuario));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        EMAIL,
                        "n/a",
                        List.of(new SimpleGrantedAuthority("ROLE_" + perfil))));
    }

    private void vincularUsuario(boolean ativo) {
        when(usuarioUnidadeRepository.existeVinculoAtivo(
                USUARIO_AUTENTICADO_ID, UNIDADE_ID))
                .thenReturn(ativo);
    }

    private void quandoUsuarioAutenticadoParaMovimentacao() {
        when(usuarioRepository.findById(USUARIO_AUTENTICADO_ID))
                .thenReturn(Optional.of(usuario()));
    }

    private void prepararUnidadeParaAtualizacao(Long unidadeId) {
        Unidade unidade = new Unidade();
        unidade.setId(unidadeId);
        when(unidadeRepository.findByIdParaAtualizacao(unidadeId))
                .thenReturn(Optional.of(unidade));
    }

    private Usuario usuario() {
        Usuario usuario = new Usuario();
        usuario.setId(USUARIO_AUTENTICADO_ID);
        usuario.setEmail(EMAIL);
        return usuario;
    }

    private EstoqueUnidade estoque(Long unidadeId, int disponivel, int reservado) {
        EstoqueUnidade estoque = new EstoqueUnidade();
        estoque.setId(1L);
        estoque.setUnidade(new Unidade());
        estoque.getUnidade().setId(unidadeId);
        estoque.setProduto(new Produto());
        estoque.getProduto().setId(PRODUTO_ID);
        estoque.setQuantidadeDisponivel(disponivel);
        estoque.setQuantidadeReservada(reservado);
        return estoque;
    }
}
