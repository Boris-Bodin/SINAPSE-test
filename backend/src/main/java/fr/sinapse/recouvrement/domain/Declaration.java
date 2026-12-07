package fr.sinapse.recouvrement.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.math.BigDecimal;
import java.time.YearMonth;

@Getter
@RequiredArgsConstructor
public class Declaration {

    private final String employeurId;
    private final YearMonth periode;
    private final BigDecimal assiette;
}
