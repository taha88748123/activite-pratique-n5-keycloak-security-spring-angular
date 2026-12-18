/**
 * Configuration de l'application Angular.
 *
 * - Keycloak est expose sur le port hote 8180 (mappe vers 8080 dans le conteneur).
 * - L'API passe par la passerelle (gateway-service) exposee sur le port 8080.
 * - Le client "enset-frontend" est un client public : Authorization Code Flow + PKCE (S256).
 */
export const environment = {
  production: false,
  keycloak: {
    url: 'http://localhost:8180',
    realm: 'enset-realm',
    clientId: 'enset-frontend',
  },
  apiUrl: 'http://localhost:8080',
} as const;
