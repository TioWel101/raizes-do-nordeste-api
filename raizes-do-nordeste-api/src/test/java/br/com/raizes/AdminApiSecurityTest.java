package br.com.raizes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.core.userdetails.User;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import br.com.raizes.entity.Perfil;
import br.com.raizes.entity.Usuario;
import br.com.raizes.repository.EnderecoUsuarioRepository;
import br.com.raizes.repository.PerfilRepository;
import br.com.raizes.repository.UsuarioRepository;
import br.com.raizes.security.JwtService;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AdminApiSecurityTest {

    private static final String CLIENTE_EMAIL = "seguranca-cliente@raizes.local";
    private static final String ADMIN_EMAIL = "seguranca-admin@raizes.local";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private PerfilRepository perfilRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private EnderecoUsuarioRepository enderecoUsuarioRepository;

    @BeforeEach
    void prepararUsuariosAutenticaveis() {
        prepararUsuario(CLIENTE_EMAIL, "CLIENTE");
        prepararUsuario(ADMIN_EMAIL, "ADMINISTRADOR");
    }

    @Test
    void endpointsAdministrativosExigemAutenticacao() throws Exception {
        mockMvc.perform(get("/api/v1/admin/usuarios"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void perfilNaoAdministradorRecebeAcessoNegado() throws Exception {
        mockMvc.perform(get("/api/v1/admin/usuarios")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken("CLIENTE")))
                .andExpect(status().isForbidden());
    }

    @Test
    void administradorPodeConsultarUsuarios() throws Exception {
        mockMvc.perform(get("/api/v1/admin/usuarios")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken("ADMINISTRADOR")))
                .andExpect(status().isOk());
    }

    @Test
    void usuarioDesativadoNaoPodeUsarTokenJaEmitido() throws Exception {
        String token = bearerToken("ADMINISTRADOR");
        Usuario administrador = usuarioRepository
                .findByEmailComPerfis(ADMIN_EMAIL).orElseThrow();
        administrador.setAtivo(false);
        usuarioRepository.saveAndFlush(administrador);

        mockMvc.perform(get("/api/v1/admin/usuarios")
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void autorizacaoUsaPerfilAtualDoBancoEmVezDoClaimAntigo()
            throws Exception {
        String tokenAdministrador = bearerToken("ADMINISTRADOR");
        atualizarPerfil(ADMIN_EMAIL, "CLIENTE");

        mockMvc.perform(get("/api/v1/admin/usuarios")
                        .header(HttpHeaders.AUTHORIZATION,
                                tokenAdministrador))
                .andExpect(status().isForbidden());

        String tokenCliente = bearerToken("CLIENTE");
        atualizarPerfil(CLIENTE_EMAIL, "ADMINISTRADOR");

        mockMvc.perform(get("/api/v1/admin/usuarios")
                        .header(HttpHeaders.AUTHORIZATION,
                                tokenCliente))
                .andExpect(status().isOk());
    }

    @Test
    void clienteAutenticadoCadastraEnderecoSemInformarIdentidade()
            throws Exception {
        mockMvc.perform(post("/api/v1/enderecos")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken("CLIENTE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "apelido": "Casa",
                                  "cep": "50000000",
                                  "logradouro": "Rua A",
                                  "numero": "8",
                                  "bairro": "Centro",
                                  "cidade": "Recife",
                                  "estado": "PE"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.ativo").value(true));

        assertEquals(1, enderecoUsuarioRepository
                .findByUsuarioIdAndAtivoTrueOrderByPrincipalDescDataCriacaoDesc(
                        usuarioRepository.findByEmailComPerfis(CLIENTE_EMAIL)
                                .orElseThrow()
                                .getId())
                .size());
    }

    @Test
    void enderecosExigemAutenticacao() throws Exception {
        mockMvc.perform(get("/api/v1/enderecos/meus"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void promocaoTambemExigePerfilAdministrador() throws Exception {
        mockMvc.perform(get("/api/v1/admin/promocoes")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken("CLIENTE")))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/admin/promocoes")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken("ADMINISTRADOR")))
                .andExpect(status().isOk());
    }

    @Test
    void fidelidadeExigeJwtEClienteParaConsultaPropria() throws Exception {
        mockMvc.perform(get("/api/v1/fidelidade/meu-saldo"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void clienteNaoPodeConsultarFidelidadeDeOutroUsuario() throws Exception {
        mockMvc.perform(get("/api/v1/admin/fidelidade/clientes/2")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken("CLIENTE")))
                .andExpect(status().isForbidden());
    }

    @Test
    void consentimentosExigemJwtEConsultaDeTerceirosExigeAdministrador()
            throws Exception {
        mockMvc.perform(get("/api/v1/consentimentos/meus"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/admin/consentimentos/usuarios/999999")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken("CLIENTE")))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/admin/consentimentos/usuarios/999999")
                        .header(HttpHeaders.AUTHORIZATION,
                                bearerToken("ADMINISTRADOR")))
                .andExpect(status().isNotFound());
    }

    @Test
    void consultaDeAuditoriaEhExclusivaDoAdministrador() throws Exception {
        mockMvc.perform(get("/api/v1/admin/auditoria"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/admin/auditoria")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken("CLIENTE")))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/admin/auditoria")
                        .header(HttpHeaders.AUTHORIZATION,
                                bearerToken("ADMINISTRADOR")))
                .andExpect(status().isOk());
    }

    private String bearerToken(String perfil) {
        String email = "ADMINISTRADOR".equals(perfil)
                ? ADMIN_EMAIL
                : CLIENTE_EMAIL;
        var usuario = User.withUsername(email)
                .password("senha")
                .roles(perfil)
                .build();
        return "Bearer " + jwtService.gerarToken(usuario);
    }

    private void prepararUsuario(String email, String nomePerfil) {
        Perfil perfil = perfilRepository.findByNome(nomePerfil)
                .orElseGet(() -> {
                    Perfil novoPerfil = new Perfil();
                    novoPerfil.setNome(nomePerfil);
                    return perfilRepository.save(novoPerfil);
                });
        Usuario usuario = usuarioRepository.findByEmailComPerfis(email)
                .orElseGet(Usuario::new);
        usuario.setNome("Usuário de teste");
        usuario.setEmail(email);
        usuario.setSenha(passwordEncoder.encode("senha-temporaria-de-teste"));
        usuario.setAtivo(true);
        usuario.getPerfis().clear();
        usuario.getPerfis().add(perfil);
        usuarioRepository.saveAndFlush(usuario);
    }

    private void atualizarPerfil(String email, String nomePerfil) {
        Perfil perfil = perfilRepository.findByNome(nomePerfil).orElseThrow();
        Usuario usuario = usuarioRepository.findByEmailComPerfis(email)
                .orElseThrow();
        usuario.getPerfis().clear();
        usuario.getPerfis().add(perfil);
        usuarioRepository.saveAndFlush(usuario);
    }

}
