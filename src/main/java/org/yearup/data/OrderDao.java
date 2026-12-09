package org.yearup.data;

import org.yearup.models.Order;
import org.yearup.models.Profile;

public interface OrderDao
{
    /**
     * Turns the user's cart into an order. Saving the order, saving its line
     * items and clearing the cart happen in one transaction, so either all of
     * them are saved or none are.
     *
     * @param userId  the user checking out
     * @param profile the user's profile, used for the shipping address
     * @return the saved order, with its generated id
     * @throws EmptyCartException if the user's cart is empty
     */
    Order checkOut(int userId, Profile profile);
}
