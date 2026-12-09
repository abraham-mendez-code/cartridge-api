package org.yearup.data.mysql;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.yearup.data.EmptyCartException;
import org.yearup.models.Order;
import org.yearup.models.Profile;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class MySqlOrderDaoTest extends BaseDaoTestClass
{
    // test-data.sql seeds user 1 with a Dallas, TX 75051 profile and no orders
    private static final int USER_ID = 1;
    private static final int OTHER_USER_ID = 2;

    private MySqlOrderDao dao;
    private MySqlShoppingCartDao cartDao;
    private MySqlProfileDao profileDao;

    @BeforeEach
    public void setup()
    {
        dao = new MySqlOrderDao(dataSource);
        cartDao = new MySqlShoppingCartDao(dataSource);
        profileDao = new MySqlProfileDao(dataSource);
    }

    @Test
    public void checkOut_shouldSaveOrder_withProfileAddress_andShippingFee() throws SQLException
    {
        // arrange
        cartDao.addItem(USER_ID, 1);
        Profile profile = profileDao.getByUserId(USER_ID);

        // act
        Order order = dao.checkOut(USER_ID, profile);

        // assert: the returned order has a new id
        assertTrue(order.getOrderId() > 0, "checkOut should set the generated order id.");

        // assert: the saved row matches the profile
        try (PreparedStatement statement = connection().prepareStatement(
                "SELECT * FROM orders WHERE order_id = ?"))
        {
            statement.setInt(1, order.getOrderId());
            try (ResultSet row = statement.executeQuery())
            {
                assertTrue(row.next(), "The order row should exist.");
                assertAll("saved order",
                        () -> assertEquals(USER_ID, row.getInt("user_id")),
                        () -> assertEquals("789 Oak Avenue", row.getString("address")),
                        () -> assertEquals("Dallas", row.getString("city")),
                        () -> assertEquals("TX", row.getString("state")),
                        () -> assertEquals("75051", row.getString("zip")),
                        () -> assertEquals(0, new BigDecimal("10.99").compareTo(row.getBigDecimal("shipping_amount")))
                );
            }
        }
    }

    @Test
    public void checkOut_shouldSaveOneLineItem_perCartItem() throws SQLException
    {
        // arrange: Smartphone x1, Headphones x2
        cartDao.addItem(USER_ID, 1);
        cartDao.addItem(USER_ID, 3);
        cartDao.updateItem(USER_ID, 3, 2);

        // act
        Order order = dao.checkOut(USER_ID, profileDao.getByUserId(USER_ID));

        // assert
        assertEquals(2, countLineItems(order.getOrderId()), "Two cart items should become two line items.");
        try (PreparedStatement statement = connection().prepareStatement(
                "SELECT * FROM order_line_items WHERE order_id = ? AND product_id = 3"))
        {
            statement.setInt(1, order.getOrderId());
            try (ResultSet row = statement.executeQuery())
            {
                assertTrue(row.next(), "Headphones should be on the order.");
                assertAll("headphones line item",
                        () -> assertEquals(2, row.getInt("quantity")),
                        () -> assertEquals(0, new BigDecimal("99.99").compareTo(row.getBigDecimal("sales_price"))),
                        () -> assertEquals(0, BigDecimal.ZERO.compareTo(row.getBigDecimal("discount")))
                );
            }
        }
    }

    @Test
    public void checkOut_shouldOnlyInclude_thisUsersCart() throws SQLException
    {
        // arrange: each user has one different item
        cartDao.addItem(USER_ID, 1);
        cartDao.addItem(OTHER_USER_ID, 4);

        // act
        Order order = dao.checkOut(USER_ID, profileDao.getByUserId(USER_ID));

        // assert
        assertAll("only user 1 is affected",
                () -> assertEquals(1, countLineItems(order.getOrderId()), "Only user 1's item should be on the order."),
                () -> assertEquals(1, cartDao.getByUserId(OTHER_USER_ID).getItems().size(), "User 2's cart should be untouched.")
        );
    }

    @Test
    public void secondCheckOut_shouldNotCopy_itemsOntoTheFirstOrder() throws SQLException
    {
        // arrange: a first order, then a new cart
        cartDao.addItem(USER_ID, 1);
        Order first = dao.checkOut(USER_ID, profileDao.getByUserId(USER_ID));
        cartDao.addItem(USER_ID, 2);

        // act
        Order second = dao.checkOut(USER_ID, profileDao.getByUserId(USER_ID));

        // assert
        assertAll("each order keeps only its own items",
                () -> assertEquals(1, countLineItems(first.getOrderId())),
                () -> assertEquals(1, countLineItems(second.getOrderId()))
        );
    }

    @Test
    public void checkOut_shouldClearTheCart()
    {
        // arrange
        cartDao.addItem(USER_ID, 1);
        cartDao.addItem(USER_ID, 2);

        // act
        dao.checkOut(USER_ID, profileDao.getByUserId(USER_ID));

        // assert
        assertTrue(cartDao.getByUserId(USER_ID).getItems().isEmpty(), "The cart should be empty after checkout.");
    }

    @Test
    public void checkOut_withEmptyCart_shouldBeRejected_andSaveNothing() throws SQLException
    {
        // act and assert: the cart is empty, so checkout refuses
        assertThrows(EmptyCartException.class,
                () -> dao.checkOut(USER_ID, profileDao.getByUserId(USER_ID)));

        // assert: no order was created
        assertEquals(0, countOrders(USER_ID), "An empty cart should not create an order.");
    }

    @Test
    public void checkOut_whenAStepFails_shouldSaveNothing_andKeepTheCart() throws SQLException
    {
        // arrange: a DAO whose line item step always fails, after the order row is already inserted
        MySqlOrderDao failingDao = new MySqlOrderDao(dataSource)
        {
            @Override
            protected void insertLineItems(Connection connection, Order order) throws SQLException
            {
                throw new SQLException("Simulated failure while saving line items.");
            }
        };
        cartDao.addItem(USER_ID, 1);
        cartDao.addItem(USER_ID, 3);

        // act
        assertThrows(RuntimeException.class,
                () -> failingDao.checkOut(USER_ID, profileDao.getByUserId(USER_ID)));

        // assert: the order insert was undone and the cart is exactly as before
        assertAll("nothing from the failed checkout is kept",
                () -> assertEquals(0, countOrders(USER_ID), "The order row should be rolled back."),
                () -> assertEquals(2, cartDao.getByUserId(USER_ID).getItems().size(), "The cart should be unchanged.")
        );
    }

    // helpers

    private Connection connection() throws SQLException
    {
        // the test data source shares one connection, so this sees the same uncommitted rows as the DAO
        return dataSource.getConnection();
    }

    private int countLineItems(int orderId) throws SQLException
    {
        try (PreparedStatement statement = connection().prepareStatement(
                "SELECT COUNT(*) FROM order_line_items WHERE order_id = ?"))
        {
            statement.setInt(1, orderId);
            try (ResultSet row = statement.executeQuery())
            {
                row.next();
                return row.getInt(1);
            }
        }
    }

    private int countOrders(int userId) throws SQLException
    {
        try (PreparedStatement statement = connection().prepareStatement(
                "SELECT COUNT(*) FROM orders WHERE user_id = ?"))
        {
            statement.setInt(1, userId);
            try (ResultSet row = statement.executeQuery())
            {
                row.next();
                return row.getInt(1);
            }
        }
    }
}
