package br.com.raizes.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;

import br.com.raizes.entity.LogAuditoria;
import br.com.raizes.entity.LogAuditoria.Acao;
import br.com.raizes.entity.Unidade;
import br.com.raizes.entity.Unidade.TipoUnidade;
import br.com.raizes.entity.Usuario;
import br.com.raizes.repository.LogAuditoriaRepository;
import br.com.raizes.repository.UnidadeRepository;
import br.com.raizes.repository.UsuarioRepository;

@SpringBootTest
class AuditoriaPersistenceTest {

    @Autowired
    private AuditoriaService auditoriaService;
    @Autowired
    private LogAuditoriaRepository logRepository;
    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private UnidadeRepository unidadeRepository;

    @AfterEach
    void limparContexto() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @Transactional
    void persisteAuditoriaComUsuarioUnidadeEJsonConformeV11() {
        String email = "auditoria-" + UUID.randomUUID() + "@raizes.local";
        Usuario usuario = new Usuario();
        usuario.setNome("Usuário de teste");
        usuario.setEmail(email);
        usuario.setSenha("hash-de-teste");
        usuario.setAtivo(true);
        usuario = usuarioRepository.saveAndFlush(usuario);
        Long usuarioId = usuario.getId();

        Unidade unidade = new Unidade();
        unidade.setNome("Unidade de auditoria");
        unidade.setCnpj("12345678000199");
        unidade.setTipo(TipoUnidade.MATRIZ);
        unidade.setCep("50000000");
        unidade.setLogradouro("Rua de teste");
        unidade.setNumero("1");
        unidade.setBairro("Centro");
        unidade.setCidade("Recife");
        unidade.setEstado("PE");
        unidade.setAtiva(true);
        unidade = unidadeRepository.saveAndFlush(unidade);

        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(
                        email,
                        "n/a",
                        List.of(new SimpleGrantedAuthority("ROLE_CLIENTE"))));

        auditoriaService.registrar(
                Acao.UPDATE,
                "Unidade",
                unidade.getId(),
                unidade.getId(),
                Map.of("ativa", false),
                Map.of("ativa", true));
        logRepository.flush();

        LogAuditoria log = logRepository.findAll().stream()
                .filter(registro -> registro.getUsuario().getId().equals(usuarioId))
                .findFirst()
                .orElseThrow();

        assertEquals(usuarioId, log.getUsuario().getId());
        assertEquals(unidade.getId(), log.getUnidade().getId());
        assertEquals(Acao.UPDATE, log.getAcao());
        assertFalse(log.getDadosAnteriores().get("ativa").asBoolean());
        assertEquals(true, log.getDadosNovos().get("ativa").asBoolean());
        assertEquals(-1, log.getDadosNovos().toString().indexOf("hash-de-teste"));
    }
}
