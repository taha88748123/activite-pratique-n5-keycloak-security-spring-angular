/** Produit tel que retourne par inventory-service (via la passerelle). */
export interface Product {
  id: number;
  name: string;
  price: number;
  quantity: number;
}

/** Donnees envoyees pour creer ou modifier un produit. */
export type ProductPayload = Omit<Product, 'id'>;
