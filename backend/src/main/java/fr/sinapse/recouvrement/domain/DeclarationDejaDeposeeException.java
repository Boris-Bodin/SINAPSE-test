package fr.sinapse.recouvrement.domain;

import java.time.YearMonth;

public class DeclarationDejaDeposeeException extends Exception {

    public DeclarationDejaDeposeeException(String employeurId, YearMonth periode) {
        super("Une déclaration existe déjà pour l'employeur " + employeurId + " sur la période " + periode);
    }
}
