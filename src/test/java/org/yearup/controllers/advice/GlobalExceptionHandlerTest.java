package org.yearup.controllers.advice;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.yearup.data.EmptyCartException;

import javax.validation.Valid;
import javax.validation.constraints.NotEmpty;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Checks that GlobalExceptionHandler turns each kind of exception into the
 * same ApiError JSON. A small fake controller throws each kind on purpose,
 * so no database or real endpoint is needed.
 */
class GlobalExceptionHandlerTest
{
    @RestController
    static class ThrowingController
    {
        @GetMapping("/bad-request")
        public void badRequest()
        {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "That username is not available.");
        }

        @GetMapping("/empty-cart")
        public void emptyCart()
        {
            throw new EmptyCartException(1);
        }

        @GetMapping("/unexpected")
        public void unexpected()
        {
            throw new IllegalStateException("database password is hunter2");
        }

        @GetMapping("/forbidden")
        public void forbidden()
        {
            throw new AccessDeniedException("not allowed");
        }

        @PostMapping("/validated")
        public void validated(@Valid @RequestBody NamedThing body)
        {
        }
    }

    static class NamedThing
    {
        @NotEmpty
        private String name;

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
    }

    private MockMvc mockMvc;

    @BeforeEach
    public void setup()
    {
        mockMvc = MockMvcBuilders.standaloneSetup(new ThrowingController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    public void responseStatusException_shouldKeepItsStatusAndMessage() throws Exception
    {
        mockMvc.perform(get("/bad-request"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value("That username is not available."))
                .andExpect(jsonPath("$.path").value("/bad-request"))
                .andExpect(jsonPath("$.timestamp", notNullValue()));
    }

    @Test
    public void emptyCart_shouldBeABadRequest() throws Exception
    {
        mockMvc.perform(get("/empty-cart"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Your cart is empty."));
    }

    @Test
    public void failedValidation_shouldNameTheField() throws Exception
    {
        mockMvc.perform(post("/validated").contentType(MediaType.APPLICATION_JSON).content("{ \"name\": \"\" }"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("name")));
    }

    @Test
    public void unreadableJson_shouldBeABadRequest() throws Exception
    {
        mockMvc.perform(post("/validated").contentType(MediaType.APPLICATION_JSON).content("{ not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("The request body could not be read."));
    }

    @Test
    public void unexpectedError_shouldBeAGeneric500_withoutTheDetails() throws Exception
    {
        mockMvc.perform(get("/unexpected"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.message").value("Something went wrong. Please try again."))
                .andExpect(content().string(not(containsString("hunter2"))));
    }

    @Test
    public void securityErrors_shouldBePassedOn_notTurnedInto500() throws Exception
    {
        // Spring Security turns this into a 401 or 403 (see ControllerSecurityTest).
        // Here there is no security layer, so the exception simply comes back out.
        Exception thrown = assertThrows(Exception.class, () -> mockMvc.perform(get("/forbidden")));
        assertInstanceOf(AccessDeniedException.class, thrown.getCause());
    }
}
