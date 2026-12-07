package fr.sinapse.recouvrement.infrastructure.persistence;

import fr.sinapse.recouvrement.domain.Declaration;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
interface DeclarationEntityMapper {

    @Mapping(target = "annee", source = "periode.year")
    @Mapping(target = "mois", source = "periode.monthValue")
    DeclarationEntity toEntity(Declaration declaration);
}
