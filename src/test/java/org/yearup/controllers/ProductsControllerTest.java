package org.yearup.controllers;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.yearup.controllers.advice.GlobalExceptionHandler;
import org.yearup.data.ProductDao;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Checks the error responses of /products. Access rules are covered by
 * ControllerSecurityTest, so these tests skip security.
 */
class ProductsControllerTest
{
    private ProductDao productDao;
    private MockMvc mockMvc;

    @BeforeEach
    public void setup()
    {
        productDao = mock(ProductDao.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new ProductsController(productDao))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    public void getById_shouldReturn404_whenProductDoesNotExist() throws Exception
    {
        // before #49 the catch all turned this 404 into a 500
        when(productDao.getById(anyInt())).thenReturn(null);

        mockMvc.perform(get("/products/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Product not found."));
    }

    @Test
    public void delete_shouldReturn404_andDeleteNothing_whenProductDoesNotExist() throws Exception
    {
        when(productDao.getById(anyInt())).thenReturn(null);

        mockMvc.perform(delete("/products/999"))
                .andExpect(status().isNotFound());
        verify(productDao, never()).delete(anyInt());
    }

    @Test
    public void search_shouldReturnAGeneric500_whenTheDatabaseFails() throws Exception
    {
        when(productDao.search(null, null, null, null)).thenThrow(new RuntimeException("connection refused"));

        mockMvc.perform(get("/products"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("Something went wrong. Please try again."));
    }
}
