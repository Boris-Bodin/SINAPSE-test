package fr.sinapse.recouvrement.infrastructure.messaging;

import fr.sinapse.recouvrement.domain.AvisEcheancePublisher;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.YearMonth;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
class AvisEcheanceOutbox implements AvisEcheancePublisher {

    private final JdbcTemplate jdbcTemplate;

    @Override
    public void publier(String employeurId, YearMonth periode) {
        jdbcTemplate.update("insert into avis_echeance (employeur_id, annee, mois) values (?, ?, ?)",
                employeurId, periode.getYear(), periode.getMonthValue());
    }

    // SKIP LOCKED lets several instances relay in parallel: an avis being sent by one instance is invisible to the others.
    Optional<AvisEcheanceEnAttente> reserverProchainEnAttente() {
        return jdbcTemplate.query("""
                        select employeur_id, annee, mois from avis_echeance
                        where publie_le is null
                        order by cree_le
                        limit 1
                        for update skip locked
                        """,
                (rs, rowNum) -> new AvisEcheanceEnAttente(rs.getString("employeur_id"),
                        YearMonth.of(rs.getInt("annee"), rs.getInt("mois"))))
                .stream().findFirst();
    }

    void marquerPublie(AvisEcheanceEnAttente avis) {
        jdbcTemplate.update("update avis_echeance set publie_le = now() where employeur_id = ? and annee = ? and mois = ?",
                avis.employeurId(), avis.periode().getYear(), avis.periode().getMonthValue());
    }
}
