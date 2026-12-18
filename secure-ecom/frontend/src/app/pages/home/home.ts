import { DatePipe } from '@angular/common';
import { Component, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { KeycloakService } from '../../core/services/keycloak.service';

/**
 * Page d'accueil : presentation de l'architecture, etat de la session Keycloak,
 * parcours d'une requete authentifiee, matrice des autorisations et comptes de demonstration.
 */
@Component({
  selector: 'app-home',
  imports: [RouterLink, DatePipe],
  templateUrl: './home.html',
  styleUrl: './home.css',
})
export class Home {
  protected readonly keycloak = inject(KeycloakService);

  protected login(): void {
    void this.keycloak.login();
  }
}
