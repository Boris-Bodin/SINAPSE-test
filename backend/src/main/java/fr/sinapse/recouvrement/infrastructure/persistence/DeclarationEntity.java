package fr.sinapse.recouvrement.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "declaration")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class DeclarationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Setter
    @Column(name = "employeur_id", nullable = false)
    private String employeurId;

    @Setter
    @Column(nullable = false)
    private int annee;

    @Setter
    @Column(nullable = false)
    private int mois;

    @Setter
    @Column(nullable = false)
    private BigDecimal assiette;
}
