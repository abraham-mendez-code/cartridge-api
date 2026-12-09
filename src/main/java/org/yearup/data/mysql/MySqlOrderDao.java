package org.yearup.data.mysql;

import org.springframework.stereotype.Component;
import org.yearup.data.EmptyCartException;
import org.yearup.data.OrderDao;
import org.yearup.models.Order;
import org.yearup.models.Profile;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Savepoint;
import java.sql.Statement;

@Component
public class MySqlOrderDao extends MySqlDaoBase implements OrderDao
{
    public MySqlOrderDao(DataSource dataSource)
    {
        super(dataSource);
    }

    @Override
    public Order checkOut(int userId, Profile profile)
    {
        Order order = new Order();
        order.setUserId(userId);
        order.setAddress(profile.getAddress());
        order.setCity(profile.getCity());
        order.setState(profile.getState());
        order.setZip(profile.getZip());

        try (Connection connection = getConnection())
        {
            // Normally the connection commits every statement on its own (auto commit).
            // Turning that off makes the three steps below one transaction.
            // If a caller already turned it off (the tests do), we join their transaction
            // instead and use a savepoint so a failure still undoes only our steps.
            boolean startedTransaction = connection.getAutoCommit();
            if (startedTransaction)
            {
                connection.setAutoCommit(false);
            }
            Savepoint beforeCheckout = connection.setSavepoint();

            try
            {
                if (countCartItems(connection, userId) == 0)
                {
                    throw new EmptyCartException(userId);
                }

                insertOrder(connection, order);
                insertLineItems(connection, order);
                clearCart(connection, userId);

                if (startedTransaction)
                {
                    connection.commit();
                }
                return order;
            }
            catch (SQLException | RuntimeException e)
            {
                // undo every step of this checkout, then report the failure
                connection.rollback(beforeCheckout);
                if (e instanceof RuntimeException runtimeException)
                {
                    throw runtimeException;
                }
                throw new RuntimeException(e);
            }
            finally
            {
                if (startedTransaction)
                {
                    connection.setAutoCommit(true);
                }
            }
        }
        catch (SQLException e)
        {
            throw new RuntimeException(e);
        }
    }

    // Each step below uses the connection it is given, so they all share one transaction.
    // They are protected so a test can replace one of them to simulate a failure.

    protected int countCartItems(Connection connection, int userId) throws SQLException
    {
        String sql = "SELECT COUNT(*) FROM shopping_cart WHERE user_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql))
        {
            statement.setInt(1, userId);
            try (ResultSet row = statement.executeQuery())
            {
                row.next();
                return row.getInt(1);
            }
        }
    }

    protected void insertOrder(Connection connection, Order order) throws SQLException
    {
        String sql = """
                INSERT INTO
                    orders(user_id, date, address, city, state, zip, shipping_amount)
                    VALUES(?, NOW(), ?, ?, ?, ?, ?);
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS))
        {
            statement.setInt(1, order.getUserId());
            statement.setString(2, order.getAddress());
            statement.setString(3, order.getCity());
            statement.setString(4, order.getState());
            statement.setString(5, order.getZip());
            statement.setDouble(6, order.getShippingFee());
            statement.executeUpdate();

            try (ResultSet keys = statement.getGeneratedKeys())
            {
                if (keys.next())
                {
                    order.setOrderId(keys.getInt(1));
                }
            }
        }
    }

    protected void insertLineItems(Connection connection, Order order) throws SQLException
    {
        // copies every cart row into the order; the discount rate is currently always 0
        String sql = """
                INSERT INTO
                    order_line_items(order_id, product_id, sales_price, quantity, discount)
                SELECT
                    ?
                    ,shopping_cart.product_id
                    ,(products.price * (1 - ?))
                    ,shopping_cart.quantity
                    ,?
                FROM
                    shopping_cart
                    JOIN products ON products.product_id = shopping_cart.product_id
                WHERE
                    shopping_cart.user_id = ?;
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql))
        {
            statement.setInt(1, order.getOrderId());
            statement.setDouble(2, 0);
            statement.setDouble(3, 0);
            statement.setInt(4, order.getUserId());
            statement.executeUpdate();
        }
    }

    protected void clearCart(Connection connection, int userId) throws SQLException
    {
        String sql = "DELETE FROM shopping_cart WHERE user_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql))
        {
            statement.setInt(1, userId);
            statement.executeUpdate();
        }
    }
}
