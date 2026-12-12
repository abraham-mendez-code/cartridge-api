package org.yearup.controllers;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.yearup.controllers.advice.GlobalExceptionHandler;
import org.yearup.data.EmptyCartException;
import org.yearup.data.OrderDao;
import org.yearup.data.ProfileDao;
import org.yearup.data.UserDao;
import org.yearup.models.Order;
import org.yearup.models.Profile;
import org.yearup.models.User;

import java.security.Principal;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests the /orders checkout endpoint without a database. The DAOs are
 * Mockito fakes, so each test decides what checkout does.
 */
class OrderControllerTest
{
    private static final int USER_ID = 1;
    private static final Principal LOGGED_IN_USER = () -> "user";

    private OrderDao orderDao;
    private MockMvc mockMvc;

    @BeforeEach
    public void setup()
    {
        orderDao = mock(OrderDao.class);
        UserDao userDao = mock(UserDao.class);
        ProfileDao profileDao = mock(ProfileDao.class);

        when(userDao.getByUserName("user")).thenReturn(new User(USER_ID, "user", "", "USER"));
        when(profileDao.getByUserId(USER_ID)).thenReturn(new Profile());

        // the controller no longer catches errors itself, so the test needs the global handler too
        mockMvc = MockMvcBuilders.standaloneSetup(new OrderController(orderDao, userDao, profileDao))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    public void checkOut_shouldReturnOk_whenCheckoutSucceeds() throws Exception
    {
        // arrange
        when(orderDao.checkOut(eq(USER_ID), any(Profile.class))).thenReturn(new Order());

        // act and assert
        mockMvc.perform(post("/orders").principal(LOGGED_IN_USER))
                .andExpect(status().isOk());
    }

    @Test
    public void checkOut_shouldReturnBadRequest_whenCartIsEmpty() throws Exception
    {
        // arrange
        when(orderDao.checkOut(eq(USER_ID), any(Profile.class))).thenThrow(new EmptyCartException(USER_ID));

        // act and assert
        mockMvc.perform(post("/orders").principal(LOGGED_IN_USER))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Your cart is empty."));
    }
}
