package fr.sinapse.recouvrement.infrastructure.persistence;

import fr.sinapse.recouvrement.domain.Declaration;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
interface DeclarationEntityMapper {

    DeclarationEntity toEntity(Declaration declaration);
}
