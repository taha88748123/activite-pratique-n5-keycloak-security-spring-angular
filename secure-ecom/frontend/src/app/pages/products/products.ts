import { HttpErrorResponse } from '@angular/common/http';
import { DecimalPipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule, NgForm } from '@angular/forms';
import { Product } from '../../core/models/product.model';
import { KeycloakService } from '../../core/services/keycloak.service';
import { ProductService } from '../../core/services/product.service';
import { describeHttpError } from '../../core/utils/http-error.util';

/**
 * Page "Produits" : liste les produits via la passerelle (GET /api/products).
 * Les utilisateurs ADMIN disposent en plus du formulaire d'ajout et de la suppression.
 */
@Component({
  selector: 'app-products',
  imports: [FormsModule, DecimalPipe],
  templateUrl: './products.html',
  styleUrl: './products.css',
})
export class Products implements OnInit {
  private readonly productService = inject(ProductService);
  protected readonly keycloak = inject(KeycloakService);

  protected readonly products = signal<Product[]>([]);
  protected readonly loading = signal(false);
  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly success = signal<string | null>(null);

  // Champs du formulaire d'ajout (formulaire template-driven)
  protected name = '';
  protected price: number | null = null;
  protected quantity: number | null = null;

  ngOnInit(): void {
    this.loadProducts();
  }

  protected loadProducts(): void {
    this.loading.set(true);
    this.error.set(null);
    this.productService.getAll().subscribe({
      next: (products) => {
        this.products.set(products);
        this.loading.set(false);
      },
      error: (error: HttpErrorResponse) => {
        this.loading.set(false);
        this.error.set(describeHttpError(error, 'le chargement des produits'));
      },
    });
  }

  protected createProduct(form?: NgForm): void {
    this.error.set(null);
    this.success.set(null);

    const name = this.name.trim();
    const price = this.price === null ? NaN : Number(this.price);
    const quantity = this.quantity === null ? NaN : Number(this.quantity);

    if (name.length < 2) {
      this.error.set('Le nom du produit doit contenir au moins 2 caractères.');
      return;
    }
    if (!Number.isFinite(price) || price < 0) {
      this.error.set('Le prix doit être un nombre positif ou nul.');
      return;
    }
    if (!Number.isInteger(quantity) || quantity < 0) {
      this.error.set('La quantité doit être un entier positif ou nul.');
      return;
    }

    this.saving.set(true);
    this.productService.create({ name, price, quantity }).subscribe({
      next: (created) => {
        this.products.update((list) => [...list, created]);
        this.name = '';
        this.price = null;
        this.quantity = null;
        form?.resetForm();
        this.saving.set(false);
        this.success.set(`Produit « ${created.name} » ajouté avec l'identifiant ${created.id}.`);
      },
      error: (error: HttpErrorResponse) => {
        this.saving.set(false);
        this.error.set(describeHttpError(error, "la création d'un produit"));
      },
    });
  }

  protected deleteProduct(product: Product): void {
    if (!window.confirm(`Supprimer le produit « ${product.name} » ?`)) {
      return;
    }
    this.error.set(null);
    this.success.set(null);
    this.productService.delete(product.id).subscribe({
      next: () => {
        this.products.update((list) => list.filter((item) => item.id !== product.id));
        this.success.set(`Produit « ${product.name} » supprimé.`);
      },
      error: (error: HttpErrorResponse) => {
        this.error.set(describeHttpError(error, "la suppression d'un produit"));
      },
    });
  }
}
