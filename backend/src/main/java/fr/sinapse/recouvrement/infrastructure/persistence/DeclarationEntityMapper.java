package fr.sinapse.recouvrement.infrastructure.persistence;

import fr.sinapse.recouvrement.domain.Declaration;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;

import java.time.YearMonth;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, imports = YearMonth.class)
interface DeclarationEntityMapper {

    @Mapping(target = "periode", expression = "java(YearMonth.of(entity.getAnnee(), entity.getMois()))")
    Declaration toDomain(DeclarationEntity entity);
}
