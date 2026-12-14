package org.yearup.controllers;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.yearup.data.CategoryDao;
import org.yearup.data.OrderDao;
import org.yearup.data.ProductDao;
import org.yearup.data.ProfileDao;
import org.yearup.data.ShoppingCartDao;
import org.yearup.data.UserDao;
import org.yearup.models.Product;
import org.yearup.models.User;
import org.yearup.security.JwtAccessDeniedHandler;
import org.yearup.security.JwtAuthenticationEntryPoint;
import org.yearup.security.UserModelDetailsService;
import org.yearup.security.jwt.TokenProvider;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Checks who is allowed to call each endpoint. This class is also the
 * reference for the API's access rules:
 *
 * <table>
 *   <caption>Who can call what</caption>
 *   <tr><th>Endpoint</th><th>Anyone</th><th>Logged in user</th><th>Admin</th></tr>
 *   <tr><td>GET /products, GET /categories</td><td>yes</td><td>yes</td><td>yes</td></tr>
 *   <tr><td>POST /login, POST /register</td><td>yes</td><td>yes</td><td>yes</td></tr>
 *   <tr><td>/cart, /profile, POST /orders</td><td>no (401)</td><td>yes</td><td>yes</td></tr>
 *   <tr><td>POST, PUT, DELETE on /products and /categories</td><td>no (401)</td><td>no (403)</td><td>yes</td></tr>
 *   <tr><td>PUT /users/{id}/role</td><td>no (401)</td><td>no (403)</td><td>yes</td></tr>
 * </table>
 *
 * <p>401 Unauthorized means "you are not logged in". 403 Forbidden means
 * "you are logged in, but your role is not allowed to do this".
 *
 * <p>{@code @WebMvcTest} starts only the web and security layers, not the
 * database. Every DAO is a Mockito fake ({@code @MockBean}), so these tests
 * check the access rules and nothing else. {@code @WithMockUser} pretends a
 * user with the given role is logged in, so no real JWT is needed.
 */
@WebMvcTest
@Import({JwtAuthenticationEntryPoint.class, JwtAccessDeniedHandler.class})
class ControllerSecurityTest
{
    @Autowired
    private MockMvc mockMvc;

    @MockBean private ProductDao productDao;
    @MockBean private CategoryDao categoryDao;
    @MockBean private ShoppingCartDao shoppingCartDao;
    @MockBean private ProfileDao profileDao;
    @MockBean private OrderDao orderDao;
    @MockBean private UserDao userDao;
    @MockBean private TokenProvider tokenProvider;
    @MockBean private UserModelDetailsService userModelDetailsService;

    private static final String PRODUCT_JSON = """
            { "name": "Test Product", "price": 9.99, "categoryId": 1 }
            """;
    private static final String CATEGORY_JSON = """
            { "name": "Test Category", "description": "For tests" }
            """;
    private static final String ROLE_JSON = """
            { "role": "ADMIN" }
            """;

    @BeforeEach
    public void setup()
    {
        // the logged in endpoints look the user up by name; return a user so they can run
        when(userDao.getByUserName(anyString())).thenReturn(new User(1, "user", "", "USER"));
        // delete looks the product up first; return one so delete reaches its normal path
        when(productDao.getById(anyInt())).thenReturn(new Product());
        // the role change looks the target user up; someone other than the caller
        when(userDao.getUserById(anyInt())).thenReturn(new User(5, "someone", "", "USER"));
    }

    @Nested
    class Anyone
    {
        @Test
        public void canBrowseProductsAndCategories() throws Exception
        {
            mockMvc.perform(get("/products")).andExpect(status().isOk());
            mockMvc.perform(get("/categories")).andExpect(status().isOk());
        }

        @Test
        public void isRejectedFromCartProfileAndOrders() throws Exception
        {
            mockMvc.perform(get("/cart")).andExpect(status().isUnauthorized());
            mockMvc.perform(get("/profile")).andExpect(status().isUnauthorized());
            mockMvc.perform(post("/orders")).andExpect(status().isUnauthorized());
        }

        @Test
        public void isRejectedFromChangingProducts() throws Exception
        {
            mockMvc.perform(post("/products").contentType(MediaType.APPLICATION_JSON).content(PRODUCT_JSON))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        public void isRejectedFromChangingRoles() throws Exception
        {
            mockMvc.perform(put("/users/5/role").contentType(MediaType.APPLICATION_JSON).content(ROLE_JSON))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @WithMockUser(username = "user", roles = "USER")
    class LoggedInUser
    {
        @Test
        public void canUseTheirCartAndProfile() throws Exception
        {
            mockMvc.perform(get("/cart")).andExpect(status().isOk());
            mockMvc.perform(get("/profile")).andExpect(status().isOk());
        }

        @Test
        public void isForbiddenFromChangingProducts() throws Exception
        {
            mockMvc.perform(post("/products").contentType(MediaType.APPLICATION_JSON).content(PRODUCT_JSON))
                    .andExpect(status().isForbidden());
            mockMvc.perform(put("/products/1").contentType(MediaType.APPLICATION_JSON).content(PRODUCT_JSON))
                    .andExpect(status().isForbidden());
            mockMvc.perform(delete("/products/1")).andExpect(status().isForbidden());
        }

        @Test
        public void isForbiddenFromChangingCategories() throws Exception
        {
            mockMvc.perform(post("/categories").contentType(MediaType.APPLICATION_JSON).content(CATEGORY_JSON))
                    .andExpect(status().isForbidden());
            mockMvc.perform(put("/categories/1").contentType(MediaType.APPLICATION_JSON).content(CATEGORY_JSON))
                    .andExpect(status().isForbidden());
            mockMvc.perform(delete("/categories/1")).andExpect(status().isForbidden());
        }

        @Test
        public void isForbiddenFromChangingRoles() throws Exception
        {
            // a regular user must never be able to make themselves or anyone else an admin
            mockMvc.perform(put("/users/5/role").contentType(MediaType.APPLICATION_JSON).content(ROLE_JSON))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @WithMockUser(username = "admin", roles = "ADMIN")
    class Admin
    {
        @Test
        public void canChangeProducts() throws Exception
        {
            mockMvc.perform(post("/products").contentType(MediaType.APPLICATION_JSON).content(PRODUCT_JSON))
                    .andExpect(status().is2xxSuccessful());
            mockMvc.perform(put("/products/1").contentType(MediaType.APPLICATION_JSON).content(PRODUCT_JSON))
                    .andExpect(status().is2xxSuccessful());
            mockMvc.perform(delete("/products/1")).andExpect(status().is2xxSuccessful());
        }

        @Test
        public void canChangeCategories() throws Exception
        {
            mockMvc.perform(post("/categories").contentType(MediaType.APPLICATION_JSON).content(CATEGORY_JSON))
                    .andExpect(status().is2xxSuccessful());
            mockMvc.perform(put("/categories/1").contentType(MediaType.APPLICATION_JSON).content(CATEGORY_JSON))
                    .andExpect(status().is2xxSuccessful());
            mockMvc.perform(delete("/categories/1")).andExpect(status().is2xxSuccessful());
        }

        @Test
        public void canChangeRoles() throws Exception
        {
            mockMvc.perform(put("/users/5/role").contentType(MediaType.APPLICATION_JSON).content(ROLE_JSON))
                    .andExpect(status().is2xxSuccessful());
        }
    }
}
