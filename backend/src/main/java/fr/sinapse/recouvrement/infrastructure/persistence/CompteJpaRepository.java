package fr.sinapse.recouvrement.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;

interface CompteJpaRepository extends JpaRepository<CompteEntity, String> {

    @Modifying
    @Query("update CompteEntity c set c.solde = c.solde + :montant where c.employeurId = :employeurId")
    void crediterSolde(@Param("employeurId") String employeurId, @Param("montant") BigDecimal montant);
}
