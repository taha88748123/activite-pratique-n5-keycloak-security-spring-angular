/** Client tel que retourne par customer-service (via la passerelle). */
export interface Customer {
  id: number;
  name: string;
  email: string;
}

/** Donnees envoyees pour creer ou modifier un client. */
export type CustomerPayload = Omit<Customer, 'id'>;
