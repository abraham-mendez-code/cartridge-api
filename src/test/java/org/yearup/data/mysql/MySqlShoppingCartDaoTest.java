package org.yearup.data.mysql;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.yearup.models.ShoppingCart;
import org.yearup.models.ShoppingCartItem;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class MySqlShoppingCartDaoTest extends BaseDaoTestClass
{
    // test-data.sql seeds two users and no cart rows, so every test starts with empty carts
    private static final int USER_ID = 1;
    private static final int OTHER_USER_ID = 2;

    private MySqlShoppingCartDao dao;

    @BeforeEach
    public void setup()
    {
        dao = new MySqlShoppingCartDao(dataSource);
    }

    // getByUserId

    @Test
    public void getByUserId_shouldReturnEmptyCart_whenUserHasNoItems()
    {
        // act
        ShoppingCart cart = dao.getByUserId(USER_ID);

        // assert
        assertNotNull(cart, "An empty cart should still be returned, not null.");
        assertAll("a new cart should be empty",
                () -> assertTrue(cart.getItems().isEmpty()),
                () -> assertEquals(0, cart.getTotal().compareTo(BigDecimal.ZERO))
        );
    }

    // addItem

    @Test
    public void addItem_shouldAddProduct_withQuantityOne()
    {
        // act
        dao.addItem(USER_ID, 1);

        // assert
        ShoppingCart cart = dao.getByUserId(USER_ID);
        ShoppingCartItem item = cart.get(1);
        assertNotNull(item, "Product 1 should be in the cart after addItem.");
        assertAll("the item should carry the product details from the join",
                () -> assertEquals(1, cart.getItems().size()),
                () -> assertEquals(1, item.getQuantity()),
                () -> assertEquals("Smartphone", item.getProduct().getName()),
                () -> assertEquals(new BigDecimal("499.99"), item.getProduct().getPrice())
        );
    }

    @Test
    public void addItem_twice_shouldIncreaseQuantity_notAddASecondRow()
    {
        // act
        dao.addItem(USER_ID, 1);
        dao.addItem(USER_ID, 1);

        // assert
        ShoppingCart cart = dao.getByUserId(USER_ID);
        assertAll("adding the same product again should bump the quantity",
                () -> assertEquals(1, cart.getItems().size()),
                () -> assertEquals(2, cart.get(1).getQuantity())
        );
    }

    // updateItem

    @Test
    public void updateItem_shouldSetQuantity()
    {
        // arrange
        dao.addItem(USER_ID, 1);

        // act
        dao.updateItem(USER_ID, 1, 5);

        // assert
        assertEquals(5, dao.getByUserId(USER_ID).get(1).getQuantity());
    }

    // clearCart

    @Test
    public void clearCart_shouldEmptyThatUsersCart_only()
    {
        // arrange
        dao.addItem(USER_ID, 1);
        dao.addItem(USER_ID, 2);
        dao.addItem(OTHER_USER_ID, 3);

        // act
        dao.clearCart(USER_ID);

        // assert
        assertAll("only user 1's cart should be cleared",
                () -> assertTrue(dao.getByUserId(USER_ID).getItems().isEmpty()),
                () -> assertEquals(1, dao.getByUserId(OTHER_USER_ID).getItems().size())
        );
    }

    // carts belong to one user

    @Test
    public void getByUserId_shouldNotReturn_anotherUsersItems()
    {
        // arrange
        dao.addItem(OTHER_USER_ID, 3);

        // act
        ShoppingCart cart = dao.getByUserId(USER_ID);

        // assert
        assertTrue(cart.getItems().isEmpty(), "User 1 should not see user 2's items.");
    }

    // getTotal

    @Test
    public void cartTotal_shouldAddUpPrice_timesQuantity()
    {
        // arrange: Smartphone 499.99 x1, Headphones 99.99 x2
        dao.addItem(USER_ID, 1);
        dao.addItem(USER_ID, 3);
        dao.updateItem(USER_ID, 3, 2);

        // act
        BigDecimal total = dao.getByUserId(USER_ID).getTotal();

        // assert
        assertEquals(0, new BigDecimal("699.97").compareTo(total),
                "Expected 499.99 + (99.99 x 2) = 699.97 but was " + total);
    }
}
