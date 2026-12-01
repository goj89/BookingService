package org.example.bookingservice.entity;
import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDate;

@Entity
@Data
@Table(name = "BOOKING")
public class BookingEntity {


    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String description;

    private String firstName;

    private String lastName;

    private LocalDate bookingDate;

    private LocalDate checkOutDate;

    private Long totalAmountCents;

    private Boolean paid = false;

    @ManyToOne
    @JoinColumn(name = "location_id")
    private LocationEntity location;

    @ManyToOne
    @JoinColumn(name = "user_id")
    private UserEntity user;

}
