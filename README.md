# SINAPSE

Socle applicatif : backend Spring Boot, frontend Angular, messagerie JMS via ActiveMQ Artemis, persistance PostgreSQL.

## Stack

| Composant | Version | Dossier |
|-----------|---------|---------|
| Spring Boot (Maven, Java 21) | 3.5.16 | `backend/` |
| Angular (Yarn) | 22.3 | `frontend/` |
| PostgreSQL | 18 | `compose.yaml` |
| ActiveMQ Artemis | 2.57.0 | `compose.yaml` |

## Prérequis

- JDK 21 (`JAVA_HOME` pointant dessus)
- Node.js 24 + Yarn 4 (Corepack)
- Docker

## Démarrage local

```bash
docker compose up -d --wait        # PostgreSQL :5432, Artemis :61616 (console :8161)

cd backend && ./mvnw spring-boot:run   # http://localhost:8080

cd frontend && yarn install && yarn start   # http://localhost:4200
```

Le serveur Angular proxifie `/api` et `/actuator` vers le backend (`frontend/proxy.conf.json`).

Vérification : `curl http://localhost:4200/actuator/health` doit renvoyer `db` et `jms` à `UP`.

## Configuration backend

Variables d'environnement lues par `backend/src/main/resources/application.yaml` :

| Variable | Défaut |
|----------|--------|
| `DB_HOST` / `DB_PORT` / `DB_NAME` | `localhost` / `5432` / `sinapse` |
| `DB_USER` / `DB_PASSWORD` | `sinapse` / `sinapse` |
| `ARTEMIS_HOST` / `ARTEMIS_PORT` | `localhost` / `61616` |
| `ARTEMIS_USER` / `ARTEMIS_PASSWORD` | `artemis` / `artemis` |

Le schéma est géré par Liquibase : chaque fichier de changements est référencé par un `include` dans `backend/src/main/resources/db/changelog/db.changelog-master.yaml`. Hibernate est en `validate`.

## API

Identification par session HTTP (cookie `JSESSIONID`), sans mot de passe. Le compte `EMP-001` est créé par Liquibase.

| Méthode | Chemin | Corps | Réponses |
|---------|--------|-------|----------|
| `POST` | `/api/connexion` | `{"employeurId": "EMP-001"}` | `200 {"employeurId": "EMP-001"}`, `404` employeur inconnu, `400` identifiant vide |
| `POST` | `/api/employeurs/{employeurId}/declarations` | `{"mois": 3, "annee": 2026, "montant": 1000.00}` | `201`, `401` non connecté, `403` autre employeur que celui connecté, `409` période déjà déclarée, `422` montant négatif, `400` champ manquant ou mois hors 1-12 |

`montant` est l'assiette : la cotisation (10 %) est calculée par le backend et créditée sur le solde du compte.

## Avis d'échéance

Le premier dépôt d'une période (`201`) émet un avis d'échéance dans la file JMS `avis-echeance` (corps : l'identifiant employeur). Un dépôt identique (`200`) ou refusé (`409`) n'en émet pas.

L'avis passe par une outbox transactionnelle :

1. Le dépôt enregistre l'avis dans la table `avis_echeance`, clé `(employeur_id, annee, mois)`, dans la même transaction que la déclaration et le solde. Il réussit même si Artemis est indisponible.
2. Une tâche planifiée publie les avis en attente (`publie_le` nul), toutes les `recouvrement.avis-echeance.delai-publication` (défaut `1s`). Après une panne du broker ou un redémarrage du backend, elle reprend les avis restés en attente.
3. Chaque avis est réservé par `select … for update skip locked`, envoyé, puis marqué publié dans la même transaction. Plusieurs instances peuvent tourner : un avis réservé par l'une est ignoré par les autres.

Si le processus s'arrête après l'envoi JMS mais avant le commit qui marque l'avis publié, l'avis reste en attente et il est envoyé une seconde fois. Chaque message porte la propriété `_AMQ_DUPL_ID` (`avis-echeance:<employeurId>:<aaaa-mm>`) : la détection de doublons d'Artemis écarte ce second envoi, et l'avis n'arrive qu'une fois dans la file.

Limite : Artemis ne retient que les 20 000 derniers identifiants reçus (`id-cache-size`, valeur par défaut). Un renvoi survenant après plus de 20 000 messages porteurs d'un identifiant serait de nouveau livré. Le consommateur reste la dernière ligne de défense.

## Frontend

Deux écrans Angular Material, routés par `frontend/src/app/app.routes.ts` :

| Route | Écran | Appel |
|-------|-------|-------|
| `/connexion` | Identifiant employeur | `POST /api/connexion` |
| `/declaration` | Dépôt : période (mois, année N à N-2), montant de l'assiette | `POST /api/employeurs/{id}/declarations` |

`/declaration` exige une session ouverte côté client, sinon redirection vers `/connexion`. La session client est en mémoire : un rechargement de page ramène à la connexion.

Thème : palette Material 3 générée depuis `#1b6179` (bleu canard SINAPSE, `src/_theme-colors.scss`), en-tête `#0f3f59`, filet `#52b6cf`. Le cyan `#52b6cf` n'atteint pas 4,5:1 sur blanc : il ne porte jamais de texte.

Accessibilité :

- Période : deux `<select matNativeControl>` natifs dans un `<fieldset>`. `<input type="month">` n'est pas pris en charge par Firefox ni Safari desktop et se rend mal aux lecteurs d'écran ; un champ texte « MM/AAAA » impose un format à deviner.
  L'aide de la période décrit le `<fieldset>` (`aria-describedby`), pas chaque liste : NVDA lisait la même aide sur Mois et sur Année.
- Montant : `type="text"` + `inputmode="decimal"`, virgule et espaces acceptés, deux décimales au plus.
- Erreurs affichées seulement après un envoi, pas en quittant un champ (`ErrorStateMatcher` de `shared/formulaires.ts`).
- Formulaire invalide : aucun appel API, focus sur le premier champ invalide (classe `ng-invalid` : Material ne pose pas `aria-invalid` sur un champ obligatoire vide) et annonce des champs à corriger, par exemple « 3 champs à corriger : Mois, Année, Montant. ».
- Messages des champs : la région `aria-live` de Material est retirée (`MessagesSansRegionLive`). Avec elle, NVDA lisait chaque erreur deux fois et relisait l'aide à chaque frappe.
- Envoi : bouton `disabledInteractive` (`aria-disabled`, garde le focus), second envoi ignoré, zone `role="status"` « Envoi de la déclaration en cours ».
- Résultat (201, 200, 409, panne) : encadré qui reçoit le focus. La saisie n'est jamais effacée sur une erreur. Une session expirée (401, 403) renvoie à la connexion et restitue la saisie après reconnexion du même employeur.
- Parcours vérifié avec NVDA 2026.3 et Chrome, journal de parole à l'appui.
- axe-core contrôle les deux écrans dans les tests Vitest (`src/testing/accessibility.ts`) : ouverture, erreurs affichées et réponses 201 et 409. La règle de contraste est désactivée, car jsdom ne calcule pas les couleurs ; le contraste reste à vérifier dans un navigateur.

## Tests

```bash
cd backend && ./mvnw verify      # Testcontainers : PostgreSQL + Artemis (Docker requis)
cd frontend && yarn test --watch=false
```

`backend/src/test/java/fr/sinapse/TestBackendApplication.java` lance le backend avec des conteneurs Testcontainers, sans `docker compose`.
