import { ApplicationConfig, inject, provideAppInitializer, provideBrowserGlobalErrorListeners } from '@angular/core';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { provideRouter, withInMemoryScrolling } from '@angular/router';

import { routes } from './app.routes';
import { authInterceptor } from './core/interceptors/auth.interceptor';
import { KeycloakService } from './core/services/keycloak.service';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideRouter(routes, withInMemoryScrolling({ scrollPositionRestoration: 'top' })),
    // Tous les appels HTTP vers la passerelle recoivent le header Authorization: Bearer <token>
    provideHttpClient(withInterceptors([authInterceptor])),
    // Initialise Keycloak (check-sso + PKCE S256) avant le demarrage des composants
    provideAppInitializer(() => inject(KeycloakService).init()),
  ],
};
