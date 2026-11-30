package br.com.raizes.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import br.com.raizes.dto.UnidadeRequestDTO;
import br.com.raizes.entity.Unidade;
import br.com.raizes.entity.Unidade.TipoUnidade;
import br.com.raizes.exception.BusinessRuleException;
import br.com.raizes.exception.ConflictException;
import br.com.raizes.repository.UnidadeRepository;

@ExtendWith(MockitoExtension.class)
class UnidadeAdminServiceTest {

    @Mock
    private UnidadeRepository unidadeRepository;

    @Mock
    private AuditoriaService auditoriaService;

    private UnidadeAdminService service;

    @BeforeEach
    void setUp() {
        service = new UnidadeAdminService(unidadeRepository, auditoriaService);
        autenticar("ADMINISTRADOR");
    }

    @AfterEach
    void limparContexto() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void cadastraMatrizEFilialComHierarquiaValida() {
        when(unidadeRepository.findByCnpj("12345678000199"))
                .thenReturn(Optional.empty());
        when(unidadeRepository.findByTipo(TipoUnidade.MATRIZ))
                .thenReturn(List.of());
        when(unidadeRepository.save(any(Unidade.class)))
                .thenAnswer(invocacao -> {
                    Unidade unidade = invocacao.getArgument(0);
                    unidade.setId(1L);
                    return unidade;
                });

        var matriz = service.cadastrar(dados(TipoUnidade.MATRIZ, null));
        assertEquals(TipoUnidade.MATRIZ, matriz.tipo());
        assertNull(matriz.matrizId());

        Unidade entidadeMatriz = new Unidade();
        entidadeMatriz.setId(1L);
        entidadeMatriz.setTipo(TipoUnidade.MATRIZ);
        entidadeMatriz.setAtiva(true);
        when(unidadeRepository.findById(1L)).thenReturn(Optional.of(entidadeMatriz));

        UnidadeRequestDTO filialDados = dados(TipoUnidade.FILIAL, 1L);
        var filial = service.cadastrar(filialDados);

        assertEquals(TipoUnidade.FILIAL, filial.tipo());
        assertEquals(1L, filial.matrizId());
    }

    @Test
    void filialSemMatrizERejeitada() {
        assertThrows(BusinessRuleException.class,
                () -> service.cadastrar(dados(TipoUnidade.FILIAL, null)));
        verify(unidadeRepository, never()).save(any(Unidade.class));
    }

    @Test
    void consultaUnidadePorId() {
        Unidade unidade = new Unidade();
        unidade.setId(3L);
        unidade.setNome("Matriz");
        unidade.setCnpj("12345678000199");
        unidade.setTipo(TipoUnidade.MATRIZ);
        when(unidadeRepository.findById(3L)).thenReturn(Optional.of(unidade));

        var resposta = service.buscarPorId(3L);

        assertEquals(3L, resposta.id());
        assertEquals("Matriz", resposta.nome());
        assertNull(resposta.matrizId());
    }

    @Test
    void rejeitaCnpjDuplicado() {
        Unidade existente = new Unidade();
        existente.setId(2L);
        when(unidadeRepository.findByCnpj("12345678000199"))
                .thenReturn(Optional.of(existente));

        assertThrows(ConflictException.class,
                () -> service.cadastrar(dados(TipoUnidade.MATRIZ, null)));
    }

    @Test
    void naoDesativaMatrizComFiliaisAtivas() {
        Unidade matriz = new Unidade();
        matriz.setId(1L);
        matriz.setTipo(TipoUnidade.MATRIZ);
        when(unidadeRepository.findById(1L)).thenReturn(Optional.of(matriz));
        when(unidadeRepository.existsByMatrizIdAndAtivaTrue(1L)).thenReturn(true);

        assertThrows(BusinessRuleException.class,
                () -> service.atualizarAtivacao(1L, false));
        verify(unidadeRepository, never()).save(any(Unidade.class));
    }

    @Test
    void perfilNaoAdministradorNaoPodeListarUnidades() {
        autenticar("ATENDENTE");

        assertThrows(AccessDeniedException.class, () -> service.listar());
    }

    private UnidadeRequestDTO dados(TipoUnidade tipo, Long matrizId) {
        return new UnidadeRequestDTO(
                "Unidade", "12345678000199", tipo, matrizId, null, null,
                "50000000", "Rua A", "10", null, "Centro", "Recife", "PE");
    }

    private void autenticar(String perfil) {
        var authentication = UsernamePasswordAuthenticationToken.authenticated(
                "admin",
                "N/A",
                List.of(new SimpleGrantedAuthority("ROLE_" + perfil)));
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
    }
}
