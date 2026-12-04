# MonEtab (projet-Smartacademy v1.1)

Application Spring Boot 3.5 (Java 17) de gestion d'établissement scolaire avec intégration bancaire.

## Prérequis

- Java 17+
- PostgreSQL (base `monetablissement`)

## Configuration

Les secrets ne sont **pas** dans le code. Ils sont lus depuis des variables d'environnement,
ou en local depuis un fichier `.env` à la racine (ignoré par git) :

```bash
cp .env.example .env   # puis remplir les valeurs
```

| Variable | Rôle |
|---|---|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | Connexion PostgreSQL |
| `JWT_SECRET`, `JWT_BASE64_SECRET` | Signature des jetons JWT |
| `BANK_API_EMAIL`, `BANK_API_PASSWORD` | Identifiants de l'API bancaire |
| `BANK_TRUSTSTORE_PASSWORD` | Mot de passe de `bank-truststore.jks` |
| `PORT` | Port HTTP (défaut 8080) |
| `CORS_ALLOWED_ORIGINS` | Origines front autorisées, séparées par des virgules |

## Lancer en local

```bash
./mvnw spring-boot:run
```

L'application démarre sur http://localhost:8080.

## Intégration continue

GitHub Actions (`.github/workflows/ci.yml`) compile et lance les tests sur chaque push
vers `main`/`dev` et sur chaque pull request, avec une base PostgreSQL éphémère.
