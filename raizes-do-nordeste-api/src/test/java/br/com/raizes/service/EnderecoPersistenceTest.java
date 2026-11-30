package br.com.raizes.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import br.com.raizes.entity.EnderecoPedido;
import br.com.raizes.entity.EnderecoUsuario;
import br.com.raizes.entity.Pedido;
import br.com.raizes.entity.Pedido.CanalPedido;
import br.com.raizes.entity.Pedido.ModalidadeAtendimento;
import br.com.raizes.entity.Pedido.StatusPedido;
import br.com.raizes.entity.Unidade;
import br.com.raizes.entity.Unidade.TipoUnidade;
import br.com.raizes.entity.Usuario;
import br.com.raizes.repository.EnderecoPedidoRepository;
import br.com.raizes.repository.EnderecoUsuarioRepository;
import br.com.raizes.repository.PedidoRepository;
import br.com.raizes.repository.UnidadeRepository;
import br.com.raizes.repository.UsuarioRepository;
import jakarta.persistence.EntityManager;

@SpringBootTest
@Transactional
class EnderecoPersistenceTest {

    @Autowired
    private EnderecoService enderecoService;

    @Autowired
    private EnderecoUsuarioRepository enderecoUsuarioRepository;

    @Autowired
    private EnderecoPedidoRepository enderecoPedidoRepository;

    @Autowired
    private PedidoRepository pedidoRepository;

    @Autowired
    private UnidadeRepository unidadeRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void persisteEnderecoDoUsuarioEOCopiaParaOPedido() {
        Usuario usuario = usuarioRepository.saveAndFlush(usuario());
        Unidade unidade = unidadeRepository.saveAndFlush(unidade());

        EnderecoUsuario endereco = new EnderecoUsuario();
        endereco.setUsuario(usuario);
        endereco.setCep("50000000");
        endereco.setLogradouro("Rua A");
        endereco.setNumero("8");
        endereco.setBairro("Centro");
        endereco.setCidade("Recife");
        endereco.setEstado("PE");
        endereco.setAtivo(true);
        endereco.setPrincipal(false);
        endereco = enderecoUsuarioRepository.saveAndFlush(endereco);

        Pedido pedido = new Pedido();
        pedido.setUsuario(usuario);
        pedido.setUnidade(unidade);
        pedido.setCodigo("RDN-ENDERECO-TESTE");
        pedido.setCanalPedido(CanalPedido.APP);
        pedido.setModalidadeAtendimento(ModalidadeAtendimento.DELIVERY);
        pedido.setStatus(StatusPedido.AGUARDANDO_PAGAMENTO);
        pedido.setValorSubtotal(new java.math.BigDecimal("10.00"));
        pedido.setValorDesconto(java.math.BigDecimal.ZERO);
        pedido.setValorTotal(new java.math.BigDecimal("10.00"));
        pedido = pedidoRepository.saveAndFlush(pedido);

        EnderecoUsuario enderecoAutorizado = enderecoService
                .buscarEnderecoParaEntrega(endereco.getId(), usuario.getId());
        EnderecoPedido snapshot = enderecoService
                .criarSnapshotDoPedido(pedido, enderecoAutorizado);
        enderecoPedidoRepository.flush();
        Long pedidoId = pedido.getId();

        entityManager.clear();

        Pedido recarregado = pedidoRepository.findById(pedidoId).orElseThrow();

        assertEquals(snapshot.getCep(), recarregado.getEnderecoEntrega().getCep());
        assertEquals(
                snapshot.getLogradouro(),
                recarregado.getEnderecoEntrega().getLogradouro());
        assertEquals("PE", recarregado.getEnderecoEntrega().getEstado());
        assertEquals(pedidoId, enderecoPedidoRepository
                .findByPedidoId(pedidoId).orElseThrow()
                .getPedido()
                .getId());
    }

    private Usuario usuario() {
        Usuario usuario = new Usuario();
        usuario.setNome("Cliente de teste");
        usuario.setEmail("endereco-persistencia@raizes.local");
        usuario.setSenha("hash-de-teste");
        usuario.setAtivo(true);
        return usuario;
    }

    private Unidade unidade() {
        Unidade unidade = new Unidade();
        unidade.setNome("Unidade de teste");
        unidade.setCnpj("12345678000199");
        unidade.setTipo(TipoUnidade.MATRIZ);
        unidade.setCep("50000000");
        unidade.setLogradouro("Rua B");
        unidade.setNumero("1");
        unidade.setBairro("Centro");
        unidade.setCidade("Recife");
        unidade.setEstado("PE");
        unidade.setAtiva(true);
        return unidade;
    }
}
