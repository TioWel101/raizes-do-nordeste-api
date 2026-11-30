package br.com.raizes.service;

import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.raizes.dto.UnidadeRequestDTO;
import br.com.raizes.dto.UnidadeResponseDTO;
import br.com.raizes.entity.Unidade;
import br.com.raizes.entity.Unidade.TipoUnidade;
import br.com.raizes.entity.LogAuditoria.Acao;
import br.com.raizes.exception.BusinessRuleException;
import br.com.raizes.exception.ConflictException;
import br.com.raizes.exception.ResourceNotFoundException;
import br.com.raizes.repository.UnidadeRepository;
import br.com.raizes.security.SecurityPrincipal;

@Service
public class UnidadeAdminService {

    private final UnidadeRepository unidadeRepository;
    private final AuditoriaService auditoriaService;

    public UnidadeAdminService(
            UnidadeRepository unidadeRepository,
            AuditoriaService auditoriaService) {
        this.unidadeRepository = unidadeRepository;
        this.auditoriaService = auditoriaService;
    }

    @Transactional(readOnly = true)
    public List<UnidadeResponseDTO> listar() {
        exigirAdministrador();
        return unidadeRepository.findAll().stream()
                .map(this::paraResposta)
                .toList();
    }

    @Transactional(readOnly = true)
    public UnidadeResponseDTO buscarPorId(Long id) {
        exigirAdministrador();
        return paraResposta(buscarUnidade(id));
    }

    @Transactional
    public UnidadeResponseDTO cadastrar(UnidadeRequestDTO dados) {
        exigirAdministrador();
        validarCnpjDisponivel(dados.cnpj(), null);
        Unidade matriz = resolverMatriz(dados, null);
        Unidade unidade = new Unidade();
        aplicarDados(unidade, dados, matriz);
        unidade.setAtiva(true);
        Unidade salva = unidadeRepository.save(unidade);
        auditoriaService.registrar(
                Acao.INSERT,
                "Unidade",
                salva.getId(),
                salva.getId(),
                null,
                resumo(salva));
        return paraResposta(salva);
    }

    @Transactional
    public UnidadeResponseDTO atualizar(Long id, UnidadeRequestDTO dados) {
        exigirAdministrador();
        Unidade unidade = buscarUnidade(id);
        validarCnpjDisponivel(dados.cnpj(), id);
        Unidade matriz = resolverMatriz(dados, id);
        Map<String, ?> anterior = resumo(unidade);
        aplicarDados(unidade, dados, matriz);
        Unidade salva = unidadeRepository.save(unidade);
        auditoriaService.registrar(
                Acao.UPDATE,
                "Unidade",
                salva.getId(),
                salva.getId(),
                anterior,
                resumo(salva));
        return paraResposta(salva);
    }

    @Transactional
    public UnidadeResponseDTO atualizarAtivacao(Long id, boolean ativa) {
        exigirAdministrador();
        Unidade unidade = buscarUnidade(id);
        if (!ativa
                && unidade.getTipo() == TipoUnidade.MATRIZ
                && unidadeRepository.existsByMatrizIdAndAtivaTrue(id)) {
            throw new BusinessRuleException(
                    "Desative as filiais ativas antes de desativar a matriz.");
        }
        boolean ativaAnterior = unidade.getAtiva();
        unidade.setAtiva(ativa);
        Unidade salva = unidadeRepository.save(unidade);
        auditoriaService.registrar(
                Acao.UPDATE,
                "Unidade",
                salva.getId(),
                salva.getId(),
                Map.of("ativa", ativaAnterior),
                Map.of("ativa", salva.getAtiva()));
        return paraResposta(salva);
    }

    private Unidade buscarUnidade(Long id) {
        return unidadeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Unidade não encontrada."));
    }

    private void validarCnpjDisponivel(String cnpj, Long unidadeId) {
        unidadeRepository.findByCnpj(cnpj)
                .filter(existente -> !Objects.equals(existente.getId(), unidadeId))
                .ifPresent(existente -> {
                    throw new ConflictException(
                            "Já existe uma unidade com esse CNPJ.");
                });
    }

    private Unidade resolverMatriz(UnidadeRequestDTO dados, Long unidadeId) {
        if (dados.tipo() == TipoUnidade.MATRIZ) {
            if (dados.matrizId() != null) {
                throw new BusinessRuleException(
                        "Uma matriz não pode estar vinculada a outra unidade.");
            }
            boolean outraMatrizExiste = unidadeRepository
                    .findByTipo(TipoUnidade.MATRIZ)
                    .stream()
                    .anyMatch(matriz -> !Objects.equals(matriz.getId(), unidadeId));
            if (outraMatrizExiste) {
                throw new ConflictException(
                        "Já existe uma unidade matriz cadastrada.");
            }
            return null;
        }

        if (dados.matrizId() == null) {
            throw new BusinessRuleException(
                    "Uma filial deve estar vinculada a uma matriz.");
        }
        if (Objects.equals(dados.matrizId(), unidadeId)) {
            throw new BusinessRuleException(
                    "Uma unidade não pode ser sua própria matriz.");
        }

        Unidade matriz = buscarUnidade(dados.matrizId());
        if (matriz.getTipo() != TipoUnidade.MATRIZ) {
            throw new BusinessRuleException(
                    "A unidade informada como matriz não é uma matriz.");
        }
        if (!Boolean.TRUE.equals(matriz.getAtiva())) {
            throw new BusinessRuleException(
                    "Não é possível vincular uma filial a uma matriz inativa.");
        }
        return matriz;
    }

    private void aplicarDados(
            Unidade unidade,
            UnidadeRequestDTO dados,
            Unidade matriz) {
        unidade.setNome(dados.nome().trim());
        unidade.setCnpj(dados.cnpj());
        unidade.setTipo(dados.tipo());
        unidade.setMatriz(matriz);
        unidade.setTelefone(normalizarOpcional(dados.telefone()));
        unidade.setEmail(normalizarOpcional(dados.email()));
        unidade.setCep(dados.cep());
        unidade.setLogradouro(dados.logradouro().trim());
        unidade.setNumero(dados.numero().trim());
        unidade.setComplemento(normalizarOpcional(dados.complemento()));
        unidade.setBairro(dados.bairro().trim());
        unidade.setCidade(dados.cidade().trim());
        unidade.setEstado(dados.estado());
    }

    private UnidadeResponseDTO paraResposta(Unidade unidade) {
        return new UnidadeResponseDTO(
                unidade.getId(),
                unidade.getNome(),
                unidade.getCnpj(),
                unidade.getTipo(),
                unidade.getMatriz() == null ? null : unidade.getMatriz().getId(),
                unidade.getTelefone(),
                unidade.getEmail(),
                unidade.getCep(),
                unidade.getLogradouro(),
                unidade.getNumero(),
                unidade.getComplemento(),
                unidade.getBairro(),
                unidade.getCidade(),
                unidade.getEstado(),
                unidade.getAtiva());
    }

    private Map<String, ?> resumo(Unidade unidade) {
        return Map.of(
                "nome", unidade.getNome(),
                "tipo", unidade.getTipo().name(),
                "ativa", unidade.getAtiva(),
                "cidade", unidade.getCidade(),
                "estado", unidade.getEstado());
    }

    private String normalizarOpcional(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }

    private void exigirAdministrador() {
        if (!SecurityPrincipal.temPerfil("ADMINISTRADOR")) {
            throw new AccessDeniedException(
                    "A operação exige o perfil ADMINISTRADOR.");
        }
    }
}
