package fr.sinapse.recouvrement.domain;

public class EmployeurInconnuException extends Exception {

    public EmployeurInconnuException(String employeurId) {
        super("Employeur inconnu : " + employeurId);
    }
}
