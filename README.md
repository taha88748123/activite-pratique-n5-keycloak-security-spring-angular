# Activité Pratique N5 — Keycloak : OAuth2 / OpenID Connect, sécurisation d'une architecture microservices Spring & Angular

> **ENSET — Systèmes Distribués**  
> Partie 1 : configuration de **Keycloak 19** (realm, rôles, utilisateurs, clients) et tests Postman des JWT  
> Partie 2 : sécurisation d'une architecture microservices **Spring Boot 3.4.5 / Spring Cloud 2024.0.1 / Angular 21** avec Keycloak

---

## Sommaire

1. [Présentation et objectifs](#1-présentation-et-objectifs)
2. [Arborescence livrée](#2-arborescence-livrée)
3. [Stack technique et prérequis](#3-stack-technique-et-prérequis)
4. [Mapping consigne → réalisation](#4-mapping-consigne--réalisation)
5. [Partie 1 — Keycloak pas à pas (étapes 1 à 9)](#5-partie-1--keycloak-pas-à-pas-étapes-1-à-9)
6. [Partie 2 — Sécurisation de l'architecture microservices](#6-partie-2--sécurisation-de-larchitecture-microservices)
7. [Docker et stack complète](#7-docker-et-stack-complète)
8. [Dépannage](#8-dépannage)
9. [Bonnes pratiques de sécurité](#9-bonnes-pratiques-de-sécurité)
10. [Arrêt et nettoyage](#10-arrêt-et-nettoyage)
11. [Références](#11-références)

---

## 1. Présentation et objectifs

Cette activité pratique met en œuvre une chaîne d'authentification et d'autorisation complète basée sur
**Keycloak 19** (serveur d'autorisation **OAuth2 / OpenID Connect**) :

- **Partie 1** : installer/démarrer Keycloak 19, créer un compte administrateur, un realm (`enset-realm`),
  des rôles (`ADMIN`, `USER`, `CLIENT`), des utilisateurs (`admin`, `user`), des clients
  (`enset-client` confidentiel et `enset-frontend` public), puis tester avec **Postman** :
  - l'authentification par mot de passe (*password grant* / *Direct Access Grant*) ;
  - l'analyse des **JWT** (*Access Token*, *Refresh Token*, *ID Token*) : header, payload, claims ;
  - l'authentification avec le **Refresh Token** ;
  - l'authentification **Client ID + Client Secret** (`client_credentials`) ;
  - le changement des paramètres des jetons (*Access Token Lifespan*, *SSO Session Idle*...) ;
  - en bonus : **UserInfo** et **Introspection** de jeton.
- **Partie 2** : sécuriser une architecture microservices **Spring / Angular** :
  - `discovery-service` : annuaire **Eureka** (port 8761) ;
  - `gateway-service` : **Spring Cloud Gateway** (port 8080) configurée en **resource server OAuth2** ;
  - `customer-service` (port 8081) et `inventory-service` (port 8082) : microservices REST CRUD,
    **resource servers OAuth2** avec `JwtAuthConverter` et autorisations par rôles ;
  - `frontend` : application **Angular 21** (composants standalone) utilisant **`keycloak-js`** :
    login/logout, intercepteur HTTP `Authorization: Bearer`, pages Clients et Produits via la passerelle.

Tout le code a été compilé et testé (voir [§ 6.12](#612-tests-automatisés) et [§ 6.13](#613-validation-end-to-end-effectuée)).
Docker n'étant pas démarré sur la machine de rédaction, les fichiers `docker-compose*.yml` et `Dockerfile`
sont fournis et prêts à l'emploi mais **n'ont pas été exécutés** ; en revanche Keycloak 19.0.3 a été démarré
en local (distribution ZIP) pour valider réellement l'import du realm, les tests Postman (Newman), les
microservices et le frontend (Playwright).

---

## 2. Arborescence livrée

```
Activite-Pratique-N5-Keycloak-Security/
├── README.md                                   ← ce document
├── .gitignore
├── docker-compose.yml                          ← Keycloak 19 seul (port hôte 8180 → 8080)
├── docker-compose.full.yml                     ← bonus : Keycloak + Eureka + Gateway + services + frontend Nginx
├── requests.http                               ← équivalents Postman (VS Code REST Client / IntelliJ HTTP Client)
├── keycloak/
│   ├── realm-export.json                       ← export Keycloak 19.0.3 complet et importable (realm enset-realm)
│   └── realm-settings.md                       ← guide : modifier Access Token / Refresh Token, etc.
├── postman/
│   └── Keycloak-AP-N5.postman_collection.json  ← collection Postman v2.1 (16 requêtes, scripts de test + décodage JWT)
└── secure-ecom/
    ├── discovery-service/                      ← Eureka Server (8761) — Spring Boot 3.4.5 / Java 17
    │   ├── Dockerfile
    │   ├── pom.xml
    │   └── src/main/..., src/test/...
    ├── gateway-service/                        ← Spring Cloud Gateway (8080) + OAuth2 resource server (WebFlux)
    │   ├── Dockerfile
    │   ├── pom.xml
    │   └── src/main/..., src/test/...
    ├── customer-service/                       ← CRUD /api/customers (8081), H2, JwtAuthConverter, SecurityConfig
    │   ├── Dockerfile
    │   ├── pom.xml
    │   └── src/main/..., src/test/...
    ├── inventory-service/                      ← CRUD /api/products (8082), H2, JwtAuthConverter, SecurityConfig
    │   ├── Dockerfile
    │   ├── pom.xml
    │   └── src/main/..., src/test/...
    └── frontend/                               ← Angular 21 standalone + keycloak-js 19.0.3
        ├── Dockerfile, nginx.conf, .dockerignore
        ├── README.md
        ├── angular.json, package.json, package-lock.json, tsconfig*.json
        ├── public/assets/silent-check-sso.html
        └── src/
            ├── environments/environment.ts
            ├── styles.css, index.html, main.ts
            └── app/
                ├── app.ts / app.html / app.css
                ├── app.config.ts, app.routes.ts
                ├── core/
                │   ├── guards/auth.guard.ts
                │   ├── interceptors/auth.interceptor.ts
                │   ├── models/customer.model.ts, product.model.ts
                │   ├── services/keycloak.service.ts, customer.service.ts, product.service.ts
                │   └── utils/http-error.util.ts
                └── pages/
                    ├── home/      (présentation, session, matrice des rôles)
                    ├── customers/ (liste + ajout/suppression ADMIN)
                    └── products/  (liste + ajout/suppression ADMIN)
```

---

## 3. Stack technique et prérequis

| Composant | Version utilisée | Remarque |
|---|---|---|
| Java | **17** (Temurin 17.0.17) | `java.version=17` dans tous les `pom.xml` |
| Maven | 3.9.15 | `mvn -B -q -DskipTests package` et `mvn -B -q test` |
| Spring Boot | **3.4.5** | parent `spring-boot-starter-parent` |
| Spring Cloud | **2024.0.1** | BOM importé dans `<dependencyManagement>` |
| Spring Security | **6.4.x** | fourni par Boot 3.4.5 (DSL lambda, `SecurityFilterChain`, `ServerHttpSecurity`) |
| SpringDoc OpenAPI | **2.8.6** | `springdoc-openapi-starter-webmvc-ui` (services) / `-webflux-ui` (gateway) |
| Keycloak | **19.0.3** | image `quay.io/keycloak/keycloak:19.0.3`, port hôte **8180** |
| Base de données | H2 en mémoire | `customer-db`, `inventory-db` (réinitialisées à chaque démarrage) |
| Node.js / npm | Node 24.11 / npm 11.6 | nécessaires pour Angular |
| Angular | **21.2** (standalone, signals, `@if`/`@for`) | généré avec `@angular/cli@21` |
| keycloak-js | **19.0.3** | même version que le serveur Keycloak |
| Docker / Docker Compose | optionnel | fichiers fournis, non exécutés sur la machine de rédaction |

**Prérequis pour rejouer le TP** : Java 17, Maven 3.9+, Node 20.19+/22.12+/24+, Docker (facultatif),
Postman (ou Newman) et un navigateur.

> ⚠️ **Ports** : Keycloak écoute sur **8180** côté hôte (mappé vers 8080 dans le conteneur) afin de laisser
> le port **8080** à la passerelle `gateway-service`. Les microservices utilisent 8081 et 8082, Eureka 8761,
> Angular 4200.

---

## 4. Mapping consigne → réalisation

### Partie 1

| Étape de l'énoncé | Réalisation dans le projet |
|---|---|
| 1. Télécharger Keycloak 19 | Image Docker `quay.io/keycloak/keycloak:19.0.3` (`docker-compose.yml`) ; procédure ZIP officielle décrite au [§ 5.1](#51-étape-1--télécharger-keycloak-19) |
| 2. Démarrer Keycloak | `docker compose up -d` → <http://localhost:8180> ; commande `start-dev --import-realm` documentée |
| 3. Créer un compte Admin | `KEYCLOAK_ADMIN=admin` / `KEYCLOAK_ADMIN_PASSWORD=admin` (compte `admin` du realm `master`) |
| 4. Créer une Realm | Realm **`enset-realm`** (création manuelle guidée + import automatique via `keycloak/realm-export.json`) |
| 5. Créer un client à sécuriser | **`enset-client`** (confidentiel, secret `enset-secret`, direct access grants, service accounts, standard flow) et **`enset-frontend`** (public, PKCE S256) dans `realm-export.json` |
| 6. Créer des utilisateurs | **`admin` / `admin`** et **`user` / `user`** (credentials non temporaires, e-mail vérifié) |
| 7. Créer des rôles | Rôles de realm **`ADMIN`**, **`USER`**, **`CLIENT`** |
| 8. Affecter les rôles aux utilisateurs | `admin` → `ADMIN` + `USER` ; `user` → `USER` ; `service-account-enset-client` → `CLIENT` |
| 9. Tester avec Postman | `postman/Keycloak-AP-N5.postman_collection.json` (16 requêtes, scripts de test + décodage JWT) et `requests.http` ; guide complet au [§ 5.9](#59-étape-9--tester-avec-postman) |
| 9 bis. Changer les paramètres des jetons | `keycloak/realm-settings.md` (Access Token Lifespan, SSO Session Idle, Revoke Refresh Token, surcharge client, API admin) |
| Bonus | UserInfo, Introspection (actif/inactif), document de découverte OIDC, appels de l'API sécurisée via la gateway |

### Partie 2

| Exigence | Réalisation |
|---|---|
| Annuaire Eureka | `secure-ecom/discovery-service` (port 8761) |
| Passerelle + resource server OAuth2 | `secure-ecom/gateway-service` (port 8080) : `SecurityWebFilterChain`, `ReactiveJwtDecoder` sur le JWK Set Keycloak, routes `/api/customers/** → lb://customer-service` et `/api/products/** → lb://inventory-service`, CORS, SpringDoc WebFlux |
| Microservice clients | `secure-ecom/customer-service` (8081) : `Customer(id, name, email)`, CRUD `/api/customers`, `SecurityConfig` stateless + `JwtAuthConverter`, H2, Eureka client |
| Microservice produits | `secure-ecom/inventory-service` (8082) : `Product(id, name, price, quantity)`, CRUD `/api/products`, mêmes règles de sécurité |
| Règles d'autorisation | `GET` → `hasAnyRole("USER","ADMIN")` ; `POST/PUT/DELETE` → `hasRole("ADMIN")` ; `/actuator/health`, `/v3/api-docs/**`, `/swagger-ui/**` → `permitAll` |
| `JwtAuthConverter` | `realm_access.roles` → `ROLE_<role>` (sans double préfixe), principal = `preferred_username` (fallback `sub`) |
| Frontend Angular | `secure-ecom/frontend` : Angular 21 standalone, `keycloak-js` (check-sso + PKCE S256), login/logout, intercepteur Bearer, garde de route, pages Clients & Produits, affichage utilisateur + rôles |
| Build Angular | `npm run build` vérifié (succès, sans avertissement) |
| Bonus Docker | `secure-ecom/*/Dockerfile`, `secure-ecom/frontend/{Dockerfile,nginx.conf}`, `docker-compose.full.yml` |

---

## 5. Partie 1 — Keycloak pas à pas (étapes 1 à 9)

### 5.1 Étape 1 — Télécharger Keycloak 19

Deux possibilités :

**A. Avec Docker (recommandé, utilisé par `docker-compose.yml`)** — l'image est téléchargée automatiquement
au premier `docker compose up` :

```yaml
services:
  keycloak:
    image: quay.io/keycloak/keycloak:19.0.3
    command: start-dev --import-realm
    environment:
      KEYCLOAK_ADMIN: admin
      KEYCLOAK_ADMIN_PASSWORD: admin
    ports:
      - "8180:8080"
    volumes:
      - ./keycloak/realm-export.json:/opt/keycloak/data/import/realm-export.json:ro
```

**B. Distribution ZIP (sans Docker)** — télécharger `keycloak-19.0.3.zip` depuis
<https://github.com/keycloak/keycloak/releases/tag/19.0.3>, puis :

```powershell
Expand-Archive .\keycloak-19.0.3.zip -DestinationPath C:\tools
# Copier le realm a importer dans le dossier d'import :
Copy-Item .\keycloak\realm-export.json C:\tools\keycloak-19.0.3\data\import\realm-export.json
```

> Keycloak 19 fonctionne avec Java 11 ou 17 (Temurin 17 utilisé pour la validation locale).

### 5.2 Étape 2 — Démarrer Keycloak

**Avec Docker** (depuis la racine du projet) :

```bash
docker compose up -d
docker compose logs -f keycloak     # attendre "Running the server in development mode" / "Listening on: http://0.0.0.0:8080"
```

**Avec la distribution ZIP** :

```powershell
$env:KEYCLOAK_ADMIN = "admin"
$env:KEYCLOAK_ADMIN_PASSWORD = "admin"
C:\tools\keycloak-19.0.3\bin\kc.bat start-dev --http-port=8180 --import-realm
```

- Console d'administration : **<http://localhost:8180/admin>**
- Compte de découverte du realm : <http://localhost:8180/realms/enset-realm/account>
- Document OIDC : <http://localhost:8180/realms/enset-realm/.well-known/openid-configuration>
- Endpoint JWK Set (clés publiques) : <http://localhost:8180/realms/enset-realm/protocol/openid-connect/certs>

> 💡 **Import automatique** : `--import-realm` lit les fichiers `*.json` présents dans
> `/opt/keycloak/data/import` (Docker) ou `data/import` (ZIP). Avec `docker-compose.yml`, le fichier
> `keycloak/realm-export.json` est monté sous le nom `realm-export.json` et importé au premier démarrage
> (si le realm existe déjà, l'import est ignoré). Pour suivre les étapes manuelles 3 à 8 dans la console,
> remplacez `command: start-dev --import-realm` par `command: start-dev` dans `docker-compose.yml` et
> repartez d'un conteneur sans données (`docker compose down`).

### 5.3 Étape 3 — Créer un compte Admin

- En mode développement, le compte administrateur du realm **`master`** est créé au démarrage à partir des
  variables `KEYCLOAK_ADMIN=admin` et `KEYCLOAK_ADMIN_PASSWORD=admin` (encodage base64 par le script
  d'entrypoint de l'image Docker).
- Sans ces variables, Keycloak affiche au premier accès à <http://localhost:8180/admin> un formulaire
  **Create an administrator account** : renseigner *Username* = `admin`, *Password* = `admin`,
  confirmer le mot de passe, puis cliquer sur **Create**.
- Se connecter ensuite sur <http://localhost:8180/admin> avec `admin` / `admin`.
- Le realm **master** ne sert qu'à administrer Keycloak ; notre application utilise le realm **enset-realm**.

### 5.4 Étape 4 — Créer une Realm `enset-realm`

**Création manuelle (console)** :

1. Menu déroulant du realm (en haut à gauche) → **Create realm**.
2. **Realm name** : `enset-realm` → **Create**.
3. Vérifier dans **Realm settings → General** que **Enabled** est activé (et éventuellement *Display name* :
   `ENSET Realm`).

**Import automatique** : le realm complet est déjà décrit dans `keycloak/realm-export.json` (export réel
Keycloak 19.0.3) et importé par `--import-realm` — voir [§ 5.10](#510-import-et-contenu-de-keycloakrealm-exportjson).
Il contient :

- realm `enset-realm` activé, durées par défaut (`accessTokenLifespan: 300`, `ssoSessionIdleTimeout: 1800`,
  `ssoSessionMaxLifespan: 36000`) ;
- rôles de realm `ADMIN`, `USER`, `CLIENT` (+ rôles par défaut `default-roles-enset-realm`,
  `offline_access`, `uma_authorization`) ;
- utilisateurs `admin` (`ADMIN` + `USER`), `user` (`USER`) et le compte de service
  `service-account-enset-client` (`CLIENT`) ;
- clients `enset-client` (confidentiel) et `enset-frontend` (public, PKCE S256) ;
- les clients internes standards (`account`, `account-console`, `admin-cli`, `broker`, `realm-management`,
  `security-admin-console`), les client scopes par défaut (`profile`, `email`, `roles`, `web-origins`, `acr`...)
  et les flux d'authentification standards.

### 5.5 Étape 5 — Créer un client à sécuriser

#### Client A — `enset-client` (confidentiel : Postman, `curl`, services)

Dans **Clients → Create client** :

| Champ / option | Valeur |
|---|---|
| Client type | OpenID Connect |
| Client ID | `enset-client` |
| Name | `ENSET Client confidentiel (Postman / curl / services)` |
| Client authentication | **On** (client confidentiel) |
| Authorization | Off |
| Standard flow | **On** |
| Direct access grants | **On** (indispensable pour `grant_type=password`) |
| Implicit flow | Off |
| Service accounts roles | **On** (indispensable pour `grant_type=client_credentials`) |
| Valid redirect URIs | `http://localhost:4200/*`, `http://localhost:8080/*` |
| Web origins | `+` (toutes les origines des redirect URIs) |
| Advanced → Access Token Lifespan / SSO Session Idle | laisser vide (héritent du realm) |

Puis **Clients → enset-client → Credentials** : copier/régler le **Client secret** sur
**`enset-secret`** (Client Authenticator = *Client Id and Secret*).

> Avec `enset-client`, le compte de service `service-account-enset-client` est créé automatiquement
> (onglet *Service accounts roles*). Dans `realm-export.json`, il reçoit le rôle de realm **`CLIENT`**.
> Pour reproduire cela manuellement : **Clients → enset-client → Service accounts roles → Assign role →
> filtre *Filter by realm roles* → cocher `CLIENT` → Assign**.

#### Client B — `enset-frontend` (public : application Angular)

| Champ / option | Valeur |
|---|---|
| Client type | OpenID Connect |
| Client ID | `enset-frontend` |
| Name | `ENSET Frontend Angular (client public PKCE)` |
| Client authentication | **Off** (client public) |
| Standard flow | **On** |
| Direct access grants | **Off** |
| Implicit flow | **Off** |
| Valid redirect URIs | `http://localhost:4200/*` |
| Valid post logout redirect URIs | `http://localhost:4200/*` |
| Web origins | `+` |
| Advanced → Proof Key for Code Exchange Code Challenge Method | **S256** (`pkce.code.challenge.method`) |

> Le client public n'a **pas de secret** : le code d'autorisation est protégé par **PKCE S256**
> (`keycloak-js` génère un `code_verifier` et envoie le `code_challenge`). `directAccessGrantsEnabled=false`
> empêche le vol de mot de passe par un client public.

### 5.6 Étape 6 — Créer des utilisateurs

**Users → Add user** (répéter pour chaque utilisateur) :

| Username | First name | Last name | Email | Email verified | Groups / Roles |
|---|---|---|---|---|---|
| `admin` | Admin | ENSET | `admin@enset.ma` | On | `ADMIN`, `USER` |
| `user` | Utilisateur | Standard | `user@enset.ma` | On | `USER` |

Après création de chaque utilisateur : onglet **Credentials → Set password** :
- `admin` : mot de passe **`admin`** ; `user` : mot de passe **`user`** ;
- **Temporary = Off** (credential non temporaire — sinon Keycloak demanderait un changement de mot de passe
  à la première connexion et le *password grant* échouerait avec `invalid_grant: Account is not fully set up`).

Dans `realm-export.json`, les mots de passe sont stockés **hachés** (PBKDF2-SHA256, format d'export standard
Keycloak 19) ; l'import recrée les comptes avec les mots de passe `admin` / `user`.

### 5.7 Étape 7 — Créer des rôles

**Realm roles → Create role** :

| Role name | Description | Type |
|---|---|---|
| `ADMIN` | Administrateur : lecture + création / modification / suppression des ressources | Realm role |
| `USER` | Utilisateur standard : lecture seule des ressources | Realm role |
| `CLIENT` | Client / service : accès machine-to-machine (`client_credentials`) | Realm role |

> Ne pas confondre avec les rôles de **client** (ex. `view-profile` du client `account`) : nos rôles sont
> des **rôles de realm**, placés dans le claim `realm_access.roles` du JWT.

### 5.8 Étape 8 — Affecter les rôles aux utilisateurs

- **Users → admin → Role mapping → Assign role** : cocher **`ADMIN`** et **`USER`**
  (filtre *Filter by realm roles*), puis **Assign**.
- **Users → user → Role mapping → Assign role** : cocher **`USER`**, puis **Assign**.
- **Clients → enset-client → Service accounts roles → Assign role** : cocher **`CLIENT`**
  (compte `service-account-enset-client`).

Résultat visible dans les jetons :

| Compte | Rôles dans `realm_access.roles` |
|---|---|
| `admin` (mot de passe) | `["ADMIN", "USER"]` |
| `user` (mot de passe) | `["USER"]` |
| `service-account-enset-client` (`client_credentials`) | `["CLIENT"]` |

### 5.9 Étape 9 — Tester avec Postman

#### a) Importer la collection

1. Ouvrir Postman → **Import** → sélectionner `postman/Keycloak-AP-N5.postman_collection.json`.
2. Ouvrir la collection **AP N5 - Keycloak (enset-realm)** → onglet **Variables** : les variables sont
   déjà pré-remplies :

| Variable | Valeur par défaut | Rôle |
|---|---|---|
| `keycloakUrl` | `http://localhost:8180` | URL de base Keycloak |
| `realm` | `enset-realm` | Realm cible |
| `clientId` | `enset-client` | Client confidentiel |
| `clientSecret` | `enset-secret` | Secret du client |
| `username` / `password` | `user` / `user` | Compte utilisé pour le password grant (mettre `admin`/`admin` pour tester l'admin) |
| `gatewayUrl` | `http://localhost:8080` | URL de la passerelle (partie 2) |
| `access_token`, `refresh_token`, `id_token` | *(vides)* | Renseignées par les scripts de test |
| `admin_access_token`, `service_account_token`, `created_customer_id`... | *(vides)* | Renseignées par les scripts |

3. Ouvrir la **console Postman** : *View → Show Postman Console* (les scripts y affichent les JWT décodés).
4. Exécuter les requêtes **dans l'ordre** (ou utiliser le *Collection Runner* qui les enchaîne) :

| # | Requête | Méthode / URL | Vérifications du script |
|---|---|---|---|
| 1 | Token - Password grant (user) | `POST {{keycloakUrl}}/realms/{{realm}}/protocol/openid-connect/token` (form : `grant_type=password`, `client_id`, `client_secret`, `username`, `password`, `scope=openid profile email`) | 200 ; présence de `access_token`, `refresh_token`, `id_token` ; stockage des jetons ; décodage des 3 JWT (header + payload) affiché dans la console ; `alg=RS256`, `kid` ; `exp > iat` ; `exp - iat = expires_in` ; `iss`, `azp`, `preferred_username`, `typ=Bearer` ; `realm_access.roles` contient `USER` ; refresh token `typ=Refresh`, même `sid`, `exp - iat = refresh_expires_in` |
| 1b | Token - Password grant (admin) | idem avec `username=admin&password=admin` | 200 ; stockage dans `admin_access_token` ; `preferred_username=admin` ; rôles `ADMIN` et `USER` |
| 2 | Token - Refresh token | `POST .../token` (form : `grant_type=refresh_token`, `client_id`, `client_secret`, `refresh_token`) | 200 ; nouvel `access_token` différent de l'ancien ; remplacement des jetons stockés ; nouveau JWT valide (`exp > iat`, `iss`, `azp`, `USER`) ; refresh token `typ=Refresh` ; `refresh_expires_in > 0` |
| 3 | Token - Client credentials | `POST .../token` (form : `grant_type=client_credentials`, `client_id`, `client_secret`) | 200 ; `access_token` présent ; **pas** de `refresh_token` ni d'`id_token` ; `azp=enset-client`, `preferred_username=service-account-enset-client`, `clientId=enset-client`, `realm_access.roles` contient `CLIENT` ; stockage dans `service_account_token` |
| 4 | Analyser Access Token (décodage JWT) | `GET {{keycloakUrl}}/realms/{{realm}}/.well-known/openid-configuration` | Pre-request : décode `{{access_token}}` (Base64URL → JSON), stocke `jwt_header` / `jwt_payload`, affiche header + payload + signature tronquée dans la console. Tests : cohérence du document OIDC (`issuer`, `token_endpoint`, `jwks_uri`, `userinfo_endpoint`, `introspection_endpoint`) avec le JWT (`iss`), header `RS256`/`kid`, claims `azp`, `sub`, `preferred_username`, `realm_access.roles`, `exp > iat`, `exp - iat = expires_in` |
| 5 | UserInfo | `GET {{keycloakUrl}}/realms/{{realm}}/protocol/openid-connect/userinfo` avec `Authorization: Bearer {{access_token}}` | 200 ; `sub`, `preferred_username` = utilisateur connecté, `email_verified=true` ; `sub` identique au claim `sub` de l'access token |
| 6 | Introspect token (actif) | `POST {{keycloakUrl}}/realms/{{realm}}/protocol/openid-connect/token/introspect` (form : `token`, `client_id`, `client_secret`) | 200 ; `active=true` ; `typ=Bearer` ; `azp` / `client_id` = `enset-client` ; `username` ; `realm_access.roles` contient `USER` |
| 6b | Introspect token (invalide) | idem avec un faux jeton | `active=false` |
| 7 | Gateway - GET `/api/customers` (Bearer USER) | `GET {{gatewayUrl}}/api/customers` + `Authorization: Bearer {{access_token}}` | 200 ; liste de clients `{id, name, email}` |
| 7b | Gateway - GET `/api/products` (Bearer USER) | `GET {{gatewayUrl}}/api/products` | 200 ; liste de produits `{id, name, price, quantity}` |
| 7c | Gateway - GET `/api/customers` sans jeton | sans header `Authorization` | **401 Unauthorized** + `WWW-Authenticate: Bearer` |
| 7d | Gateway - GET `/api/customers` avec token CLIENT | `Authorization: Bearer {{service_account_token}}` | **403 Forbidden** (rôle `CLIENT` non autorisé) |
| 7e | Gateway - POST `/api/customers` avec token USER | corps JSON valide, `Authorization: Bearer {{access_token}}` | **403 Forbidden** (`ADMIN` requis) |
| 7f | Gateway - POST `/api/customers` avec token ADMIN | corps JSON valide, `Authorization: Bearer {{admin_access_token}}` | **201 Created** + header `Location` ; stocke `created_customer_id` |
| 7g | Gateway - DELETE `/api/customers/{id}` avec token ADMIN | `Authorization: Bearer {{admin_access_token}}` | **204 No Content** |
| 7h | Gateway - GET `/api/customers/me` (ADMIN) | `Authorization: Bearer {{admin_access_token}}` | 200 ; `username=admin` ; autorités `ROLE_ADMIN`, `ROLE_USER`, `SCOPE_*` |

> **Validation réelle** : la collection a été exécutée avec **Newman** contre Keycloak 19.0.3 et la stack
> complète : **16 requêtes, 45 assertions, 0 échec** (voir [§ 6.13](#613-validation-end-to-end-effectuée)).

#### b) Anatomie des JWT émis par Keycloak 19

Un JWT comporte trois parties séparées par des points : `header.payload.signature`, encodées en
**Base64URL**. Exemple réel de payload d'*access token* pour `user` :

```json
{
  "exp": 1797532744,
  "iat": 1797532444,
  "jti": "45f99570-1726-441c-9fc0-8b2807992149",
  "iss": "http://localhost:8180/realms/enset-realm",
  "sub": "22222222-2222-4222-8222-222222222222",
  "typ": "Bearer",
  "azp": "enset-client",
  "session_state": "e46aafee-2d0e-4126-8c81-7b1b8159def3",
  "acr": "1",
  "allowed-origins": ["http://localhost:8080", "http://localhost:4200"],
  "realm_access": { "roles": ["USER"] },
  "scope": "openid email profile",
  "sid": "e46aafee-2d0e-4126-8c81-7b1b8159def3",
  "email_verified": true,
  "name": "Utilisateur Standard",
  "preferred_username": "user",
  "given_name": "Utilisateur",
  "family_name": "Standard",
  "email": "user@enset.ma"
}
```

Pour `admin` : `"realm_access": { "roles": ["ADMIN", "USER"] }` et `"preferred_username": "admin"`.
Pour `client_credentials` :

```json
{
  "iss": "http://localhost:8180/realms/enset-realm",
  "sub": "33333333-3333-4333-8333-333333333333",
  "typ": "Bearer",
  "azp": "enset-client",
  "realm_access": { "roles": ["CLIENT"] },
  "scope": "email profile",
  "clientId": "enset-client",
  "clientHost": "127.0.0.1",
  "preferred_username": "service-account-enset-client",
  "clientAddress": "127.0.0.1"
}
```

Pour le *refresh token* :

```json
{
  "exp": 1797534244,
  "iat": 1797532444,
  "jti": "a875ca1a-ef92-4ec1-b3ea-7082c3ed4566",
  "iss": "http://localhost:8180/realms/enset-realm",
  "aud": "http://localhost:8180/realms/enset-realm",
  "sub": "22222222-2222-4222-8222-222222222222",
  "typ": "Refresh",
  "azp": "enset-client",
  "session_state": "e46aafee-2d0e-4126-8c81-7b1b8159def3",
  "scope": "openid email profile",
  "sid": "e46aafee-2d0e-4126-8c81-7b1b8159def3"
}
```

**Header** (commun, algorithme RS256) :

```json
{ "alg": "RS256", "typ": "JWT", "kid": "uXlAnRLRvYatbEIHRCPw5T39zIxS5cWBzIMMTxvpyi0" }
```

| Claim | Signification |
|---|---|
| `alg`, `typ`, `kid` (header) | Algorithme de signature (RS256), type, identifiant de la clé publique utilisée (à retrouver dans le JWK Set `/protocol/openid-connect/certs`) |
| `iss` | Émetteur : `http://localhost:8180/realms/enset-realm` (validé par les microservices via `issuer-uri`) |
| `sub` | Identifiant unique de l'utilisateur (UUID) ou du compte de service |
| `aud` | Audience (présent dans le refresh token : URL du realm) |
| `azp` / `clientId` | Client à l'origine de l'émission (`enset-client`) |
| `iat` / `exp` | Dates d'émission et d'expiration (epoch secondes) ; `exp - iat` = `Access Token Lifespan` (300 s par défaut) |
| `jti` | Identifiant unique du jeton |
| `typ` | `Bearer` pour l'access token, `Refresh` pour le refresh token, `ID` pour l'ID token |
| `preferred_username`, `name`, `given_name`, `family_name`, `email`, `email_verified` | Identité de l'utilisateur (scopes `profile` et `email`) |
| `realm_access.roles` | **Rôles de realm** : `ADMIN`, `USER`, `CLIENT` — exploités par `JwtAuthConverter` |
| `scope` | Scopes OAuth2 accordés (`openid email profile`) |
| `sid` / `session_state` | Identifiant de session SSO (commun à l'access token et au refresh token) |
| `allowed-origins` | Origines CORS autorisées (issues des *Web origins* du client) |

**Différences entre les trois jetons** :

| Jeton | Rôle | Durée de vie | Utilisation |
|---|---|---|---|
| **Access Token** | Prouver l'identité et les droits auprès des API (resource servers). Signé **RS256** (vérifiable hors ligne avec la clé publique du JWK Set). | `accessTokenLifespan` (5 min par défaut) | Header `Authorization: Bearer <access_token>` |
| **Refresh Token** | Obtenir un nouvel access token sans redemander le mot de passe. Jeton opaque pour les API (ne pas l'envoyer aux microservices). | `ssoSessionIdleTimeout` (30 min d'inactivité par défaut), plafonné par `ssoSessionMaxLifespan` | `grant_type=refresh_token` auprès de Keycloak uniquement |
| **ID Token** | Prouver l'authentification de l'utilisateur au **client** (OIDC). | comme l'access token | Lu par l'application cliente (Angular), jamais envoyé comme Bearer aux API |

#### c) Refresh token (`grant_type=refresh_token`)

```bash
curl -s -X POST http://localhost:8180/realms/enset-realm/protocol/openid-connect/token \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "grant_type=refresh_token&client_id=enset-client&client_secret=enset-secret&refresh_token=$REFRESH_TOKEN"
```

La réponse contient un **nouveau** `access_token` et un **nouveau** `refresh_token` (la session SSO est
prolongée tant que `ssoSessionIdleTimeout` et `ssoSessionMaxLifespan` ne sont pas dépassés). La requête
Postman **2** met à jour les variables `access_token` / `refresh_token` pour les requêtes suivantes.

#### d) Client ID + Client Secret (`grant_type=client_credentials`)

```bash
curl -s -X POST http://localhost:8180/realms/enset-realm/protocol/openid-connect/token \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "grant_type=client_credentials&client_id=enset-client&client_secret=enset-secret"
```

Pas de `refresh_token` ni d'`id_token` : le jeton représente le **compte de service**
`service-account-enset-client` (rôle `CLIENT`). C'est le flux des échanges machine-to-machine.
Erreur typique : `unauthorized_client` si **Service accounts roles** n'est pas activé sur le client, ou
`invalid_client` si le secret est erroné / `Client authentication` désactivé.

#### e) Changer les paramètres des jetons

Voir le guide détaillé **`keycloak/realm-settings.md`** : chemin dans la console
(**Realm settings → Tokens**), tableau des paramètres (`Access Token Lifespan`, `SSO Session Idle`,
`SSO Session Max`, `Revoke Refresh Token`...), surcharge par client, modification dans
`realm-export.json`, API d'administration et vérification avec `curl`/Postman. En résumé :

1. **Realm settings → Tokens → Token Lifespans** : `Access Token Lifespan` = 5 min → p. ex. `60` s ;
   `SSO Session Idle` = 30 min → p. ex. `600` s ; **Save**.
2. Relancer la requête Postman **1** : `expires_in` vaut `60`, `refresh_expires_in` vaut `600`,
   `exp - iat = 60` dans l'access token et `exp - iat = 600` dans le refresh token.
3. Après expiration de l'access token, l'appel à la gateway renvoie **401** ; la requête **2** (refresh)
   fournit un nouveau couple valide tant que la session SSO n'a pas expiré.

### 5.10 Import et contenu de `keycloak/realm-export.json`

`realm-export.json` est un **export réel produit par Keycloak 19.0.3** (`"keycloakVersion": "19.0.3"`),
puis ré-importé avec succès dans une instance vierge (`--import-realm`). Il est importable :

- automatiquement : `command: start-dev --import-realm` + fichier monté dans `/opt/keycloak/data/import` ;
- manuellement : console → menu realm → **Create realm** → **Browse** → sélectionner `realm-export.json`
  → **Create** (ou **Realm settings → Action → Partial import**).

Éléments clés à vérifier après import (console → realm `enset-realm`) :

| Élément | Valeur attendue |
|---|---|
| Realm | `enset-realm`, `enabled: true` |
| Realm roles | `ADMIN`, `USER`, `CLIENT` |
| Users | `admin` (rôles `ADMIN`, `USER`), `user` (rôle `USER`), `service-account-enset-client` (rôle `CLIENT`) |
| Client `enset-client` | `publicClient: false`, `secret: "enset-secret"`, `directAccessGrantsEnabled: true`, `serviceAccountsEnabled: true`, `standardFlowEnabled: true`, `redirectUris: ["http://localhost:8080/*", "http://localhost:4200/*"]`, `webOrigins: ["+"]` |
| Client `enset-frontend` | `publicClient: true`, `standardFlowEnabled: true`, `directAccessGrantsEnabled: false`, `implicitFlowEnabled: false`, `redirectUris: ["http://localhost:4200/*"]`, `webOrigins: ["+"]`, attribut `pkce.code.challenge.method: "S256"`, `post.logout.redirect.uris: "http://localhost:4200/*"` |
| Durées | `accessTokenLifespan: 300`, `ssoSessionIdleTimeout: 1800`, `ssoSessionMaxLifespan: 36000` |

> Les mots de passe des utilisateurs sont hachés dans l'export (PBKDF2-SHA256, sel aléatoire). Les
> identifiants de connexion restent `admin`/`admin` et `user`/`user`. Le secret `enset-secret` et les
> comptes de démonstration sont à remplacer en production.

### 5.11 `requests.http` (VS Code REST Client / IntelliJ HTTP Client)

Le fichier `requests.http` à la racine contient les mêmes scénarios que Postman (requêtes 1 → 7j) avec
des scripts `> {% ... %}` qui stockent `access_token`, `refresh_token`, `admin_access_token`,
`service_account_token` et `created_customer_id` dans des variables globales, puis les réutilisent
(`Authorization: Bearer {{access_token}}`). Ouvrir le fichier dans VS Code avec l'extension *REST Client*
et cliquer sur *Send Request* au-dessus de chaque requête, dans l'ordre.

---

## 6. Partie 2 — Sécurisation de l'architecture microservices

### 6.1 Architecture

```
                         ┌──────────────────────────────┐
                         │   Navigateur (Angular 21)    │
                         │   http://localhost:4200      │
                         │   keycloak-js (PKCE S256)    │
                         └───────┬──────────────┬───────┘
                                 │              │
              (1) OIDC Auth Code │              │ (3) API REST + Authorization: Bearer <access_token>
                  + PKCE S256    │              │
                                 ▼              ▼
                 ┌──────────────────────┐   ┌───────────────────────────────────────────┐
                 │  Keycloak 19 (8180)  │   │  gateway-service (8080) — Spring Cloud     │
                 │  realm enset-realm   │◄──┤  Gateway + Resource Server OAuth2          │
                 │  clients:            │(2)│  - vérifie le JWT via JWK Set Keycloak     │
                 │   enset-client       │JWK│  - CORS http://localhost:4200              │
                 │   enset-frontend     │   │  - routes statiques :                      │
                 └──────────▲───────────┘   │      /api/customers/** → lb://customer-... │
                            │               │      /api/products/**  → lb://inventory-.. │
                (4) login / │ token         └───────┬───────────────────────┬────────────┘
                    refresh │ (password,            │ lb://                 │ lb://
                    token)  │ refresh,        ┌─────▼──────────────┐  ┌─────▼──────────────┐
                            │ client_cred.)   │ customer-service   │  │ inventory-service  │
                 ┌──────────┴───────────┐    │ (8081) H2          │  │ (8082) H2          │
                 │ Postman / curl       │    │ JwtAuthConverter   │  │ JwtAuthConverter   │
                 └──────────────────────┘    │ USER/ADMIN (GET)   │  │ USER/ADMIN (GET)   │
                                             │ ADMIN (POST/PUT/D) │  │ ADMIN (POST/PUT/D) │
                                             └─────────▲──────────┘  └─────────▲──────────┘
                                                       │ enregistrement / découverte
                                             ┌─────────┴───────────────────────┴──────────┐
                                             │ discovery-service (8761) — Eureka Server   │
                                             └────────────────────────────────────────────┘
```

### 6.2 Ports et modules

| Module | Port | Rôle | Dépendances principales |
|---|---|---|---|
| `discovery-service` | **8761** | Serveur Eureka (`@EnableEurekaServer`) | `spring-cloud-starter-netflix-eureka-server` |
| `gateway-service` | **8080** | Passerelle API réactive + **resource server OAuth2** | `spring-cloud-starter-gateway`, `spring-cloud-starter-netflix-eureka-client`, `spring-boot-starter-oauth2-resource-server`, `spring-boot-starter-security`, `springdoc-openapi-starter-webflux-ui` |
| `customer-service` | **8081** | CRUD `/api/customers` (H2) — resource server OAuth2 | `web`, `data-jpa`, `security`, `oauth2-resource-server`, `eureka-client`, `h2`, `validation`, `actuator`, `springdoc-openapi-starter-webmvc-ui`, `lombok` |
| `inventory-service` | **8082** | CRUD `/api/products` (H2) — resource server OAuth2 | idem |
| `frontend` | **4200** | SPA Angular 21 sécurisée (`keycloak-js`) | `@angular/*` 21.2, `keycloak-js` 19.0.3 |
| Keycloak | **8180** → 8080 | Serveur d'autorisation OIDC | `quay.io/keycloak/keycloak:19.0.3` |

Tous les `pom.xml` des modules Maven sont **indépendants** (pas de parent multi-modules) et utilisent
`spring-boot-starter-parent:3.4.5`, `<java.version>17</java.version>` et le BOM
`spring-cloud-dependencies:2024.0.1`.

### 6.3 Flux d'authentification Angular (Authorization Code + PKCE S256)

1. Au démarrage, `provideAppInitializer(() => inject(KeycloakService).init())` exécute
   `keycloak.init({ onLoad: 'check-sso', silentCheckSsoRedirectUri: '/assets/silent-check-sso.html',
   pkceMethod: 'S256', checkLoginIframe: false, flow: 'standard' })`.
   - Si une session Keycloak existe, l'iframe silencieuse renvoie le code d'autorisation et l'utilisateur
     est reconnecté sans redirection visible.
   - Sinon l'application reste en mode « non connecté ».
2. L'utilisateur clique sur **Se connecter** (ou accède à `/customers` / `/products`, protégés par
   `authGuard`) : `keycloak.login({ redirectUri })` redirige le navigateur vers
   `http://localhost:8180/realms/enset-realm/protocol/openid-connect/auth?client_id=enset-frontend&response_type=code&...&code_challenge=...&code_challenge_method=S256`.
3. L'utilisateur s'authentifie (`user/user` ou `admin/admin`). Keycloak renvoie un **code d'autorisation**
   sur `http://localhost:4200/...`.
4. `keycloak-js` échange le code + le `code_verifier` contre des jetons (endpoint `token`), stocke
   `access_token` / `refresh_token` / `id_token` et expose `tokenParsed` (dont `realm_access.roles`).
5. `KeycloakService` met à jour ses **signaux** : `authenticated`, `username`, `email`, `roles`,
   `isAdmin`, `tokenExpiration`. La navbar affiche le nom d'utilisateur et les badges de rôles.
6. Avant chaque appel API, l'intercepteur appelle `updateToken(30)` (rafraîchissement silencieux si le
   jeton expire dans moins de 30 s), puis ajoute `Authorization: Bearer <access_token>`.
7. **Se déconnecter** appelle `keycloak.logout({ redirectUri: 'http://localhost:4200/' })` : déconnexion
   de la session SSO Keycloak puis retour sur l'accueil.

### 6.4 Flux d'un appel API sécurisé

1. Angular appelle `GET http://localhost:8080/api/customers` (via `CustomerService`) ; l'intercepteur
   ajoute `Authorization: Bearer <access_token>`.
2. `gateway-service` (resource server OAuth2) vérifie la signature RS256 du JWT avec les clés publiques
   du JWK Set Keycloak (`/realms/enset-realm/protocol/openid-connect/certs`), ainsi que `exp`.
   - Sans jeton ou jeton invalide/expiré → **401 Unauthorized** (`WWW-Authenticate: Bearer`).
   - Jeton valide → la requête est routée vers `lb://customer-service` (résolution via Eureka) en
     relayant le header `Authorization`.
3. `customer-service` revalide le JWT (signature, expiration, **émetteur** `iss` via `issuer-uri`),
   puis `JwtAuthConverter` construit le `JwtAuthenticationToken` :
   - rôles `realm_access.roles` → autorités `ROLE_ADMIN`, `ROLE_USER` (préfixe `ROLE_` ajouté sans
     doublon) ; les scopes donnent aussi `SCOPE_openid`, `SCOPE_profile`, `SCOPE_email` ;
   - nom du principal = claim `preferred_username` (sinon `sub`).
4. `SecurityConfig` applique les règles : `GET /api/customers/**` → `hasAnyRole("USER","ADMIN")` ;
   `POST/PUT/DELETE` → `hasRole("ADMIN")`. Un jeton valide sans le bon rôle → **403 Forbidden**.
5. La réponse JSON est renvoyée par la gateway au navigateur.

Exemple réel (endpoint de diagnostic `GET /api/customers/me`) :

```json
{
  "username": "admin",
  "authorities": ["ROLE_ADMIN", "ROLE_USER", "SCOPE_email", "SCOPE_openid", "SCOPE_profile"],
  "authenticated": true
}
```

### 6.5 `gateway-service` (8080)

- **`SecurityConfig`** (`@EnableWebFluxSecurity`) :
  - `csrf` désactivé, `httpBasic` / `formLogin` / `logout` désactivés, `cors` activé ;
  - `authorizeExchange` : `OPTIONS /**`, `/actuator/health`, `/actuator/info`, `/auth/**`,
    `/v3/api-docs/**`, `/swagger-ui/**`, `/swagger-ui.html`, `/webjars/**` → `permitAll()` ;
    tout le reste (`/api/**`) → `authenticated()` ;
  - `oauth2ResourceServer(o -> o.jwt(withDefaults()))`.
- **`ReactiveJwtDecoder`** : `NimbusReactiveJwtDecoder.withJwkSetUri(jwkSetUri).build()` avec
  `jwk-set-uri` = `${JWK_SET_URI:http://localhost:8180/realms/enset-realm/protocol/openid-connect/certs}`.
- **CORS** : `CorsConfigurationSource` réactive autorisant `http://localhost:4200` (méthodes `GET, POST,
  PUT, DELETE, PATCH, OPTIONS`, header `Authorization`...).
- **Routes statiques** (`application.properties`) :
  ```properties
  spring.cloud.gateway.routes[0].id=customer-service
  spring.cloud.gateway.routes[0].uri=lb://customer-service
  spring.cloud.gateway.routes[0].predicates[0]=Path=/api/customers/**
  spring.cloud.gateway.routes[1].id=inventory-service
  spring.cloud.gateway.routes[1].uri=lb://inventory-service
  spring.cloud.gateway.routes[1].predicates[0]=Path=/api/products/**
  ```
- **Dédoublonnage CORS** : filtre par défaut
  `DedupeResponseHeader=Access-Control-Allow-Origin Access-Control-Allow-Credentials, RETAIN_FIRST` —
  la gateway et les microservices ajoutent tous les deux les headers CORS ; sans ce filtre le navigateur
  recevrait deux headers `Access-Control-Allow-Origin` et refuserait la réponse.
- **SpringDoc WebFlux** : `/swagger-ui.html` et `/v3/api-docs` ouverts.

### 6.6 `customer-service` (8081) et `inventory-service` (8082)

- **Entités / API** :
  - `Customer(id, name, email)` — validation `@NotBlank`, `@Size(2..100)`, `@Email` ;
    `GET/POST/PUT/DELETE /api/customers`, `GET /api/customers/me` ; données initiales : 3 clients.
  - `Product(id, name, price, quantity)` — validation `@NotBlank`, `@Size(2..100)`,
    `@NotNull @DecimalMin("0.0")` sur `price`, `@PositiveOrZero` sur `quantity` ;
    `GET/POST/PUT/DELETE /api/products`, `GET /api/products/me` ; données initiales : 4 produits.
  - Codes HTTP : `201 Created` + `Location` (POST), `200` (GET/PUT), `204` (DELETE), `400` avec
    `fieldErrors` (validation), `404` (`CustomerNotFoundException`/`ProductNotFoundException` gérée par
    `@RestControllerAdvice`).
- **`JwtAuthConverter`** (`Converter<Jwt, AbstractAuthenticationToken>`) :
  - lit `realm_access.roles` ; convertit chaque rôle en `ROLE_<role>` (si le rôle commence déjà par
    `ROLE_`, il n'est pas préfixé une seconde fois) ; ignore les valeurs non textuelles ;
  - conserve les autorités `SCOPE_*` issues du convertisseur par défaut ;
  - principal = `preferred_username`, à défaut `sub` ;
  - retourne `new JwtAuthenticationToken(jwt, authorities, principalName)`.
- **`SecurityConfig`** (Spring Security 6.4, DSL lambda) :
  ```java
  http
    .csrf(AbstractHttpConfigurer::disable)
    .cors(Customizer.withDefaults())
    .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
    .authorizeHttpRequests(auth -> auth
        .requestMatchers("/actuator/health", "/actuator/info").permitAll()
        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
        .requestMatchers(HttpMethod.GET, "/api/customers/**").hasAnyRole("USER", "ADMIN")
        .requestMatchers(HttpMethod.POST, "/api/customers/**").hasRole("ADMIN")
        .requestMatchers(HttpMethod.PUT, "/api/customers/**").hasRole("ADMIN")
        .requestMatchers(HttpMethod.DELETE, "/api/customers/**").hasRole("ADMIN")
        .anyRequest().authenticated())
    .oauth2ResourceServer(oauth2 -> oauth2
        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthConverter)));
  ```
  (`inventory-service` : mêmes règles avec `/api/products/**`.)
  Bean `CorsConfigurationSource` autorisant `http://localhost:4200`.
- **Configuration OAuth2** (`application.properties`) :
  ```properties
  spring.security.oauth2.resourceserver.jwt.issuer-uri=${KEYCLOAK_ISSUER_URI:http://localhost:8180/realms/enset-realm}
  spring.security.oauth2.resourceserver.jwt.jwk-set-uri=${KEYCLOAK_JWK_SET_URI:http://localhost:8180/realms/enset-realm/protocol/openid-connect/certs}
  ```
  Spring Boot 3.4 utilise le `jwk-set-uri` pour télécharger les clés et **l'`issuer-uri` pour valider le
  claim `iss`**. En Docker, l'`issuer-uri` reste `http://localhost:8180/...` (valeur vue par le navigateur)
  tandis que le `jwk-set-uri` devient `http://keycloak:8080/...` (réseau interne Docker).

### 6.7 Frontend Angular (`secure-ecom/frontend`)

- **Angular 21** standalone, signals, nouveau control flow `@if` / `@for`, formulaires template-driven
  (`FormsModule`), lazy loading des pages Clients/Produits, styles CSS maison (aucune dépendance externe).
- **`KeycloakService`** (`core/services/keycloak.service.ts`) :
  - `new Keycloak({ url: 'http://localhost:8180', realm: 'enset-realm', clientId: 'enset-frontend' })` ;
  - `init()` : `check-sso` + `silentCheckSsoRedirectUri` + `pkceMethod: 'S256'` + `checkLoginIframe: false` ;
    en cas de Keycloak injoignable, l'application démarre quand même et affiche un message d'erreur ;
  - `login(redirectPath?)`, `logout()`, `getValidToken(minValidity=30)` (`updateToken`), `hasRole(role)` ;
  - état exposé par signaux : `authenticated`, `username`, `email`, `roles` (rôles métier filtrés),
    `isAdmin`, `tokenExpiration`, `error` ;
  - callbacks `onTokenExpired`, `onAuthRefreshSuccess`, `onAuthLogout`, `onAuthRefreshError`.
- **`authInterceptor`** (`core/interceptors/auth.interceptor.ts`) : intercepteur fonctionnel
  `HttpInterceptorFn` ; pour toute URL commençant par `environment.apiUrl` (`http://localhost:8080`), il
  obtient un jeton valide via `getValidToken()` puis clone la requête avec
  `Authorization: Bearer <token>`.
- **`authGuard`** (`core/guards/auth.guard.ts`) : protège `/customers` et `/products` ; redirige vers
  Keycloak en mémorisant la page demandée (`redirectUri`).
- **Pages** :
  - **Accueil** : présentation, carte « Session en cours » (utilisateur, e-mail, rôles, expiration),
    parcours d'une requête, matrice des autorisations, comptes de démonstration, ports ;
  - **Clients** : tableau (id, nom, email) chargé via `GET /api/customers` ; pour `ADMIN` :
    formulaire d'ajout (`POST`) et bouton Supprimer (`DELETE`, confirmation) ; pour `USER` : bandeau
    « lecture seule » ;
  - **Produits** : tableau (id, produit, prix, quantité avec badge « stock faible » < 10) via
    `GET /api/products` ; ajout/suppression réservés à `ADMIN`.
- **Environnement** (`src/environments/environment.ts`) :
  ```ts
  export const environment = {
    production: false,
    keycloak: { url: 'http://localhost:8180', realm: 'enset-realm', clientId: 'enset-frontend' },
    apiUrl: 'http://localhost:8080',
  } as const;
  ```
- **Build** : `npm run build` → sortie `dist/frontend/browser` (vérifié, exit 0, sans avertissement).
- Détails dans `secure-ecom/frontend/README.md`.

### 6.8 Contrat d'API et matrice des autorisations

| Endpoint | Méthode | Rôles requis | Réponse |
|---|---|---|---|
| `http://localhost:8080/api/customers` | `GET` | `USER` ou `ADMIN` | `200` liste de clients |
| `http://localhost:8080/api/customers/{id}` | `GET` | `USER` ou `ADMIN` | `200` / `404` |
| `http://localhost:8080/api/customers/me` | `GET` | `USER` ou `ADMIN` | `200` identité + autorités |
| `http://localhost:8080/api/customers` | `POST` | `ADMIN` | `201` + `Location` / `400` / `403` |
| `http://localhost:8080/api/customers/{id}` | `PUT` | `ADMIN` | `200` / `404` / `403` |
| `http://localhost:8080/api/customers/{id}` | `DELETE` | `ADMIN` | `204` / `404` / `403` |
| `http://localhost:8080/api/products` | `GET` | `USER` ou `ADMIN` | `200` liste de produits |
| `http://localhost:8080/api/products/{id}` | `GET` | `USER` ou `ADMIN` | `200` / `404` |
| `http://localhost:8080/api/products/me` | `GET` | `USER` ou `ADMIN` | `200` identité + autorités |
| `http://localhost:8080/api/products` | `POST` | `ADMIN` | `201` + `Location` / `400` / `403` |
| `http://localhost:8080/api/products/{id}` | `PUT` | `ADMIN` | `200` / `404` / `403` |
| `http://localhost:8080/api/products/{id}` | `DELETE` | `ADMIN` | `204` / `404` / `403` |

Accès directs (diagnostic) : `http://localhost:8081/api/customers`, `http://localhost:8082/api/products`.

| Ressource | URL | Accès |
|---|---|---|
| Health gateway | `http://localhost:8080/actuator/health` | public |
| Health customer / inventory | `http://localhost:8081/actuator/health`, `http://localhost:8082/actuator/health` | public |
| Swagger gateway | `http://localhost:8080/swagger-ui.html` | public |
| Swagger customer | `http://localhost:8081/swagger-ui.html` | public |
| Swagger inventory | `http://localhost:8082/swagger-ui.html` | public |
| Eureka dashboard | `http://localhost:8761` | public (dev) |
| Keycloak admin | `http://localhost:8180/admin` | `admin` / `admin` |
| Frontend | `http://localhost:4200` | login Keycloak |

### 6.9 Lancement local (pas à pas)

Ordre conseillé (5 terminaux) :

```bash
# 0) Keycloak 19 (Docker) — ou distribution ZIP, voir § 5.2
cd Activite-Pratique-N5-Keycloak-Security
docker compose up -d

# 1) Annuaire Eureka (8761)
cd secure-ecom/discovery-service && mvn spring-boot:run

# 2) Microservice clients (8081)
cd secure-ecom/customer-service && mvn spring-boot:run

# 3) Microservice produits (8082)
cd secure-ecom/inventory-service && mvn spring-boot:run

# 4) Passerelle (8080) — attendre ~30 s que les services soient enregistrés dans Eureka
cd secure-ecom/gateway-service && mvn spring-boot:run

# 5) Frontend Angular (4200)
cd secure-ecom/frontend && npm install && npm start
```

Ou avec les JAR déjà construits (`mvn -B -q -DskipTests package`) : `java -jar target/<module>-1.0.0.jar`.
Vérifier l'enregistrement dans Eureka : <http://localhost:8761> (applications `CUSTOMER-SERVICE`,
`INVENTORY-SERVICE`, `GATEWAY-SERVICE`).

> Les microservices appliquent `issuer-uri`/`jwk-set-uri` sur `http://localhost:8180` par défaut ;
> aucune variable d'environnement n'est nécessaire en local. Si le port 8180 ou 8080 est occupé par un
> autre projet, adaptez les URLs dans `application.properties` et `environment.ts`.

### 6.10 Tests avec `curl`

> Les exemples ci-dessous sont en syntaxe **bash / Git Bash / WSL**. En PowerShell, utilisez `curl.exe`
> et attention au quoting des corps JSON (préférez un fichier : `--data-binary "@body.json"`).

```bash
# --- 1) Obtenir les jetons ---
USER_TOKEN=$(curl -s -X POST http://localhost:8180/realms/enset-realm/protocol/openid-connect/token \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "grant_type=password&client_id=enset-client&client_secret=enset-secret&username=user&password=user&scope=openid profile email" | jq -r .access_token)

ADMIN_TOKEN=$(curl -s -X POST http://localhost:8180/realms/enset-realm/protocol/openid-connect/token \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "grant_type=password&client_id=enset-client&client_secret=enset-secret&username=admin&password=admin&scope=openid profile email" | jq -r .access_token)

CLIENT_TOKEN=$(curl -s -X POST http://localhost:8180/realms/enset-realm/protocol/openid-connect/token \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "grant_type=client_credentials&client_id=enset-client&client_secret=enset-secret" | jq -r .access_token)

# --- 2) Sans jeton : 401 ---
curl -i http://localhost:8080/api/customers

# --- 3) Lecture avec le rôle USER : 200 ---
curl -s http://localhost:8080/api/customers -H "Authorization: Bearer $USER_TOKEN" | jq
curl -s http://localhost:8080/api/products  -H "Authorization: Bearer $USER_TOKEN" | jq
curl -s http://localhost:8080/api/customers/me -H "Authorization: Bearer $USER_TOKEN" | jq

# --- 4) Jeton CLIENT (rôle CLIENT) : 403 ---
curl -i http://localhost:8080/api/customers -H "Authorization: Bearer $CLIENT_TOKEN"

# --- 5) Création avec USER : 403 ---
curl -i -X POST http://localhost:8080/api/customers \
  -H "Authorization: Bearer $USER_TOKEN" -H "Content-Type: application/json" \
  -d '{"name":"Refuse","email":"refuse@enset.ma"}'

# --- 6) Création avec ADMIN : 201 + Location ---
curl -i -X POST http://localhost:8080/api/customers \
  -H "Authorization: Bearer $ADMIN_TOKEN" -H "Content-Type: application/json" \
  -d '{"name":"Karim Alaoui","email":"karim.alaoui@enset.ma"}'

# --- 7) Mise à jour, lecture, suppression avec ADMIN : 200 puis 204 ---
curl -i -X PUT http://localhost:8080/api/customers/4 \
  -H "Authorization: Bearer $ADMIN_TOKEN" -H "Content-Type: application/json" \
  -d '{"name":"Karim Alaoui Modifie","email":"karim.alaoui@enset.ma"}'
curl -i -X DELETE http://localhost:8080/api/customers/4 -H "Authorization: Bearer $ADMIN_TOKEN"

# --- 8) Produits ---
curl -s -X POST http://localhost:8080/api/products \
  -H "Authorization: Bearer $ADMIN_TOKEN" -H "Content-Type: application/json" \
  -d '{"name":"Casque Bluetooth Sony","price":1299.50,"quantity":7}' | jq
curl -i -X POST http://localhost:8080/api/products \
  -H "Authorization: Bearer $USER_TOKEN" -H "Content-Type: application/json" \
  -d '{"name":"Refuse","price":10,"quantity":1}'          # 403

# --- 9) Jeton invalide : 401 ---
curl -i http://localhost:8080/api/customers -H "Authorization: Bearer faux.jeton.invalide"

# --- 10) CORS preflight (origine Angular) : 200 + Access-Control-Allow-Origin ---
curl -i -X OPTIONS http://localhost:8080/api/customers \
  -H "Origin: http://localhost:4200" \
  -H "Access-Control-Request-Method: GET" \
  -H "Access-Control-Request-Headers: authorization,content-type"

# --- 11) Endpoints publics ---
curl -s http://localhost:8080/actuator/health | jq
curl -s -o /dev/null -w "%{http_code}\n" http://localhost:8080/v3/api-docs
```

### 6.11 Swagger / Actuator

- Gateway : <http://localhost:8080/swagger-ui.html> (SpringDoc WebFlux), health : `/actuator/health`,
  routes : `/actuator/gateway/routes`.
- customer-service : <http://localhost:8081/swagger-ui.html>, `/v3/api-docs`, `/actuator/health`.
- inventory-service : <http://localhost:8082/swagger-ui.html>, `/v3/api-docs`, `/actuator/health`.
- Les endpoints `/v3/api-docs/**`, `/swagger-ui/**`, `/actuator/health` sont publics ; les appels
  « Try it out » vers les API protégées nécessitent un Bearer token (bouton *Authorize*).

### 6.12 Tests automatisés

Aucun test ne dépend de Keycloak, d'Eureka ou d'un conteneur : les tests sont unitaires ou des slices
Spring (`@WebMvcTest`, `@DataJpaTest`, `@SpringBootTest` avec Eureka désactivé et JWK factice).

| Module | Classe de test | Nb tests | Ce qui est vérifié |
|---|---|---|---|
| `discovery-service` | `DiscoveryServiceApplicationTests` | 1 | chargement du contexte Eureka (sans s'enregistrer) |
| `gateway-service` | `GatewaySecurityTests` | 6 | `/actuator/health` 200 ; `/api/customers` et `/api/products` 401 sans jeton ; jeton invalide 401 ; `/v3/api-docs` 200 ; `/auth/**` public (404 et non 401) |
| `customer-service` | `JwtAuthConverterTest` | 6 | `realm_access.roles` → `ROLE_*`, pas de double préfixe `ROLE_ROLE_`, principal `preferred_username`/`sub`, token sans rôles, valeurs non textuelles ignorées, scopes `SCOPE_*` |
| | `CustomerRestControllerTest` (`@WebMvcTest` + `SecurityConfig` réelle) | 17 | 401 sans jeton / jeton invalide, 200 GET pour USER et ADMIN, 403 pour CLIENT, CRUD complet (201/200/204), 403 POST/PUT/DELETE pour USER, 400 validation (`fieldErrors`), 404 inconnu, `/me` |
| | `CustomerServiceTest` (Mockito) | 8 | findAll, findById, exception, save (id ignoré), update, exception, delete, exception |
| | `CustomerRepositoryTest` (`@DataJpaTest` H2) | 3 | save/find, recherche par mot-clé insensible à la casse, `existsByEmail` |
| `inventory-service` | `JwtAuthConverterTest` | 6 | idem customer-service |
| | `ProductRestControllerTest` (`@WebMvcTest` + `SecurityConfig` réelle) | 17 | mêmes règles sur `/api/products`, validation prix/quantité, `/me` |
| | `ProductServiceTest` (Mockito) | 8 | CRUD + exceptions |
| | `ProductRepositoryTest` (`@DataJpaTest` H2) | 3 | save/find, recherche par mot-clé, suppression |

Total : **75 tests** (discovery 1 + gateway 6 + customer 34 + inventory 34), tous au vert.

Commandes exécutées dans **chaque** module Maven (`secure-ecom/<module>`) :

```bash
mvn -B -q -DskipTests package     # BUILD SUCCESS (exit 0)
mvn -B -q test                    # Tests run: ... Failures: 0, Errors: 0, Skipped: 0 (exit 0)
```

Résultats obtenus :

| Module | `mvn -B -q -DskipTests package` | `mvn -B -q test` | Détail tests |
|---|---|---|---|
| `discovery-service` | ✅ exit 0 | ✅ exit 0 | 1 test, 0 échec |
| `gateway-service` | ✅ exit 0 | ✅ exit 0 | 6 tests, 0 échec |
| `customer-service` | ✅ exit 0 | ✅ exit 0 | 34 tests, 0 échec |
| `inventory-service` | ✅ exit 0 | ✅ exit 0 | 34 tests, 0 échec |

Frontend : `npm run build` → **exit 0**, bundle initial 332,18 kB (92,38 kB transférés), chunks lazy
`customers` et `products`, aucun avertissement.

### 6.13 Validation end-to-end effectuée

En complément des tests automatisés, la chaîne complète a été validée en conditions réelles avec
**Keycloak 19.0.3** (distribution ZIP, `start-dev --http-port=8180 --import-realm` et le fichier
`keycloak/realm-export.json`), les 4 services Spring et Angular 21 :

1. **Import du realm** : `Imported realm enset-realm from file ...\data\import\realm-export.json` —
   connexions `admin/admin`, `user/user`, `client_credentials` (`enset-client` / `enset-secret`) OK.
2. **Appels API via la gateway** (avec une instance Eureka isolée pour éviter les collisions de ports
   avec d'autres projets lancés en parallèle sur la machine) :

   | Requête | Résultat observé |
   |---|---|
   | `GET /actuator/health` | `200` `{"status":"UP",...}` |
   | `GET /v3/api-docs` | `200` document OpenAPI 3.1 |
   | `GET /api/customers` sans jeton | `401` + `WWW-Authenticate: Bearer` |
   | `GET /api/customers` (USER) | `200` 3 clients initiaux |
   | `GET /api/customers/me` (USER) | `200` `username=user`, `authorities=[ROLE_USER, SCOPE_email, SCOPE_openid, SCOPE_profile]` |
   | `GET /api/customers` (CLIENT) | `403` |
   | `GET /api/customers` (jeton invalide) | `401` |
   | `POST /api/customers` (USER / CLIENT) | `403` |
   | `POST /api/customers` (ADMIN) | `201`, `Location: /api/customers/4`, corps `{"id":4,...}` |
   | `POST /api/customers` invalide (ADMIN) | `400` `{"status":400,"message":"Donnees invalides","fieldErrors":{...}}` |
   | `PUT /api/customers/4` (ADMIN) | `200` client modifié |
   | `GET /api/customers/999` (USER) | `404` `{"status":404,"message":"Client introuvable avec l'id 999",...}` |
   | `DELETE /api/customers/4` (ADMIN) | `204`, puis `GET` → `404` |
   | `GET /api/products` (USER) | `200` 4 produits initiaux |
   | `POST /api/products` (ADMIN) | `201` ; `POST` (USER) → `403` ; `PUT` → `200` ; `DELETE` → `204` |
   | `OPTIONS /api/customers` (Origin 4200) | `200` + `Access-Control-Allow-Origin: http://localhost:4200` |
   | `GET /api/customers` (Origin 4200) | `200` + **un seul** header `Access-Control-Allow-Origin` (dédoublonné) |

3. **Collection Postman via Newman** : `16 requests`, `16 test-scripts`, `11 prerequest-scripts`,
   **`45 assertions`, `0 failed`**, exit 0.
4. **Frontend Angular via Playwright (Chromium headless)** — 16 étapes, **16/16 PASS, 0 erreur console** :
   - accueil non connecté, puis clic sur *Clients* → redirection Keycloak avec
     `client_id=enset-frontend`, `response_type=code`, `code_challenge_method=S256` ;
   - connexion `user/user`, retour sur `/customers`, navbar `user` + badge `USER`, mode lecture seule
     (pas de formulaire ni de bouton Supprimer), 3 clients affichés, 4 produits affichés ;
   - déconnexion → retour accueil non authentifié ;
   - connexion `admin/admin` → badges `ADMIN` + `USER` ; ajout d'un client (POST 201) puis suppression
     (DELETE 204) ; ajout d'un produit (POST 201) puis suppression ; carte « Session en cours » ;
   - rechargement complet de `/customers` : session restaurée par `check-sso` silencieux.

---

## 7. Docker et stack complète

> ⚠️ Le daemon Docker n'était pas démarré sur la machine de rédaction : les fichiers ci-dessous sont
> fournis « prêts à l'emploi » mais **n'ont pas été exécutés**. La configuration Keycloak a en revanche
> été validée avec la même commande et le même fichier d'import sur une distribution locale.

### 7.1 `docker-compose.yml` — Keycloak seul (Partie 1)

```bash
docker compose up -d
docker compose logs -f keycloak
# Console : http://localhost:8180/admin  (admin / admin)
```

- Image `quay.io/keycloak/keycloak:19.0.3`, `command: start-dev --import-realm`, `ports: "8180:8080"`,
  `KEYCLOAK_ADMIN=admin`, `KEYCLOAK_ADMIN_PASSWORD=admin`.
- Volume : `./keycloak/realm-export.json:/opt/keycloak/data/import/realm-export.json:ro`.
- Pour créer le realm manuellement : remplacer `command: start-dev --import-realm` par
  `command: start-dev` et supprimer/commenter le volume d'import.

### 7.2 `docker-compose.full.yml` — stack complète (bonus)

```bash
docker compose -f docker-compose.full.yml up -d --build
docker compose -f docker-compose.full.yml ps
```

| Service Compose | Image / build | Port(s) | Variables d'environnement |
|---|---|---|---|
| `keycloak` | `quay.io/keycloak/keycloak:19.0.3` | `8180:8080` | `KEYCLOAK_ADMIN`, `KEYCLOAK_ADMIN_PASSWORD`, import `./keycloak/realm-export.json` |
| `discovery-service` | build `./secure-ecom/discovery-service` | `8761:8761` | `EUREKA_HOSTNAME=discovery-service` |
| `customer-service` | build `./secure-ecom/customer-service` | `8081:8081` | `EUREKA_URL=http://discovery-service:8761/eureka`, `KEYCLOAK_ISSUER_URI=http://localhost:8180/realms/enset-realm`, `KEYCLOAK_JWK_SET_URI=http://keycloak:8080/realms/enset-realm/protocol/openid-connect/certs` |
| `inventory-service` | build `./secure-ecom/inventory-service` | `8082:8082` | idem customer-service |
| `gateway-service` | build `./secure-ecom/gateway-service` | `8080:8080` | `EUREKA_URL`, `JWK_SET_URI=http://keycloak:8080/realms/enset-realm/protocol/openid-connect/certs` |
| `frontend` | build `./secure-ecom/frontend` (Node 24 → Nginx) | `4200:80` | configuration Angular compilée (Keycloak `localhost:8180`, gateway `localhost:8080`) |

**Point clé — URL Keycloak dans Docker** : les jetons portent `iss = http://localhost:8180/realms/enset-realm`
(URL du navigateur/Postman). Depuis les conteneurs, Keycloak est joignable via `http://keycloak:8080`.
C'est pourquoi les microservices séparent :

- `KEYCLOAK_ISSUER_URI` = `http://localhost:8180/realms/enset-realm` → validation du claim `iss` ;
- `KEYCLOAK_JWK_SET_URI` = `http://keycloak:8080/.../certs` → récupération des clés publiques.

La gateway n'utilise que `JWK_SET_URI` (pas de validation d'`iss` côté gateway).

**Dockerfiles** : build multi-étapes `maven:3.9-eclipse-temurin-17` → `eclipse-temurin:17-jre-alpine`
(pour les 4 services) et `node:24-bookworm-slim` → `nginx:1.27-alpine` (frontend, avec `nginx.conf`
SPA fallback `try_files $uri $uri/ /index.html`). Chaque Dockerfile compile le module avec
`mvn -B -q -DskipTests package` ; aucun JAR local n'est requis.

---

## 8. Dépannage

| Symptôme | Cause probable | Solution |
|---|---|---|
| `Port 8080 was already in use` au démarrage de la gateway | Keycloak démarré directement sur 8080 (sans le mapping 8180) ou autre service | Utiliser `docker-compose.yml` (mapping `8180:8080`) ou `kc.bat start-dev --http-port=8180` ; vérifier les ports avec `netstat -ano` |
| `invalid_grant` / `Account is not fully set up` au password grant | Mot de passe temporaire, action requise (ex. *Update password*, *Verify email*) | Users → Credentials : mot de passe avec **Temporary = Off** ; Required user actions vide ; Email verified = On |
| `invalid_client` / `unauthorized_client` | Mauvais `client_id`/`client_secret`, ou `Direct access grants` désactivé, ou `Client authentication` off | Vérifier `enset-client` (confidentiel, secret `enset-secret`, Direct access grants = On) |
| `{"error":"invalid_grant","error_description":"Invalid refresh token"}` | Refresh token expiré (SSO Session Idle dépassé), déjà utilisé avec rotation activée, ou session fermée | Relancer la requête 1 (password grant) ; augmenter `SSO Session Idle` si besoin (`keycloak/realm-settings.md`) |
| Réponse **401** de la gateway avec un jeton valide dans Postman | Jeton expiré (5 min par défaut), horloge décalée, `iss` non conforme, JWK Set inaccessible | Regénérer le jeton ; vérifier `iss = http://localhost:8180/realms/enset-realm` ; vérifier les logs gateway (`invalid_token`, `Jwt expired at ...`, `An error occurred while attempting to decode the Jwt`) ; en Docker vérifier `JWK_SET_URI` |
| Réponse **401** sur `/api/...` alors que le token est bon : logs `Jwt issuer ... is not valid` | `issuer-uri` ne correspond pas à l'`iss` du jeton (ex. `localhost` vs `keycloak:8080`) | Laisser `KEYCLOAK_ISSUER_URI` sur l'URL vue par le navigateur (`http://localhost:8180/...`) et utiliser `KEYCLOAK_JWK_SET_URI` pour l'URL interne Docker |
| Réponse **403** pour un utilisateur qui devrait avoir accès | Rôle non affecté, jeton émis avant l'affectation du rôle, ou rôle de client au lieu de rôle de realm | Assigner les rôles de realm (`ADMIN`/`USER`), se reconnecter pour obtenir un nouveau jeton ; vérifier `realm_access.roles` dans le JWT et le résultat de `/api/customers/me` |
| `403` avec le jeton `client_credentials` | Le compte de service n'a que `CLIENT` | Comportement attendu : `CLIENT` n'a aucun droit sur `/api/customers` et `/api/products`. Affecter `USER`/`ADMIN` au compte de service si nécessaire |
| La gateway répond **503 Service Unavailable** / `Unable to find instance for customer-service` | Microservice non enregistré dans Eureka ou pas encore visible | Attendre ~30 s après le démarrage, vérifier <http://localhost:8761> (statut `UP`), redémarrer la gateway si nécessaire |
| **CORS** : `No 'Access-Control-Allow-Origin' header` ou header dupliqué | Origine non autorisée ou headers CORS ajoutés deux fois (gateway + microservice) | L'origine doit être exactement `http://localhost:4200` ; le filtre `DedupeResponseHeader` de la gateway supprime le doublon (déjà configuré) |
| `Invalid parameter: redirect_uri` sur la page Keycloak | URL de retour différente de `http://localhost:4200/*` (ex. `127.0.0.1`, autre port) | Ouvrir l'application via `http://localhost:4200` (pas `127.0.0.1`) ; vérifier les *Valid redirect URIs* de `enset-frontend` |
| `Missing parameter: code_challenge_method` / erreur PKCE | Client `enset-frontend` sans `pkce.code.challenge.method=S256` | Ajouter l'attribut dans *Advanced settings* (déjà présent dans `realm-export.json`) |
| Page blanche / application Angular bloquée au démarrage | Keycloak injoignable (message affiché dans l'application) ou port 4200 occupé | Vérifier `http://localhost:8180` ; consulter la console navigateur ; libérer le port 4200 |
| Erreur `Cannot GET /customers` après rechargement en production | Serveur statique sans fallback SPA | Utiliser `nginx.conf` fourni (`try_files $uri $uri/ /index.html`) ; en développement `npm start` gère le fallback |
| L'iframe `silent-check-sso` ne fonctionne pas | `checkLoginIframe` activé ou page `silent-check-sso.html` absente | `checkLoginIframe: false` est configuré ; vérifier que `http://localhost:4200/assets/silent-check-sso.html` répond |
| `npm run build` échoue avec `EACCES`/`ENOSPC` | Cache npm corrompu ou disque plein | `npm cache clean --force`, libérer de l'espace disque, relancer `npm install` |
| Les données créées disparaissent au redémarrage | Bases H2 **en mémoire** (`create-drop`) | Comportement normal pour ce TP ; brancher PostgreSQL/MySQL pour persister |

---

## 9. Bonnes pratiques de sécurité

- **Secrets** : `enset-secret`, `admin/admin`, `user/user` sont des valeurs de démonstration. En
  production : secrets forts générés, stockés dans un coffre (Vault, variables d'environnement, secrets
  Docker/Kubernetes) et jamais commités. Les URL sensibles sont déjà paramétrables par variables
  d'environnement (`${KEYCLOAK_ISSUER_URI:...}`, `${JWK_SET_URI:...}`, `${EUREKA_URL:...}`).
- **Keycloak** : ne jamais utiliser `start-dev` ni HTTP en clair en production ; activer HTTPS
  (`KC_HOSTNAME`, certificats), `sslRequired=external` (déjà positionné), politique de mots de passe,
  MFA/OTP, rotation des clés, limitation des *redirect URIs* (éviter les jokers `/*` trop larges).
- **Flux OAuth2** : privilégier **Authorization Code + PKCE** pour les SPA (pas d'implicit flow, pas de
  `directAccessGrants` pour les clients publics). Réserver `client_credentials` aux échanges
  machine-to-machine et limiter les rôles du compte de service au strict nécessaire.
- **Jetons** : durées courtes (`Access Token Lifespan` 5 min ou moins), activer la **rotation des refresh
  tokens** (`Revoke Refresh Token`), ne jamais journaliser les jetons, ne pas stocker de jetons dans
  `localStorage` (keycloak-js conserve ses jetons en mémoire).
- **Ressources** : validation systématique de la signature, de l'expiration et de l'émetteur
  (`issuer-uri`) dans chaque microservice (défense en profondeur, même derrière la gateway) ; principe du
  moindre privilège (`USER` lecture, `ADMIN` écriture) ; CORS restreint à l'origine du frontend.
- **Exploitation** : Actuator exposé au minimum (`health`, `info`), bases de données avec utilisateur
  dédié en production, journalisation des refus 401/403, supervision des échecs d'authentification.

---

## 10. Arrêt et nettoyage

```bash
# Docker
docker compose down                              # Keycloak seul
docker compose -f docker-compose.full.yml down   # stack complète

# Processus locaux : Ctrl+C dans chaque terminal (mvn spring-boot:run, npm start)
# Nettoyage des builds Maven
cd secure-ecom/discovery-service  && mvn -q clean
cd secure-ecom/gateway-service    && mvn -q clean
cd secure-ecom/customer-service   && mvn -q clean
cd secure-ecom/inventory-service  && mvn -q clean
# Frontend : supprimer dist/ et .angular/ si besoin (node_modules/ ignoré par .gitignore)
```

---

## 11. Références

- Énoncé : `Activite_Pratique_N5.txt` (Keycloak Partie 1 + vidéos YouTube
  <https://www.youtube.com/watch?v=GkdfhMiok3c>, <https://www.youtube.com/watch?v=33B_nQgQaSs>,
  <https://www.youtube.com/watch?v=YQRYMKbfJTA>).
- Documentation Keycloak 19 : <https://www.keycloak.org/docs/19.0.3/> (Server Administration Guide,
  Securing Applications and Services Guide).
- Spring Security — OAuth 2.0 Resource Server (JWT) :
  <https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html> et version
  WebFlux pour la gateway.
- Spring Cloud Gateway 4.2 : <https://docs.spring.io/spring-cloud-gateway/reference/>.
- SpringDoc OpenAPI 2.8.x : <https://springdoc.org/>.
- Angular 21 : <https://angular.dev/> ; keycloak-js : <https://www.npmjs.com/package/keycloak-js>.
