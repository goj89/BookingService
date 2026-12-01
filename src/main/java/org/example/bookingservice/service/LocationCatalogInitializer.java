package org.example.bookingservice.service;

import lombok.RequiredArgsConstructor;
import org.example.bookingservice.entity.LocationEntity;
import org.example.bookingservice.repository.LocationRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

@Component
@RequiredArgsConstructor
public class LocationCatalogInitializer implements ApplicationRunner {

    private final LocationRepository repository;
    private static final Pattern NON_ASCII_ALPHANUMERIC = Pattern.compile("[^a-z0-9]+");

    private static final List<String[]> LOCATIONS = List.of(
            new String[]{"Amalfi", "Campania", "MARE"},
            new String[]{"Anacapri", "Campania", "MARE"},
            new String[]{"Cefalù", "Sicilia", "MARE"},
            new String[]{"Cinque Terre", "Liguria", "MARE"},
            new String[]{"Costa Smeralda", "Sardegna", "MARE"},
            new String[]{"Gallipoli", "Puglia", "MARE"},
            new String[]{"Ischia", "Campania", "MARE"},
            new String[]{"Lampedusa", "Sicilia", "MARE"},
            new String[]{"Otranto", "Puglia", "MARE"},
            new String[]{"Polignano a Mare", "Puglia", "MARE"},
            new String[]{"Portofino", "Liguria", "MARE"},
            new String[]{"Positano", "Campania", "MARE"},
            new String[]{"Rimini", "Emilia-Romagna", "MARE"},
            new String[]{"San Vito Lo Capo", "Sicilia", "MARE"},
            new String[]{"Sestri Levante", "Liguria", "MARE"},
            new String[]{"Taormina", "Sicilia", "MARE"},
            new String[]{"Alpe di Siusi", "Trentino-Alto Adige", "MONTAGNA"},
            new String[]{"Bormio", "Lombardia", "MONTAGNA"},
            new String[]{"Cortina d'Ampezzo", "Veneto", "MONTAGNA"},
            new String[]{"Courmayeur", "Valle d'Aosta", "MONTAGNA"},
            new String[]{"Madonna di Campiglio", "Trentino-Alto Adige", "MONTAGNA"},
            new String[]{"Ortisei", "Trentino-Alto Adige", "MONTAGNA"},
            new String[]{"Passo del Tonale", "Trentino-Alto Adige", "MONTAGNA"},
            new String[]{"Prato allo Stelvio", "Trentino-Alto Adige", "MONTAGNA"},
            new String[]{"Roccaraso", "Abruzzo", "MONTAGNA"},
            new String[]{"Sestriere", "Piemonte", "MONTAGNA"},
            new String[]{"Stelvio", "Trentino-Alto Adige", "MONTAGNA"},
            new String[]{"Tarvisio", "Friuli-Venezia Giulia", "MONTAGNA"},
            new String[]{"Val Gardena", "Trentino-Alto Adige", "MONTAGNA"},
            new String[]{"Val di Fassa", "Trentino-Alto Adige", "MONTAGNA"},
            new String[]{"Val di Sole", "Trentino-Alto Adige", "MONTAGNA"},
            new String[]{"Valtournenche", "Valle d'Aosta", "MONTAGNA"}
    );

    @Override
    public void run(ApplicationArguments args) {
        for (String[] location : LOCATIONS) {
            LocationEntity entity = repository.findByName(location[0])
                    .orElseGet(LocationEntity::new);
            entity.setName(location[0]);
            entity.setRegion(location[1]);
            entity.setCategory(location[2]);
            entity.setImageUrl("/location-images/" + slug(location[0]) + ".svg");
            repository.save(entity);
        }
    }

    private String slug(String name) {
        String normalized = Normalizer.normalize(name, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT);
        return NON_ASCII_ALPHANUMERIC.matcher(normalized)
                .replaceAll("-")
                .replaceAll("^-|-$", "");
    }
}
