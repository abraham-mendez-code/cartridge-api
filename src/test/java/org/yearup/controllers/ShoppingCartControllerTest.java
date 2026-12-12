package org.yearup.controllers;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.yearup.controllers.advice.GlobalExceptionHandler;
import org.yearup.data.ProductDao;
import org.yearup.data.ShoppingCartDao;
import org.yearup.data.UserDao;
import org.yearup.models.User;

import java.security.Principal;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Checks the error responses of /cart. Access rules are covered by
 * ControllerSecurityTest, so these tests skip security.
 */
class ShoppingCartControllerTest
{
    private static final Principal LOGGED_IN_USER = () -> "user";

    private ShoppingCartDao shoppingCartDao;
    private MockMvc mockMvc;

    @BeforeEach
    public void setup()
    {
        shoppingCartDao = mock(ShoppingCartDao.class);
        UserDao userDao = mock(UserDao.class);
        when(userDao.getByUserName("user")).thenReturn(new User(1, "user", "", "USER"));

        mockMvc = MockMvcBuilders.standaloneSetup(
                        new ShoppingCartController(shoppingCartDao, userDao, mock(ProductDao.class)))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    public void updateCart_withNegativeQuantity_shouldReturn400_andChangeNothing() throws Exception
    {
        // before #49 this threw a plain Exception, which the catch all turned into a 500
        mockMvc.perform(put("/cart/products/1").principal(LOGGED_IN_USER)
                        .contentType(MediaType.APPLICATION_JSON).content("{ \"quantity\": -1 }"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Quantity cannot be negative."));
        verify(shoppingCartDao, never()).updateItem(anyInt(), anyInt(), anyInt());
    }

    @Test
    public void updateCart_withValidQuantity_shouldUpdateTheItem() throws Exception
    {
        mockMvc.perform(put("/cart/products/1").principal(LOGGED_IN_USER)
                        .contentType(MediaType.APPLICATION_JSON).content("{ \"quantity\": 3 }"))
                .andExpect(status().isOk());
        verify(shoppingCartDao).updateItem(1, 1, 3);
    }
}
