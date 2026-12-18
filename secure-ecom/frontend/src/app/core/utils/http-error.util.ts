import { HttpErrorResponse } from '@angular/common/http';
import { environment } from '../../../environments/environment';

/**
 * Traduit une erreur HTTP en message comprehensible pour l'utilisateur.
 */
export function describeHttpError(error: HttpErrorResponse, action: string): string {
  if (error.status === 0) {
    return (
      `Impossible de joindre la passerelle (${environment.apiUrl}). ` +
      `Vérifiez que gateway-service (8080), discovery-service (8761) et les microservices sont démarrés.`
    );
  }
  switch (error.status) {
    case 401:
      return 'Authentification requise ou jeton expiré (401). Veuillez vous reconnecter.';
    case 403:
      return `Accès refusé (403) : le rôle ADMIN est requis pour ${action}.`;
    case 400: {
      const fieldErrors = error.error?.fieldErrors as Record<string, string> | undefined;
      const details = fieldErrors ? ' ' + Object.values(fieldErrors).join(' ') : '';
      return `Données invalides (400).${details}`;
    }
    case 404:
      return `Ressource introuvable (404) lors de ${action}.`;
    default:
      return `Erreur HTTP ${error.status} lors de ${action}.`;
  }
}
