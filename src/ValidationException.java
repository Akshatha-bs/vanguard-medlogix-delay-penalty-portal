/** A record that cannot be accepted (missing timestamp, negative payout, wrong format...). */
public class ValidationException extends Exception {
    private static final long serialVersionUID = 1L;
    private final String deliveryIdGuess;     // the ID text of the bad row, if we could read one

    public ValidationException(String message, String deliveryIdGuess) {
        super(message);
        this.deliveryIdGuess = deliveryIdGuess;
    }

    public String getDeliveryIdGuess() { return deliveryIdGuess; }
}
