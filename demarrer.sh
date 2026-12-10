#!/usr/bin/env sh
# Démarre MonEtab en une commande : Maven construit le frontend Angular (frontend/),
# puis lance le backend Spring Boot qui sert tout sur http://localhost:8080
#   - pages du serveur :      http://localhost:8080/
#   - application Angular :   http://localhost:8080/app/
cd "$(dirname "$0")/backend" && exec ./mvnw spring-boot:run "$@"
