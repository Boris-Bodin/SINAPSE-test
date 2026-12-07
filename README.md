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

## Tests

```bash
cd backend && ./mvnw verify      # Testcontainers : PostgreSQL + Artemis (Docker requis)
cd frontend && yarn test --watch=false
```

`backend/src/test/java/fr/sinapse/TestBackendApplication.java` lance le backend avec des conteneurs Testcontainers, sans `docker compose`.
