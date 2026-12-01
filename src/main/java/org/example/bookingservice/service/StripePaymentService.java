package org.example.bookingservice.service;

import com.stripe.Stripe;
import com.stripe.exception.StripeException;
import com.stripe.model.Event;
import com.stripe.model.StripeObject;
import com.stripe.model.checkout.Session;
import com.stripe.net.Webhook;
import com.stripe.param.checkout.SessionCreateParams;
import lombok.RequiredArgsConstructor;
import org.example.bookingservice.entity.BookingEntity;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@Service
@RequiredArgsConstructor
public class StripePaymentService {
    private final BookingService bookingService;

    @Value("${stripe.secret-key:}")
    private String secretKey;

    @Value("${stripe.webhook-secret:}")
    private String webhookSecret;

    @Value("${stripe.success-url:http://localhost:4300/?payment=success}")
    private String successUrl;

    @Value("${stripe.cancel-url:http://localhost:4300/?payment=cancelled}")
    private String cancelUrl;

    public String createCheckoutSession(BookingEntity booking) {
        if (secretKey.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Stripe non è configurato: impostare STRIPE_SECRET_KEY.");
        }
        if (Boolean.TRUE.equals(booking.getPaid())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La prenotazione risulta già pagata.");
        }
        if (booking.getTotalAmountCents() == null || booking.getCheckOutDate() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La prenotazione non contiene date e importo validi per il pagamento.");
        }

        Stripe.apiKey = secretKey;
        long nights = java.time.temporal.ChronoUnit.DAYS.between(
                booking.getBookingDate(), booking.getCheckOutDate());
        String locationName = booking.getLocation() == null ? "Soggiorno" : booking.getLocation().getName();
        SessionCreateParams params = SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.PAYMENT)
                .setSuccessUrl(successUrl)
                .setCancelUrl(cancelUrl)
                .setClientReferenceId(booking.getId().toString())
                .putMetadata("bookingId", booking.getId().toString())
                .addLineItem(SessionCreateParams.LineItem.builder()
                        .setQuantity(1L)
                        .setPriceData(SessionCreateParams.LineItem.PriceData.builder()
                                .setCurrency("eur")
                                .setUnitAmount(booking.getTotalAmountCents())
                                .setProductData(SessionCreateParams.LineItem.PriceData.ProductData.builder()
                                        .setName(locationName + " - " + nights + " notti")
                                        .build())
                                .build())
                        .build())
                .build();

        try {
            return Session.create(params).getUrl();
        } catch (StripeException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Stripe non ha potuto creare la sessione di pagamento.", exception);
        }
    }

    public void handleWebhook(String payload, String signature) {
        if (webhookSecret.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Webhook Stripe non configurato: impostare STRIPE_WEBHOOK_SECRET.");
        }

        final Event event;
        try {
            event = Webhook.constructEvent(payload, signature, webhookSecret);
        } catch (com.stripe.exception.SignatureVerificationException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Firma del webhook Stripe non valida.");
        }

        if (!"checkout.session.completed".equals(event.getType())
                && !"checkout.session.async_payment_succeeded".equals(event.getType())) {
            return;
        }

        StripeObject stripeObject = event.getDataObjectDeserializer().getObject()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Impossibile leggere l'evento Stripe."));
        if (!(stripeObject instanceof Session session) || !"paid".equals(session.getPaymentStatus())) {
            return;
        }

        Map<String, String> metadata = session.getMetadata();
        if (metadata == null || metadata.get("bookingId") == null || session.getAmountTotal() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "L'evento di pagamento non contiene i dati della prenotazione.");
        }
        try {
            bookingService.markPaid(
                    Long.parseLong(metadata.get("bookingId")),
                    session.getAmountTotal(),
                    session.getCurrency());
        } catch (NumberFormatException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "ID prenotazione non valido nell'evento Stripe.");
        }
    }
}
