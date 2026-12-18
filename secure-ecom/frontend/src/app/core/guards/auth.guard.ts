import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { KeycloakService } from '../services/keycloak.service';

/**
 * Garde de route fonctionnelle : protege /customers et /products.
 *
 * Si l'utilisateur n'est pas authentifie, il est redirige vers Keycloak
 * (Authorization Code Flow + PKCE) puis revient sur la page demandee.
 */
export const authGuard: CanActivateFn = () => {
  const keycloakService = inject(KeycloakService);
  if (keycloakService.authenticated()) {
    return true;
  }

  const router = inject(Router);
  const target = router.getCurrentNavigation()?.extractedUrl.toString() ?? '/';
  void keycloakService.login(target);
  return false;
};
