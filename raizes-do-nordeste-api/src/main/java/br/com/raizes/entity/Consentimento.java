package br.com.raizes.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "consentimento")
@Getter
@Setter
@NoArgsConstructor
public class Consentimento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_consentimento", nullable = false)
    private TipoConsentimento tipoConsentimento;

    @Column(name = "versao_termo", nullable = false, length = 30)
    private String versaoTermo;

    @Column(nullable = false)
    private boolean concedido;

    @Column(name = "data_consentimento", nullable = false, updatable = false)
    private LocalDateTime dataConsentimento;

    @Column(name = "data_revogacao")
    private LocalDateTime dataRevogacao;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Origem origem;

    @Column(name = "data_criacao", nullable = false, updatable = false)
    private LocalDateTime dataCriacao;

    @PrePersist
    protected void aoCriar() {
        LocalDateTime agora = LocalDateTime.now();
        if (dataConsentimento == null) {
            dataConsentimento = agora;
        }
        if (dataCriacao == null) {
            dataCriacao = agora;
        }
    }

    public enum TipoConsentimento {
        TERMOS_USO,
        POLITICA_PRIVACIDADE,
        TRATAMENTO_DADOS,
        MARKETING
    }

    public enum Origem {
        APP,
        WEB,
        TOTEM,
        BALCAO
    }
}
