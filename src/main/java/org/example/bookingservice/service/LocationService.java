package org.example.bookingservice.service;

import com.example.demo.model.LocationResponse;
import lombok.RequiredArgsConstructor;
import org.example.bookingservice.entity.LocationEntity;
import org.example.bookingservice.repository.LocationRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@RequiredArgsConstructor
public class LocationService {

    private final LocationRepository repository;

    public List<LocationResponse> listLocations() {
        return repository.findAll().stream()
                .sorted((left, right) -> {
                    int categoryOrder = left.getCategory().compareTo(right.getCategory());
                    return categoryOrder != 0 ? categoryOrder : left.getName().compareTo(right.getName());
                })
                .map(this::toResponse)
                .toList();
    }

    public LocationEntity getLocation(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Location not found: " + id
                ));
    }

    private LocationResponse toResponse(LocationEntity entity) {
        LocationResponse response = new LocationResponse();
        response.setId(entity.getId());
        response.setName(entity.getName());
        response.setRegion(entity.getRegion());
        response.setCategory(LocationResponse.CategoryEnum.fromValue(entity.getCategory()));
        response.setImageUrl(entity.getImageUrl());
        return response;
    }
}
