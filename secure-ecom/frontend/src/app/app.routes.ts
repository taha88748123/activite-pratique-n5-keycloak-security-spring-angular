import { Routes } from '@angular/router';
import { authGuard } from './core/guards/auth.guard';
import { Home } from './pages/home/home';

export const routes: Routes = [
  {
    path: '',
    title: 'Accueil | ENSET Secure Ecom',
    component: Home,
  },
  {
    path: 'customers',
    title: 'Clients | ENSET Secure Ecom',
    canActivate: [authGuard],
    loadComponent: () => import('./pages/customers/customers').then((m) => m.Customers),
  },
  {
    path: 'products',
    title: 'Produits | ENSET Secure Ecom',
    canActivate: [authGuard],
    loadComponent: () => import('./pages/products/products').then((m) => m.Products),
  },
  {
    path: '**',
    redirectTo: '',
  },
];
