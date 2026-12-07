package fr.sinapse.recouvrement.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Entity
@Table(name = "compte")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class CompteEntity {

    @Id
    @Column(name = "employeur_id")
    private String employeurId;

    @Column(nullable = false)
    private BigDecimal solde;
}
