# Frontend Angular — ENSET Secure Ecom (AP N5)

Application **Angular 21** (composants standalone, signals, nouveau control flow `@if` / `@for`)
sécurisée avec **Keycloak 19** via `keycloak-js`.

## Fonctionnalités

- Authentification OIDC **Authorization Code Flow + PKCE (S256)** sur le client public `enset-frontend`
  du realm `enset-realm` (`onLoad: 'check-sso'`, page `assets/silent-check-sso.html`).
- Boutons **Se connecter** / **Se déconnecter** dans la barre de navigation, affichage du nom
  d'utilisateur et de ses rôles (`realm_access.roles` : `ADMIN`, `USER`, `CLIENT`).
- **Intercepteur HTTP fonctionnel** (`authInterceptor`) qui rafraîchit le jeton si nécessaire
  (`updateToken(30)`) et ajoute `Authorization: Bearer <access_token>` à tous les appels vers la
  passerelle `http://localhost:8080`.
- **Garde de route** (`authGuard`) sur `/customers` et `/products` : redirection vers Keycloak si
  l'utilisateur n'est pas connecté, retour sur la page demandée après connexion.
- Pages **Clients** (`GET/POST/DELETE /api/customers`) et **Produits** (`GET/POST/DELETE /api/products`)
  chargées via la passerelle ; les formulaires d'ajout et les boutons de suppression ne sont visibles
  que pour le rôle `ADMIN`.

## Configuration

`src/environments/environment.ts` :

```ts
export const environment = {
  production: false,
  keycloak: {
    url: 'http://localhost:8180',
    realm: 'enset-realm',
    clientId: 'enset-frontend',
  },
  apiUrl: 'http://localhost:8080',
} as const;
```

## Prérequis

- Node.js 20.19+ / 22.12+ / 24+ et npm
- Keycloak 19 démarré sur `http://localhost:8180` (realm `enset-realm` importé)
- `discovery-service` (8761), `gateway-service` (8080), `customer-service` (8081) et
  `inventory-service` (8082) démarrés

## Commandes

```bash
# Installer les dépendances (keycloak-js 19.0.3 est déjà dans package.json)
npm install

# Développement : http://localhost:4200
npm start

# Build de production (vérifié) -> dist/frontend/browser
npm run build
```

## Structure

```
src/
├── environments/environment.ts          # URL Keycloak (8180), realm, clientId, URL gateway (8080)
├── public/assets/silent-check-sso.html  # page de check-sso silencieux pour keycloak-js
└── app/
    ├── app.config.ts                    # provideHttpClient(withInterceptors), provideAppInitializer
    ├── app.routes.ts                    # routes /, /customers (authGuard), /products (authGuard)
    ├── app.ts / app.html / app.css      # barre de navigation, utilisateur + rôles, login/logout
    ├── core/
    │   ├── guards/auth.guard.ts
    │   ├── interceptors/auth.interceptor.ts
    │   ├── models/customer.model.ts, product.model.ts
    │   ├── services/keycloak.service.ts, customer.service.ts, product.service.ts
    │   └── utils/http-error.util.ts
    └── pages/
        ├── home/                        # présentation, session en cours, matrice des rôles
        ├── customers/                   # liste + ajout/suppression (ADMIN)
        └── products/                    # liste + ajout/suppression (ADMIN)
```

## Docker

Le `Dockerfile` réalise un build multi-étapes (Node 24 puis Nginx) et `nginx.conf` sert la SPA avec
fallback `index.html`. En partant de `secure-ecom/frontend` :

```bash
docker build -t enset-frontend .
docker run --rm -p 4200:80 enset-frontend
```
