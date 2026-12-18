# Guide — Paramètres des jetons (Access Token / Refresh Token) dans Keycloak 19

Ce guide explique **où et comment modifier les paramètres des jetons** dans la console
d'administration Keycloak 19 (étape 9 de la partie 1 du TP : *« Changer les paramètres des
Tokens Access Token et Refresh Token »*), comment le vérifier avec Postman / `curl`, et comment
ces paramètres sont représentés dans `keycloak/realm-export.json`.

---

## 1. Accéder aux paramètres du realm

1. Ouvrir la console d'administration : <http://localhost:8180/admin> (compte `admin` / `admin`).
2. En haut à gauche, sélectionner le realm **`enset-realm`** (menu déroulant *master* → *enset-realm*).
3. Dans le menu de gauche : **Realm settings** → onglet **Tokens**.
4. La page présente plusieurs sections :
   - **Token Lifespans** : durée de vie des jetons (Access Token, SSO Session Idle/Max, etc.) ;
   - **Revoke Refresh Token** / **Refresh Token Max Reuse** ;
   - **Login** : durées des codes d'autorisation et des actions utilisateur.

> 💡 Ne pas confondre avec **Clients → enset-client → Settings → Advanced settings**, qui permet
> de **surcharger** ces valeurs pour un client donné (durées *Access Token Lifespan*,
> *Client Session Idle*, *Client Session Max*). Une valeur vide (0) signifie « hériter du realm ».

---

## 2. Paramètres principaux (Realm settings → Tokens)

| Paramètre (UI Keycloak 19) | Clé dans `realm-export.json` | Valeur par défaut | Valeur dans notre `realm-export.json` | Effet |
|---|---|---|---|---|
| **Access Token Lifespan** | `accessTokenLifespan` | 5 min (`300` s) | `300` s | Durée de validité de l'*access token* (`exp - iat`, champ `expires_in` de la réponse token) |
| **Access Token Lifespan For Implicit Flow** | `accessTokenLifespanForImplicitFlow` | 15 min (`900` s) | `900` s | Non utilisé ici (implicit flow désactivé) |
| **SSO Session Idle** | `ssoSessionIdleTimeout` | 30 min (`1800` s) | `1800` s | Inactivité maximale avant expiration de la session **et du refresh token** (`refresh_expires_in`) |
| **SSO Session Max** | `ssoSessionMaxLifespan` | 10 h (`36000` s) | `36000` s | Durée de vie absolue de la session, même avec activité continue |
| **Client Session Idle** | `clientSessionIdleTimeout` | 0 (hérite de SSO Session Idle) | `0` | Inactivité maximale pour un client donné |
| **Client Session Max** | `clientSessionMaxLifespan` | 0 (hérite de SSO Session Max) | `0` | Durée de vie absolue de la session d'un client |
| **SSO Session Idle Remember Me** | `ssoSessionIdleTimeoutRememberMe` | `0` | `0` | Variante lorsque « Remember me » est coché |
| **Offline Session Idle** | `offlineSessionIdleTimeout` | 30 jours (`2592000` s) | `2592000` s | Uniquement pour les jetons *offline* (`scope=offline_access`) |
| **Access Code Lifespan** | `accessCodeLifespan` | 1 min (`60` s) | `60` s | Durée de vie du code d'autorisation (flux Angular) |
| **Revoke Refresh Token** | `revokeRefreshToken` | `false` | `false` | Si activé : chaque refresh token est à usage unique (rotation) |
| **Refresh Token Max Reuse** | `refreshTokenMaxReuse` | `0` | `0` | Nombre de réutilisations autorisées d'un refresh token avant révocation (si rotation activée) |

### Point important sur la durée de vie du Refresh Token

Dans Keycloak 19, il n'existe **pas de champ « Refresh Token Lifespan »** séparé au niveau du realm :
la durée de vie du *refresh token* est pilotée par **SSO Session Idle** (et plafonnée par
**SSO Session Max**). C'est ce qui est renvoyé dans le champ `refresh_expires_in` de la réponse
du endpoint token :

```json
{
  "access_token": "eyJhbGciOiJSUzI1NiIsInR5cCIgOiAiSldUIiwia2lkIiA6ICIuLi4ifQ...",
  "expires_in": 300,
  "refresh_expires_in": 1800,
  "refresh_token": "eyJhbGciOiJIUzI1NiIsInR5cCIgOiAi...",
  "token_type": "Bearer",
  "id_token": "eyJhbGciOiJSUzI1NiIs...",
  "scope": "openid email profile"
}
```

- `expires_in` = durée de vie de l'access token (`exp - iat` dans le JWT) ;
- `refresh_expires_in` = temps restant avant expiration de la session SSO inactive
  (`exp - iat` dans le refresh token, égal à `ssoSessionIdleTimeout` à la création de la session).

---

## 3. Modifier les paramètres dans la console (procédure pas à pas)

1. **Realm settings → Tokens → Token Lifespans**.
2. Modifier par exemple :
   - `Access Token Lifespan` : `300` → **`60`** (ou `120`) secondes ;
   - `SSO Session Idle` : `1800` → **`600`** secondes (10 min) ;
   - `SSO Session Max` : `36000` → **`28800`** secondes (8 h).
3. Cliquer sur **Save**.
4. Dans Postman (ou `requests.http`), relancer la requête **1. Token - Password grant** :
   - la réponse contient `"expires_in": 60` et `"refresh_expires_in": 600` ;
   - dans le payload décodé du *access token* : `exp - iat = 60` ;
   - dans le payload décodé du *refresh token* : `exp - iat = 600`.
5. Tester le **Refresh Token** (requête 2) avant l'expiration de la session : un nouveau couple
   `access_token` / `refresh_token` est émis.
6. Attendre le délai choisi (ex. 60 s) sans rafraîchir puis appeler la gateway avec l'ancien
   jeton : réponse **401 Unauthorized** (jeton expiré). Rafraîchir alors avec le refresh token
   (requête 2) redonne un access token valide tant que la session SSO n'est pas expirée.

### Surcharge par client (optionnel)

`Clients` → `enset-client` → **Settings** → section **Advanced settings** (déplier) :

- **Access Token Lifespan** : surcharge `accessTokenLifespan` pour ce client uniquement ;
- **Client Session Idle** / **Client Session Max** : surchargent `ssoSessionIdleTimeout` /
  `ssoSessionMaxLifespan` pour ce client.

Vider le champ (ou mettre `0`) rétablit l'héritage des valeurs du realm.

### Rotation des refresh tokens

Toujours dans **Realm settings → Tokens** :

- **Revoke Refresh Token** = `ON` : chaque utilisation d'un refresh token le révoque et un nouveau
  est émis (détection de rejeu) ;
- **Refresh Token Max Reuse** : nombre de réutilisations tolérées avant révocation de la session
  (utile en cas de requêtes concurrentes).

Avec `Revoke Refresh Token = OFF` (valeur de notre export), un même refresh token peut être
réutilisé plusieurs fois jusqu'à l'expiration de la session SSO.

---

## 4. Modifier directement dans `keycloak/realm-export.json`

Les paramètres du realm sont stockés en tête du fichier `keycloak/realm-export.json` :

```json
{
  "realm": "enset-realm",
  "accessTokenLifespan": 300,
  "accessTokenLifespanForImplicitFlow": 900,
  "ssoSessionIdleTimeout": 1800,
  "ssoSessionMaxLifespan": 36000,
  "clientSessionIdleTimeout": 0,
  "clientSessionMaxLifespan": 0,
  "accessCodeLifespan": 60,
  "revokeRefreshToken": false,
  "refreshTokenMaxReuse": 0
}
```

Après modification, ré-importer le realm :

```bash
# Option 1 : repartir d'une base vierge (le volume de donnees Keycloak est dans le conteneur)
docker compose down
docker compose up -d

# Option 2 : depuis la console -> Realm settings -> Action -> Partial import -> realm-export.json
# (ou supprimer le realm puis "Create realm" -> Import)
```

---

## 5. Modifier via l'API d'administration (bonus)

```bash
# 1) Jeton admin du realm master
ADMIN_TOKEN=$(curl -s -X POST http://localhost:8180/realms/master/protocol/openid-connect/token \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "grant_type=password&client_id=admin-cli&username=admin&password=admin" | jq -r .access_token)

# 2) Lire la configuration du realm
curl -s http://localhost:8180/admin/realms/enset-realm \
  -H "Authorization: Bearer $ADMIN_TOKEN" | jq '{accessTokenLifespan, ssoSessionIdleTimeout, ssoSessionMaxLifespan}'

# 3) Modifier Access Token Lifespan (120 s) et SSO Session Idle (900 s)
curl -s -X PUT http://localhost:8180/admin/realms/enset-realm \
  -H "Authorization: Bearer $ADMIN_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"accessTokenLifespan":120,"ssoSessionIdleTimeout":900}'
```

---

## 6. Vérification rapide avec `curl` (décodage du payload)

```bash
# Récupérer un jeton
RESP=$(curl -s -X POST http://localhost:8180/realms/enset-realm/protocol/openid-connect/token \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "grant_type=password&client_id=enset-client&client_secret=enset-secret&username=user&password=user&scope=openid")
echo "$RESP" | jq '{expires_in, refresh_expires_in, token_type}'

# Décoder le payload de l'access token (PowerShell / Git Bash)
echo "$RESP" | jq -r .access_token | cut -d. -f2 | base64 -d 2>/dev/null | jq '{iat, exp, duree: (.exp - .iat), iss, azp, realm_access}'
echo "$RESP" | jq -r .refresh_token | cut -d. -f2 | base64 -d 2>/dev/null | jq '{iat, exp, duree: (.exp - .iat), typ, azp}'
```

> Sur Windows, `base64 -d` peut nécessiter Git Bash/WSL ; la collection Postman réalise ce
> décodage automatiquement (Base64URL) et affiche header + payload dans la console Postman.

---

## 7. Résumé pour le TP

| Objectif du TP | Manipulation | Résultat attendu |
|---|---|---|
| Changer la durée de l'Access Token | `Access Token Lifespan` : 300 → 60 s | `expires_in: 60`, `exp - iat = 60` dans le JWT |
| Changer la durée du Refresh Token | `SSO Session Idle` : 1800 → 600 s | `refresh_expires_in: 600`, `exp - iat = 600` dans le refresh token |
| Vérifier l'expiration | Attendre > durée de l'access token puis appeler l'API | `401 Unauthorized` |
| Renouveler sans se reconnecter | Requête Postman `2. Token - Refresh token` | Nouveau `access_token` + nouveau `refresh_token` |
| Révoquer les refresh tokens | `Revoke Refresh Token = ON` | L'ancien refresh token devient inutilisable après usage |
