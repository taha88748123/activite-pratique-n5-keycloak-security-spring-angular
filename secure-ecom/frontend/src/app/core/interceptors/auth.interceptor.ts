import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, from, switchMap } from 'rxjs';
import { environment } from '../../../environments/environment';
import { KeycloakService } from '../services/keycloak.service';

/**
 * Intercepteur HTTP fonctionnel (Angular 19+).
 *
 * Pour chaque appel destine a l'API (gateway http://localhost:8080), il :
 *  1. verifie aupres de Keycloak que le jeton d'acces est encore valide (updateToken si < 30 s) ;
 *  2. ajoute le header "Authorization: Bearer <access_token>" ;
 *  3. laisse passer la requete si l'utilisateur n'est pas connecte (la passerelle repondra 401).
 *
 * Les appels vers Keycloak lui-meme ou vers des ressources externes ne sont pas modifies.
 */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const isApiRequest = req.url.startsWith(environment.apiUrl);
  if (!isApiRequest || req.headers.has('Authorization')) {
    return next(req);
  }

  const keycloakService = inject(KeycloakService);
  if (!keycloakService.authenticated()) {
    return next(req);
  }

  return from(keycloakService.getValidToken()).pipe(
    switchMap((token) => {
      if (!token) {
        return next(req);
      }
      const authorizedRequest = req.clone({
        setHeaders: { Authorization: `Bearer ${token}` },
      });
      return next(authorizedRequest);
    }),
    // En cas d'erreur inattendue, la requete part sans jeton : la passerelle renverra 401.
    catchError(() => next(req))
  );
};
