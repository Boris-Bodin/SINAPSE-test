package fr.sinapse.recouvrement.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

interface DeclarationJpaRepository extends JpaRepository<DeclarationEntity, Long> {
}
