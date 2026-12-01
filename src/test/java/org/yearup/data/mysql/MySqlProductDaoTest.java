package org.yearup.data.mysql;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.yearup.models.Product;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

@SpringBootTest
class MySqlProductDaoTest extends BaseDaoTestClass
{
    private MySqlProductDao dao;

    @BeforeEach
    public void setup()
    {
        dao = new MySqlProductDao(dataSource);
    }

    @Test
    public void getById_shouldReturn_theCorrectProduct()
    {
        // arrange
        int productId = 1;

        // act
        Product actual = dao.getById(productId);

        // assert
        assertNotNull(actual, "Product 1 exists in test-data.sql, so it should be found.");
        assertAll("every field of product 1 should match test-data.sql",
                () -> assertEquals(1, actual.getProductId()),
                () -> assertEquals("Smartphone", actual.getName()),
                () -> assertEquals(new BigDecimal("499.99"), actual.getPrice()),
                () -> assertEquals(1, actual.getCategoryId()),
                () -> assertEquals("A powerful and feature-rich smartphone for all your communication needs.", actual.getDescription()),
                () -> assertEquals("Black", actual.getSubCategory()),
                () -> assertEquals(50, actual.getStock()),
                () -> assertFalse(actual.isFeatured()),
                () -> assertEquals("smartphone.jpg", actual.getImageUrl())
        );
    }

    @Test
    public void getById_shouldReturnNull_whenProductDoesNotExist()
    {
        // arrange
        int missingProductId = 999999;

        // act
        Product actual = dao.getById(missingProductId);

        // assert
        assertNull(actual, "No product has this id, so the DAO should return null.");
    }
}
