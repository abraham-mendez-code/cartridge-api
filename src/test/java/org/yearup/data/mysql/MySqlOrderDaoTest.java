package org.yearup.data.mysql;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.yearup.models.Order;
import org.yearup.models.Profile;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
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
        assertEquals(1, countLineItems(order.getOrderId()), "Only user 1's item should be on the order.");
    }

    @Test
    public void secondCheckOut_shouldNotCopy_itemsOntoTheFirstOrder() throws SQLException
    {
        // arrange: a first order, then a new cart
        cartDao.addItem(USER_ID, 1);
        Order first = dao.checkOut(USER_ID, profileDao.getByUserId(USER_ID));
        cartDao.clearCart(USER_ID);
        cartDao.addItem(USER_ID, 2);

        // act
        Order second = dao.checkOut(USER_ID, profileDao.getByUserId(USER_ID));

        // assert
        assertAll("each order keeps only its own items",
                () -> assertEquals(1, countLineItems(first.getOrderId())),
                () -> assertEquals(1, countLineItems(second.getOrderId()))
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
}
