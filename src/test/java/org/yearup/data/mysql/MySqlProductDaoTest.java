package org.yearup.data.mysql;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.yearup.models.Product;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

    // search
    // test-data.sql has 12 products: 3 in category 1, 6 in category 2, 3 in category 3.

    @Test
    public void search_withNoFilters_shouldReturnAllProducts()
    {
        // act
        List<Product> actual = dao.search(null, null, null, null);

        // assert
        assertEquals(12, actual.size(), "With no filters, every product should come back.");
    }

    @Test
    public void search_byCategory_shouldReturnOnlyThatCategory()
    {
        // act
        List<Product> actual = dao.search(1, null, null, null);

        // assert
        assertEquals(3, actual.size());
        assertTrue(actual.stream().allMatch(p -> p.getCategoryId() == 1),
                "Every product returned should be in category 1.");
    }

    @Test
    public void search_byMinPrice_shouldReturnProductsAtOrAboveIt()
    {
        // arrange
        BigDecimal minPrice = new BigDecimal("100.00");

        // act
        List<Product> actual = dao.search(null, minPrice, null, null);

        // assert
        assertEquals(3, actual.size(), "Smartphone, Laptop and Cookware Set cost 100 or more.");
        assertTrue(actual.stream().allMatch(p -> p.getPrice().compareTo(minPrice) >= 0));
    }

    @Test
    public void search_byMaxPrice_shouldReturnProductsAtOrBelowIt()
    {
        // arrange
        BigDecimal maxPrice = new BigDecimal("50.00");

        // act
        List<Product> actual = dao.search(null, null, maxPrice, null);

        // assert
        assertEquals(3, actual.size(), "Men's T-Shirt, Men's Dress Shirt and Women's Blouse cost 50 or less.");
        assertTrue(actual.stream().allMatch(p -> p.getPrice().compareTo(maxPrice) <= 0));
    }

    @Test
    public void search_bySubCategory_shouldReturnOnlyThatSubCategory()
    {
        // act
        List<Product> actual = dao.search(null, null, null, "Blue");

        // assert
        assertEquals(2, actual.size(), "Men's Jeans and Women's Jeans are Blue.");
        assertTrue(actual.stream().allMatch(p -> p.getSubCategory().equals("Blue")));
    }

    @Test
    public void search_withAllFilters_shouldApplyThemTogether()
    {
        // act: category 2, priced between 50 and 70
        List<Product> actual = dao.search(2, new BigDecimal("50.00"), new BigDecimal("70.00"), null);

        // assert
        assertEquals(2, actual.size(), "Only Men's Jeans (59.99) and Women's Jeans (69.99) match.");
    }

    // create

    @Test
    public void create_shouldInsertProduct_andReturnItWithNewId()
    {
        // arrange
        Product newProduct = new Product(0, "Game Console", new BigDecimal("399.99"), 1,
                "A test console.", "White", 10, true, "console.jpg");

        // act
        Product created = dao.create(newProduct);

        // assert
        assertNotNull(created, "create should return the saved product.");
        assertTrue(created.getProductId() > 12, "The database should assign a new id after the 12 seed products.");
        assertEquals("Game Console", created.getName());
        assertEquals(new BigDecimal("399.99"), created.getPrice());

        Product reloaded = dao.getById(created.getProductId());
        assertNotNull(reloaded, "The new product should be readable from the database.");
    }

    // update

    @Test
    public void update_shouldChangeTheRow_withoutAddingANewOne()
    {
        // arrange: start from the real product so every field has a value
        Product changes = dao.getById(1);
        changes.setName("Smartphone Pro");
        changes.setPrice(new BigDecimal("599.99"));
        changes.setStock(25);

        // act
        dao.update(1, changes);

        // assert
        Product actual = dao.getById(1);
        assertAll(
                () -> assertEquals("Smartphone Pro", actual.getName()),
                () -> assertEquals(new BigDecimal("599.99"), actual.getPrice()),
                () -> assertEquals(25, actual.getStock())
        );
        assertEquals(12, dao.search(null, null, null, null).size(),
                "Updating must not create a duplicate product (regression check for issue #13).");
    }

    @Test
    public void update_withOnlyAPrice_shouldKeepEveryOtherField()
    {
        // arrange: product 3 (Headphones) is category 1, stock 100 and featured in test-data.sql.
        // Only the price is sent; every other field is left out (null), like a partial JSON body.
        Product changes = new Product();
        changes.setPrice(new BigDecimal("89.99"));

        // act
        dao.update(3, changes);

        // assert: the price changed and nothing else was reset to 0 or false (regression check for issue #41)
        Product actual = dao.getById(3);
        assertAll("only the price should change",
                () -> assertEquals(new BigDecimal("89.99"), actual.getPrice()),
                () -> assertEquals("Headphones", actual.getName()),
                () -> assertEquals(1, actual.getCategoryId()),
                () -> assertEquals(100, actual.getStock()),
                () -> assertTrue(actual.isFeatured())
        );
    }

    // delete

    @Test
    public void delete_shouldRemoveTheProduct()
    {
        // arrange: delete a product made by this test, so no other rows depend on it
        Product temp = dao.create(new Product(0, "Temp", new BigDecimal("1.00"), 1,
                "Delete me.", "Gray", 1, false, "temp.jpg"));

        // act
        dao.delete(temp.getProductId());

        // assert
        assertNull(dao.getById(temp.getProductId()), "The deleted product should no longer be found.");
    }
}
