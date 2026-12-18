import { Injectable, computed, signal } from '@angular/core';
import Keycloak, { KeycloakTokenParsed } from 'keycloak-js';
import { environment } from '../../../environments/environment';

/** Roles techniques Keycloak masques dans l'interface (non pertinents pour l'utilisateur). */
const TECHNICAL_ROLES = new Set(['offline_access', 'uma_authorization']);

/**
 * Service d'integration Keycloak (keycloak-js) pour l'application Angular.
 *
 * - Initialisation au demarrage avec `onLoad: 'check-sso'` + PKCE S256
 *   (verifie silencieusement si une session Keycloak existe deja, sans rediriger).
 * - `login()` redirige vers la page de connexion Keycloak (Authorization Code Flow + PKCE).
 * - `logout()` deconnecte la session Keycloak puis revient sur l'application.
 * - `getValidToken()` rafraichit le jeton si necessaire (utilise par l'intercepteur HTTP).
 * - L'etat (authentifie, nom, roles, expiration) est expose sous forme de signaux Angular.
 */
@Injectable({ providedIn: 'root' })
export class KeycloakService {
  private readonly keycloak: Keycloak = new Keycloak({
    url: environment.keycloak.url,
    realm: environment.keycloak.realm,
    clientId: environment.keycloak.clientId,
  });

  private readonly _initialized = signal(false);
  private readonly _authenticated = signal(false);
  private readonly _username = signal<string | null>(null);
  private readonly _email = signal<string | null>(null);
  private readonly _realmRoles = signal<string[]>([]);
  private readonly _tokenParsed = signal<KeycloakTokenParsed | null>(null);
  private readonly _error = signal<string | null>(null);

  /** Etat expose en lecture seule aux composants. */
  readonly initialized = this._initialized.asReadonly();
  readonly authenticated = this._authenticated.asReadonly();
  readonly username = this._username.asReadonly();
  readonly email = this._email.asReadonly();
  readonly tokenParsed = this._tokenParsed.asReadonly();
  readonly error = this._error.asReadonly();

  /** Roles "metier" a afficher (ADMIN, USER, CLIENT...). */
  readonly roles = computed(() =>
    this._realmRoles().filter(
      (role) => !TECHNICAL_ROLES.has(role) && !role.startsWith('default-roles-')
    )
  );

  /** Vrai si l'utilisateur possede le role ADMIN. */
  readonly isAdmin = computed(() => this._realmRoles().includes('ADMIN'));

  /** Date d'expiration du jeton d'acces. */
  readonly tokenExpiration = computed(() => {
    const exp = this._tokenParsed()?.['exp'];
    return typeof exp === 'number' ? new Date(exp * 1000) : null;
  });

  /**
   * Initialise l'adaptateur Keycloak (appelee par provideAppInitializer au demarrage).
   * En cas de serveur Keycloak injoignable, l'application demarre quand meme en mode "non connecte".
   */
  async init(): Promise<boolean> {
    if (this._initialized()) {
      return this._authenticated();
    }
    try {
      const authenticated = await this.keycloak.init({
        onLoad: 'check-sso',
        silentCheckSsoRedirectUri: `${window.location.origin}/assets/silent-check-sso.html`,
        pkceMethod: 'S256',
        checkLoginIframe: false,
        flow: 'standard',
      });
      this.registerCallbacks();
      this.setAuthenticated(authenticated);
      return authenticated;
    } catch (error) {
      console.error('[Keycloak] Initialisation impossible :', error);
      this._error.set(
        `Impossible de joindre Keycloak (${environment.keycloak.url}). ` +
          `Verifiez que le serveur Keycloak 19 est demarre et que le realm "${environment.keycloak.realm}" existe.`
      );
      this.setAuthenticated(false);
      return false;
    } finally {
      this._initialized.set(true);
    }
  }

  /**
   * Redirige le navigateur vers la page de connexion Keycloak.
   * @param redirectPath chemin interne vers lequel revenir apres connexion (defaut : page courante)
   */
  async login(redirectPath?: string): Promise<void> {
    this._error.set(null);
    let redirectUri = window.location.href;
    if (redirectPath) {
      try {
        redirectUri = new URL(redirectPath, window.location.origin).toString();
      } catch {
        redirectUri = window.location.href;
      }
    }
    try {
      await this.keycloak.login({ redirectUri });
    } catch (error) {
      console.error('[Keycloak] Redirection vers la page de connexion impossible :', error);
      this._error.set(
        `Impossible de joindre Keycloak (${environment.keycloak.url}). Verifiez que le serveur est demarre.`
      );
    }
  }

  /** Deconnecte l'utilisateur (session Keycloak + session locale) et revient a l'accueil. */
  async logout(): Promise<void> {
    try {
      await this.keycloak.logout({ redirectUri: `${window.location.origin}/` });
    } catch (error) {
      console.error('[Keycloak] Deconnexion serveur impossible, nettoyage local :', error);
      this.keycloak.clearToken();
      this.setAuthenticated(false);
      window.location.assign('/');
    }
  }

  /**
   * Retourne un jeton d'acces valide (rafraichi si son expiration est proche).
   * Retourne undefined si l'utilisateur n'est pas authentifie ou si le rafraichissement echoue.
   */
  async getValidToken(minValiditySeconds = 30): Promise<string | undefined> {
    if (!this._authenticated() || !this.keycloak.token) {
      return undefined;
    }
    try {
      await this.keycloak.updateToken(minValiditySeconds);
      this.setAuthenticated(true);
      return this.keycloak.token;
    } catch (error) {
      console.warn('[Keycloak] Rafraichissement du jeton impossible :', error);
      this.resetSession();
      return undefined;
    }
  }

  /** Indique si l'utilisateur possede un role de realm donne (ADMIN, USER, CLIENT...). */
  hasRole(role: string): boolean {
    return this._realmRoles().includes(role);
  }

  // ------------------------------------------------------------------
  // Methodes internes
  // ------------------------------------------------------------------

  private registerCallbacks(): void {
    this.keycloak.onTokenExpired = () => {
      this.keycloak
        .updateToken(30)
        .then((refreshed) => {
          if (refreshed) {
            this.setAuthenticated(true);
          }
        })
        .catch(() => this.resetSession());
    };
    this.keycloak.onAuthRefreshSuccess = () => this.setAuthenticated(true);
    this.keycloak.onAuthLogout = () => this.setAuthenticated(false);
    this.keycloak.onAuthRefreshError = () => this.resetSession();
  }

  private setAuthenticated(authenticated: boolean): void {
    this._authenticated.set(authenticated);
    const parsed = authenticated ? this.keycloak.tokenParsed : undefined;
    if (!parsed) {
      this._tokenParsed.set(null);
      this._username.set(null);
      this._email.set(null);
      this._realmRoles.set([]);
      return;
    }
    this._tokenParsed.set(parsed);
    this._username.set(
      parsed['preferred_username'] ?? parsed['name'] ?? parsed.sub ?? null
    );
    this._email.set(parsed['email'] ?? null);
    this._realmRoles.set(parsed.realm_access?.roles ?? []);
  }

  private resetSession(): void {
    this.keycloak.clearToken();
    this.setAuthenticated(false);
    this._error.set('Votre session a expiré. Veuillez vous reconnecter.');
  }
}
