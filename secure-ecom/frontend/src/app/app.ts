import { Component, computed, inject } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { KeycloakService } from './core/services/keycloak.service';

/**
 * Composant racine : barre de navigation (liens, etat de connexion, roles,
 * boutons Se connecter / Se deconnecter), zone de contenu et pied de page.
 */
@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  templateUrl: './app.html',
  styleUrl: './app.css',
})
export class App {
  protected readonly keycloak = inject(KeycloakService);

  protected readonly initials = computed(() => {
    const name = this.keycloak.username();
    return name ? name.charAt(0).toUpperCase() : '?';
  });

  protected login(): void {
    void this.keycloak.login();
  }

  protected logout(): void {
    void this.keycloak.logout();
  }
}
