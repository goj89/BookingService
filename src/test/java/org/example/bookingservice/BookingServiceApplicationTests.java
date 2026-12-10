package org.example.bookingservice;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.hamcrest.Matchers.hasItem;

@SpringBootTest(properties = {
        "stripe.secret-key=",
        "stripe.webhook-secret=whsec_test_secret_for_webhook",
        "security.jwt.secret=test-secret-key-for-jwt-signing-at-least-32-bytes"
})
@AutoConfigureMockMvc
class BookingServiceApplicationTests {

    private static final String TEST_PASSWORD = "test-password-123";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String email;
    private String accessToken;

    @BeforeEach
    void registerTestAccount() throws Exception {
        email = "test-" + java.util.UUID.randomUUID() + "@example.com";
        String response = mockMvc.perform(post("/auth/register")
                        .contentType("application/json")
                        .content(authRequest(email, TEST_PASSWORD)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        accessToken = objectMapper.readTree(response).get("accessToken").asText();
    }

    @Test
    void createsAndListsBookingsFromDockerFrontendOrigin() throws Exception {
        mockMvc.perform(post("/booking")
                        .header("Authorization", bearerToken())
                        .header("Origin", "http://localhost:4300")
                        .contentType("application/json")
                        .content("""
                                {
                                  "description":"Test booking",
                                  "firstName":"Mario",
                                  "lastName":"Rossi",
                                  "bookingDate":"2026-12-15",
                                  "checkOutDate":"2026-12-17",
                                  "paid":true,
                                  "locationId":1
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.firstName").value("Mario"))
                .andExpect(jsonPath("$.lastName").value("Rossi"))
                .andExpect(jsonPath("$.bookingDate").value("2026-12-15"))
                .andExpect(jsonPath("$.checkOutDate").value("2026-12-17"))
                .andExpect(jsonPath("$.totalAmountCents").value(10000))
                .andExpect(jsonPath("$.paid").value(false))
                .andExpect(jsonPath("$.locationId").value(1))
                .andExpect(jsonPath("$.locationName").value("Amalfi"))
                .andExpect(jsonPath("$.locationCategory").value("MARE"))
                .andExpect(jsonPath("$.imageUrl").value("/location-images/amalfi.svg"));

        mockMvc.perform(get("/booking")
                        .header("Authorization", bearerToken())
                        .header("Origin", "http://localhost:4300"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:4300"))
                .andExpect(jsonPath("$..description", hasItem("Test booking")))
                .andExpect(jsonPath("$..firstName", hasItem("Mario")))
                .andExpect(jsonPath("$..lastName", hasItem("Rossi")))
                .andExpect(jsonPath("$..bookingDate", hasItem("2026-12-15")))
                .andExpect(jsonPath("$..paid", hasItem(false)))
                .andExpect(jsonPath("$..locationName", hasItem("Amalfi")));
    }

    @Test
    void defaultsPaidToFalseWhenCreatingBooking() throws Exception {
        mockMvc.perform(post("/booking")
                        .header("Authorization", bearerToken())
                        .contentType("application/json")
                        .content("""
                                {
                                  "description":"Unpaid booking",
                                  "firstName":"Giulia",
                                  "lastName":"Bianchi",
                                  "bookingDate":"2026-12-20",
                                  "checkOutDate":"2026-12-21",
                                  "locationId":1
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.paid").value(false));
    }

    @Test
    void rejectsCheckoutOnOrBeforeCheckin() throws Exception {
        mockMvc.perform(post("/booking")
                        .header("Authorization", bearerToken())
                        .contentType("application/json")
                        .content("""
                                {
                                  "description":"Invalid date range",
                                  "firstName":"Giulia",
                                  "lastName":"Bianchi",
                                  "bookingDate":"2026-12-20",
                                  "checkOutDate":"2026-12-20",
                                  "locationId":1
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void requiresStripeConfigurationToCreateCheckoutSession() throws Exception {
        String response = mockMvc.perform(post("/booking")
                        .header("Authorization", bearerToken())
                        .contentType("application/json")
                        .content("""
                                {
                                  "description":"Stripe configuration test",
                                  "firstName":"Luca",
                                  "lastName":"Verdi",
                                  "bookingDate":"2026-12-20",
                                  "checkOutDate":"2026-12-22",
                                  "locationId":1
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        long id = com.fasterxml.jackson.databind.json.JsonMapper.builder()
                .build()
                .readTree(response)
                .get("id")
                .asLong();

        mockMvc.perform(post("/booking/" + id + "/checkout-session")
                        .header("Authorization", bearerToken()))
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    void listsAvailableLocations() throws Exception {
        mockMvc.perform(get("/locations")
                        .header("Origin", "http://localhost:4300"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:4300"))
                .andExpect(jsonPath("$.length()").value(32))
                .andExpect(jsonPath("$[0].name").value("Amalfi"))
                .andExpect(jsonPath("$[0].category").value("MARE"))
                .andExpect(jsonPath("$[0].imageUrl").value("/location-images/amalfi.svg"));
    }

    @Test
    void allowsAngularDevelopmentOrigin() throws Exception {
        mockMvc.perform(get("/booking")
                        .header("Authorization", bearerToken())
                        .header("Origin", "http://localhost:4200"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:4200"));
    }

    @Test
    void loginReturnsBearerToken() throws Exception {
        mockMvc.perform(post("/auth/login")
                        .contentType("application/json")
                        .content(authRequest(email.toUpperCase(java.util.Locale.ROOT), TEST_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.expiresIn").value(900))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void rejectsDuplicateRegistrationAndInvalidLogin() throws Exception {
        mockMvc.perform(post("/auth/register")
                        .contentType("application/json")
                        .content(authRequest(email, TEST_PASSWORD)))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/auth/login")
                        .contentType("application/json")
                        .content(authRequest(email, "wrong-password")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void bookingEndpointsRequireAuthentication() throws Exception {
        mockMvc.perform(get("/booking"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void usersCanOnlyReadTheirOwnBookings() throws Exception {
        String response = mockMvc.perform(post("/booking")
                        .header("Authorization", bearerToken())
                        .contentType("application/json")
                        .content("""
                                {
                                  "description":"Private booking",
                                  "firstName":"Mario",
                                  "lastName":"Rossi",
                                  "bookingDate":"2026-12-15",
                                  "checkOutDate":"2026-12-17",
                                  "locationId":1
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        long bookingId = objectMapper.readTree(response).get("id").asLong();

        String otherToken = registerAnotherAccount();
        mockMvc.perform(get("/booking/" + bookingId)
                        .header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/booking")
                        .header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(post("/booking/" + bookingId + "/checkout-session")
                        .header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isNotFound());
    }

    @Test
    void successfulStripeWebhookMarksBookingPaid() throws Exception {
        String response = mockMvc.perform(post("/booking")
                        .header("Authorization", bearerToken())
                        .contentType("application/json")
                        .content("""
                                {
                                  "description":"Stripe webhook test",
                                  "firstName":"Fabio",
                                  "lastName":"Goj",
                                  "bookingDate":"2026-12-23",
                                  "checkOutDate":"2026-12-30",
                                  "locationId":1
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.paid").value(false))
                .andReturn()
                .getResponse()
                .getContentAsString();
        long bookingId = objectMapper.readTree(response).get("id").asLong();

        String payload = """
                {
                  "id":"evt_test_payment",
                  "object":"event",
                  "type":"checkout.session.completed",
                  "data":{"object":{
                    "id":"cs_test_payment",
                    "object":"checkout.session",
                    "payment_status":"paid",
                    "amount_total":35000,
                    "currency":"eur",
                    "metadata":{"bookingId":"%d"}
                  }}
                }
                """.formatted(bookingId);
        long timestamp = System.currentTimeMillis() / 1000;
        String signature = stripeSignature(payload, timestamp);

        mockMvc.perform(post("/payments/stripe/webhook")
                        .header("Stripe-Signature", signature)
                        .contentType("application/json")
                        .content(payload))
                .andExpect(status().isOk());

        mockMvc.perform(get("/booking/" + bookingId)
                        .header("Authorization", bearerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paid").value(true));
    }

    private String registerAnotherAccount() throws Exception {
        String otherEmail = "other-" + java.util.UUID.randomUUID() + "@example.com";
        String response = mockMvc.perform(post("/auth/register")
                        .contentType("application/json")
                        .content(authRequest(otherEmail, TEST_PASSWORD)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        JsonNode json = objectMapper.readTree(response);
        return json.get("accessToken").asText();
    }

    private String bearerToken() {
        return "Bearer " + accessToken;
    }

    private String authRequest(String requestEmail, String password) {
        return """
                {"email":"%s","password":"%s"}
                """.formatted(requestEmail, password);
    }

    private String stripeSignature(String payload, long timestamp) throws Exception {
        String signedPayload = timestamp + "." + payload;
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec("whsec_test_secret_for_webhook".getBytes(StandardCharsets.UTF_8),
                "HmacSHA256"));
        byte[] digest = mac.doFinal(signedPayload.getBytes(StandardCharsets.UTF_8));
        return "t=" + timestamp + ",v1=" + HexFormat.of().formatHex(digest);
    }
}
