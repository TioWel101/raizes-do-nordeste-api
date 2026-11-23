package br.com.raizes.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "usuario_unidade")
@Getter
@Setter
@NoArgsConstructor
public class UsuarioUnidade {

    @EmbeddedId
    private UsuarioUnidadeId id;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("usuarioId")
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("unidadeId")
    @JoinColumn(name = "unidade_id")
    private Unidade unidade;

    @Column(name = "data_vinculo", nullable = false,
            updatable = false)
    private LocalDateTime dataVinculo;

    @Column(nullable = false)
    private Boolean ativo = true;

    @PrePersist
    protected void aoCriar() {
        dataVinculo = LocalDateTime.now();
    }
}
