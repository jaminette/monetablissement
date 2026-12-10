# MonEtab (projet-Smartacademy v1.1)

Application Spring Boot 3.5 (Java 17) de gestion d'établissement scolaire avec intégration bancaire.

## Prérequis

- Java 17+
- PostgreSQL (base `monetablissement`)
- Node.js n'est pas obligatoire : Maven installe sa propre copie dans `frontend/node`

## Organisation

```
backend/    Spring Boot : API, sécurité, pages du serveur (Thymeleaf)
frontend/   Angular : nouvelle interface, servie par le backend sous /app
demarrer.sh Lance tout en une commande (demarrer.cmd sous Windows)
```

La migration vers Angular se fait espace par espace. L'espace **Direction** (tableau de bord,
élèves, journal des actions) est déjà en Angular ; les autres pages restent servies par le
serveur en attendant, avec la même session et la même charte.

## Configuration

Les secrets ne sont **pas** dans le code. Ils sont lus depuis des variables d'environnement,
ou en local depuis un fichier `.env` dans `backend/` (ignoré par git) :

```bash
cp backend/.env.example backend/.env   # puis remplir les valeurs
```

| Variable | Rôle |
|---|---|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | Connexion PostgreSQL |
| `JWT_SECRET`, `JWT_BASE64_SECRET` | Signature des jetons JWT |
| `BANK_API_EMAIL`, `BANK_API_PASSWORD` | Identifiants de l'API bancaire |
| `BANK_TRUSTSTORE_PASSWORD` | Mot de passe de `bank-truststore.jks` |
| `BANK_API_BASE_URL` | URL de l'API bancaire |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD` | Compte dirigeant créé au premier démarrage (10 caractères min.) |
| `DEMO_DATA` | `true` pour créer les comptes de démo (mot de passe `123456`) : **local uniquement** |
| `PORT` | Port HTTP (défaut 8080) |
| `CORS_ALLOWED_ORIGINS` | Origines front autorisées, séparées par des virgules |
| `SWAGGER_ENABLED` | `false` pour masquer Swagger en production |
| `COOKIE_SECURE` | `true` derrière HTTPS (déjà le cas dans l'image Docker) |

## Lancer en local

```bash
./demarrer.sh
```

Maven construit Angular puis démarre Spring Boot : tout est sur http://localhost:8080
(application Angular : http://localhost:8080/app/, Swagger : http://localhost:8080/swagger-ui.html).

Pour travailler sur l'interface avec rechargement instantané, lancez le backend puis :

```bash
cd frontend && npm start     # http://localhost:4200/app/, appels relayés vers le port 8080
```

Pour ne compiler que le Java : `./mvnw -Dfront.skip=true …` dans `backend/`.

## Sécurité

- **Application web** (`/dirigeant`, `/enseignant`, `/parent`, `/eleve`) : connexion par formulaire,
  accès par rôle, protection CSRF.
- **API REST** (`/api/**`) : jeton JWT obligatoire.

```bash
TOKEN=$(curl -s -X POST localhost:8080/api/authenticate \
  -H 'Content-Type: application/json' \
  -d '{"username":"admin@gmail.com","password":"123456"}' | jq -r .token)
curl -H "Authorization: Bearer $TOKEN" localhost:8080/api/eleves
```

`/api/utilisateurs/**` et `/api/dirigeants/**` sont réservés au rôle ADMIN.

## Tests

```bash
cd backend && ./mvnw test
```

Les tests utilisent une base H2 en mémoire (profil `test`) : PostgreSQL n'est pas nécessaire.

## Déploiement

L'application est une API Java qui tourne en continu : elle ne peut pas être hébergée sur Vercel
(réservé aux sites front et fonctions serverless). Elle est prête pour **Render**, Railway, Fly.io
ou tout hébergeur Docker.

**Render** : *New → Blueprint* → choisir ce dépôt. `render.yaml` crée la base PostgreSQL et le
service web ; renseigner ensuite `JWT_BASE64_SECRET` (`openssl rand -base64 64 | tr -d '\n'`),
`ADMIN_EMAIL`, `ADMIN_PASSWORD` et les identifiants bancaires.

**Docker** :

```bash
docker build -t monetab .
docker run -p 8080:8080 --env-file .env monetab
```

## Intégration continue

GitHub Actions (`.github/workflows/ci.yml`) compile, lance les tests et construit l'image Docker
sur chaque push vers `main`/`dev` et sur chaque pull request.
