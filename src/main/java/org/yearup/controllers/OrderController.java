package org.yearup.controllers;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.yearup.data.OrderDao;
import org.yearup.data.ProfileDao;
import org.yearup.data.UserDao;
import org.yearup.models.Order;
import org.yearup.models.Profile;
import org.yearup.models.User;

import java.security.Principal;

@RestController
@RequestMapping("orders")
@CrossOrigin
public class OrderController
{
    // CLASS ATTRIBUTES
    private final OrderDao orderDao;
    private final UserDao userDao;
    private final ProfileDao profileDao;

    @Autowired
    public OrderController(OrderDao orderDao, UserDao userDao, ProfileDao profileDao) {
        this.orderDao = orderDao;
        this.userDao = userDao;
        this.profileDao = profileDao;
    }

    // Errors are not caught here. GlobalExceptionHandler turns EmptyCartException
    // into a 400 and anything unexpected into a 500.
    @PostMapping
    @PreAuthorize("isAuthenticated()")
    public Order checkOut(Principal principal) {
        User user = userDao.getByUserName(principal.getName());
        int userId = user.getId();

        Profile profile = profileDao.getByUserId(userId);

        // saves the order and its items and clears the cart, all in one transaction
        return orderDao.checkOut(userId, profile);
    }
}
