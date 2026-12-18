package ma.enset.inventoryservice.exceptions;

/**
 * Levee lorsqu'un produit demande n'existe pas.
 */
public class ProductNotFoundException extends RuntimeException {

    public ProductNotFoundException(Long id) {
        super("Produit introuvable avec l'id " + id);
    }

    public ProductNotFoundException(String message) {
        super(message);
    }
}
