import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule, NgForm } from '@angular/forms';
import { Customer } from '../../core/models/customer.model';
import { CustomerService } from '../../core/services/customer.service';
import { KeycloakService } from '../../core/services/keycloak.service';
import { describeHttpError } from '../../core/utils/http-error.util';

/**
 * Page "Clients" : liste les clients via la passerelle (GET /api/customers).
 * Les utilisateurs ADMIN disposent en plus du formulaire d'ajout et de la suppression.
 */
@Component({
  selector: 'app-customers',
  imports: [FormsModule],
  templateUrl: './customers.html',
  styleUrl: './customers.css',
})
export class Customers implements OnInit {
  private readonly customerService = inject(CustomerService);
  protected readonly keycloak = inject(KeycloakService);

  protected readonly customers = signal<Customer[]>([]);
  protected readonly loading = signal(false);
  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly success = signal<string | null>(null);

  // Champs du formulaire d'ajout (formulaire template-driven)
  protected name = '';
  protected email = '';

  ngOnInit(): void {
    this.loadCustomers();
  }

  protected loadCustomers(): void {
    this.loading.set(true);
    this.error.set(null);
    this.customerService.getAll().subscribe({
      next: (customers) => {
        this.customers.set(customers);
        this.loading.set(false);
      },
      error: (error: HttpErrorResponse) => {
        this.loading.set(false);
        this.error.set(describeHttpError(error, 'le chargement des clients'));
      },
    });
  }

  protected createCustomer(form?: NgForm): void {
    this.error.set(null);
    this.success.set(null);

    const payload = { name: this.name.trim(), email: this.email.trim() };
    if (payload.name.length < 2) {
      this.error.set('Le nom du client doit contenir au moins 2 caractères.');
      return;
    }
    if (!payload.email) {
      this.error.set("L'email du client est obligatoire.");
      return;
    }

    this.saving.set(true);
    this.customerService.create(payload).subscribe({
      next: (created) => {
        this.customers.update((list) => [...list, created]);
        this.name = '';
        this.email = '';
        form?.resetForm();
        this.saving.set(false);
        this.success.set(`Client « ${created.name} » ajouté avec l'identifiant ${created.id}.`);
      },
      error: (error: HttpErrorResponse) => {
        this.saving.set(false);
        this.error.set(describeHttpError(error, "la création d'un client"));
      },
    });
  }

  protected deleteCustomer(customer: Customer): void {
    if (!window.confirm(`Supprimer le client « ${customer.name} » ?`)) {
      return;
    }
    this.error.set(null);
    this.success.set(null);
    this.customerService.delete(customer.id).subscribe({
      next: () => {
        this.customers.update((list) => list.filter((item) => item.id !== customer.id));
        this.success.set(`Client « ${customer.name} » supprimé.`);
      },
      error: (error: HttpErrorResponse) => {
        this.error.set(describeHttpError(error, "la suppression d'un client"));
      },
    });
  }
}
