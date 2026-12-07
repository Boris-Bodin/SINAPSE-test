package fr.sinapse.recouvrement.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Optional;

interface DeclarationJpaRepository extends JpaRepository<DeclarationEntity, Long> {

    // Relies on uk_declaration_employeur_periode: a concurrent insert for the same periode waits for
    // the first transaction to end, then inserts nothing instead of failing on the constraint.
    @Modifying
    @Query(nativeQuery = true, value = """
            insert into declaration (employeur_id, annee, mois, assiette)
            values (:employeurId, :annee, :mois, :assiette)
            on conflict (employeur_id, annee, mois) do nothing
            """)
    int insererSiPeriodeLibre(@Param("employeurId") String employeurId, @Param("annee") int annee,
                              @Param("mois") int mois, @Param("assiette") BigDecimal assiette);

    Optional<DeclarationEntity> findByEmployeurIdAndAnneeAndMois(String employeurId, int annee, int mois);
}
