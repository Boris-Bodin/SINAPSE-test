package fr.sinapse.recouvrement.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.YearMonth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BaremeTest {

    private static final String EMPLOYEUR_ID = "EMP-001";
    private static final YearMonth PERIODE = YearMonth.of(2026, 1);

    private final Bareme bareme = new Bareme();

    @Test
    void calculerAppliesTauxToAssiette() throws CalculException {
        assertThat(bareme.calculer(declaration("1000.00"))).isEqualTo(new BigDecimal("100.00"));
    }

    @Test
    void calculerReturnsZeroForZeroAssiette() throws CalculException {
        assertThat(bareme.calculer(declaration("0.00"))).isEqualTo(new BigDecimal("0.00"));
    }

    @Test
    void calculerRoundsHalfUpToCents() throws CalculException {
        assertThat(bareme.calculer(declaration("0.05"))).isEqualTo(new BigDecimal("0.01"));
    }

    @Test
    void calculerRejectsNegativeAssiette() {
        assertThatThrownBy(() -> bareme.calculer(declaration("-1.00")))
                .isInstanceOf(CalculException.class)
                .hasMessageContaining(EMPLOYEUR_ID);
    }

    @Test
    void calculerRejectsMissingAssiette() {
        assertThatThrownBy(() -> bareme.calculer(new Declaration(EMPLOYEUR_ID, PERIODE, null)))
                .isInstanceOf(CalculException.class);
    }

    private Declaration declaration(String assiette) {
        return new Declaration(EMPLOYEUR_ID, PERIODE, new BigDecimal(assiette));
    }

}
