package org.example.bookingservice.service;

import com.example.demo.model.BookingRequest;
import com.example.demo.model.BookingResponse;
import lombok.RequiredArgsConstructor;
import org.example.bookingservice.entity.BookingEntity;
import org.example.bookingservice.entity.LocationEntity;
import org.example.bookingservice.entity.UserEntity;
import org.example.bookingservice.repository.BookingRepository;
import org.example.bookingservice.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
@RequiredArgsConstructor
public class BookingService {
    private static final long NIGHTLY_RATE_CENTS = 5_000L;

    private final BookingRepository repository;
    private final LocationService locationService;
    private final UserRepository userRepository;

    public List<BookingResponse> listBookings(String email) {
        return repository.findAllByUserEmailIgnoreCase(email).stream()
                .map(this::toResponse)
                .toList();
    }

    public BookingResponse getBooking(Long id, String email) {
        return toResponse(getEntityForUser(id, email));
    }

    public BookingResponse createBooking(BookingRequest request, String email) {

        BookingEntity entity = new BookingEntity();

        entity.setDescription(request.getDescription());
        entity.setFirstName(request.getFirstName());
        entity.setLastName(request.getLastName());
        entity.setBookingDate(request.getBookingDate());
        if (request.getCheckOutDate() == null
                || !request.getCheckOutDate().isAfter(request.getBookingDate())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La data di check-out deve essere successiva al check-in.");
        }
        long nights = ChronoUnit.DAYS.between(request.getBookingDate(), request.getCheckOutDate());
        entity.setCheckOutDate(request.getCheckOutDate());
        try {
            entity.setTotalAmountCents(Math.multiplyExact(nights, NIGHTLY_RATE_CENTS));
        } catch (ArithmeticException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Intervallo di soggiorno non valido.");
        }
        entity.setPaid(false);
        entity.setLocation(locationService.getLocation(request.getLocationId()));
        UserEntity user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                        "Account non trovato."));
        entity.setUser(user);

        BookingEntity saved = repository.save(entity);

        return toResponse(saved);
    }

    public BookingEntity getEntity(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Prenotazione non trovata."));
    }

    public BookingEntity getEntityForUser(Long id, String email) {
        return repository.findByIdAndUserEmailIgnoreCase(id, email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Prenotazione non trovata."));
    }

    public void markPaid(Long id, Long amountCents, String currency) {
        BookingEntity entity = getEntity(id);
        if (entity.getTotalAmountCents() == null
                || !entity.getTotalAmountCents().equals(amountCents)
                || !"eur".equalsIgnoreCase(currency)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Importo o valuta del pagamento non validi.");
        }
        if (!Boolean.TRUE.equals(entity.getPaid())) {
            entity.setPaid(true);
            repository.save(entity);
        }
    }

    private BookingResponse toResponse(BookingEntity entity) {
        BookingResponse response = new BookingResponse();
        response.setId(entity.getId());
        response.setDescription(entity.getDescription());
        response.setFirstName(entity.getFirstName());
        response.setLastName(entity.getLastName());
        response.setBookingDate(entity.getBookingDate());
        response.setCheckOutDate(entity.getCheckOutDate());
        response.setTotalAmountCents(entity.getTotalAmountCents());
        response.setPaid(Boolean.TRUE.equals(entity.getPaid()));
        if (entity.getLocation() != null) {
            LocationEntity location = entity.getLocation();
            response.setLocationId(location.getId());
            response.setLocationName(location.getName());
            response.setLocationCategory(
                    com.example.demo.model.BookingResponse.LocationCategoryEnum.fromValue(location.getCategory())
            );
            response.setImageUrl(location.getImageUrl());
        }
        return response;
    }

}
