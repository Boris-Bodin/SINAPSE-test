# AGENTS.md

Commandes et pièges du projet. Toutes les commandes sont données pour PowerShell, depuis la racine du repo sauf mention contraire.

## Structure

| Dossier | Contenu | Outil |
|---------|---------|-------|
| `backend/` | Spring Boot 3.5.16, Java 21, package `fr.sinapse` | Maven Wrapper (`mvnw.cmd`) |
| `frontend/` | Angular 22.3, tests Vitest | Yarn 4 (`nodeLinker: node-modules`) |
| `compose.yaml` | PostgreSQL 18 (`:5432`), Artemis 2.57.0 (`:61616`, console `:8161`) | Docker Compose |

Aucun Maven, Gradle ni Angular CLI global : passer par `mvnw.cmd` et `yarn`.

## Backend

Le `java` du PATH est un JDK 17 : **toujours définir `JAVA_HOME` sur un JDK 21** avant Maven.

```powershell
$env:JAVA_HOME = "$env:USERPROFILE\.jdks\temurin-21.0.11"
Set-Location backend
.\mvnw.cmd -version              # doit afficher Java 21
.\mvnw.cmd -B clean verify       # build + tests (Docker requis)
.\mvnw.cmd -B -q spring-boot:run # :8080, nécessite docker compose up
.\mvnw.cmd -B -q spring-boot:test-run # :8080, PostgreSQL et Artemis via Testcontainers, sans docker compose
```

- `clean` est obligatoire après un changement de JDK, sinon erreur `class file has wrong version`.
- Les tests et `spring-boot:test-run` démarrent PostgreSQL et Artemis via Testcontainers : Docker doit tourner. Compter ~30 s, plus le pull des images au premier lancement. Les conteneurs sont supprimés automatiquement à l'arrêt.
- `spring-boot:run` et `spring-boot:test-run` écoutent tous deux sur 8080 : n'en lancer qu'un. Testcontainers utilise des ports aléatoires, il cohabite avec `docker compose`.
- Filtrer la sortie Maven : `| Select-String "Tests run:|BUILD|\[ERROR\]"`.

## Frontend

```powershell
Set-Location frontend
yarn install
yarn test --watch=false   # Vitest, sans mode watch
yarn build
yarn start --port 4200    # proxy /api et /actuator vers :8080 (proxy.conf.json)
```

Ne pas repasser Yarn en Plug'n'Play : les tests Vitest d'Angular ne fonctionnent pas avec PnP.

## Infra locale

```powershell
docker compose up -d --wait   # attend que PostgreSQL et Artemis soient prêts
docker compose stop
docker compose down -v        # repart d'une base et d'un broker vides
```

## Vérification de bout en bout

Infra, backend et frontend démarrés :

```powershell
curl.exe -s http://localhost:4200/actuator/health   # via le proxy Angular
curl.exe -s http://localhost:8080/actuator/health   # backend direct
```

Attendu : `"status":"UP"`, avec `components.db.status` et `components.jms.status` à `UP`.

Utiliser `curl.exe` ou `Invoke-RestMethod` : `Invoke-WebRequest` renvoie le corps en octets pour le type `application/vnd.spring-boot.actuator.v3+json`.

Arrêter le backend et le serveur Angular lancés en arrière-plan :

```powershell
Get-CimInstance Win32_Process | Where-Object { $_.CommandLine -match 'fr\.sinapse\.|ng serve|yarn.*start' -and $_.ProcessId -ne $PID } | ForEach-Object { Stop-Process -Id $_.ProcessId -Force -Confirm:$false }
```

## Conventions et pièges

- **Schéma de base** : Liquibase, Hibernate en `validate`. Chaque fichier de changements se déclare par un `include` explicite dans `backend/src/main/resources/db/changelog/db.changelog-master.yaml`. Ne pas utiliser `includeAll` sur un dossier contenant un `.gitkeep` : Liquibase tente de le parser.
- **Testcontainers 1.x et Artemis** : l'image `apache/artemis` doit être déclarée avec `asCompatibleSubstituteFor("apache/activemq-artemis")` (voir `TestcontainersConfiguration`).
- **Spring Boot 3.x** : les starters modulaires de Boot 4 (`spring-boot-starter-webmvc`, `*-test`) n'existent pas. Utiliser `spring-boot-starter-web` et `spring-boot-starter-test`.
- **Configuration** : variables d'environnement `DB_*` et `ARTEMIS_*`, valeurs par défaut dans `application.yaml` (détail dans le README).
- **Fichiers IDE** : `.idea/` et `SINAPSE-test.iml` sont gérés par l'utilisateur. Ne pas les inclure dans les commits ; committer avec un pathspec (`git commit -m "..." -- <chemins>`).
