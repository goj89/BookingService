package org.example.bookingservice.controller;

import com.example.demo.api.BookingApi;
import com.example.demo.model.BookingRequest;
import com.example.demo.model.BookingResponse;
import com.example.demo.model.CheckoutSessionResponse;
import com.example.demo.model.LocationResponse;
import lombok.RequiredArgsConstructor;
import org.example.bookingservice.service.BookingService;
import org.example.bookingservice.service.LocationService;
import org.example.bookingservice.service.StripePaymentService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.net.URI;

@RestController
@RequiredArgsConstructor
@CrossOrigin(origins = {"http://localhost:4200", "http://localhost:4300"})
public class BookingController implements BookingApi {

    private final BookingService service;
    private final LocationService locationService;
    private final StripePaymentService stripePaymentService;

    @GetMapping("/locations")
    public ResponseEntity<List<LocationResponse>> listLocations() {
        return ResponseEntity.ok(locationService.listLocations());
    }

    @Override
    public ResponseEntity<List<BookingResponse>> listBookings() {
        return ResponseEntity.ok(service.listBookings(currentUserEmail()));
    }

    @Override
    public ResponseEntity<BookingResponse> getBooking(Long id) {

        return ResponseEntity.ok(
                service.getBooking(id, currentUserEmail())
        );
    }

    @Override
    public ResponseEntity<BookingResponse> createBooking(
            BookingRequest bookingRequest) {

        BookingResponse response =
                service.createBooking(bookingRequest, currentUserEmail());

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(response);
    }

    @Override
    public ResponseEntity<CheckoutSessionResponse> createCheckoutSession(Long id) {
        CheckoutSessionResponse response = new CheckoutSessionResponse();
        response.setUrl(URI.create(stripePaymentService.createCheckoutSession(
                service.getEntityForUser(id, currentUserEmail()))));
        return ResponseEntity.ok(response);
    }

    private String currentUserEmail() {
        return SecurityContextHolder.getContext().getAuthentication().getName();
    }

}
