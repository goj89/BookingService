package org.example.bookingservice.repository;


import org.example.bookingservice.entity.BookingEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BookingRepository extends JpaRepository<BookingEntity, Long> {
    List<BookingEntity> findAllByUserEmailIgnoreCase(String email);

    Optional<BookingEntity> findByIdAndUserEmailIgnoreCase(Long id, String email);
}
