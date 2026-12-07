package fr.sinapse.recouvrement.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.math.BigDecimal;

@Getter
@RequiredArgsConstructor
public class Declaration {

    private final String employeurId;
    private final BigDecimal assiette;
}
