package org.yearup.models;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Checks how Product turns into JSON and back. No database or Spring needed.
 */
class ProductJsonTest
{
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    public void toJson_shouldStillUseTheFieldName_featured() throws Exception
    {
        // arrange
        Product product = new Product(3, "Headphones", new BigDecimal("99.99"), 1,
                "Wireless", "White", 100, true, "headphones.jpg");

        // act
        String json = mapper.writeValueAsString(product);

        // assert: the frontend reads "featured", so the name must not change
        assertTrue(json.contains("\"featured\":true"), "JSON was: " + json);
    }

    @Test
    public void fromJson_shouldLeaveFieldsThatWereNotSent_asNull() throws Exception
    {
        // act: a partial update body with only a price
        Product product = mapper.readValue("{ \"price\": 89.99 }", Product.class);

        // assert: null means "not sent", which is what lets the update keep the old values
        assertAll("fields that were not sent",
                () -> assertEquals(new BigDecimal("89.99"), product.getPrice()),
                () -> assertNull(product.getCategoryId()),
                () -> assertNull(product.getStock()),
                () -> assertNull(product.isFeatured())
        );
    }
}
