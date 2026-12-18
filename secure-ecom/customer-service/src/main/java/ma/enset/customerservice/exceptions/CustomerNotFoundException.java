package ma.enset.customerservice.exceptions;

/**
 * Levee lorsqu'un client demande n'existe pas.
 */
public class CustomerNotFoundException extends RuntimeException {

    public CustomerNotFoundException(Long id) {
        super("Client introuvable avec l'id " + id);
    }

    public CustomerNotFoundException(String message) {
        super(message);
    }
}
