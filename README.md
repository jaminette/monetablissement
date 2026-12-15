# Smart Academy

Gestion scolaire en ligne (Spring Boot 3.5, Java 17, Angular) : direction, personnel administratif,
enseignants, parents et élèves. Inscriptions, emplois du temps, appel, notes et bulletins,
vie scolaire, frais de scolarité avec paiement en ligne PayDunya (Mobile Money, carte).

« MonEtab » (`mon_etab`, `monetab.css`…) n'est que le nom technique du dépôt.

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

Les cinq espaces (Direction, Personnel administratif, Enseignant, Parent, Élève) sont en Angular,
servis sous `/app`. Les anciennes adresses du serveur (`/dirigeant/…`, `/eleve/carte`…) redirigent
vers les pages Angular ; la page d'accueil publique (`/`) et la connexion restent en Thymeleaf.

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
| `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_EXPEDITEUR` | Envoi des e-mails (SMTP). Sans `MAIL_HOST`, aucun e-mail ne part |
| `SMS_URL`, `SMS_TOKEN`, `SMS_EXPEDITEUR` | Passerelle SMS HTTP. Sans `SMS_URL`, aucun SMS ne part |
| `PAYDUNYA_MODE`, `PAYDUNYA_MASTER_KEY`, `PAYDUNYA_PRIVATE_KEY`, `PAYDUNYA_TOKEN` | Paiement en ligne (`live` = production, sinon sandbox) |
| `UPLOADS_DIR` | Dossier des photos (à placer sur un disque persistant en production) |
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
`ADMIN_EMAIL`, `ADMIN_PASSWORD`, l'envoi d'e-mails (`MAIL_*`) et les clés PayDunya.

Points à prévoir en production :

- **HTTPS** obligatoire (cookies sécurisés, notifications PayDunya sur
  `https://<domaine>/api/paydunya/notification`).
- **Photos** : `UPLOADS_DIR` (par défaut `/data/uploads` dans l'image) doit être un disque
  persistant, sinon les photos disparaissent à chaque redéploiement.
- **Sauvegardes** : celles du fournisseur PostgreSQL, ou `app.sauvegarde.*` (pg_dump de la même
  version majeure que le serveur).

**Docker** :

```bash
docker build -t smart-academy .
docker run -p 8080:8080 -v smart-academy-photos:/data --env-file backend/.env smart-academy
```

## Intégration continue

GitHub Actions (`.github/workflows/ci.yml`) compile, lance les tests et construit l'image Docker
sur chaque push vers `main`/`dev` et sur chaque pull request.
