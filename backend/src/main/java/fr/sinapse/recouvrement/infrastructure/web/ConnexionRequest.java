package fr.sinapse.recouvrement.infrastructure.web;

import jakarta.validation.constraints.NotBlank;

record ConnexionRequest(@NotBlank String employeurId) {
}
