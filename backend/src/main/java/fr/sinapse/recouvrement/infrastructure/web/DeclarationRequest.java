package fr.sinapse.recouvrement.infrastructure.web;

import fr.sinapse.recouvrement.domain.Declaration;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.YearMonth;

record DeclarationRequest(
        @NotNull @Min(1) @Max(12) Integer mois,
        @NotNull @Min(1) @Max(9999) Integer annee,
        @NotNull @Digits(integer = 17, fraction = 2) BigDecimal montant) {

    Declaration toDeclaration(String employeurId) {
        return new Declaration(employeurId, YearMonth.of(annee, mois), montant);
    }
}
